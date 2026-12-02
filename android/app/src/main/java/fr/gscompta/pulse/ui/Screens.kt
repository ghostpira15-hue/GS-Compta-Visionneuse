package fr.gscompta.pulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.gscompta.pulse.core.*

// ---------- helpers ----------
fun eur(c: Long) = fmtEUR(c)
fun AppModel.clientName(id: String?) = if (id == null) "Vente anonyme" else s.clients.find { it.id == id }?.name ?: "Client supprimé"
fun AppModel.product(id: String) = s.products.first { it.id == id }
fun AppModel.supName(id: String) = s.suppliers.find { it.id == id }?.name ?: "—"
fun AppModel.liveClients() = s.clients.filter { it.mergedInto == null }.sortedBy { normName(it.name) }
fun longDate(d: String) = fmtDate(d, "EEEE d MMMM").replaceFirstChar { it.uppercase() }
fun AppModel.qtySummary(o: Order) = if (o.lines.size == 1) fmtQty(o.lines[0].qty, product(o.lines[0].productId).unit) else "${o.lines.size} articles"

@Composable fun OrderRow(m: AppModel, o: Order) {
    val st = m.s.orderPayState(o); val pending = o.status == OrderStatus.PENDING
    ListRow(if (pending) "clock" else "bag", if (pending) Nova.cyan else payColor(st), m.clientName(o.clientId),
        listOf(o.address.ifBlank { "Adresse non renseignée" }, o.lines.joinToString { m.product(it.productId).name }),
        rightTop = m.qtySummary(o), right = eur(m.s.orderBilled(o)),
        badge = { if (pending) Badge("En attente", Nova.cyan) else PayBadge(st) }, onClick = { m.open(Sheet.OrderS(o.id)) })
}

// ===== ACCUEIL =====
@Composable fun HomeScreen(m: AppModel) {
    val t = m.today(); val A = m.a; val b = m.s.balancesAt(t, A.M); val R = m.s.receivables(); val F = m.s.payables()
    val stockValue = A.stock.sumOf { it.value }; val d = A.dayDetail(t); val low = A.stock.filter { it.low }
    // En-tête
    Column(Modifier.padding(top = 4.dp, bottom = 14.dp)) {
        Text(longDate(t) + " " + t.take(4), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Nova.muted)
        Text("Bonjour", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
    }
    // Carte de solde en relief
    val heroShape = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth().relief(heroShape, Nova.hero, 14.dp, Nova.p.heroBorder).clickable { m.go(Screen.TREASURY) }.padding(20.dp)) {
        Text("ESPÈCES DISPONIBLES", fontSize = 11.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold, color = Nova.heroSub)
        Text(eur(b.cash), fontFamily = if (Nova.p.serifDisplay) NovaFonts.serif else NovaFonts.mono, fontSize = if (Nova.p.serifDisplay) 42.sp else 35.sp,
            fontWeight = FontWeight.SemiBold, color = Nova.heroInk, letterSpacing = (-0.5).sp, modifier = Modifier.padding(vertical = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroPill("+" + eur(d.cashIn), true); HeroPill("−" + eur(d.cashOut), false)
            if (b.showTotal) HeroPill("Total " + eur(b.total), null)
        }
    }
    Gap(20.dp)
    // Tuiles en relief (style icônes d’app)
    val tiles = listOf(
        Triple("Journal", "journal", "${m.s.orders.count { !it.deleted && it.date == t }} cmd.") to { m.go(Screen.JOURNAL) },
        Triple("Stocks", "box", eur(stockValue)) to { m.go(Screen.STOCKS) },
        Triple("Stats", "chart", eur(d.revenue)) to { m.statsView = View.DAY; m.anchor = t; m.go(Screen.STATS) },
        Triple("Créances", "users", eur(R.net)) to { m.go(Screen.CLIENTS) },
        Triple("Dettes", "truck", eur(F.debt)) to { m.go(Screen.SUPPLIERS) },
        Triple("Caisse", "wallet", eur(b.total)) to { m.go(Screen.TREASURY) })
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        tiles.chunked(3).forEachIndexed { row, chunk ->
            Row(Modifier.fillMaxWidth()) {
                chunk.forEachIndexed { k, (info, go) -> AppTile(info.first, info.second, info.third, row * 3 + k, Modifier.weight(1f), go) }
            }
        }
    }
    Gap(12.dp)
    Grid(2, listOf(
        { md -> Kpi("Bénéfice du jour", eur(d.profit), "après coût d’achat et dépenses", md, if (d.profit < 0) Nova.bad else Nova.ok) { m.statsView = View.DAY; m.anchor = t; m.go(Screen.STATS) } },
        { md -> Kpi(if (low.isEmpty()) "En attente" else "Alertes stock", if (low.isEmpty()) "${R.pendingCount}" else "${low.size}",
            if (low.isEmpty()) "${eur(R.pendingAmount)} à livrer" else low.take(2).joinToString { it.product.name }, md, if (low.isEmpty()) Nova.text else Nova.warn) {
            if (low.isEmpty()) { m.journalFilter = 1; m.go(Screen.JOURNAL) } else m.go(Screen.STOCKS) } }
    ))
    H2("Journal du jour", "Tout voir") { m.go(Screen.JOURNAL) }
    val todays = m.s.orders.filter { !it.deleted && (it.date == t || it.deliveredDate == t) }.sortedByDescending { it.seq }
    Card(pad = 6.dp) {
        if (todays.isEmpty()) { Empty("Aucune commande aujourd’hui."); Btn("Ajouter une commande", Modifier.fillMaxWidth().padding(8.dp), primary = true, icon = "plus") { m.go(Screen.ADD) } }
        todays.forEach { OrderRow(m, it) }
    }
}
@Composable private fun HeroPill(text: String, plus: Boolean?) =
    Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Nova.heroInk, modifier = Modifier.clip(RoundedCornerShape(50))
        .background(if (plus == false) Color.Black.copy(alpha = .14f) else Color.White.copy(alpha = .18f)).padding(horizontal = 10.dp, vertical = 4.dp))

/** Tuile carrée en relief, dégradé propre à chaque rubrique, libellé et valeur dessous. */
@Composable fun AppTile(label: String, icon: String, value: String, index: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = label, onClick = onClick).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).relief(RoundedCornerShape(22.dp), Nova.tile(index), 10.dp), contentAlignment = Alignment.Center) { Ico(icon, Nova.onTile, 30.dp) }
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
        Text(value, fontSize = 12.sp, fontFamily = NovaFonts.mono, color = Nova.muted, maxLines = 1)
    }
}

// ===== JOURNAL =====
@Composable fun JournalScreen(m: AppModel) {
    var limit by remember { mutableStateOf(21) }
    val q = normName(m.search)
    val filters: List<(Order) -> Boolean> = listOf({ true }, { it.status == OrderStatus.PENDING }, { it.status == OrderStatus.DELIVERED }, { m.s.orderDue(it) > 0 })
    val list = m.s.orders.filter { o -> !o.deleted && filters[m.journalFilter](o) && (q.isEmpty() || normName(m.clientName(o.clientId) + " " + o.address + " " + o.lines.joinToString { m.product(it.productId).name }).contains(q)) }
    val days = list.groupBy { it.date }.toSortedMap(compareByDescending { it })
    H1("Journal", "${list.size} commande(s) · touchez un jour pour le déplier")
    Field("Rechercher client, adresse, produit…", m.search) { m.search = it }
    ChipRow(listOf("Toutes", "En attente", "Livrées", "À encaisser"), m.journalFilter) { m.journalFilter = it }
    Gap(6.dp)
    if (days.isEmpty()) Card { Empty("Aucune commande pour ce filtre.") }
    days.entries.take(limit).forEachIndexed { i, (d, os) -> DayBlock(m, d, os.sortedByDescending { it.seq }, i < 2 || q.isNotEmpty()); Gap() }
    if (days.size > limit) Btn("Afficher les jours précédents", Modifier.fillMaxWidth()) { limit += 21 }
}
@Composable private fun DayBlock(m: AppModel, d: String, os: List<Order>, initiallyOpen: Boolean) {
    var open by remember(d) { mutableStateOf(initiallyOpen) }
    val tot = os.sumOf { m.s.orderBilled(it) }
    val qtys = os.flatMap { it.lines }.groupBy { m.product(it.productId).unit }.map { (u, ls) -> fmtQty(ls.sumOf { it.qty }, u) }
    Column(Modifier.fillMaxWidth().glass(pad = 0.dp)) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(longDate(d), fontWeight = FontWeight.SemiBold); Text("${os.size} commande(s) · ${qtys.joinToString(" · ")}", fontSize = 12.sp, color = Nova.muted) }
            Column(horizontalAlignment = Alignment.End) { Text(eur(tot), fontWeight = FontWeight.Bold); Text("${os.count { it.status == OrderStatus.PENDING }} en attente", fontSize = 11.5.sp, color = Nova.muted) }
            Spacer(Modifier.width(8.dp)); Ico(if (open) "down" else "chev", Nova.muted, 18.dp)
        }
        if (open) Column(Modifier.padding(start = 6.dp, end = 6.dp, bottom = 6.dp)) { os.forEach { OrderRow(m, it) } }
    }
}

// ===== AJOUTER =====
@Composable fun AddScreen(m: AppModel) {
    H1("Ajouter")
    Seg(listOf("Commande", "Encaissement", "Réassort", "Dépense"), m.addMode, Modifier.padding(vertical = 10.dp)) { m.addMode = it }
    when (m.addMode) {
        0 -> SaleForm(m)
        1 -> Card { Text("Enregistrer de l’argent reçu d’un client : affecté aux commandes les plus anciennes ou conservé en acompte.", color = Nova.muted); Gap(); Btn("Nouvel encaissement", Modifier.fillMaxWidth(), primary = true, icon = "cash") { m.open(Sheet.PayForm(null, null)) } }
        2 -> RestockForm(m)
        else -> ExpenseForm(m)
    }
}
fun unitChoices(u: QtyUnit): List<Pair<String, Double>> = if (u.big == null) listOf(u.base to 1.0) else listOf(u.base to 1.0, u.big!! to 1000.0)

@Composable private fun SaleForm(m: AppModel) {
    val d = m.draft; fun upd(f: SaleDraft.() -> SaleDraft) { m.draft = m.draft.f() }
    var newClient by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    Card {
        if (newClient == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Picker("Client", listOf<Pair<String?, String>>(null to "Vente anonyme (règlement immédiat)") + m.liveClients().map { it.id to (it.name + if (it.phone.isNotBlank()) " · " + it.phone else "") }, d.clientId, Modifier.weight(1f)) { id ->
                    upd { copy(clientId = id, address = id?.let { cid -> m.s.clients.first { it.id == cid }.address } ?: "", payMode = if (id == null) 0 else payMode, useCredit = false) } }
                Spacer(Modifier.width(8.dp)); Btn("+ Client") { newClient = Triple("", "", "") }
            }
        } else {
            val nc = newClient!!; val dups = m.s.findDuplicates(nc.first, nc.second)
            Field("Nom du client", nc.first) { newClient = nc.copy(first = it) }
            Field("Téléphone", nc.second, numeric = true) { newClient = nc.copy(second = it) }
            Field("Adresse", nc.third) { newClient = nc.copy(third = it) }
            dups.forEach { c -> Banner("Fiche similaire : « ${c.name} ». Touchez pour l’utiliser.", "users", Nova.warn) { upd { copy(clientId = c.id, address = c.address) }; newClient = null } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Annuler", Modifier.weight(1f)) { newClient = null }
                Btn("Créer la fiche", Modifier.weight(1f), primary = true) { m.exec("addClient") { addClient(nc.first, nc.second, nc.third) }.onSuccess { id -> upd { copy(clientId = id, address = nc.third) }; newClient = null } }
            }
        }
        Field("Adresse de livraison", d.address) { v -> upd { copy(address = v) } }
    }
    Gap()
    val cats = listOf("") + m.s.products.filter { !it.archived }.map { it.category }.filter { it.isNotBlank() }.distinct()
    val p = d.productId?.let { m.product(it) }
    Card {
        ChipRow(cats.map { it.ifEmpty { "Toutes catégories" } }, cats.indexOf(d.category).coerceAtLeast(0)) { i -> upd { copy(category = cats[i]) } }
        Picker("Produit / service", m.s.products.filter { !it.archived && (d.category.isEmpty() || it.category == d.category) }.map { it.id to it.name }, d.productId) { id -> upd { copy(productId = id, qtyTxt = "", priceTxt = "") } }
        if (p != null) {
            val v = m.a.stock.first { it.product.id == p.id }
            Text("Disponible : ${fmtQty(v.available, p.unit)} · physique ${fmtQty(v.physical, p.unit)} · réservé ${fmtQty(v.reserved, p.unit)}", fontSize = 12.sp, color = Nova.faint)
            if (p.presets.isNotEmpty()) Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                p.presets.forEach { ps -> Chip("${fmtQty(ps.qty, p.unit)} — ${eur(ps.price)}", false) {
                    val big = p.unit.big != null && ps.qty >= 1000 && ps.qty % 1000 == 0.0
                    upd { copy(bigUnit = big, qtyTxt = fmtNum(if (big) ps.qty / 1000 else ps.qty), priceTxt = fmtNum(ps.price / 100.0)) } } }
            }
            val units = unitChoices(p.unit)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Quantité", d.qtyTxt, Modifier.weight(1f), numeric = true) { v -> upd { copy(qtyTxt = v) } }
                if (units.size > 1) Seg(units.map { it.first }, if (d.bigUnit) 1 else 0, Modifier.width(100.dp)) { i -> upd { copy(bigUnit = i == 1) } }
                Field("Prix final (€)", d.priceTxt, Modifier.weight(1f), numeric = true) { v -> upd { copy(priceTxt = v) } }
            }
            Btn("Ajouter cette ligne", Modifier.fillMaxWidth(), icon = "plus") {
                val qty = parseQty(d.qtyTxt)?.times(if (d.bigUnit) 1000.0 else 1.0); val price = parseEUR(d.priceTxt)
                if (qty == null || qty <= 0) m.say("Quantité invalide", true) else if (price == null || price < 0) m.say("Prix invalide (ex. 12,50)", true)
                else upd { copy(lines = lines + DraftLine(p.id, qty, price), productId = null, qtyTxt = "", priceTxt = "") }
            }
        }
        if (d.lines.isNotEmpty()) {
            Gap()
            d.lines.forEachIndexed { i, l -> ListRow("bag", Nova.violet, m.product(l.productId).name, listOf(fmtQty(l.qty, m.product(l.productId).unit)), right = eur(l.price),
                trailing = { Text("Retirer", color = Nova.bad, fontSize = 12.sp, modifier = Modifier.clickable { upd { copy(lines = lines.filterIndexed { j, _ -> j != i }) } }) }) }
            KV("Total", eur(d.lines.sumOf { it.price }), total = true)
        }
    }
    if (d.lines.isNotEmpty()) {
        Gap()
        val credit = d.clientId?.let { m.s.clientCredit(it) } ?: 0
        Card {
            Text("Livraison", fontSize = 12.sp, color = Nova.muted); Seg(listOf("Livrée maintenant", "En attente"), if (d.delivered) 0 else 1, Modifier.padding(vertical = 6.dp)) { i -> upd { copy(delivered = i == 0) } }
            Text("Règlement", fontSize = 12.sp, color = Nova.muted)
            Seg(if (d.clientId != null) listOf("Immédiat", "Partiel", "Différé") else listOf("Immédiat (obligatoire)"), d.payMode, Modifier.padding(vertical = 6.dp)) { i -> upd { copy(payMode = i) } }
            if (d.payMode == 1) Field("Montant reçu maintenant (€)", d.payTxt, numeric = true) { v -> upd { copy(payTxt = v) } }
            if (d.payMode != 2) Seg(Method.entries.map { it.label }, d.method.ordinal, Modifier.padding(vertical = 6.dp)) { i -> upd { copy(method = Method.entries[i]) } }
            if (credit > 0) Check("Ce client a ${eur(credit)} d’acompte non affecté. L’utiliser pour cette commande ? (confirmation demandée, aucun nouvel encaissement)", d.useCredit) { v -> upd { copy(useCredit = v) } }
            Field("Date (AAAA-MM-JJ)", d.date) { v -> upd { copy(date = v) } }
            Btn("Voir le récapitulatif", Modifier.fillMaxWidth().padding(top = 6.dp), primary = true) { m.open(Sheet.Recap) }
        }
    }
}
fun fmtNum(x: Double): String = if (x == Math.floor(x)) x.toLong().toString() else String.format(java.util.Locale.FRANCE, "%.2f", x)

@Composable private fun RestockForm(m: AppModel) {
    if (m.s.products.isEmpty()) { Card { Empty("Créez d’abord un produit (onglet Stocks).") }; return }
    var sup by remember { mutableStateOf(m.s.suppliers.firstOrNull()?.id) }
    var pid by remember { mutableStateOf(m.s.products.first().id) }
    var qtyTxt by remember { mutableStateOf("") }; var big by remember { mutableStateOf(true) }
    var byUnit by remember { mutableStateOf(false) }; var costTxt by remember { mutableStateOf("") }
    var received by remember { mutableStateOf(true) }; var paid by remember { mutableStateOf(false) }; var method by remember { mutableStateOf(Method.TRANSFER) }
    val p = m.product(pid); val units = unitChoices(p.unit); val uLbl = units[if (big && units.size > 1) 1 else 0].first
    val q = parseQty(qtyTxt) ?: 0.0; val cost = parseEUR(costTxt)
    val total = if (cost == null) null else if (byUnit) Math.round(cost * q) else cost
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Picker("Fournisseur", m.s.suppliers.map { it.id to it.name }, sup, Modifier.weight(1f)) { sup = it }
            Spacer(Modifier.width(8.dp)); Btn("+ Fourn.") { m.ask = Ask("Nouveau fournisseur", inputLabel = "Nom", ok = "Créer") { n -> m.exec("addSupplier") { addSupplier(n) }.onSuccess { sup = it } } }
        }
        Picker("Produit", m.s.products.map { it.id to it.name }, pid) { pid = it }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Quantité", qtyTxt, Modifier.weight(1f), numeric = true) { qtyTxt = it }
            if (units.size > 1) Seg(units.map { it.first }, if (big) 1 else 0, Modifier.width(100.dp)) { big = it == 1 }
        }
        Seg(listOf("Prix total d’achat", "Coût par $uLbl"), if (byUnit) 1 else 0, Modifier.padding(vertical = 6.dp)) { byUnit = it == 1 }
        Field(if (byUnit) "Coût unitaire (€ / $uLbl)" else "Prix total (€)", costTxt, numeric = true) { costTxt = it }
        if (q > 0 && total != null) Banner("Conversion automatique : total ${eur(total)} · soit ${eur(Math.round(total / q))} / $uLbl", "arrows")
        Seg(listOf("Reçu (entre en stock)", "Commandé (entrée prévue)"), if (received) 0 else 1, Modifier.padding(vertical = 6.dp)) { received = it == 0 }
        Check("Payé maintenant au fournisseur (sinon : dette fournisseur à réception)", paid) { paid = it }
        if (paid) Seg(Method.entries.map { it.label }, method.ordinal) { method = Method.entries[it] }
        Btn("Enregistrer le réassort", Modifier.fillMaxWidth().padding(top = 8.dp), primary = true) {
            val s0 = sup
            if (s0 == null) m.say("Créez d’abord un fournisseur", true) else if (q <= 0 || total == null || total < 0) m.say("Quantité ou coût invalide", true) else {
                val base = q * (if (big && units.size > 1) 1000.0 else 1.0)
                m.exec("addPurchase", if (received) "Réassort reçu — stock et coût moyen mis à jour" else "Réassort commandé — entrée prévue") {
                    val id = addPurchase(m.today(), s0, pid, base, total, if (received) PurchaseStatus.RECEIVED else PurchaseStatus.ORDERED)
                    if (paid && total > 0) addSupplierPayment(m.today(), s0, total, method); id
                }.onSuccess { qtyTxt = ""; costTxt = "" }
            }
        }
    }
}
@Composable private fun ExpenseForm(m: AppModel) {
    var label by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }; var cat by remember { mutableStateOf("Frais") }; var method by remember { mutableStateOf(Method.CASH) }
    Card {
        Field("Libellé", label, placeholder = "ex. Carburant") { label = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Field("Montant (€)", amount, Modifier.weight(1f), numeric = true) { amount = it }; Field("Catégorie", cat, Modifier.weight(1f)) { cat = it } }
        Seg(Method.entries.map { it.label }, method.ordinal, Modifier.padding(vertical = 6.dp)) { method = Method.entries[it] }
        Text("Les achats de marchandises passent par « Réassort » : ils deviennent du stock, pas une dépense immédiate.", fontSize = 12.sp, color = Nova.faint)
        Btn("Enregistrer la dépense", Modifier.fillMaxWidth().padding(top = 8.dp), primary = true) {
            val a = parseEUR(amount); if (a == null) m.say("Montant invalide", true) else m.exec("addExpense", "Dépense enregistrée") { addExpense(m.today(), label, cat, a, method) }.onSuccess { label = ""; amount = "" }
        }
    }
}

// ===== STOCKS =====
@Composable fun StocksScreen(m: AppModel) {
    var cat by remember { mutableStateOf("") }; var q by remember { mutableStateOf("") }
    val all = m.a.stock; val incoming = m.s.purchases.filter { !it.deleted && it.status == PurchaseStatus.ORDERED }
    H1("Stocks", "Physique, réservé, disponible, prévisionnel — valorisé au coût moyen pondéré.")
    Grid(2, listOf(
        { md -> Kpi("Valeur du stock (coût)", eur(all.sumOf { it.value }), "n’est pas de la trésorerie", md, big = true) },
        { md -> Kpi("Entrées prévues", "${incoming.size}", eur(incoming.sumOf { it.totalCost }) + " commandés", md) },
        { md -> Kpi("Réservé (commandes)", "${all.count { it.reserved > 0 }} produit(s)", "sorties prévues", md) },
        { md -> Kpi("Alertes", "${all.count { it.low }}", "disponible ≤ seuil", md, if (all.any { it.low }) Nova.warn else Nova.text) }))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        Field("Rechercher un produit", q, Modifier.weight(1f)) { q = it }; Spacer(Modifier.width(8.dp)); Btn("+ Produit") { m.open(Sheet.ProductForm(null)) }
    }
    val cats = listOf("") + m.s.products.map { it.category }.filter { it.isNotBlank() }.distinct()
    ChipRow(cats.map { it.ifEmpty { "Toutes" } }, cats.indexOf(cat).coerceAtLeast(0)) { cat = cats[it] }
    Gap(6.dp)
    val list = all.filter { !it.product.archived && (cat.isEmpty() || it.product.category == cat) && (q.isBlank() || normName(it.product.name).contains(normName(q))) }
    if (list.isEmpty()) Card { Empty("Aucun produit.") }
    list.forEach { StockCard(m, it); Gap() }
}
@Composable private fun StockCard(m: AppModel, v: StockLine) {
    val p = v.product; val base = maxOf(v.physical + v.incoming, 1e-9); val per = if (p.unit == QtyUnit.U) 1.0 else 1000.0; val pu = p.unit.big ?: "u"
    Column(Modifier.fillMaxWidth().glass().clickable { m.open(Sheet.ProductS(p.id)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.name, fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, modifier = Modifier.weight(1f))
            if (v.low) { Badge("Seuil", Nova.warn); Spacer(Modifier.width(8.dp)) }
            Text(fmtQty(v.physical, p.unit), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text((p.category.ifBlank { "Sans catégorie" }) + " · stock physique", fontSize = 12.sp, color = Nova.faint)
        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp).height(7.dp).clip(RoundedCornerShape(6.dp)).background(Nova.track)) {
            fun w(x: Double) = (maxOf(0.0, x) / base).toFloat()
            if (w(v.available) > 0) Box(Modifier.weight(w(v.available)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Nova.blue, Nova.violet))))
            if (w(v.reserved) > 0) Box(Modifier.weight(w(v.reserved)).fillMaxHeight().background(Nova.copper))
            if (w(v.incoming) > 0) Box(Modifier.weight(w(v.incoming)).fillMaxHeight().background(Nova.cyan.copy(alpha = .45f)))
            val rest = 1f - w(v.available) - w(v.reserved) - w(v.incoming); if (rest > 0.001f) Spacer(Modifier.weight(rest))
        }
        Mini(listOf("Disponible" to fmtQty(v.available, p.unit), "Réservé" to fmtQty(v.reserved, p.unit), "Prévisionnel" to fmtQty(v.forecast, p.unit),
            "Coût moyen /$pu" to eur(Math.round(v.cmp * per)), "Prix moyen /$pu" to (if (v.avgPrice > 0) eur(Math.round(v.avgPrice * per)) else "—"), "Valeur" to eur(v.value)))
    }
}
@Composable fun Mini(cells: List<Pair<String, String>>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cells.chunked(3).forEach { row -> Row { row.forEach { (k, v) -> Column(Modifier.weight(1f)) { Text(k, fontSize = 11.sp, color = Nova.muted); Text(v, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold) } } } }
    }
}
