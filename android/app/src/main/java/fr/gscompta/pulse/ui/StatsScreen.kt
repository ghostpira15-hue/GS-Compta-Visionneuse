package fr.gscompta.pulse.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.gscompta.pulse.core.*

@Composable fun StatsScreen(m: AppModel) {
    val A = m.a; val view = m.statsView; val P = periodOf(view, m.anchor); val prevP = previousPeriod(view, m.anchor)
    val cur = A.stats(P.from, P.to); val prev = A.stats(prevP.from, prevP.to)
    val chartView = if (view == View.DAY) View.WEEK else view
    val ser = A.series(chartView, m.anchor); val prevSer = A.series(chartView, shiftAnchor(chartView, m.anchor, -1))
    var pick by remember(view, m.anchor) { mutableStateOf<Int?>(null) }
    val label = when (view) {
        View.DAY -> longDate(P.from); View.WEEK -> "Semaine du ${fmtDate(P.from)} au ${fmtDate(P.to)}"
        View.MONTH -> fmtDate(P.from, "MMMM yyyy").replaceFirstChar { it.uppercase() }; View.YEAR -> P.from.take(4)
    }
    fun delta(c: Long, p: Long, invert: Boolean = false): Pair<String?, Color> {
        if (!m.compare) return null to Nova.muted
        if (p == 0L) return (if (c == 0L) "= période préc." else "préc. : 0") to Nova.faint
        val r = (c - p).toDouble() / kotlin.math.abs(p); val up = r > 0.0005; val down = r < -0.0005
        val txt = if (kotlin.math.abs(r) >= 10) "×" + Math.round(c.toDouble() / p) else fmtPct(kotlin.math.abs(r))
        return ((if (up) "▲ " else if (down) "▼ " else "= ") + txt) to (if (!up && !down) Nova.faint else if (up != invert) Nova.ok else Nova.bad)
    }
    @Composable fun K(l: String, c: Long, p: Long, md: Modifier, invert: Boolean = false, dot: Color? = null, big: Boolean = false, value: String = eur(c), neg: Boolean = false) {
        val (t, col) = delta(c, p, invert); Kpi(l, value, t, md, if (neg) Nova.bad else Nova.text, dot, big, col)
    }

    H1("Statistiques")
    Seg(View.entries.map { it.label }, view.ordinal, Modifier.padding(top = 8.dp)) { m.statsView = View.entries[it] }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        NavBtn("left") { m.anchor = shiftAnchor(view, m.anchor, -1) }
        Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
        NavBtn("chev") { m.anchor = shiftAnchor(view, m.anchor, 1) }
    }
    Chip("⇅  Comparer à la période précédente", m.compare) { m.compare = !m.compare }

    if (view == View.DAY) {
        val dd = A.dayDetail(P.from)
        H2("Détail de la journée")
        Grid(2, listOf(
            { md -> K("1 · Ventes / CA", dd.revenue, prev.revenue, md, dot = Nova.blue, big = true) },
            { md -> K("2 · Dépenses", dd.expenses, prev.expenses, md, invert = true, dot = Nova.copper, big = true) },
            { md -> K("3 · Bénéfice", dd.profit, prev.profit, md, dot = Nova.violet, big = true, neg = dd.profit < 0) },
            { md -> K("4 · Solde disponible fin de journée", dd.cashEnd, prev.closing.cash, md, dot = Nova.cyan, big = true) }))
        Banner("Solde de début ${eur(dd.cashStart)} + entrées espèces ${eur(dd.cashIn)} − sorties espèces ${eur(dd.cashOut)} = ${eur(dd.cashEnd)}. Le solde de fin de journée n’est pas le bénéfice du jour.")
    }

    H2(if (view == View.DAY) "A · Semaine en contexte" else "A · Chiffre d’affaires et bénéfice")
    Card {
        val sel = if (view == View.DAY) ser.indexOfFirst { it.from == m.anchor } else pick
        BarChart(ser, if (m.compare) prevSer else null, sel, chartView) { i -> pick = if (pick == i) null else i }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
            Legend(Nova.blue, "CA"); Legend(Nova.copper, "Bénéfice"); if (m.compare) Legend(Color(0x40FFFFFF), "Période précédente")
        }
        val pt = pick?.let { ser.getOrNull(it) }
        if (pt != null && view != View.DAY) {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp).glass(14.dp, pad = 12.dp)) {
                Text(if (chartView == View.YEAR) fmtDate(pt.from, "MMMM yyyy") else longDate(pt.from), fontWeight = FontWeight.Bold)
                KV("CA", eur(pt.revenue)); KV("Bénéfice", eur(pt.profit)); KV("Commandes livrées", "${pt.orders}"); KV("Solde disponible en fin de période", eur(pt.cash), total = true)
                Btn("Ouvrir la période détaillée", Modifier.fillMaxWidth(), primary = true) { m.statsView = if (chartView == View.YEAR) View.MONTH else View.DAY; m.anchor = pt.from }
            }
        } else if (view != View.DAY) Text("Touchez une barre pour explorer le point, puis ouvrir la période détaillée.", fontSize = 12.sp, color = Nova.faint, modifier = Modifier.padding(top = 8.dp))
    }

    H2("Synthèse financière")
    Grid(2, buildList {
        add { md -> K("Chiffre d’affaires", cur.revenue, prev.revenue, md) }
        add { md -> K("Dépenses", cur.expenses, prev.expenses, md, invert = true) }
        add { md -> K("Bénéfice", cur.profit, prev.profit, md, neg = cur.profit < 0) }
        add { md -> K("Solde disponible (fin)", cur.closing.cash, prev.closing.cash, md) }
        add { md -> K("Encaissements", cur.netReceipts, prev.netReceipts, md) }
        add { md -> K("Marge brute", cur.margin, prev.margin, md) }
        add { md -> Kpi("Taux de marque", fmtPct(cur.marginRate), "marge / CA", md) }
        add { md -> Kpi("Taux de marge", fmtPct(cur.markupRate), "marge / coût d’achat", md) }
        add { md -> K("Panier moyen", cur.avgBasket, prev.avgBasket, md) }
        add { md -> K("Commandes livrées", cur.orders.toLong(), prev.orders.toLong(), md, value = "${cur.orders}") }
        if (cur.closing.showTotal) add { md -> Kpi("Trésorerie totale", eur(cur.closing.total), "espèces + comptes", md) }
    })
    if (cur.revenue != cur.netReceipts) Banner("CA ${eur(cur.revenue)} ≠ encaissements ${eur(cur.netReceipts)} : écart dû aux ventes à crédit, acomptes et règlements de périodes antérieures.")
    Gap()
    Card { KV("Coût d’achat des ventes", eur(cur.cogs)); KV("Charges", eur(cur.charges)); KV("Pertes de stock (casse, inventaire)", eur(cur.stockLoss)); KV("Retours clients", eur(cur.returnsAmount)); KV("Achats de stock reçus (≠ dépense)", eur(cur.purchasesReceived)); KV("Payé aux fournisseurs", eur(cur.supplierPaid)) }

    H2("Clients")
    val c = cur.clients; val pc = prev.clients
    Grid(2, listOf(
        { md -> K("Commandes (clients identifiés)", c.orders.toLong(), pc.orders.toLong(), md, value = "${c.orders}") },
        { md -> K("Clients distincts", c.distinct.toLong(), pc.distinct.toLong(), md, value = "${c.distinct}") },
        { md -> Kpi("Nouveaux clients", "${c.newCount}", "1re commande livrée dans la période", md) },
        { md -> Kpi("Clients récurrents", "${c.returningCount}", "déjà clients avant la période", md) },
        { md -> Kpi("Fidèles (≥ 2 commandes)", "${c.loyalCount}", "dans la période", md) },
        { md -> Kpi("Fréquence", String.format(java.util.Locale.FRANCE, "%.2f", c.frequency), "commandes / client", md) },
        { md -> K("Panier moyen / client", c.avgPerClient, pc.avgPerClient, md) },
        { md -> Kpi("Ventes anonymes", "${c.anonymousOrders}", eur(c.anonymousRevenue) + " (hors stats clients)", md) }))
    if (c.top.isNotEmpty()) { Gap(); Card(pad = 6.dp) { c.top.take(5).forEach { x -> ListRow("users", Nova.violet, m.clientName(x.clientId), listOf("${x.orders} commande(s)"), right = eur(x.revenue)) { m.open(Sheet.ClientS(x.clientId)) } } } }

    H2("B · Solde disponible en fin de " + if (chartView == View.YEAR) "mois" else "jour")
    Card { LineChart(ser.map { it.cash }) }
    H2("C · Classement des produits")
    Card {
        if (cur.products.isEmpty()) Empty("Aucune vente dans la période.")
        val max = maxOf(1L, cur.products.firstOrNull()?.revenue ?: 1L)
        cur.products.forEach { x ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) { Text(m.product(x.productId).name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text("${eur(x.revenue)} · marge ${eur(x.margin)}", fontSize = 13.sp) }
            Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp).height(8.dp).clip(RoundedCornerShape(5.dp)).background(Color(0x0FFFFFFF))) {
                Box(Modifier.fillMaxWidth((x.revenue.coerceAtLeast(0).toFloat() / max)).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(Brush.horizontalGradient(listOf(Nova.blue, Nova.violet))))
                Box(Modifier.fillMaxWidth((x.margin.coerceAtLeast(0).toFloat() / max)).height(3.dp).align(Alignment.BottomStart).background(Nova.copper))
            }
        }
    }
    Definitions()
}
@Composable private fun NavBtn(icon: String, onClick: () -> Unit) =
    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Nova.glass).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Ico(icon) }
@Composable private fun Legend(c: Color, t: String) = Row(verticalAlignment = Alignment.CenterVertically) { Dot(c); Spacer(Modifier.width(6.dp)); Text(t, fontSize = 12.sp, color = Nova.muted) }

@Composable fun BarChart(ser: List<Point>, prev: List<Point>?, sel: Int?, view: View, onPick: (Int) -> Unit) {
    val vals = ser.flatMap { listOf(it.revenue, it.profit) } + (prev?.map { it.revenue } ?: emptyList())
    val max = maxOf(1L, vals.maxOrNull() ?: 1L).toFloat(); val min = minOf(0L, vals.minOrNull() ?: 0L).toFloat()
    val n = ser.size
    Column {
        Canvas(Modifier.fillMaxWidth().height(170.dp).pointerInput(n) { detectTapGestures { o -> onPick(((o.x / size.width) * n).toInt().coerceIn(0, n - 1)) } }) {
            val h = size.height - 6f; val bw = size.width / n
            fun y(v: Float) = 6f + (h - 6f) * (1 - (v - min) / (max - min))
            listOf(0f, .5f, 1f).forEach { t -> val yy = y(min + (max - min) * t); drawLine(Color(0x0FFFFFFF), Offset(0f, yy), Offset(size.width, yy), 1f) }
            ser.forEachIndexed { i, b ->
                val cx = i * bw + bw / 2; val w = maxOf(2f, bw * .62f)
                prev?.getOrNull(i)?.let { p -> val top = y(maxOf(0f, p.revenue.toFloat())); drawRoundRect(Color(0x1FFFFFFF), Offset(cx - w / 2 - 2, top), Size(w, kotlin.math.abs(y(0f) - top)), CornerRadius(3f)) }
                val top = y(maxOf(0f, b.revenue.toFloat()))
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF7AA2FF), Nova.violet)), Offset(cx - w / 2 + if (prev != null) 2 else 0, top), Size(w, kotlin.math.abs(y(b.revenue.toFloat()) - y(0f))), CornerRadius(3f), alpha = if (sel == null || sel == i) 1f else .35f)
            }
            val path = Path(); ser.forEachIndexed { i, b -> val x = i * bw + bw / 2; val yy = y(b.profit.toFloat()); if (i == 0) path.moveTo(x, yy) else path.lineTo(x, yy) }
            drawPath(path, Nova.copper, style = Stroke(4f, cap = StrokeCap.Round))
            ser.forEachIndexed { i, b -> drawCircle(Nova.copper, if (sel == i) 9f else 5f, Offset(i * bw + bw / 2, y(b.profit.toFloat()))) }
            drawLine(Color(0x33FFFFFF), Offset(0f, y(0f)), Offset(size.width, y(0f)), 1.5f)
        }
        Row(Modifier.fillMaxWidth()) {
            ser.forEachIndexed { i, b ->
                val show = n <= 12 || i % ((n + 7) / 8) == 0
                Text(if (!show) "" else when (view) { View.YEAR -> fmtDate(b.from, "MMMMM"); View.WEEK -> fmtDate(b.from, "EEE").take(3); else -> b.from.takeLast(2).trimStart('0') },
                    Modifier.weight(1f), fontSize = 10.sp, color = if (sel == i) Nova.text else Nova.muted, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}
@Composable fun LineChart(vals: List<Long>) {
    val max = maxOf(1L, vals.maxOrNull() ?: 1L).toFloat(); val min = minOf(0L, vals.minOrNull() ?: 0L).toFloat()
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val n = vals.size
        fun x(i: Int): Float = if (n == 1) size.width / 2 else size.width * i / (n - 1)
        fun y(v: Float): Float = 6f + (size.height - 12f) * (1 - (v - min) / (max - min))
        val line = Path(); vals.forEachIndexed { i, v -> if (i == 0) line.moveTo(x(i), y(v.toFloat())) else line.lineTo(x(i), y(v.toFloat())) }
        val area = Path().apply { addPath(line); lineTo(x(n - 1), y(min)); lineTo(x(0), y(min)); close() }
        drawPath(area, Brush.verticalGradient(listOf(Nova.cyan.copy(alpha = .35f), Color.Transparent)))
        drawPath(line, Nova.cyan, style = Stroke(4f))
        drawCircle(Nova.text, 6f, Offset(x(n - 1), y(vals.last().toFloat())))
    }
    Text("Fin de période : ${eur(vals.last())}", fontSize = 12.sp, color = Nova.muted, modifier = Modifier.padding(top = 4.dp))
}
@Composable private fun Definitions() {
    var open by remember { mutableStateOf(false) }
    Text(if (open) "▾ Définitions utilisées" else "▸ Définitions utilisées", modifier = Modifier.padding(top = 16.dp).clickable { open = !open }, fontWeight = FontWeight.SemiBold)
    if (open) listOf(
        "Chiffre d’affaires" to "Ventes livrées dans la période (fait générateur : la livraison), moins les retours.",
        "Encaissements" to "Argent réellement reçu, moins les remboursements. Une affectation d’acompte n’est pas un encaissement.",
        "Dépenses" to "Charges + pertes de stock valorisées au coût moyen. Les achats de stock deviennent un coût à la vente.",
        "Bénéfice" to "CA − coût d’achat des ventes − dépenses.", "Solde disponible" to "Espèces détenues à la date.",
        "Trésorerie totale" to "Espèces + comptes, affichée seulement si différente du solde disponible.",
        "Taux de marque / de marge" to "Marge ÷ CA, et marge ÷ coût d’achat.",
        "Nouveau client" to "Première commande livrée dans la période.", "Client récurrent" to "Déjà client avant le début de la période.",
        "Clients anonymes" to "Comptés dans le CA, exclus des indicateurs clients ; règlement intégral obligatoire."
    ).forEach { (t, d) -> Text(t, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)); Text(d, fontSize = 12.5.sp, color = Nova.muted) }
}
