package fr.gscompta.pulse.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Portage à l’identique des 20 tests du moteur JavaScript (pulse/tests/core.test.mjs) : mêmes scénarios, mêmes valeurs attendues.
private const val D = "2026-10-14"

private class T {
    var s = State()
    fun <R> r(block: State.() -> R): R { val (n, v) = run(s, "test", block); s = n; return v }
    val sup: String; val p: String; val cl: String
    init {
        r { setSettings(Settings(openingDate = "2026-10-01", openingCash = 10000, openingBank = 0)) }
        sup = r { addSupplier("Fournisseur A") }
        p = r { addProduct("Produit A", "Cat", QtyUnit.G) }
        cl = r { addClient("Client 1", "06 11 22 33 44", "1 rue A") }
    }
    fun o(id: String) = s.orders.first { it.id == id }
    fun stock() = s.stockView().first()
    fun stats(from: String, to: String = from) = Analysis(s).stats(from, to)
    fun buy(date: String, qty: Double, cost: Long, status: PurchaseStatus = PurchaseStatus.RECEIVED) = r { addPurchase(date, sup, p, qty, cost, status) }
    fun sell(date: String, clientId: String?, qty: Double, price: Long, status: OrderStatus = OrderStatus.DELIVERED, pay: PayNow? = null, useCredit: Long = 0) =
        r { addOrder(date, clientId, "", listOf(Line(p, qty, price)), status, pay, useCredit) }
}
private fun cash(a: Long) = PayNow(a, Method.CASH)
private fun close(a: Double, b: Double) = assertTrue(kotlin.math.abs(a - b) < 1e-9, "$a ≠ $b")

class EngineTest {
    @Test fun `exemple valide du bilan 620 320 300`() { val t = T()
        t.buy("2026-10-01", 1000.0, 10000)
        val a = t.sell(D, t.cl, 10.0, 15000, pay = cash(10000)); val b = t.sell(D, t.cl, 10.0, 17000); val c = t.sell(D, t.cl, 10.0, 30000, pay = cash(10000))
        t.r { addPayment(D, t.cl, 12000, Method.CASH) }
        var R = t.s.receivables(); assertEquals(62000, R.billed); assertEquals(42000, R.due); assertEquals(12000, R.credits); assertEquals(30000, R.net)
        val cashBefore = t.s.balancesAt(D).cash
        t.r { allocateCredit(t.cl, a, 5000, D) }; t.r { allocateCredit(t.cl, b, 7000, D) }
        assertEquals(listOf(0L, 10000L, 20000L), listOf(a, b, c).map { t.s.orderDue(t.o(it)) })
        assertEquals(0, t.s.clientCredit(t.cl)); R = t.s.receivables(); assertEquals(30000, R.net)
        assertEquals(32000, t.stats(D).receipts); assertEquals(cashBefore, t.s.balancesAt(D).cash)
    }
    @Test fun `attente = sortie prevue, livraison = sortie physique`() { val t = T()
        t.buy("2026-10-02", 100.0, 5000)
        val o = t.sell(D, t.cl, 30.0, 3000, OrderStatus.PENDING, cash(3000))
        t.stock().let { assertEquals(100.0, it.physical); assertEquals(30.0, it.reserved); assertEquals(70.0, it.available) }
        t.r { deliverOrder(o, D) }
        t.stock().let { assertEquals(70.0, it.physical); assertEquals(0.0, it.reserved); assertEquals(70.0, it.available) }
        assertFailsWith<BusinessException> { t.r { deliverOrder(o, D) } }
    }
    @Test fun `reassort en stock seulement a reception`() { val t = T()
        val a = t.buy("2026-10-02", 500.0, 2500, PurchaseStatus.ORDERED)
        t.stock().let { assertEquals(0.0, it.physical); assertEquals(500.0, it.incoming); assertEquals(500.0, it.forecast) }
        assertEquals(0, t.s.payables().debt)
        t.r { receivePurchase(a, "2026-10-03") }
        t.stock().let { assertEquals(500.0, it.physical); assertEquals(0.0, it.incoming) }
        assertEquals(2500, t.s.payables().debt)
    }
    @Test fun `CMP et prix de vente moyen pondere`() { val t = T()
        t.buy("2026-10-02", 100.0, 1000); t.buy("2026-10-03", 300.0, 6000)
        t.stock().let { assertEquals(17.5, it.cmp); assertEquals(7000, it.value) }
        t.sell("2026-10-04", t.cl, 100.0, 4000, pay = cash(4000)); t.sell("2026-10-04", t.cl, 50.0, 3000, pay = PayNow(3000, Method.CARD))
        t.stock().let { assertEquals(250.0, it.physical); close(it.avgPrice, 7000.0 / 150); assertEquals(4375, it.value) }
        t.stats("2026-10-04").let { assertEquals(7000, it.revenue); assertEquals(2625, it.cogs); assertEquals(4375, it.margin)
            close(it.marginRate!!, 4375.0 / 7000); close(it.markupRate!!, 4375.0 / 2625) }
    }
    @Test fun `stock insuffisant refuse et etat intact`() { val t = T(); val before = t.s
        val e = assertFailsWith<BusinessException> { t.sell(D, t.cl, 1.0, 100) }; assertTrue(e.message!!.contains("Stock insuffisant")); assertSame(before, t.s)
    }
    @Test fun `CA different des encaissements`() { val t = T()
        t.buy("2026-10-02", 100.0, 1000); t.sell(D, t.cl, 10.0, 5000)
        t.stats(D).let { assertEquals(5000, it.revenue); assertEquals(0, it.receipts) }; assertEquals(5000, t.s.receivables().due)
    }
    @Test fun `vente anonyme reglee integralement`() { val t = T()
        t.buy("2026-10-02", 100.0, 1000)
        assertFailsWith<BusinessException> { t.sell(D, null, 1.0, 500, pay = cash(200)) }
        t.sell(D, null, 1.0, 500, pay = cash(500))
    }
    @Test fun `annulation de reglement tracee`() { val t = T()
        t.buy("2026-10-02", 100.0, 1000); val o = t.sell(D, t.cl, 10.0, 5000, pay = cash(5000)); val pid = t.s.payments[0].id
        assertFailsWith<BusinessException> { t.r { cancelPayment(pid, "") } }
        t.r { cancelPayment(pid, "Billet refusé") }
        assertTrue(t.s.payments[0].cancelled); assertEquals("Billet refusé", t.s.payments[0].cancelReason)
        assertEquals(5000, t.s.orderDue(t.o(o))); assertEquals(10000, t.s.balancesAt(D).cash)
        assertTrue(t.s.audit.any { it.action == "test" })
    }
    @Test fun `annulation refusee si acompte rembourse`() { val t = T()
        val pid = t.r { addPayment(D, t.cl, 3000, Method.CASH) }; t.r { refundClient(D, t.cl, 3000, Method.CASH) }
        assertFailsWith<BusinessException> { t.r { cancelPayment(pid, "erreur") } }
    }
    @Test fun `retour client`() { val t = T()
        t.buy("2026-10-02", 100.0, 2000); val o = t.sell(D, t.cl, 20.0, 6000, pay = cash(6000))
        t.r { addReturn(D, o, t.p, 5.0, 1500, true) }
        t.stats(D).let { assertEquals(4500, it.revenue); assertEquals(300, it.cogs) }
        assertEquals(85.0, t.stock().physical); assertEquals(1500, t.s.clientCredit(t.cl))
        assertFailsWith<BusinessException> { t.r { addReturn(D, o, t.p, 20.0, 0, true) } }
    }
    @Test fun `casse valorisee au CMP`() { val t = T()
        t.buy("2026-10-02", 100.0, 2000); t.r { addAdjustment(D, t.p, -10.0, AdjReason.CASSE) }
        t.stats(D).let { assertEquals(200, it.stockLoss); assertEquals(200, it.expenses); assertEquals(-200, it.profit) }
        assertEquals(90.0, t.stock().physical)
    }
    @Test fun `corbeille reversible et sure`() { val t = T()
        t.r { addPayment(D, t.cl, 1000, Method.CASH) }; t.buy("2026-10-02", 100.0, 1000)
        val o1 = t.sell(D, t.cl, 1.0, 1000, OrderStatus.PENDING, useCredit = 1000)
        t.r { trashOrder(o1) }; assertEquals(1000, t.s.clientCredit(t.cl))
        val o2 = t.sell(D, t.cl, 1.0, 1000, OrderStatus.PENDING, useCredit = 1000)
        assertFailsWith<BusinessException> { t.r { restoreOrder(o1) } }
        t.r { trashOrder(o2) }; t.r { restoreOrder(o1) }; assertEquals(0, t.s.orderDue(t.o(o1)))
    }
    @Test fun `solde de fin de journee different du benefice`() { val t = T()
        t.buy(D, 100.0, 4000); t.r { addSupplierPayment(D, t.sup, 4000, Method.CASH) }
        t.sell(D, t.cl, 10.0, 2000, pay = cash(1000)); t.r { addExpense(D, "Carburant", "Frais", 300, Method.CASH) }
        val d = Analysis(t.s).dayDetail(D)
        assertEquals(2000, d.revenue); assertEquals(300, d.expenses); assertEquals(2000 - 400 - 300L, d.profit)
        assertEquals(10000 - 4000 + 1000 - 300L, d.cashEnd); assertEquals(d.cashEnd, d.cashStart + d.cashIn - d.cashOut)
    }
    @Test fun `tresorerie totale seulement si distincte`() { val t = T()
        assertTrue(!t.s.balancesAt(D).showTotal)
        t.r { addTransfer(D, Account.CASH, Account.BANK, 2000) }
        t.s.balancesAt(D).let { assertEquals(8000, it.cash); assertEquals(10000, it.total); assertTrue(it.showTotal) }
    }
    @Test fun `dettes FIFO et avances`() { val t = T()
        t.buy("2026-10-02", 10.0, 1000); t.buy("2026-10-03", 10.0, 1000)
        t.r { addSupplierPayment(D, t.sup, 1500, Method.TRANSFER) }
        t.s.supplierView(t.sup).let { assertEquals(listOf(PayState.PAID, PayState.PARTIAL), it.rows.map { r -> r.payState }); assertEquals(500, it.debt) }
        t.r { addSupplierPayment(D, t.sup, 1000, Method.TRANSFER) }
        assertEquals(500, t.s.supplierView(t.sup).advance); assertEquals(-2500, t.s.balancesAt(D).bank)
    }
    @Test fun `statistiques clients`() { val t = T()
        val c2 = t.r { addClient("Client 2") }; t.buy("2026-10-01", 1000.0, 1000)
        t.sell("2026-10-05", t.cl, 1.0, 1000, pay = cash(1000)); t.sell("2026-10-13", t.cl, 1.0, 2000, pay = cash(2000))
        t.sell("2026-10-14", t.cl, 1.0, 2000, pay = cash(2000)); t.sell("2026-10-14", c2, 1.0, 3000, pay = cash(3000)); t.sell("2026-10-15", null, 1.0, 500, pay = cash(500))
        val P = periodOf(View.WEEK, "2026-10-14"); assertEquals("2026-10-12", P.from); assertEquals("2026-10-18", P.to)
        t.stats(P.from, P.to).clients.let { assertEquals(3, it.orders); assertEquals(2, it.distinct); assertEquals(1, it.newCount); assertEquals(1, it.returningCount)
            assertEquals(1, it.loyalCount); assertEquals(1.5, it.frequency); assertEquals(3500, it.avgPerClient); assertEquals(1, it.anonymousOrders); assertEquals(500, it.anonymousRevenue) }
    }
    @Test fun `dedoublonnage et fusion`() { val t = T()
        assertEquals(1, t.s.findDuplicates("x", "+33 6 11 22 33 44").size); assertEquals(1, t.s.findDuplicates("  CLIENT 1 ", "").size)
        val c2 = t.r { addClient("Client Un") }; t.r { addPayment(D, c2, 700, Method.CASH) }
        t.r { mergeClients(t.cl, c2) }; assertEquals(700, t.s.clientCredit(t.cl))
    }
    @Test fun `periodes`() {
        assertEquals("2026-02-28", periodOf(View.MONTH, "2026-02-10").to); assertEquals(29, periodOf(View.MONTH, "2028-02-10").buckets.size)
        assertEquals("2025-12-01", previousPeriod(View.MONTH, "2026-01-15").from); assertEquals("2026-12-31", periodOf(View.YEAR, "2026-06-01").buckets[11].to)
    }
    @Test fun `formats et saisie en euros`() {
        assertEquals(1250, parseEUR("12,5")); assertEquals(125000, parseEUR("1 250,00 €")); assertEquals(null, parseEUR("12,345")); assertEquals(null, parseEUR("abc"))
        assertEquals("1,5 kg", fmtQty(1500.0, QtyUnit.G)); assertEquals("250 mL", fmtQty(250.0, QtyUnit.ML)); assertEquals(30L, parseEUR("0,1")!! + parseEUR("0,2")!!)
    }
    @Test fun `integrite du jeu d essai`() {
        val s = demoState("2026-10-14"); assertEquals(emptyList(), integrity(s)); assertTrue(s.orders.size > 50)
        val st = Analysis(s).stats("2026-10-01", "2026-10-31")
        assertEquals(st.revenue - st.cogs, st.margin); assertEquals(st.margin - st.expenses, st.profit); assertEquals(st.closing.cash, st.opening.cash + st.cashIn - st.cashOut)
        assertEquals(s.toJson(), State.fromJson(s.toJson()).toJson(), "sérialisation stable")
    }
}
