package fr.gscompta.pulse.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.gscompta.pulse.core.Analysis
import fr.gscompta.pulse.core.BusinessException
import fr.gscompta.pulse.core.State
import fr.gscompta.pulse.core.View
import fr.gscompta.pulse.core.run

/** Ce que l’interface attend de la plateforme (Android : Keystore + fichier chiffré ; tests : mémoire). */
interface Platform {
    val vaultExists: Boolean
    fun today(): String
    /** Crée le coffre (phrase de passe) avec un état initial. */
    suspend fun create(passphrase: String, initial: State)
    /** Déverrouille ; lève une exception au message lisible si refusé. */
    suspend fun unlock(passphrase: String): State
    fun persist(state: State)
    fun lock()
    fun setSecureScreen(secure: Boolean)
    fun wipe()
    fun exportBackup(state: State, passphrase: String) {}
    fun importBackup(passphrase: String, onResult: (State?, String?) -> Unit) { onResult(null, "Import indisponible sur cette plateforme.") }
    /** Thème d’affichage : préférence non sensible, lisible avant le déverrouillage. */
    fun loadTheme(): String = "porcelaine"
    fun saveTheme(id: String) {}
    fun loadAutoNight(): Boolean = true
    fun saveAutoNight(on: Boolean) {}
}

enum class Screen(val label: String, val tab: Boolean) {
    HOME("Accueil", true), JOURNAL("Journal", true), ADD("Ajouter", true), STOCKS("Stocks", true), STATS("Stats", true),
    CLIENTS("Clients & créances", false), SUPPLIERS("Fournisseurs & dettes", false), EXPENSES("Dépenses", false),
    TREASURY("Trésorerie", false), TRASH("Corbeille", false), BACKUP("Sauvegarde & sécurité", false),
    INTEGRITY("Contrôle d’intégrité", false), ABOUT("À propos & limites", false)
}

sealed interface Sheet {
    data class OrderS(val id: String) : Sheet
    data class ClientS(val id: String) : Sheet
    data class SupplierS(val id: String) : Sheet
    data class ProductS(val id: String) : Sheet
    data class PayForm(val clientId: String?, val orderId: String?) : Sheet
    data class ReturnForm(val orderId: String) : Sheet
    data class AdjustForm(val productId: String) : Sheet
    data class ProductForm(val id: String?) : Sheet
    data class ClientForm(val id: String?) : Sheet
    data object Recap : Sheet
    data object SettingsS : Sheet
}

data class Ask(
    val title: String, val text: String? = null, val ok: String = "Confirmer", val danger: Boolean = false,
    val inputLabel: String? = null, val inputValue: String = "", val numeric: Boolean = false, val secret: Boolean = false,
    val onOk: (String) -> Unit
)
data class Toast(val text: String, val bad: Boolean = false, val id: Long = System.nanoTime())

class AppModel(val platform: Platform) {
    /** Variante choisie (jour) et bascule automatique en « Nuit » avec le mode sombre du téléphone. */
    var themeId by mutableStateOf(platform.loadTheme())
    var autoNight by mutableStateOf(platform.loadAutoNight())
    fun changeTheme(id: String) { themeId = id; platform.saveTheme(id) }
    fun changeAutoNight(on: Boolean) { autoNight = on; platform.saveAutoNight(on) }
    var state by mutableStateOf<State?>(null)
    var screen by mutableStateOf(Screen.HOME)
    val sheets = mutableStateListOf<Sheet>()
    var ask by mutableStateOf<Ask?>(null)
    var toast by mutableStateOf<Toast?>(null)
    var drawerOpen by mutableStateOf(false)

    // préférences d’écran
    var statsView by mutableStateOf(View.WEEK)
    var anchor by mutableStateOf(platform.today())
    var compare by mutableStateOf(true)
    var journalFilter by mutableStateOf(0)
    var search by mutableStateOf("")
    var addMode by mutableStateOf(0)
    var draft by mutableStateOf(SaleDraft(date = platform.today()))

    private var cacheFor: State? = null
    private var cache: Analysis? = null
    val s: State get() = state!!
    val a: Analysis get() { val st = s; if (cacheFor !== st) { cache = Analysis(st); cacheFor = st }; return cache!! }
    fun today() = platform.today()

    /** Exécute une écriture métier ; refusée (et état intact) si un invariant serait violé. */
    fun <T> exec(action: String, ok: String? = null, block: State.() -> T): Result<T> = try {
        val (n, r) = run(s, action, block)
        state = n; platform.persist(n); if (ok != null) toast = Toast(ok)
        Result.success(r)
    } catch (e: BusinessException) { toast = Toast(e.message ?: "Opération refusée", bad = true); Result.failure(e) }

    fun go(sc: Screen) { screen = sc; drawerOpen = false; sheets.clear() }
    fun open(sh: Sheet) { sheets += sh }
    fun close(sh: Sheet) { sheets.remove(sh) }
    fun closeTop() { if (sheets.isNotEmpty()) sheets.removeAt(sheets.lastIndex) }
    fun say(t: String, bad: Boolean = false) { toast = Toast(t, bad) }
    fun lockNow() { platform.lock(); state = null; sheets.clear(); ask = null; drawerOpen = false }

    /** Retour système Android : ferme d’abord la feuille, puis le tiroir, puis revient à l’Accueil. Retourne false si rien à faire. */
    fun back(): Boolean = when {
        ask != null -> { ask = null; true }
        sheets.isNotEmpty() -> { closeTop(); true }
        drawerOpen -> { drawerOpen = false; true }
        screen != Screen.HOME -> { screen = Screen.HOME; true }
        else -> false
    }
}

data class DraftLine(val productId: String, val qty: Double, val price: Long)
data class SaleDraft(
    val clientId: String? = null, val address: String = "", val category: String = "", val productId: String? = null,
    val qtyTxt: String = "", val bigUnit: Boolean = false, val priceTxt: String = "", val lines: List<DraftLine> = emptyList(),
    val delivered: Boolean = true, val payMode: Int = 0, val payTxt: String = "", val method: fr.gscompta.pulse.core.Method = fr.gscompta.pulse.core.Method.CASH,
    val useCredit: Boolean = false, val date: String
)
