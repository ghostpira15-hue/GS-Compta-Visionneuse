package fr.gscompta.pulse.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.gscompta.pulse.core.*

@Composable fun ClientsScreen(m: AppModel) {
    val R = m.s.receivables(); var q by remember { mutableStateOf("") }
    H1("Clients & créances", "Montants encore dus à ce jour, hors factures entièrement réglées.")
    Grid(3, listOf({ md -> Kpi("Facturé (livré)", eur(R.billed), null, md) }, { md -> Kpi("Réglé", eur(R.paid), null, md) }, { md -> Kpi("Net à recevoir", eur(R.net), null, md, Nova.warn) }))
    Gap()
    Card { KV("Restant dû sur commandes livrées", eur(R.due)); KV("Acomptes non affectés", "−" + eur(R.credits)); KV("Net à recevoir", eur(R.net), total = true)
        KV("Commandes en attente (${R.pendingCount})", "${eur(R.pendingAmount)} dont ${eur(R.pendingPrepaid)} déjà réglés") }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) { Field("Rechercher", q, Modifier.weight(1f)) { q = it }; Spacer(Modifier.width(8.dp)); Btn("+ Client") { m.open(Sheet.ClientForm(null)) } }
    val rows = m.liveClients().filter { q.isBlank() || normName(it.name + " " + it.phone + " " + it.address).contains(normName(q)) }
        .map { c -> Triple(c, m.s.clientReceivable(c.id), m.s.clientCredit(c.id)) }.sortedByDescending { it.second }
    Card(pad = 6.dp) {
        if (rows.isEmpty()) Empty("Aucun client.")
        rows.forEach { (c, due, credit) ->
            val n = m.s.orders.count { !it.deleted && it.clientId == c.id }
            ListRow("users", if (due > 0) Nova.bad else Nova.ok, c.name, listOf(listOf(c.phone, c.address).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" }, "$n commande(s)" + if (credit > 0) " · acompte ${eur(credit)}" else ""),
                right = if (due > 0) eur(due) else "À jour", rightColor = if (due > 0) Nova.warn else Nova.text) { m.open(Sheet.ClientS(c.id)) }
        }
    }
}

@Composable fun SuppliersScreen(m: AppModel) {
    val F = m.s.payables()
    H1("Fournisseurs & dettes", "Impayé / partiel / réglé, sans échéances. La dette naît à la réception.")
    Grid(2, listOf({ md -> Kpi("Dettes fournisseurs", eur(F.debt), "${F.unpaidRows} réassort(s) non soldé(s)", md, Nova.warn, big = true) }, { md -> Kpi("Avances versées", eur(F.advance), "payé avant réception", md) }))
    Btn("+ Fournisseur", Modifier.padding(vertical = 10.dp)) { m.ask = Ask("Nouveau fournisseur", inputLabel = "Nom", ok = "Créer") { n -> m.exec("addSupplier", "Fournisseur créé") { addSupplier(n) } } }
    Card(pad = 6.dp) {
        if (m.s.suppliers.isEmpty()) Empty("Aucun fournisseur.")
        m.s.suppliers.forEach { f -> val v = m.s.supplierView(f.id)
            ListRow("truck", if (v.debt > 0) Nova.bad else Nova.ok, f.name, listOf("Reçu ${eur(v.received)} · payé ${eur(v.paid)}"), right = if (v.debt > 0) eur(v.debt) else if (v.advance > 0) "Avance ${eur(v.advance)}" else "Soldé") { m.open(Sheet.SupplierS(f.id)) } }
    }
}

@Composable fun ExpensesScreen(m: AppModel) {
    val list = m.s.expenses.filter { !it.deleted }.sortedByDescending { it.date }; val month = list.filter { it.date.startsWith(m.today().take(7)) }.sumOf { it.amount }
    H1("Dépenses", "Charges hors achats de stock.")
    Grid(2, listOf({ md -> Kpi("Ce mois", eur(month), null, md, big = true) }, { md -> Kpi("Nombre", "${list.size}", null, md) }))
    Btn("+ Dépense", Modifier.padding(vertical = 10.dp), primary = true) { m.addMode = 3; m.go(Screen.ADD) }
    Card(pad = 6.dp) {
        if (list.isEmpty()) Empty("Aucune dépense.")
        list.take(80).forEach { e -> ListRow("receipt", Nova.copper, e.label, listOf("${fmtDate(e.date)} · ${e.category} · ${e.method.label}"), right = eur(e.amount),
            trailing = { Text("Corbeille", color = Nova.bad, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp).clickableNoRipple { m.ask = Ask("Mettre en corbeille ?", ok = "Corbeille", danger = true) { m.exec("trashExpense", "Dépense placée dans la corbeille") { trashExpense(e.id) } } }) }) }
    }
}

@Composable fun TreasuryScreen(m: AppModel) {
    val M = m.a.M; val b = m.s.balancesAt(m.today(), M)
    H1("Trésorerie", "Soldes à date. Le stock n’est jamais ajouté à la trésorerie.")
    Grid(3, listOf({ md -> Kpi("Espèces", eur(b.cash), null, md) }, { md -> Kpi("Comptes", eur(b.bank), null, md) }, { md -> Kpi("Total", eur(b.total), null, md) }))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
        Btn("Dépôt → banque", Modifier.weight(1f)) { transfer(m, Account.CASH, Account.BANK) }
        Btn("Retrait → espèces", Modifier.weight(1f)) { transfer(m, Account.BANK, Account.CASH) }
    }
    H2("Derniers mouvements")
    Card(pad = 6.dp) { M.takeLast(60).reversed().forEach { mv -> ListRow("wallet", if (mv.amount < 0) Nova.bad else Nova.ok, mv.kind.label, listOf("${fmtDate(mv.date)} · ${if (mv.account == Account.CASH) "Espèces" else "Compte"}"),
        right = (if (mv.amount > 0) "+" else "") + eur(mv.amount), rightColor = if (mv.amount < 0) Nova.bad else Nova.ok) } }
}
private fun transfer(m: AppModel, from: Account, to: Account) {
    m.ask = Ask(if (from == Account.CASH) "Dépôt d’espèces en banque" else "Retrait d’espèces", "Mouvement interne : la trésorerie totale ne change pas.", "Enregistrer", inputLabel = "Montant (€)", numeric = true) { v ->
        val a = parseEUR(v); if (a == null) m.say("Montant invalide", true) else m.exec("addTransfer", "Virement interne enregistré") { addTransfer(m.today(), from, to, a) }
    }
}

@Composable fun TrashScreen(m: AppModel) {
    val o = m.s.orders.filter { it.deleted }; val a = m.s.purchases.filter { it.deleted }; val e = m.s.expenses.filter { it.deleted }
    H1("Corbeille", "Éléments exclus des calculs, restaurables. La restauration est refusée si elle rendait les données incohérentes.")
    Card(pad = 6.dp) {
        if (o.isEmpty() && a.isEmpty() && e.isEmpty()) Empty("La corbeille est vide.")
        o.forEach { x -> ListRow("bag", Nova.muted, "Commande — " + m.clientName(x.clientId), listOf("${fmtDate(x.date)} · ${eur(lineTotal(x))}"), trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Restaurer", color = Nova.cyan, fontSize = 13.sp, modifier = Modifier.clickableNoRipple { m.exec("restoreOrder", "Restaurée") { restoreOrder(x.id) } })
                Text("Purger", color = Nova.bad, fontSize = 13.sp, modifier = Modifier.clickableNoRipple { m.ask = Ask("Supprimer définitivement ?", "Action irréversible.", "Supprimer", true) { m.exec("purgeOrder", "Supprimée définitivement") { purgeOrder(x.id) } } })
            } }) }
        a.forEach { x -> ListRow("box", Nova.muted, "Réassort — " + m.product(x.productId).name, listOf("${fmtDate(x.date)} · ${eur(x.totalCost)}"), trailing = { Text("Restaurer", color = Nova.cyan, fontSize = 13.sp, modifier = Modifier.clickableNoRipple { m.exec("restorePurchase", "Restauré") { restorePurchase(x.id) } }) }) }
        e.forEach { x -> ListRow("receipt", Nova.muted, "Dépense — " + x.label, listOf("${fmtDate(x.date)} · ${eur(x.amount)}"), trailing = { Text("Restaurer", color = Nova.cyan, fontSize = 13.sp, modifier = Modifier.clickableNoRipple { m.exec("restoreExpense", "Restaurée") { restoreExpense(x.id) } }) }) }
    }
}

@Composable fun BackupScreen(m: AppModel) {
    H1("Sauvegarde & sécurité")
    Card {
        KV("Stockage", "Local, sur cet appareil"); KV("Chiffrement au repos", "AES-256-GCM · double clé"); KV("Clé de l’appareil", "Android Keystore (matériel si disponible)")
        KV("Dérivation de la phrase de passe", "PBKDF2-SHA-256 · 600 000 it."); KV("Verrouillage auto", "${m.s.settings.autoLockMin} min d’inactivité")
        KV("Captures d’écran", if (m.s.settings.allowScreenshots) "Autorisées" else "Bloquées"); KV("Réseau", "Aucune permission Internet", total = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
        Btn("Exporter (chiffré)", Modifier.weight(1f), primary = true, icon = "download") {
            m.ask = Ask("Phrase de passe de la sauvegarde", "12 caractères minimum. Sans elle, le fichier est illisible.", "Chiffrer et exporter", inputLabel = "Phrase de passe", secret = true) { p ->
                if (p.length < 12) m.say("12 caractères minimum", true) else m.platform.exportBackup(m.s, p) }
        }
        Btn("Restaurer", Modifier.weight(1f)) {
            m.ask = Ask("Déchiffrer une sauvegarde", "Choisissez ensuite le fichier.", "Choisir le fichier", inputLabel = "Phrase de passe", secret = true) { p ->
                m.platform.importBackup(p) { st, err ->
                    if (st == null) m.say(err ?: "Import annulé", true)
                    else { val errs = integrity(st); if (errs.isNotEmpty()) m.say("Sauvegarde incohérente : " + errs.first(), true)
                        else m.ask = Ask("Remplacer les données actuelles ?", "Sauvegarde valide : ${st.orders.size} commandes, ${st.clients.size} clients.", "Remplacer", true) { m.state = st; m.platform.persist(st); m.say("Sauvegarde restaurée") } }
                }
            }
        }
    }
    Banner("La sauvegarde est chiffrée par une phrase de passe distincte : conservez-la hors de l’appareil.")
}

@Composable fun IntegrityScreen(m: AppModel) {
    val A = m.a; val errs = integrity(m.s); val t = m.today(); val b = m.s.balancesAt(t, A.M); val R = m.s.receivables()
    val checks = listOf(
        Triple("Invariants métier (acomptes, règlements, stock, retours)", errs.isEmpty(), errs.firstOrNull() ?: "${m.s.orders.size} commandes, ${m.s.payments.size} règlements vérifiés"),
        Triple("Trésorerie = ouverture + mouvements", b.total == m.s.settings.openingCash + m.s.settings.openingBank + A.M.filter { it.date <= t }.sumOf { it.amount }, eur(b.total)),
        Triple("Net à recevoir = facturé − réglé − acomptes", R.net == R.billed - R.paid - R.credits, eur(R.net)),
        Triple("Valeur du stock = Σ quantité × coût moyen", A.stock.all { it.value == Math.round(maxOf(it.physical, 0.0) * it.cmp) }, eur(A.stock.sumOf { it.value })),
        Triple("Affectations rattachées à un encaissement", m.s.allocations.all { a -> m.s.payments.any { it.id == a.paymentId } }, "${m.s.allocations.size} affectations"))
    H1("Contrôle d’intégrité", "Vérifications recalculées à l’instant. Chaque saisie est déjà refusée si elle viole un invariant.")
    Card(pad = 6.dp) { checks.forEach { (l, ok, d) -> ListRow(if (ok) "check" else "x", if (ok) Nova.ok else Nova.bad, l, listOf(d)) } }
    H2("Journal d’audit")
    Card { m.s.audit.takeLast(40).reversed().forEach { KV(it.at.take(16).replace('T', ' '), it.action + (it.ref?.let { r -> " · $r" } ?: "")) } }
}

@Composable fun AboutScreen() {
    H1("À propos & limites")
    Card {
        Text("GS Compta PulseLock — application Android native (Jetpack Compose). Moteur métier Kotlin testé automatiquement (20 tests), interface vérifiée par compilation et captures de bureau.")
        Gap()
        Text("Limites connues : pas encore de recette sur un Redmi physique ; chiffrement non audité indépendamment ; TVA non gérée ; données de démonstration fictives.", color = Nova.muted, fontSize = 13.sp)
    }
}
