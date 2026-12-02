package fr.gscompta.pulse.preview

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import fr.gscompta.pulse.core.*
import fr.gscompta.pulse.ui.*
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/** Plateforme en mémoire pour l’aperçu (pas de chiffrement réel : celui-ci est dans le module Android). */
class FakePlatform(private val day: String) : Platform {
    override var vaultExists = false
    var saved: State? = null; var pass: String? = null
    override fun today() = day
    override suspend fun create(passphrase: String, initial: State) { pass = passphrase; saved = initial; vaultExists = true }
    override suspend fun unlock(passphrase: String): State = if (passphrase == pass) saved!! else throw IllegalArgumentException("Phrase de passe incorrecte (1/5).")
    override fun persist(state: State) { saved = state }
    override fun lock() {}
    override fun setSecureScreen(secure: Boolean) {}
    override fun wipe() { saved = null; vaultExists = false }
}

private const val W = 393; private const val H = 873

fun shot(m: AppModel, out: File, name: String, height: Int = H) {
    ImageComposeScene(W * 2, height * 2, Density(2f)) { PulseApp(m) }.use { scene ->
        var t = 0L; repeat(40) { scene.render(t); t += 50_000_000L }   // laisse finir animations et feuilles
        val img = scene.render(t)
        File(out, "$name.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
    println("✔ capture $name")
}

fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "build/captures").apply { mkdirs() }
    val day = java.time.LocalDate.now().toString()
    val p = FakePlatform(day); val m = AppModel(p)
    val checks = mutableListOf<Pair<String, Boolean>>()

    shot(m, out, "01-bienvenue")
    m.state = demoState(day)
    shot(m, out, "02-accueil", 1250)
    m.changeAutoNight(false)
    for (t in listOf("ivoire", "celadon", "sevres", "nuit")) { m.changeTheme(t); shot(m, out, "02-accueil-$t", 1250); m.go(Screen.JOURNAL); shot(m, out, "03-journal-$t"); m.go(Screen.HOME) }
    m.changeTheme("porcelaine")
    m.go(Screen.CLIENTS)
    checks += "Ouvrir une page à fiches n’ouvre aucune fiche automatiquement" to run { shot(m, out, "11b-clients-sans-fiche"); m.sheets.isEmpty() }
    m.go(Screen.SUPPLIERS); shot(m, out, "11c-fournisseurs")
    checks += "Page Fournisseurs : aucune fiche ouverte automatiquement" to m.sheets.isEmpty()
    m.statsView = View.MONTH; m.go(Screen.STATS); shot(m, out, "09b-stats-mois", 2900)
    checks += "Page Stats (top clients) : aucune fiche ouverte automatiquement" to m.sheets.isEmpty()
    m.go(Screen.HOME)
    m.go(Screen.JOURNAL); shot(m, out, "03-journal")
    val first = m.s.orders.filter { !it.deleted }.maxBy { it.seq }
    m.open(Sheet.OrderS(first.id)); shot(m, out, "04-fiche-commande"); m.sheets.clear()

    // Saisie réelle via le modèle : commande avec règlement partiel, puis récapitulatif
    val before = m.s.orders.size
    val client = m.liveClients().first(); val prod = m.s.products.first()
    m.go(Screen.ADD)
    m.draft = SaleDraft(clientId = client.id, address = client.address, lines = listOf(DraftLine(prod.id, 250.0, 650)), payMode = 1, payTxt = "2,00", date = day)
    shot(m, out, "05-ajouter", 1300)
    m.open(Sheet.Recap); shot(m, out, "06-recapitulatif"); m.sheets.clear()
    m.exec("addOrder") { addOrder(day, client.id, client.address, listOf(Line(prod.id, 250.0, 650)), OrderStatus.DELIVERED, PayNow(200, Method.CASH)) }
    val o = m.s.orders.last()
    checks += "Commande ajoutée, 2,00 € encaissés, 4,50 € de créance" to (m.s.orders.size == before + 1 && m.s.orderPaid(o) == 200L && m.s.orderDue(o) == 450L)
    checks += "Intégrité après saisie" to integrity(m.s).isEmpty()
    m.exec("addOrder") { addOrder(day, null, "", listOf(Line(prod.id, 1.0e9, 100)), OrderStatus.DELIVERED, PayNow(100, Method.CASH)) }
    checks += "Saisie invalide refusée avec message (stock insuffisant)" to (m.toast?.bad == true && m.s.orders.size == before + 1)

    m.go(Screen.STOCKS); shot(m, out, "07-stocks", 1400)
    m.open(Sheet.ProductS(prod.id)); shot(m, out, "08-fiche-produit", 1300); m.sheets.clear()
    m.statsView = View.WEEK; m.anchor = day; m.go(Screen.STATS); shot(m, out, "09-stats-semaine", 2900)
    m.statsView = View.DAY; shot(m, out, "10-stats-jour", 1100)
    m.go(Screen.CLIENTS); shot(m, out, "11-clients", 1300)
    m.go(Screen.INTEGRITY); shot(m, out, "12-integrite")
    m.drawerOpen = true; shot(m, out, "13-tiroir"); m.drawerOpen = false
    m.lockNow(); checks += "Verrouillage : données retirées de la mémoire" to (m.state == null)
    shot(m, out, "14-verrou")

    println(); checks.forEach { (l, ok) -> println((if (ok) "✔ " else "✘ ") + l) }
    if (checks.any { !it.second }) System.exit(1)
}
