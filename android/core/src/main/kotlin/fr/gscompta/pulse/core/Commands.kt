package fr.gscompta.pulse.core

import java.time.Instant

// Toutes les écritures passent par run() : exécution sur une copie, puis validation de TOUS les invariants.
fun <T> run(state: State, action: String, block: State.() -> T): Pair<State, T> {
    val s = state.deepCopy()
    val result = s.block()
    val errs = integrity(s)
    if (errs.isNotEmpty()) fail(errs.first())
    s.audit += Audit(Instant.now().toString(), s.seq, action, result as? String)
    if (s.audit.size > 2000) repeat(s.audit.size - 2000) { s.audit.removeAt(0) }
    return s to result
}

private fun State.nid(p: String) = p + (++seq)
private fun isDate(d: String?) = d != null && Regex("""^\d{4}-\d{2}-\d{2}$""").matches(d)
private fun State.liveClient(id: String) = clients.any { it.id == id && it.mergedInto == null }
private fun State.productUsed(id: String) = orders.any { o -> o.lines.any { it.productId == id } } || purchases.any { it.productId == id } || adjustments.any { it.productId == id }

private fun State.checkLines(lines: List<Line>) {
    need(lines.isNotEmpty(), "Au moins un produit est requis.")
    for (l in lines) {
        need(products.any { it.id == l.productId }, "Produit introuvable.")
        need(l.qty > 0, "Quantité invalide.")
        need(l.price >= 0, "Prix de vente invalide.")
    }
}
private fun State.addAlloc(paymentId: String, orderId: String, amount: Long, date: String) {
    need(amount > 0, "Affectation invalide.")
    val p = payments.find { it.id == paymentId }; val o = orders.find { it.id == orderId }
    need(p != null && o != null && !o.deleted, "Affectation impossible.")
    need(p!!.clientId == o!!.clientId, "Règlement et commande de clients différents.")
    allocations += Allocation(nid("k"), seq, date, paymentId, orderId, amount)
}

fun State.setSettings(n: Settings) {
    need(isDate(n.openingDate), "Date d’ouverture invalide.")
    settings = n
}

fun State.addClient(name: String, phone: String = "", address: String = ""): String {
    need(name.isNotBlank(), "Nom du client obligatoire.")
    val id = nid("c"); clients += Client(id, seq, name.trim(), phone.trim(), address.trim()); return id
}
fun State.updateClient(id: String, name: String, phone: String, address: String) {
    val c = clients.find { it.id == id && it.mergedInto == null } ?: fail("Client introuvable.")
    need(name.isNotBlank(), "Nom du client obligatoire.")
    c.name = name.trim(); c.phone = phone.trim(); c.address = address.trim()
}
fun State.mergeClients(keepId: String, dropId: String) {
    need(keepId != dropId, "Choisir deux fiches différentes.")
    val keep = clients.find { it.id == keepId && it.mergedInto == null }; val drop = clients.find { it.id == dropId && it.mergedInto == null }
    need(keep != null && drop != null, "Fiches introuvables.")
    orders.filter { it.clientId == dropId }.forEach { it.clientId = keepId }
    payments.filter { it.clientId == dropId }.forEach { it.clientId = keepId }
    if (keep!!.phone.isBlank()) keep.phone = drop!!.phone
    if (keep.address.isBlank()) keep.address = drop!!.address
    drop!!.mergedInto = keepId
}

fun State.addProduct(name: String, category: String = "", unit: QtyUnit = QtyUnit.G, presets: List<Preset> = emptyList(), lowStock: Double = 0.0): String {
    need(name.isNotBlank(), "Nom du produit obligatoire.")
    presets.forEach { need(it.qty > 0 && it.price >= 0, "Suggestion de prix invalide.") }
    val id = nid("p"); products += Product(id, seq, name.trim(), category.trim(), unit, presets, lowStock); return id
}
fun State.updateProduct(id: String, name: String, category: String, unit: QtyUnit, presets: List<Preset>, lowStock: Double) {
    val p = products.find { it.id == id } ?: fail("Produit introuvable.")
    if (unit != p.unit) need(!productUsed(id), "Unité non modifiable : le produit a déjà des mouvements.")
    need(name.isNotBlank(), "Nom du produit obligatoire.")
    p.name = name.trim(); p.category = category.trim(); p.unit = unit; p.presets = presets; p.lowStock = lowStock
}
fun State.addSupplier(name: String, phone: String = ""): String {
    need(name.isNotBlank(), "Nom du fournisseur obligatoire.")
    val id = nid("f"); suppliers += Supplier(id, seq, name.trim(), phone); return id
}

data class PayNow(val amount: Long, val method: Method)

/** Vente. PENDING = sortie prévue ; DELIVERED = sortie physique, CA et créance. */
fun State.addOrder(date: String, clientId: String?, address: String, lines: List<Line>, status: OrderStatus, pay: PayNow? = null, useCredit: Long = 0): String {
    need(isDate(date), "Date invalide.")
    if (clientId != null) need(liveClient(clientId), "Client introuvable.")
    checkLines(lines)
    val id = nid("o")
    val o = Order(id, seq, date, clientId, address.trim(), lines, status)
    if (status == OrderStatus.DELIVERED) { o.deliveredDate = date; o.deliveredSeq = seq }
    orders += o
    if (useCredit > 0) { need(clientId != null, "Un acompte ne peut être affecté qu’à un client identifié."); allocateCredit(clientId!!, id, useCredit, date) }
    if (pay != null && pay.amount > 0) addPayment(date, clientId, pay.amount, pay.method, listOf(id to pay.amount))
    if (clientId == null) need(orderDue(o) == 0L, "Vente anonyme : règlement intégral obligatoire (créance non rattachable).")
    return id
}
fun State.updateOrder(id: String, date: String, address: String, lines: List<Line>) {
    val o = orders.find { it.id == id && !it.deleted } ?: fail("Commande introuvable.")
    need(isDate(date), "Date invalide.")
    checkLines(lines)
    if (returns.any { it.orderId == id && !it.deleted } && lines != o.lines) fail("Commande avec retour : modifier les lignes est bloqué (traçabilité).")
    o.date = date; o.address = address.trim(); o.lines = lines
    if (o.status == OrderStatus.DELIVERED && o.deliveredDate!! < o.date) o.deliveredDate = o.date
}
fun State.deliverOrder(id: String, date: String) {
    val o = orders.find { it.id == id && !it.deleted } ?: fail("Commande introuvable.")
    need(o.status == OrderStatus.PENDING, "Commande déjà livrée.")
    need(isDate(date) && date >= o.date, "La livraison ne peut précéder la commande.")
    o.status = OrderStatus.DELIVERED; o.deliveredDate = date; o.deliveredSeq = ++seq
}
fun State.undeliverOrder(id: String) {
    val o = orders.find { it.id == id && it.status == OrderStatus.DELIVERED } ?: fail("Commande non livrée.")
    need(returns.none { it.orderId == id && !it.deleted }, "Annulez d’abord les retours de cette commande.")
    o.status = OrderStatus.PENDING; o.deliveredDate = null; o.deliveredSeq = null
}
fun State.trashOrder(id: String) { (orders.find { it.id == id && !it.deleted } ?: fail("Commande introuvable.")).deleted = true }
fun State.restoreOrder(id: String) { (orders.find { it.id == id && it.deleted } ?: fail("Élément absent de la corbeille.")).deleted = false }
fun State.purgeOrder(id: String) {
    need(orders.any { it.id == id && it.deleted }, "Seuls les éléments de la corbeille peuvent être purgés.")
    orders.removeAll { it.id == id }; allocations.removeAll { it.orderId == id }; returns.removeAll { it.orderId == id }
}

/** Encaissement réel. Les affectations ne créent aucun encaissement supplémentaire. */
fun State.addPayment(date: String, clientId: String?, amount: Long, method: Method, allocations: List<Pair<String, Long>> = emptyList()): String {
    need(isDate(date), "Date invalide.")
    need(amount > 0, "Montant invalide.")
    if (clientId != null) need(liveClient(clientId), "Client introuvable.")
    val id = nid("r")
    payments += Payment(id, seq, date, clientId, amount, method)
    allocations.forEach { (oid, a) -> addAlloc(id, oid, a, date) }
    return id
}
/** Affecte un acompte non affecté (FIFO). Aucun mouvement de trésorerie. */
fun State.allocateCredit(clientId: String, orderId: String, amount: Long, date: String) {
    need(amount > 0, "Montant invalide.")
    val o = orders.find { it.id == orderId && !it.deleted && it.clientId == clientId } ?: fail("Commande non rattachée à ce client.")
    need(amount <= clientCredit(clientId), "Acompte disponible insuffisant.")
    need(amount <= orderDue(o), "Le montant dépasse le reste à régler de la commande.")
    var left = amount
    for (p in payments.filter { it.clientId == clientId && it.kind == PayKind.IN && !it.cancelled }.sortedWith(chrono({ it.date }, { it.seq.toDouble() }))) {
        val free = paymentFree(p); if (free <= 0) continue
        val take = minOf(free, left)
        addAlloc(p.id, orderId, take, date); left -= take
        if (left == 0L) break
    }
    need(left == 0L, "Acompte disponible insuffisant.")
}
fun State.cancelAllocation(id: String, reason: String = "") {
    val a = allocations.find { it.id == id && !it.cancelled } ?: fail("Affectation introuvable.")
    a.cancelled = true; a.cancelReason = reason
}
/** Annulation traçable : le règlement reste visible, barré, avec son motif. */
fun State.cancelPayment(id: String, reason: String) {
    val p = payments.find { it.id == id && !it.cancelled } ?: fail("Règlement introuvable ou déjà annulé.")
    need(reason.isNotBlank(), "Motif d’annulation obligatoire.")
    p.cancelled = true; p.cancelReason = reason.trim()
    allocations.filter { it.paymentId == id && !it.cancelled }.forEach { it.cancelled = true; it.cancelReason = "Règlement annulé" }
}
fun State.refundClient(date: String, clientId: String, amount: Long, method: Method): String {
    need(isDate(date) && amount > 0, "Remboursement invalide.")
    need(liveClient(clientId), "Client introuvable.")
    need(amount <= clientCredit(clientId), "Le remboursement dépasse l’acompte disponible.")
    val id = nid("r"); payments += Payment(id, seq, date, clientId, amount, method, PayKind.REFUND); return id
}
/** Retour client : CA et facturé réduits ; remise en stock au coût de sortie ; trop-perçu → acompte. */
fun State.addReturn(date: String, orderId: String, productId: String, qty: Double, amount: Long, restock: Boolean): String {
    val o = orders.find { it.id == orderId && !it.deleted && it.status == OrderStatus.DELIVERED } ?: fail("Retour possible uniquement sur une commande livrée.")
    need(isDate(date) && date >= o.deliveredDate!!, "Date de retour invalide.")
    need(qty > 0 && amount >= 0, "Quantité ou montant invalide.")
    val sold = o.lines.filter { it.productId == productId }.sumOf { it.qty }
    val back = returns.filter { it.orderId == orderId && it.productId == productId && !it.deleted }.sumOf { it.qty }
    need(qty <= sold - back + 1e-9, "Quantité retournée supérieure à la quantité livrée.")
    val id = nid("x"); returns += Return(id, seq, date, orderId, productId, qty, amount, restock)
    var excess = orderPaid(o) - orderBilled(o)
    for (a in allocations.filter { it.orderId == orderId && !it.cancelled }.sortedByDescending { it.seq }) {
        if (excess <= 0) break
        val cut = minOf(a.amount, excess); a.amount -= cut; excess -= cut
        if (a.amount == 0L) { a.cancelled = true; a.cancelReason = "Retour client" }
    }
    return id
}

fun State.addPurchase(date: String, supplierId: String, productId: String, qty: Double, totalCost: Long, status: PurchaseStatus = PurchaseStatus.ORDERED): String {
    need(isDate(date), "Date invalide.")
    need(suppliers.any { it.id == supplierId }, "Fournisseur introuvable.")
    need(products.any { it.id == productId }, "Produit introuvable.")
    need(qty > 0 && totalCost >= 0, "Quantité ou coût invalide.")
    val id = nid("a")
    val p = Purchase(id, seq, date, supplierId, productId, qty, totalCost)
    if (status == PurchaseStatus.RECEIVED) { p.status = PurchaseStatus.RECEIVED; p.receivedDate = date; p.receivedSeq = seq }
    purchases += p; return id
}
fun State.receivePurchase(id: String, date: String) {
    val p = purchases.find { it.id == id && !it.deleted && it.status == PurchaseStatus.ORDERED } ?: fail("Réassort introuvable ou déjà reçu.")
    need(isDate(date) && date >= p.date, "La réception ne peut précéder la commande.")
    p.status = PurchaseStatus.RECEIVED; p.receivedDate = date; p.receivedSeq = ++seq
}
fun State.trashPurchase(id: String) { (purchases.find { it.id == id && !it.deleted } ?: fail("Réassort introuvable.")).deleted = true }
fun State.restorePurchase(id: String) { (purchases.find { it.id == id && it.deleted } ?: fail("Absent de la corbeille.")).deleted = false }
fun State.addSupplierPayment(date: String, supplierId: String, amount: Long, method: Method): String {
    need(isDate(date) && amount > 0, "Paiement invalide.")
    need(suppliers.any { it.id == supplierId }, "Fournisseur introuvable.")
    val id = nid("v"); supplierPayments += SupplierPayment(id, seq, date, supplierId, amount, method); return id
}
fun State.cancelSupplierPayment(id: String, reason: String) {
    val p = supplierPayments.find { it.id == id && !it.cancelled } ?: fail("Paiement introuvable.")
    need(reason.isNotBlank(), "Motif d’annulation obligatoire.")
    p.cancelled = true; p.cancelReason = reason.trim()
}
fun State.addExpense(date: String, label: String, category: String, amount: Long, method: Method): String {
    need(isDate(date) && label.isNotBlank(), "Libellé et date obligatoires.")
    need(amount > 0, "Montant invalide.")
    val id = nid("d"); expenses += Expense(id, seq, date, label.trim(), category, amount, method); return id
}
fun State.trashExpense(id: String) { (expenses.find { it.id == id && !it.deleted } ?: fail("Dépense introuvable.")).deleted = true }
fun State.restoreExpense(id: String) { (expenses.find { it.id == id && it.deleted } ?: fail("Absente de la corbeille.")).deleted = false }
fun State.addAdjustment(date: String, productId: String, qty: Double, reason: AdjReason, unitCost: Double? = null, note: String = ""): String {
    need(isDate(date) && products.any { it.id == productId }, "Produit ou date invalide.")
    need(qty != 0.0 && qty.isFinite(), "Quantité invalide.")
    if (reason == AdjReason.INITIAL) need(qty > 0 && unitCost != null && unitCost >= 0, "Stock initial : quantité positive et coût unitaire requis.")
    val id = nid("j"); adjustments += Adjustment(id, seq, date, productId, qty, reason, unitCost, note); return id
}
fun State.addTransfer(date: String, from: Account, to: Account, amount: Long): String {
    need(isDate(date) && from != to, "Virement interne invalide.")
    need(amount > 0, "Montant invalide.")
    val id = nid("t"); transfers += Transfer(id, seq, date, from, to, amount); return id
}

fun State.findDuplicates(name: String, phone: String, exceptId: String? = null): List<Client> {
    val n = normName(name); val ph = normPhone(phone)
    return clients.filter { it.mergedInto == null && it.id != exceptId && ((ph.length >= 6 && normPhone(it.phone) == ph) || (n.isNotEmpty() && normName(it.name) == n)) }
}
