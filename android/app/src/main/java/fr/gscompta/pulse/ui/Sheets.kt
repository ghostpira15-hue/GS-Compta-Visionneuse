package fr.gscompta.pulse.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.gscompta.pulse.core.*

fun Modifier.clickableNoRipple(onClick: () -> Unit) = this.clickable(onClick = onClick)
fun money(c: Long) = fmtNum(c / 100.0)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Actions(content: @Composable () -> Unit) = FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }

/** Titre de la feuille, ou null si l’objet n’existe plus (la feuille se ferme). */
fun sheetTitle(m: AppModel, sh: Sheet): String? = when (sh) {
    is Sheet.OrderS -> m.s.orders.find { it.id == sh.id && !it.deleted }?.let { "Commande " + m.clientName(it.clientId) }
    is Sheet.ClientS -> m.s.clients.find { it.id == sh.id && it.mergedInto == null }?.name
    is Sheet.SupplierS -> m.supName(sh.id)
    is Sheet.ProductS -> m.s.products.find { it.id == sh.id }?.name
    is Sheet.PayForm -> "Encaisser un règlement"; is Sheet.ReturnForm -> "Retour client"; is Sheet.AdjustForm -> "Ajustement de stock"
    is Sheet.ProductForm -> if (sh.id == null) "Nouveau produit" else "Modifier le produit"; is Sheet.ClientForm -> if (sh.id == null) "Nouveau client" else "Modifier la fiche"
    Sheet.Recap -> "Récapitulatif"; Sheet.SettingsS -> "Paramètres"
}

@Composable fun SheetBody(m: AppModel, sh: Sheet) = when (sh) {
    is Sheet.OrderS -> OrderSheet(m, sh.id); is Sheet.ClientS -> ClientSheet(m, sh.id); is Sheet.SupplierS -> SupplierSheet(m, sh.id); is Sheet.ProductS -> ProductSheet(m, sh.id)
    is Sheet.PayForm -> PayFormSheet(m, sh); is Sheet.ReturnForm -> ReturnSheet(m, sh); is Sheet.AdjustForm -> AdjustSheet(m, sh); is Sheet.ProductForm -> ProductFormSheet(m, sh)
    is Sheet.ClientForm -> ClientFormSheet(m, sh); Sheet.Recap -> RecapSheet(m, sh); Sheet.SettingsS -> SettingsSheet(m, sh)
}

// ===== commande =====
@Composable private fun OrderSheet(m: AppModel, id: String) {
    val o = m.s.orders.first { it.id == id }; val s = m.s
    val billed = s.orderBilled(o); val paid = s.orderPaid(o); val due = billed - paid
    val allocs = s.allocations.filter { it.orderId == id }; val rets = s.returns.filter { it.orderId == id && !it.deleted }
    val credit = o.clientId?.let { s.clientCredit(it) } ?: 0
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (o.status == OrderStatus.PENDING) Badge("En attente — sortie prévue", Nova.cyan) else Badge("Livrée le " + fmtDate(o.deliveredDate), Nova.muted)
        PayBadge(s.orderPayState(o))
    }
    Gap()
    Card {
        KV("Date de commande", fmtDate(o.date, "d MMMM yyyy")); KV("Client", m.clientName(o.clientId)); KV("Adresse", o.address.ifBlank { "—" })
        o.lines.forEach { l -> KV("${m.product(l.productId).name} · ${fmtQty(l.qty, m.product(l.productId).unit)}", eur(l.price)) }
        rets.forEach { r -> KV("Retour ${m.product(r.productId).name} · ${fmtQty(r.qty, m.product(r.productId).unit)}", "−" + eur(r.amount)) }
        KV("Montant facturé", eur(billed)); KV("Réglé", eur(paid)); KV("Reste à régler", eur(due), total = true)
    }
    if (allocs.isNotEmpty()) { H2("Règlements affectés"); Card(pad = 6.dp) { allocs.forEach { a ->
        val p = s.payments.first { it.id == a.paymentId }; val off = a.cancelled || p.cancelled
        ListRow("cash", if (off) Nova.muted else Nova.ok, "${p.method.label} · ${fmtDate(a.date)}",
            listOf(if (off) "Annulé : " + (if (p.cancelled) p.cancelReason else a.cancelReason) else if (p.date == a.date && p.amount == a.amount) "Encaissement direct" else "Affectation (règlement du ${fmtDate(p.date)})"),
            right = eur(a.amount), struck = off, trailing = { if (!off) Text("Annuler", color = Nova.bad, fontSize = 12.sp, modifier = Modifier.clickableNoRipple { cancelPaymentFlow(m, p, a) }) })
    } } }
    if (o.clientId != null && credit > 0 && due > 0) Banner("Acompte non affecté disponible : ${eur(credit)}. L’affecter réduit le reste à régler sans créer de nouvel encaissement.")
    Actions {
        if (o.status == OrderStatus.PENDING) Btn("Livrer", primary = true, icon = "check") {
            m.ask = Ask("Confirmer la livraison", "La sortie prévue devient une sortie physique de stock. La vente est comptabilisée à cette date.", "Livrer", inputLabel = "Date de livraison (AAAA-MM-JJ)", inputValue = maxOf(m.today(), o.date)) { d -> m.exec("deliverOrder", "Commande livrée — stock mis à jour") { deliverOrder(id, d) } } }
        if (due > 0) Btn("Encaisser", icon = "cash") { m.open(Sheet.PayForm(o.clientId, id)) }
        if (o.clientId != null && credit > 0 && due > 0) Btn("Utiliser l’acompte") {
            val amt = minOf(credit, due)
            m.ask = Ask("Affecter l’acompte", "Aucun nouvel encaissement ne sera créé : l’acompte déjà reçu est affecté à cette commande.", "Confirmer l’affectation", inputLabel = "Montant (€)", inputValue = money(amt), numeric = true) { v ->
                val c = parseEUR(v); if (c == null || c <= 0) m.say("Montant invalide", true) else m.exec("allocateCredit", "Acompte affecté") { allocateCredit(o.clientId!!, id, c, m.today()) } } }
        if (o.status == OrderStatus.DELIVERED) Btn("Retour client") { m.open(Sheet.ReturnForm(id)) }
        if (o.status == OrderStatus.DELIVERED && rets.isEmpty()) Btn("Annuler la livraison") { m.ask = Ask("Annuler la livraison ?", "Le stock physique est rétabli ; la vente redevient une sortie prévue.") { m.exec("undeliverOrder", "Livraison annulée") { undeliverOrder(id) } } }
        Btn("Corbeille", danger = true, icon = "trash") { m.ask = Ask("Mettre en corbeille ?", "La commande sort des calculs (stock, CA, créances). Ses règlements redeviennent des acomptes. Restauration possible depuis la Corbeille.", "Corbeille", true) { m.exec("trashOrder", "Commande placée dans la corbeille") { trashOrder(id) } } }
    }
}
private fun cancelPaymentFlow(m: AppModel, p: Payment, a: Allocation) {
    val cancelPayment = { m.ask = Ask("Annuler le règlement", "L’opération reste visible, barrée, avec son motif. La caisse et la créance sont corrigées.", "Annuler le règlement", true, inputLabel = "Motif (obligatoire)") { why -> m.exec("cancelPayment", "Règlement annulé (tracé)") { cancelPayment(p.id, why) } } }
    if (p.date == a.date && p.amount == a.amount) cancelPayment()
    else m.ask = Ask("Que faut-il annuler ?", "« Annuler le règlement » si l’argent n’a pas été reçu. Sinon, fermez et l’affectation seule peut être levée depuis la fiche client.", "Annuler le règlement") { cancelPayment() }
}

// ===== encaissement =====
@Composable private fun PayFormSheet(m: AppModel, sh: Sheet.PayForm) {
    var clientId by remember { mutableStateOf(sh.clientId) }
    var amount by remember { mutableStateOf(sh.orderId?.let { oid -> money(m.s.orderDue(m.s.orders.first { it.id == oid })) } ?: "") }
    var method by remember { mutableStateOf(Method.CASH) }; var fifo by remember { mutableStateOf(true) }
    val dues = clientId?.let { cid -> m.s.orders.filter { !it.deleted && it.clientId == cid && m.s.orderDue(it) > 0 }.sortedBy { it.date } } ?: emptyList()
    if (sh.orderId == null) Picker("Client", m.liveClients().map { it.id to it.name }, clientId) { clientId = it }
    Field("Montant reçu (€)", amount, numeric = true) { amount = it }
    Seg(Method.entries.map { it.label }, method.ordinal, Modifier.padding(vertical = 6.dp)) { method = Method.entries[it] }
    if (sh.orderId == null) {
        Seg(listOf("Aux plus anciennes", "Garder en acompte"), if (fifo) 0 else 1, Modifier.padding(vertical = 6.dp)) { fifo = it == 0 }
        if (clientId != null) Text(if (dues.isEmpty()) "Aucune commande à régler : le montant restera en acompte." else "${dues.size} commande(s) à régler, ${eur(dues.sumOf { m.s.orderDue(it) })} au total.", fontSize = 12.sp, color = Nova.faint)
    }
    Btn("Enregistrer l’encaissement", Modifier.fillMaxWidth().padding(top = 10.dp), primary = true) {
        val a = parseEUR(amount); val cid = clientId
        if (a == null || a <= 0) m.say("Montant invalide", true) else if (cid == null && sh.orderId == null) m.say("Choisissez un client", true) else {
            var left = a; val allocs = mutableListOf<Pair<String, Long>>()
            val targets = if (sh.orderId != null) listOf(m.s.orders.first { it.id == sh.orderId }) else if (fifo) dues else emptyList()
            for (o in targets) { if (left == 0L) break; val take = minOf(left, m.s.orderDue(o)); if (take > 0) { allocs += o.id to take; left -= take } }
            m.exec("addPayment", if (left > 0) "Encaissé — ${eur(left)} en acompte" else "Encaissement enregistré") { addPayment(m.today(), cid, a, method, allocs) }.onSuccess { m.close(sh) }
        }
    }
}

// ===== retour =====
@Composable private fun ReturnSheet(m: AppModel, sh: Sheet.ReturnForm) {
    val o = m.s.orders.first { it.id == sh.orderId }
    var pid by remember { mutableStateOf(o.lines.first().productId) }; var qty by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }; var restock by remember { mutableStateOf(true) }
    Text("À utiliser quand un client vous rapporte tout ou partie d’une commande déjà livrée (produit abîmé, erreur de produit, annulation après livraison).", fontSize = 13.5.sp)
    Text("Indiquez la quantité rendue et le montant que vous lui déduisez ou remboursez. Le chiffre d’affaires et le montant facturé baissent d’autant ; si la commande était déjà payée, le trop-perçu devient un acompte que vous pouvez rembourser depuis la fiche client. Cochez « Remettre en stock » si le produit est revendable.", color = Nova.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
    Picker("Produit", o.lines.map { it.productId }.distinct().map { it to m.product(it).name }, pid) { pid = it }
    Field("Quantité (${m.product(pid).unit.base})", qty, numeric = true) { qty = it }
    Field("Montant déduit (€)", amount, numeric = true) { amount = it }
    Check("Remettre en stock (sinon : perte valorisée au coût de sortie)", restock) { restock = it }
    Btn("Enregistrer le retour", Modifier.fillMaxWidth().padding(top = 10.dp), primary = true) {
        val q = parseQty(qty); val a = parseEUR(amount.ifBlank { "0" })
        if (q == null || a == null) m.say("Quantité ou montant invalide", true) else m.exec("addReturn", "Retour enregistré") { addReturn(m.today(), o.id, pid, q, a, restock) }.onSuccess { m.close(sh) }
    }
}

// ===== client =====
@Composable private fun ClientSheet(m: AppModel, id: String) {
    val c = m.s.clients.first { it.id == id }; val s = m.s
    val orders = s.orders.filter { !it.deleted && it.clientId == id }.sortedByDescending { it.seq }
    val pays = s.payments.filter { it.clientId == id }.sortedByDescending { it.seq }
    val due = s.clientReceivable(id); val credit = s.clientCredit(id)
    val ca = orders.filter { it.status == OrderStatus.DELIVERED }.sumOf { s.orderBilled(it) }; val dups = s.findDuplicates(c.name, c.phone, id)
    Text(listOf(c.phone, c.address).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Aucune coordonnée" }, color = Nova.muted)
    Gap()
    Grid(3, listOf({ md -> Kpi("Reste dû", eur(due), null, md, if (due > 0) Nova.warn else Nova.text) }, { md -> Kpi("Acompte", eur(credit), null, md) }, { md -> Kpi("CA cumulé", eur(ca), null, md) }))
    Text("${orders.size} commande(s) · client depuis ${m.a.firstOrder[id]?.let { fmtDate(it, "MMMM yyyy") } ?: "—"}", fontSize = 12.sp, color = Nova.faint, modifier = Modifier.padding(top = 6.dp))
    Actions {
        Btn("Encaisser", primary = true, icon = "cash") { m.open(Sheet.PayForm(id, null)) }
        if (credit > 0) Btn("Rembourser") { m.ask = Ask("Rembourser l’acompte", "Sortie d’argent réelle vers le client.", "Rembourser", inputLabel = "Montant (€)", inputValue = money(credit), numeric = true) { v ->
            val a = parseEUR(v); if (a == null) m.say("Montant invalide", true) else m.exec("refundClient", "Remboursement enregistré") { refundClient(m.today(), id, a, Method.CASH) } } }
        Btn("Modifier") { m.open(Sheet.ClientForm(id)) }
        Btn("+ Commande") { m.draft = SaleDraft(clientId = id, address = c.address, date = m.today()); m.addMode = 0; m.go(Screen.ADD) }
    }
    dups.forEach { d -> Banner("Fiche similaire : « ${d.name} ». Touchez pour fusionner dans « ${c.name} ».", "users", Nova.warn) {
        m.ask = Ask("Fusionner « ${d.name} » dans « ${c.name} » ?", "Commandes et règlements sont rattachés à cette fiche. La fiche fusionnée disparaît des listes.", "Fusionner", true) { m.exec("mergeClients", "Fiches fusionnées") { mergeClients(id, d.id) } } } }
    H2("Commandes"); Card(pad = 6.dp) { if (orders.isEmpty()) Empty("Aucune commande."); orders.take(30).forEach { OrderRow(m, it) } }
    H2("Règlements"); Card(pad = 6.dp) {
        if (pays.isEmpty()) Empty("Aucun règlement.")
        pays.forEach { p -> ListRow("cash", if (p.cancelled) Nova.muted else Nova.ok, "${if (p.kind == PayKind.REFUND) "Remboursement" else "Encaissement"} · ${fmtDate(p.date)}",
            listOf(p.method.label + if (p.cancelled) " · annulé : ${p.cancelReason}" else if (p.kind == PayKind.IN) " · non affecté ${eur(s.paymentFree(p))}" else ""), right = eur(p.amount), struck = p.cancelled,
            trailing = { if (!p.cancelled) Text("Annuler", color = Nova.bad, fontSize = 12.sp, modifier = Modifier.clickableNoRipple {
                m.ask = Ask("Annuler ce règlement", "Il reste visible, barré, avec son motif ; caisse, créances et acomptes sont recalculés.", "Annuler", true, inputLabel = "Motif (obligatoire)") { why -> m.exec("cancelPayment", "Règlement annulé (tracé)") { cancelPayment(p.id, why) } } }) }) }
    }
}
@Composable private fun ClientFormSheet(m: AppModel, sh: Sheet.ClientForm) {
    val c = sh.id?.let { id -> m.s.clients.first { it.id == id } }
    var name by remember { mutableStateOf(c?.name ?: "") }; var phone by remember { mutableStateOf(c?.phone ?: "") }; var addr by remember { mutableStateOf(c?.address ?: "") }
    Field("Nom", name) { name = it }; Field("Téléphone", phone, numeric = true) { phone = it }; Field("Adresse", addr) { addr = it }
    val dups = m.s.findDuplicates(name, phone, c?.id)
    if (dups.isNotEmpty()) Banner("Doublon possible : ${dups.joinToString { it.name }}. Vous pourrez fusionner les fiches depuis la fiche client.", "users", Nova.warn)
    Btn("Enregistrer", Modifier.fillMaxWidth().padding(top = 10.dp), primary = true) {
        (if (c == null) m.exec("addClient", "Client créé") { addClient(name, phone, addr) } else m.exec("updateClient", "Fiche modifiée") { updateClient(c.id, name, phone, addr) }).onSuccess { m.close(sh) }
    }
}

// ===== fournisseur =====
@Composable private fun SupplierSheet(m: AppModel, id: String) {
    val v = m.s.supplierView(id); val pays = m.s.supplierPayments.filter { it.supplierId == id }.sortedByDescending { it.seq }
    Grid(3, listOf({ md -> Kpi("Dette", eur(v.debt), null, md, if (v.debt > 0) Nova.warn else Nova.text) }, { md -> Kpi("Avance", eur(v.advance), null, md) }, { md -> Kpi("Commandé", eur(v.ordered), null, md) }))
    Actions {
        Method.entries.forEach { mt -> Btn("Payer (${mt.label.lowercase()})", primary = mt == Method.TRANSFER) {
            m.ask = Ask("Payer le fournisseur", "Réparti automatiquement sur les réassorts les plus anciens.", "Payer", inputLabel = "Montant (€)", inputValue = if (v.debt > 0) money(v.debt) else "", numeric = true) { a ->
                val x = parseEUR(a); if (x == null) m.say("Montant invalide", true) else m.exec("addSupplierPayment", "Paiement enregistré") { addSupplierPayment(m.today(), id, x, mt) } } } }
    }
    H2("Achats de stock"); Card(pad = 6.dp) {
        if (v.rows.isEmpty()) Empty("Aucun achat.")
        v.rows.reversed().forEach { r -> val p = m.product(r.purchase.productId)
            ListRow("box", payColor(r.payState), "${p.name} · ${fmtQty(r.purchase.qty, p.unit)}",
                listOf("${fmtDate(r.purchase.date)} · " + (if (r.purchase.status == PurchaseStatus.RECEIVED) "reçu le ${fmtDate(r.purchase.receivedDate)}" else "commandé, non reçu") + if (r.payState == PayState.PARTIAL) " · reste ${eur(r.left)}" else ""),
                right = eur(r.purchase.totalCost), badge = { PayBadge(r.payState) }) }
    }
    H2("Paiements"); Card(pad = 6.dp) {
        if (pays.isEmpty()) Empty("Aucun paiement.")
        pays.forEach { p -> ListRow("cash", if (p.cancelled) Nova.muted else Nova.ok, "${fmtDate(p.date)} · ${p.method.label}", listOf(if (p.cancelled) "Annulé : ${p.cancelReason}" else "Paiement"), right = eur(p.amount), struck = p.cancelled,
            trailing = { if (!p.cancelled) Text("Annuler", color = Nova.bad, fontSize = 12.sp, modifier = Modifier.clickableNoRipple {
                m.ask = Ask("Annuler ce paiement", null, "Annuler", true, inputLabel = "Motif (obligatoire)") { why -> m.exec("cancelSupplierPayment", "Paiement annulé (tracé)") { cancelSupplierPayment(p.id, why) } } }) }) }
    }
}

// ===== produit =====
@Composable private fun ProductSheet(m: AppModel, id: String) {
    val v = m.a.stock.first { it.product.id == id }; val p = v.product; val per = if (p.unit == QtyUnit.U) 1.0 else 1000.0; val pu = p.unit.big ?: "u"
    Grid(3, listOf({ md -> Kpi("Physique", fmtQty(v.physical, p.unit), null, md) }, { md -> Kpi("Réservé", fmtQty(v.reserved, p.unit), null, md) }, { md -> Kpi("Disponible", fmtQty(v.available, p.unit), null, md) },
        { md -> Kpi("Entrées prévues", fmtQty(v.incoming, p.unit), null, md) }, { md -> Kpi("Prévisionnel", fmtQty(v.forecast, p.unit), null, md) }, { md -> Kpi("Valeur", eur(v.value), null, md) }))
    Gap()
    Card {
        KV("Coût d’achat moyen pondéré / $pu", eur(Math.round(v.cmp * per))); KV("Prix de vente moyen pondéré / $pu", if (v.avgPrice > 0) eur(Math.round(v.avgPrice * per)) else "—")
        KV("Marge unitaire / $pu", if (v.avgPrice > 0) eur(Math.round(v.unitMargin * per)) else "—"); KV("Taux de marque (marge / prix de vente)", fmtPct(v.marginRate))
        KV("Taux de marge (marge / coût)", fmtPct(v.markupRate)); KV("Vendu (net des retours)", fmtQty(v.soldQty, p.unit)); KV("CA cumulé", eur(v.revenue), total = true)
    }
    val ordered = m.s.purchases.filter { !it.deleted && it.productId == id && it.status == PurchaseStatus.ORDERED }
    if (ordered.isNotEmpty()) { H2("Réassorts en attente de réception"); Card(pad = 6.dp) { ordered.forEach { a ->
        ListRow("truck", Nova.cyan, "${fmtQty(a.qty, p.unit)} · ${eur(a.totalCost)}", listOf("${m.supName(a.supplierId)} · commandé le ${fmtDate(a.date)}"), trailing = {
            Text("Réceptionner", color = Nova.cyan, fontSize = 13.sp, modifier = Modifier.clickableNoRipple {
                m.ask = Ask("Confirmer la réception", "Le stock physique augmente et le coût moyen pondéré est recalculé. La dette fournisseur naît à la réception.", "Réception confirmée", inputLabel = "Date (AAAA-MM-JJ)", inputValue = m.today()) { d -> m.exec("receivePurchase", "Réassort reçu") { receivePurchase(a.id, d) } } }) }) } } }
    Actions {
        Btn("Réassort", primary = true) { m.addMode = 2; m.go(Screen.ADD) }
        Btn("Ajustement / inventaire") { m.open(Sheet.AdjustForm(id)) }
        Btn("Modifier") { m.open(Sheet.ProductForm(id)) }
    }
    H2("Mouvements récents")
    Card { val ev = m.a.L.events.filter { it.productId == id }.takeLast(25).reversed()
        if (ev.isEmpty()) Empty("Aucun mouvement physique.")
        ev.forEach { e -> val minus = e.type == EvType.OUT || (e.type == EvType.ADJ && e.qty < 0)
            KV("${fmtDate(e.date)} · ${e.type.label}", "${if (minus) "−" else "+"}${fmtQty(kotlin.math.abs(e.qty), p.unit)} · ${eur(Math.round(kotlin.math.abs(e.cost)))}") } }
}
@Composable private fun AdjustSheet(m: AppModel, sh: Sheet.AdjustForm) {
    val v = m.a.stock.first { it.product.id == sh.productId }; val p = v.product
    var count by remember { mutableStateOf(true) }; var qty by remember { mutableStateOf("") }; var reason by remember { mutableStateOf(AdjReason.CASSE) }; var note by remember { mutableStateOf("") }
    Seg(listOf("Inventaire (quantité comptée)", "Casse / perte"), if (count) 0 else 1) { count = it == 0 }
    Field(if (count) "Quantité réellement comptée (${p.unit.base})" else "Quantité perdue (${p.unit.base})", qty, numeric = true) { qty = it }
    if (!count) Seg(listOf(AdjReason.CASSE, AdjReason.PERTE, AdjReason.AUTRE).map { it.label }, listOf(AdjReason.CASSE, AdjReason.PERTE, AdjReason.AUTRE).indexOf(reason), Modifier.padding(vertical = 6.dp)) { reason = listOf(AdjReason.CASSE, AdjReason.PERTE, AdjReason.AUTRE)[it] }
    Field("Note", note) { note = it }
    val q = parseQty(qty); val diff = if (q == null) null else if (count) q - v.physical else -q
    if (diff != null) Banner("Écart : ${if (diff >= 0) "+" else "−"}${fmtQty(kotlin.math.abs(diff), p.unit)} · valorisé au coût moyen : ${eur(Math.round(kotlin.math.abs(diff) * v.cmp))} ${if (diff < 0) "(perte en dépenses)" else "(gain)"}")
    Btn("Enregistrer", Modifier.fillMaxWidth().padding(top = 10.dp), primary = true) {
        if (diff == null || diff == 0.0) m.say("Aucun écart à enregistrer") else m.ask = Ask("Confirmer l’ajustement ?", "L’ajustement est tracé et impacte la valeur du stock et le bénéfice.") {
            m.exec("addAdjustment", "Ajustement enregistré") { addAdjustment(m.today(), p.id, diff, if (count) AdjReason.INVENTAIRE else reason, note = note) }.onSuccess { m.close(sh) } }
    }
}
@Composable private fun ProductFormSheet(m: AppModel, sh: Sheet.ProductForm) {
    val p = sh.id?.let { id -> m.s.products.first { it.id == id } }
    var name by remember { mutableStateOf(p?.name ?: "") }; var cat by remember { mutableStateOf(p?.category ?: "") }; var unit by remember { mutableStateOf(p?.unit ?: QtyUnit.G) }
    var low by remember { mutableStateOf(p?.lowStock?.takeIf { it > 0 }?.let { fmtNum(it) } ?: "") }
    var presets by remember { mutableStateOf<List<Pair<String, String>>>(p?.presets?.map { fmtNum(it.qty) to money(it.price) } ?: emptyList()) }
    Field("Nom", name) { name = it }; Field("Catégorie (libre)", cat) { cat = it }
    Seg(listOf("Poids (g / kg)", "Volume (mL / L)", "Unité"), unit.ordinal, Modifier.padding(vertical = 6.dp)) { unit = QtyUnit.entries[it] }
    Field("Seuil d’alerte (en ${unit.base})", low, numeric = true) { low = it }
    H2("Quantités / prix suggérés")
    presets.forEachIndexed { i, (q, pr) -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field("Qté (${unit.base})", q, Modifier.weight(1f), numeric = true) { v -> presets = presets.toMutableList().also { it[i] = v to pr } }
        Field("Prix €", pr, Modifier.weight(1f), numeric = true) { v -> presets = presets.toMutableList().also { it[i] = q to v } }
    } }
    Btn("+ Suggestion") { presets = presets + ("" to "") }
    Btn("Enregistrer", Modifier.fillMaxWidth().padding(top = 12.dp), primary = true) {
        val ps = presets.filter { it.first.isNotBlank() }.map { Preset(parseQty(it.first) ?: 0.0, parseEUR(it.second) ?: -1) }
        val l = parseQty(low) ?: 0.0
        (if (p == null) m.exec("addProduct", "Produit créé") { addProduct(name, cat, unit, ps, l) } else m.exec("updateProduct", "Produit modifié") { updateProduct(p.id, name, cat, unit, ps, l) }).onSuccess { m.close(sh) }
    }
}

// ===== récapitulatif de vente =====
@Composable private fun RecapSheet(m: AppModel, sh: Sheet) {
    val d = m.draft; val total = d.lines.sumOf { it.price }
    val credit = if (d.clientId != null && d.useCredit) minOf(m.s.clientCredit(d.clientId), total) else 0
    val payNow = when (d.payMode) { 0 -> total - credit; 1 -> parseEUR(d.payTxt) ?: -1; else -> 0 }
    if (d.payMode == 1 && (payNow <= 0 || payNow >= total - credit)) { Banner("Montant partiel invalide : il doit être positif et inférieur au reste à payer.", "info", Nova.bad); return }
    val due = total - credit - payNow
    Card(highlight = true) {
        KV("Client", m.clientName(d.clientId)); KV("Adresse", d.address.ifBlank { "—" }); KV("Date", d.date)
        d.lines.forEach { l -> KV("${m.product(l.productId).name} · ${fmtQty(l.qty, m.product(l.productId).unit)}", eur(l.price)) }
        KV("Total commande", eur(total), total = true)
    }
    H2("Impacts")
    Card {
        d.lines.forEach { l -> val p = m.product(l.productId); KV("Stock " + p.name, if (d.delivered) "−${fmtQty(l.qty, p.unit)} physique" else "+${fmtQty(l.qty, p.unit)} réservé (sortie prévue)") }
        if (payNow > 0) KV(if (d.method == Method.CASH) "Espèces disponibles" else "Compte bancaire", "+" + eur(payNow))
        if (credit > 0) KV("Acompte utilisé (sans encaissement)", "−" + eur(credit))
        KV(if (d.delivered) "Créance client" else "Reste à régler (créance à la livraison)", if (due > 0) "+" + eur(due) else "aucune")
        KV("Chiffre d’affaires", if (d.delivered) "+${eur(total)} à cette date" else "comptabilisé à la livraison", total = true)
    }
    Actions {
        Btn("Corriger") { m.close(sh) }
        Btn("Valider la commande", primary = true) {
            val submit = {
                m.exec("addOrder", "Commande enregistrée") {
                    addOrder(d.date, d.clientId, d.address, d.lines.map { Line(it.productId, it.qty, it.price) }, if (d.delivered) OrderStatus.DELIVERED else OrderStatus.PENDING, if (payNow > 0) PayNow(payNow, d.method) else null, credit)
                }.onSuccess { m.close(sh); m.draft = SaleDraft(date = m.today()) }
            }
            if (credit > 0) m.ask = Ask("Confirmer l’utilisation de l’acompte", "${eur(credit)} d’acompte déjà encaissé seront affectés à cette commande. Aucun nouvel encaissement ne sera créé.") { submit() } else submit()
        }
    }
}

// ===== paramètres =====
@Composable private fun SettingsSheet(m: AppModel, sh: Sheet) {
    val st = m.s.settings
    var date by remember { mutableStateOf(st.openingDate) }; var cash by remember { mutableStateOf(money(st.openingCash)) }; var bank by remember { mutableStateOf(money(st.openingBank)) }
    var lock by remember { mutableStateOf(st.autoLockMin.toString()) }; var neg by remember { mutableStateOf(st.allowNegativeStock) }; var shots by remember { mutableStateOf(st.allowScreenshots) }
    Picker("Thème d’affichage", Palettes.ALL.map { it.id to it.name }, m.themeId) { m.changeTheme(it) }
    Check("Passer en « Nuit » automatiquement quand le téléphone est en mode sombre", m.autoNight) { m.changeAutoNight(it) }
    Field("Date d’ouverture (AAAA-MM-JJ)", date) { date = it }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Field("Espèces à l’ouverture (€)", cash, Modifier.weight(1f), numeric = true) { cash = it }; Field("Comptes à l’ouverture (€)", bank, Modifier.weight(1f), numeric = true) { bank = it } }
    Field("Verrouillage automatique (minutes)", lock, numeric = true) { lock = it }
    Check("Autoriser le stock négatif (déconseillé)", neg) { neg = it }
    Check("Autoriser les captures d’écran (bloquées par défaut)", shots) { shots = it }
    Btn("Enregistrer", Modifier.fillMaxWidth().padding(top = 10.dp), primary = true) {
        val c = parseEUR(cash); val b = parseEUR(bank)
        if (c == null || b == null) m.say("Montants invalides", true) else m.exec("setSettings", "Paramètres enregistrés") {
            setSettings(st.copy(openingDate = date, openingCash = c, openingBank = b, autoLockMin = (lock.toIntOrNull() ?: 3).coerceAtLeast(1), allowNegativeStock = neg, allowScreenshots = shots)) }
            .onSuccess { m.platform.setSecureScreen(!shots); m.close(sh) }
    }
    H2("Données")
    Actions {
        Btn("Charger le jeu d’essai") { m.ask = Ask("Charger le jeu d’essai ?", "Données fictives cohérentes sur 45 jours. Remplace les données actuelles.", "Charger", true) { val s = demoState(m.today()); m.state = s; m.platform.persist(s); m.sheets.clear(); m.go(Screen.HOME); m.say("Jeu d’essai chargé") } }
        Btn("Tout effacer", danger = true) { m.ask = Ask("Tout effacer ?", "Toutes les données locales et la clé de l’appareil seront supprimées. Tapez EFFACER pour confirmer.", "Effacer", true, inputLabel = "Confirmation") { t -> if (t == "EFFACER") { m.platform.wipe(); m.lockNow() } else m.say("Confirmation incorrecte", true) } }
    }
}
