package fr.gscompta.pulse.core

/** Jeu d’essai fictif et déterministe (aucune donnée réelle), 45 jours jusqu’à [today]. */
fun demoState(today: String): State {
    var s = State()
    fun <T> r(block: State.() -> T): T? = try { val (n, v) = run(s, "demo", block); s = n; v } catch (e: BusinessException) { null }
    var seed = 42L
    fun rnd(): Double { seed = (seed * 1103515245 + 12345) and 0x7fffffff; return seed / 2147483648.0 }
    val start = addDays(today, -44)
    r { setSettings(Settings(openingDate = start, openingCash = 50000, openingBank = 120000)) }
    val f1 = r { addSupplier("Maison Arômes") }!!; val f2 = r { addSupplier("Atelier Verre & Co") }!!
    val P = listOf(
        r { addProduct("Café grains Moka", "Épicerie", QtyUnit.G, listOf(Preset(250.0, 650), Preset(500.0, 1200), Preset(1000.0, 2200)), 1500.0) }!!,
        r { addProduct("Thé vert Sencha", "Épicerie", QtyUnit.G, listOf(Preset(100.0, 590), Preset(250.0, 1350)), 500.0) }!!,
        r { addProduct("Huile d’olive AOP", "Épicerie", QtyUnit.ML, listOf(Preset(500.0, 1100), Preset(1000.0, 1950)), 3000.0) }!!,
        r { addProduct("Coffret dégustation", "Cadeaux", QtyUnit.U, listOf(Preset(1.0, 3900), Preset(2.0, 7400)), 3.0) }!!
    )
    val cost = listOf(1.6, 3.2, 0.9, 1850.0); val sup = listOf(f1, f1, f1, f2)
    val initQ = listOf(6000.0, 2000.0, 10000.0, 12.0); val reQ = listOf(3000.0, 1000.0, 6000.0, 6.0)
    P.forEachIndexed { i, p -> r { addAdjustment(start, p, initQ[i], AdjReason.INITIAL, cost[i]) } }
    val people = listOf(
        Triple("Camille Martin", "06 12 34 56 78", "12 rue des Lilas"), Triple("Hugo Bernard", "06 98 76 54 32", "4 av. Foch"),
        Triple("Léa Petit", "07 11 22 33 44", "8 place du Marché"), Triple("Nora Diallo", "06 55 44 33 22", "21 bd Victor-Hugo"),
        Triple("Yanis Robert", "", "3 impasse des Pins"), Triple("Inès Moreau", "06 01 02 03 04", "17 rue Pasteur"))
    val C = people.map { (n, ph, a) -> r { addClient(n, ph, a) }!! }
    for (d in 0L..44L) {
        val date = addDays(start, d)
        if (d % 9 == 3L) P.forEachIndexed { i, p -> if (i < 3 || d % 18 == 3L) r { addPurchase(date, sup[i], p, reQ[i], Math.round(reQ[i] * cost[i] * (0.95 + rnd() * 0.15)), PurchaseStatus.RECEIVED) } }
        if (d % 7 == 5L) r { addSupplierPayment(date, f1, 9000 + Math.round(rnd() * 3000), Method.TRANSFER) }
        if (d % 6 == 2L) r { addExpense(date, listOf("Carburant", "Emballages", "Téléphone", "Parking")[(rnd() * 4).toInt()], "Frais", 800 + Math.round(rnd() * 2500), if (rnd() < 0.6) Method.CASH else Method.CARD) }
        if (d % 10 == 9L) r { addTransfer(date, Account.CASH, Account.BANK, 15000) }
        repeat(1 + (rnd() * (if (d > 30) 4 else 3)).toInt()) {
            val pi = (rnd() * 4).toInt(); val ps = s.products.first { it.id == P[pi] }.presets.let { it[(rnd() * it.size).toInt()] }
            val anon = rnd() < 0.12
            val ci = if (anon) null else C[minOf(C.size - 1, (rnd() * rnd() * (C.size + 1)).toInt())]
            val delivered = d < 43 || rnd() < 0.4
            val mode = if (anon || rnd() < 0.62) 2 else if (rnd() < 0.6) 1 else 0
            val amt = when (mode) { 2 -> ps.price; 1 -> Math.round(ps.price * 0.4); else -> 0 }
            val addr = if (ci == null) "" else people[C.indexOf(ci)].third
            r { addOrder(date, ci, addr, listOf(Line(P[pi], ps.qty, ps.price)), if (delivered) OrderStatus.DELIVERED else OrderStatus.PENDING, if (amt > 0) PayNow(amt, if (rnd() < 0.7) Method.CASH else Method.CARD) else null) }
        }
        if (d % 8 == 6L) {
            val debtor = s.orders.firstOrNull { !it.deleted && it.status == OrderStatus.DELIVERED && it.clientId != null && s.orderDue(it) > 0 }
            if (debtor != null) { val due = s.orderDue(debtor); r { addPayment(date, debtor.clientId, due, Method.CASH, listOf(debtor.id to due)) } }
        }
    }
    val nc = r { addClient("Sarah Lemoine", "06 44 55 66 77", "5 allée des Tilleuls") }!!
    r { addOrder(addDays(today, -5), nc, "5 allée des Tilleuls", listOf(Line(P[0], 500.0, 1200)), OrderStatus.DELIVERED, PayNow(1200, Method.CASH)) }
    r { addOrder(addDays(today, -1), nc, "5 allée des Tilleuls", listOf(Line(P[1], 250.0, 1350)), OrderStatus.DELIVERED) }
    r { addPayment(today, C[1], 2000, Method.CASH) }
    r { addAdjustment(addDays(today, -3), P[1], -50.0, AdjReason.CASSE, note = "Sachet abîmé") }
    r { addPurchase(addDays(today, -1), f1, P[0], 2000.0, 3300) }
    return s
}
