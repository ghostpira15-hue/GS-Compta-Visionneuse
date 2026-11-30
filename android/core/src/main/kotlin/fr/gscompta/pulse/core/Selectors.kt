package fr.gscompta.pulse.core

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

fun <T> chrono(date: (T) -> String, seq: (T) -> Double) = Comparator<T> { a, b ->
    val c = date(a).compareTo(date(b)); if (c != 0) c else seq(a).compareTo(seq(b))
}
fun round3(n: Double) = Math.round(n * 1000) / 1000.0
fun normPhone(p: String) = p.filter { it.isDigit() }.replaceFirst(Regex("^33"), "0")
fun normName(n: String) = Normalizer.normalize(n, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().replace(Regex("\\s+"), " ").trim()
fun lineTotal(o: Order) = o.lines.sumOf { it.price }

// ---------- commandes, créances ----------
fun State.activeAllocs(): List<Allocation> {
    val paid = payments.filter { !it.cancelled }.map { it.id }.toSet()
    val live = orders.filter { !it.deleted }.map { it.id }.toSet()
    return allocations.filter { !it.cancelled && it.paymentId in paid && it.orderId in live }
}
fun State.orderBilled(o: Order) = lineTotal(o) - returns.filter { it.orderId == o.id && !it.deleted }.sumOf { it.amount }
fun State.orderPaid(o: Order) = activeAllocs().filter { it.orderId == o.id }.sumOf { it.amount }
fun State.orderDue(o: Order) = orderBilled(o) - orderPaid(o)
enum class PayState(val label: String) { PAID("Réglée"), PARTIAL("Partielle"), UNPAID("Impayée") }
fun State.orderPayState(o: Order): PayState { val due = orderDue(o); return if (due <= 0) PayState.PAID else if (orderPaid(o) > 0) PayState.PARTIAL else PayState.UNPAID }
fun State.paymentFree(p: Payment) = p.amount - activeAllocs().filter { it.paymentId == p.id }.sumOf { it.amount }
fun State.clientCredit(clientId: String): Long {
    val ps = payments.filter { it.clientId == clientId && !it.cancelled }
    val ins = ps.filter { it.kind == PayKind.IN }.map { it.id }.toSet()
    return ps.filter { it.kind == PayKind.IN }.sumOf { it.amount } - activeAllocs().filter { it.paymentId in ins }.sumOf { it.amount } - ps.filter { it.kind == PayKind.REFUND }.sumOf { it.amount }
}
fun State.clientReceivable(clientId: String) = orders.filter { !it.deleted && it.status == OrderStatus.DELIVERED && it.clientId == clientId }.sumOf { max(0, orderDue(it)) }

data class Receivables(val billed: Long, val paid: Long, val due: Long, val credits: Long, val net: Long, val pendingCount: Int, val pendingAmount: Long, val pendingPrepaid: Long)
fun State.receivables(): Receivables {
    val d = orders.filter { !it.deleted && it.status == OrderStatus.DELIVERED }
    val billed = d.sumOf { orderBilled(it) }; val paid = d.sumOf { orderPaid(it) }
    val credits = clients.filter { it.mergedInto == null }.sumOf { clientCredit(it.id) }
    val pend = orders.filter { !it.deleted && it.status == OrderStatus.PENDING }
    return Receivables(billed, paid, billed - paid, credits, billed - paid - credits, pend.size, pend.sumOf { orderBilled(it) }, pend.sumOf { orderPaid(it) })
}

data class PurchaseRow(val purchase: Purchase, val paid: Long, val left: Long, val payState: PayState)
data class SupplierView(val rows: List<PurchaseRow>, val received: Long, val ordered: Long, val paid: Long, val debt: Long, val advance: Long)
fun State.supplierView(supplierId: String): SupplierView {
    val ps = purchases.filter { it.supplierId == supplierId && !it.deleted }.sortedWith(chrono({ it.date }, { it.seq.toDouble() }))
    val pays = supplierPayments.filter { it.supplierId == supplierId && !it.cancelled }
    var pool = pays.sumOf { it.amount }
    val rows = ps.map { p -> val take = minOf(pool, p.totalCost); pool -= take
        PurchaseRow(p, take, p.totalCost - take, if (take >= p.totalCost) PayState.PAID else if (take > 0) PayState.PARTIAL else PayState.UNPAID) }
    val received = ps.filter { it.status == PurchaseStatus.RECEIVED }.sumOf { it.totalCost }
    val paid = pays.sumOf { it.amount }
    return SupplierView(rows, received, ps.filter { it.status == PurchaseStatus.ORDERED }.sumOf { it.totalCost }, paid, max(0, received - paid), max(0, paid - received))
}
data class Payables(val debt: Long, val advance: Long, val unpaidRows: Int)
fun State.payables(): Payables {
    val v = suppliers.map { supplierView(it.id) }
    return Payables(v.sumOf { it.debt }, v.sumOf { it.advance }, v.flatMap { it.rows }.count { it.purchase.status == PurchaseStatus.RECEIVED && it.payState != PayState.PAID })
}

// ---------- stock : rejeu chronologique au coût moyen pondéré ----------
enum class EvType(val label: String) { IN("Réassort reçu"), INIT("Stock initial"), OUT("Vente livrée"), RET("Retour client"), ADJ("Ajustement") }
class StockEvent(val date: String, val seq: Double, val type: EvType, val productId: String, val qty: Double, val unit: Double?, val ref: String, val orderId: String? = null, val restock: Boolean = true) {
    var cost = 0.0; var lost = 0.0
}
class ProductStock { var qty = 0.0; var cmp = 0.0; var minQty = 0.0; var minDate: String? = null }
class Ledger(val products: Map<String, ProductStock>, val events: List<StockEvent>)

fun State.stockLedger(): Ledger {
    val st = products.associate { it.id to ProductStock() }
    val ev = mutableListOf<StockEvent>()
    purchases.filter { !it.deleted && it.status == PurchaseStatus.RECEIVED }.forEach { ev += StockEvent(it.receivedDate!!, it.receivedSeq!!.toDouble(), EvType.IN, it.productId, it.qty, if (it.qty > 0) it.totalCost / it.qty else 0.0, it.id) }
    orders.filter { !it.deleted && it.status == OrderStatus.DELIVERED }.forEach { o -> o.lines.forEachIndexed { i, l -> ev += StockEvent(o.deliveredDate!!, o.deliveredSeq!! + i / 100.0, EvType.OUT, l.productId, l.qty, null, o.id) } }
    val live = orders.filter { !it.deleted && it.status == OrderStatus.DELIVERED }.map { it.id }.toSet()
    returns.filter { !it.deleted && it.orderId in live }.forEach { ev += StockEvent(it.date, it.seq.toDouble(), EvType.RET, it.productId, it.qty, null, it.id, it.orderId, it.restock) }
    adjustments.forEach { ev += StockEvent(it.date, it.seq.toDouble(), if (it.reason == AdjReason.INITIAL) EvType.INIT else EvType.ADJ, it.productId, it.qty, it.unitCost, it.id) }
    ev.sortWith(chrono({ it.date }, { it.seq }))
    val outUnit = mutableMapOf<String, Pair<Double, Double>>()
    for (e in ev) {
        val x = st[e.productId] ?: continue
        fun incoming(q: Double, unit: Double) { val base = max(x.qty, 0.0); val nq = base + q; x.cmp = if (nq > 0) (base * x.cmp + q * unit) / nq else unit; x.qty += q }
        when (e.type) {
            EvType.IN, EvType.INIT -> { incoming(e.qty, e.unit ?: 0.0); e.cost = e.qty * (e.unit ?: 0.0) }
            EvType.OUT -> { e.cost = e.qty * x.cmp; x.qty -= e.qty
                val k = e.ref + "|" + e.productId; val prev = outUnit[k]; outUnit[k] = if (prev == null) e.qty to e.cost else (prev.first + e.qty) to (prev.second + e.cost) }
            EvType.RET -> { val k = outUnit[e.orderId + "|" + e.productId]; val unit = if (k != null) k.second / k.first else x.cmp
                e.cost = e.qty * unit; if (e.restock) incoming(e.qty, unit) else e.lost = e.cost }
            EvType.ADJ -> { val unit = if (e.qty > 0 && e.unit != null) e.unit else x.cmp; e.cost = e.qty * unit
                if (e.qty > 0) incoming(e.qty, unit) else x.qty += e.qty }
        }
        if (x.qty < x.minQty - 1e-9) { x.minQty = x.qty; x.minDate = e.date }
    }
    return Ledger(st, ev)
}

data class StockLine(
    val product: Product, val physical: Double, val reserved: Double, val available: Double, val incoming: Double, val forecast: Double,
    val cmp: Double, val value: Long, val avgPrice: Double, val soldQty: Double, val revenue: Long, val unitMargin: Double,
    val markupRate: Double?, val marginRate: Double?, val low: Boolean
)
fun State.stockView(L: Ledger = stockLedger()): List<StockLine> = products.map { p ->
    val x = L.products.getValue(p.id)
    val pendingOut = orders.filter { !it.deleted && it.status == OrderStatus.PENDING }.flatMap { it.lines }.filter { it.productId == p.id }.sumOf { it.qty }
    val incoming = purchases.filter { !it.deleted && it.status == PurchaseStatus.ORDERED && it.productId == p.id }.sumOf { it.qty }
    val soldLines = orders.filter { !it.deleted && it.status == OrderStatus.DELIVERED }.flatMap { o -> o.lines.filter { it.productId == p.id } }
    val liveIds = orders.filter { !it.deleted }.map { it.id }.toSet()
    val rets = returns.filter { !it.deleted && it.productId == p.id && it.orderId in liveIds }
    val soldQty = soldLines.sumOf { it.qty } - rets.sumOf { it.qty }
    val revenue = soldLines.sumOf { it.price } - rets.sumOf { it.amount }
    val avg = if (soldQty > 0) revenue / soldQty else 0.0
    val phys = round3(x.qty); val res = round3(pendingOut)
    StockLine(p, phys, res, round3(phys - res), round3(incoming), round3(phys - res + incoming), x.cmp, (max(phys, 0.0) * x.cmp).roundToLong(),
        avg, round3(soldQty), revenue, if (avg != 0.0) avg - x.cmp else 0.0,
        if (avg != 0.0 && x.cmp != 0.0) (avg - x.cmp) / x.cmp else null, if (avg != 0.0) (avg - x.cmp) / avg else null,
        p.lowStock > 0 && phys - res <= p.lowStock)
}

// ---------- trésorerie ----------
enum class MoveKind(val label: String) { RECEIPT("Encaissement client"), REFUND("Remboursement client"), SUPPLIER("Paiement fournisseur"), EXPENSE("Dépense"), TRANSFER("Virement interne") }
data class Move(val date: String, val seq: Int, val account: Account, val amount: Long, val kind: MoveKind, val ref: String)
fun State.cashMovements(): List<Move> {
    val m = mutableListOf<Move>()
    payments.filter { !it.cancelled }.forEach { m += Move(it.date, it.seq, it.method.account, if (it.kind == PayKind.REFUND) -it.amount else it.amount, if (it.kind == PayKind.REFUND) MoveKind.REFUND else MoveKind.RECEIPT, it.id) }
    supplierPayments.filter { !it.cancelled }.forEach { m += Move(it.date, it.seq, it.method.account, -it.amount, MoveKind.SUPPLIER, it.id) }
    expenses.filter { !it.deleted }.forEach { m += Move(it.date, it.seq, it.method.account, -it.amount, MoveKind.EXPENSE, it.id) }
    transfers.forEach { m += Move(it.date, it.seq, it.from, -it.amount, MoveKind.TRANSFER, it.id); m += Move(it.date, it.seq, it.to, it.amount, MoveKind.TRANSFER, it.id) }
    return m.sortedWith(chrono({ it.date }, { it.seq.toDouble() }))
}
data class Balances(val cash: Long, val bank: Long) { val total get() = cash + bank
    /** Règle validée : « Trésorerie totale » affichée seulement si différente du solde disponible. */
    val showTotal get() = total != cash }
fun State.balancesAt(date: String, M: List<Move> = cashMovements()): Balances {
    var cash = settings.openingCash; var bank = settings.openingBank
    for (m in M) { if (m.date > date) break; if (m.account == Account.CASH) cash += m.amount else bank += m.amount }
    return Balances(cash, bank)
}

// ---------- périodes ----------
enum class View(val label: String) { DAY("Jour"), WEEK("Semaine"), MONTH("Mois"), YEAR("Année") }
data class Range(val from: String, val to: String)
data class Period(val from: String, val to: String, val buckets: List<Range>)
fun addDays(d: String, n: Long): String = LocalDate.parse(d).plusDays(n).toString()
fun periodOf(view: View, anchor: String): Period {
    val a = LocalDate.parse(anchor)
    return when (view) {
        View.DAY -> Period(anchor, anchor, listOf(Range(anchor, anchor)))
        View.WEEK -> { val f = a.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)); Period(f.toString(), f.plusDays(6).toString(), (0L..6L).map { Range(f.plusDays(it).toString(), f.plusDays(it).toString()) }) }
        View.MONTH -> { val f = a.withDayOfMonth(1); val t = a.with(TemporalAdjusters.lastDayOfMonth()); Period(f.toString(), t.toString(), (0 until t.dayOfMonth).map { Range(f.plusDays(it.toLong()).toString(), f.plusDays(it.toLong()).toString()) }) }
        View.YEAR -> Period("${a.year}-01-01", "${a.year}-12-31", (1..12).map { val p = periodOf(View.MONTH, "%04d-%02d-01".format(a.year, it)); Range(p.from, p.to) })
    }
}
fun shiftAnchor(view: View, anchor: String, dir: Long): String {
    val a = LocalDate.parse(anchor)
    return when (view) { View.DAY -> a.plusDays(dir); View.WEEK -> a.plusWeeks(dir); View.MONTH -> a.withDayOfMonth(1).plusMonths(dir); View.YEAR -> a.withDayOfMonth(1).plusYears(dir) }.toString()
}
fun previousPeriod(view: View, anchor: String) = periodOf(view, shiftAnchor(view, anchor, -1))

// ---------- statistiques ----------
class Analysis(val s: State) {
    val L = s.stockLedger()
    val M = s.cashMovements()
    val firstOrder: Map<String, String> = s.orders.filter { !it.deleted && it.status == OrderStatus.DELIVERED && it.clientId != null }
        .groupBy { it.clientId!! }.mapValues { (_, os) -> os.minOf { it.deliveredDate!! } }
    val stock by lazy { s.stockView(L) }
}
data class ProductStat(val productId: String, val qty: Double, val revenue: Long, val cost: Long) { val margin get() = revenue - cost }
data class ClientStat(val clientId: String, val orders: Int, val revenue: Long)
data class ClientStats(
    val orders: Int, val distinct: Int, val newCount: Int, val returningCount: Int, val loyalCount: Int, val frequency: Double,
    val avgPerClient: Long, val anonymousOrders: Int, val anonymousRevenue: Long, val top: List<ClientStat>
)
data class Stats(
    val from: String, val to: String, val grossSales: Long, val returnsAmount: Long, val revenue: Long, val cogs: Long, val margin: Long,
    val markupRate: Double?, val marginRate: Double?, val charges: Long, val stockLoss: Long, val expenses: Long, val profit: Long,
    val receipts: Long, val refunds: Long, val netReceipts: Long, val supplierPaid: Long, val purchasesReceived: Long,
    val cashIn: Long, val cashOut: Long, val opening: Balances, val closing: Balances, val orders: Int, val avgBasket: Long,
    val products: List<ProductStat>, val clients: ClientStats
)

/** Fait générateur de la vente = livraison. CA ≠ encaissements. */
fun Analysis.stats(from: String, to: String): Stats {
    fun inP(d: String?) = d != null && d >= from && d <= to
    val delivered = s.orders.filter { !it.deleted && it.status == OrderStatus.DELIVERED && inP(it.deliveredDate) }
    val live = s.orders.filter { !it.deleted }.map { it.id }.toSet()
    val rets = s.returns.filter { !it.deleted && it.orderId in live && inP(it.date) }
    val gross = delivered.sumOf { lineTotal(it) }; val retAmt = rets.sumOf { it.amount }; val revenue = gross - retAmt
    val ev = L.events.filter { inP(it.date) }
    val cogs = (ev.filter { it.type == EvType.OUT }.sumOf { it.cost } - ev.filter { it.type == EvType.RET }.sumOf { it.cost }).roundToLong()
    val loss = (-ev.filter { it.type == EvType.ADJ }.sumOf { it.cost } + ev.filter { it.type == EvType.RET }.sumOf { it.lost }).roundToLong()
    val charges = s.expenses.filter { !it.deleted && inP(it.date) }.sumOf { it.amount }
    val margin = revenue - cogs; val expenses = charges + loss
    val mv = M.filter { inP(it.date) }
    val receipts = mv.filter { it.kind == MoveKind.RECEIPT }.sumOf { it.amount }
    val refunds = -mv.filter { it.kind == MoveKind.REFUND }.sumOf { it.amount }
    val byP = linkedMapOf<String, DoubleArray>() // qty, revenue, cost
    fun bump(pid: String) = byP.getOrPut(pid) { DoubleArray(3) }
    delivered.forEach { o -> o.lines.forEach { l -> bump(l.productId).let { it[0] += l.qty; it[1] += l.price.toDouble() } } }
    rets.forEach { r -> bump(r.productId).let { it[0] -= r.qty; it[1] -= r.amount.toDouble() } }
    ev.filter { it.type == EvType.OUT || it.type == EvType.RET }.forEach { e -> bump(e.productId)[2] += if (e.type == EvType.OUT) e.cost else -e.cost }
    val prods = byP.map { (k, v) -> ProductStat(k, v[0], v[1].roundToLong(), v[2].roundToLong()) }.sortedByDescending { it.revenue }
    val named = delivered.filter { it.clientId != null }; val anon = delivered.filter { it.clientId == null }
    val per = named.groupBy { it.clientId!! }.map { (k, os) -> ClientStat(k, os.size, os.sumOf { lineTotal(it) }) }
    val ids = per.map { it.clientId }
    val namedRev = named.sumOf { lineTotal(it) }
    return Stats(from, to, gross, retAmt, revenue, cogs, margin,
        if (cogs > 0) margin.toDouble() / cogs else null, if (revenue > 0) margin.toDouble() / revenue else null,
        charges, loss, expenses, margin - expenses, receipts, refunds, receipts - refunds,
        -mv.filter { it.kind == MoveKind.SUPPLIER }.sumOf { it.amount },
        s.purchases.filter { !it.deleted && it.status == PurchaseStatus.RECEIVED && inP(it.receivedDate) }.sumOf { it.totalCost },
        mv.filter { it.account == Account.CASH && it.amount > 0 }.sumOf { it.amount }, -mv.filter { it.account == Account.CASH && it.amount < 0 }.sumOf { it.amount },
        s.balancesAt(addDays(from, -1), M), s.balancesAt(to, M), delivered.size, if (delivered.isEmpty()) 0 else Math.round(gross.toDouble() / delivered.size),
        prods,
        ClientStats(named.size, ids.size, ids.count { inP(firstOrder[it]) }, ids.count { firstOrder.getValue(it) < from }, per.count { it.orders >= 2 },
            if (ids.isEmpty()) 0.0 else named.size.toDouble() / ids.size, if (ids.isEmpty()) 0 else Math.round(namedRev.toDouble() / ids.size),
            anon.size, anon.sumOf { lineTotal(it) }, per.sortedByDescending { it.revenue })
    )
}
data class DayDetail(val revenue: Long, val expenses: Long, val profit: Long, val cashEnd: Long, val cashStart: Long, val cashIn: Long, val cashOut: Long, val stats: Stats)
fun Analysis.dayDetail(date: String): DayDetail { val x = stats(date, date); return DayDetail(x.revenue, x.expenses, x.profit, x.closing.cash, x.opening.cash, x.cashIn, x.cashOut, x) }
data class Point(val from: String, val to: String, val revenue: Long, val profit: Long, val cash: Long, val orders: Int)
fun Analysis.series(view: View, anchor: String) = periodOf(view, anchor).buckets.map { b -> val x = stats(b.from, b.to); Point(b.from, b.to, x.revenue, x.profit, x.closing.cash, x.orders) }

// ---------- intégrité ----------
fun integrity(s: State): List<String> {
    val errs = mutableListOf<String>()
    val aa = s.activeAllocs()
    s.payments.filter { it.kind == PayKind.IN && !it.cancelled }.forEach { p -> if (aa.filter { it.paymentId == p.id }.sumOf { it.amount } > p.amount) errs += "Règlement ${p.id} affecté au-delà de son montant." }
    s.clients.filter { it.mergedInto == null }.forEach { if (s.clientCredit(it.id) < 0) errs += "Acompte négatif pour ${it.name} : l’opération consommerait un acompte déjà utilisé." }
    s.orders.filter { !it.deleted }.forEach { o ->
        if (s.orderBilled(o) < 0) errs += "Commande ${o.id} : montant facturé négatif."
        if (s.orderDue(o) < 0) errs += "Commande ${o.id} : réglée au-delà de son montant."
        if (o.status == OrderStatus.DELIVERED && (o.deliveredDate == null || o.deliveredDate!! < o.date)) errs += "Commande ${o.id} : date de livraison incohérente."
    }
    s.returns.filter { !it.deleted }.forEach { r -> val o = s.orders.find { it.id == r.orderId }; if (o != null && !o.deleted && o.status != OrderStatus.DELIVERED) errs += "Retour ${r.id} sur une commande non livrée." }
    if (!s.settings.allowNegativeStock) {
        val L = s.stockLedger()
        s.products.forEach { p -> val x = L.products.getValue(p.id); if (x.minQty < -1e-9) errs += "Stock insuffisant pour « ${p.name} » (manque ${fmtQty(-x.minQty, p.unit)} au ${fmtDate(x.minDate)})." }
    }
    return errs
}

fun absD(x: Double) = abs(x)
