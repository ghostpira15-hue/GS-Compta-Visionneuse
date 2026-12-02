package fr.gscompta.pulse

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import fr.gscompta.pulse.core.State
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import fr.gscompta.pulse.ui.AppModel
import fr.gscompta.pulse.ui.NovaFonts
import fr.gscompta.pulse.ui.Platform
import fr.gscompta.pulse.ui.PulseApp
import fr.gscompta.pulse.ui.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private lateinit var vault: AndroidVault
    private lateinit var model: AppModel
    private var lastTouch = System.currentTimeMillis()
    private var stoppedAt = 0L
    private val ticker = Handler(Looper.getMainLooper())
    private var pendingExport: ByteArray? = null
    private var pendingImport: Pair<String, (State?, String?) -> Unit>? = null

    private val createDoc = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val bytes = pendingExport; pendingExport = null
        if (uri == null || bytes == null) { model.say("Export annulé", true); return@registerForActivityResult }
        runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) } }
            .onSuccess { model.say("Sauvegarde chiffrée exportée") }.onFailure { model.say("Écriture impossible : ${it.message}", true) }
    }
    private val openDoc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val (pass, cb) = pendingImport ?: return@registerForActivityResult; pendingImport = null
        if (uri == null) { cb(null, "Import annulé"); return@registerForActivityResult }
        lifecycleScope.launch {
            val r = withContext(Dispatchers.Default) { runCatching { vault.importBytes(contentResolver.openInputStream(uri)!!.use { it.readBytes() }, pass) } }
            r.onSuccess { cb(it, null) }.onFailure { cb(null, it.message) }
        }
    }

    private val platform = object : Platform {
        override val vaultExists get() = vault.exists
        override fun today() = LocalDate.now().toString()
        override suspend fun create(passphrase: String, initial: State) = vault.create(passphrase, initial)
        override suspend fun unlock(passphrase: String) = vault.unlock(passphrase)
        override fun persist(state: State) = vault.persist(state)
        override fun lock() = vault.lock()
        override fun setSecureScreen(secure: Boolean) = this@MainActivity.secure(secure)
        override fun wipe() = vault.wipe()
        override fun loadTheme(): String = getSharedPreferences("pulselock.ui", MODE_PRIVATE).getString("theme", "porcelaine") ?: "porcelaine"
        override fun loadAutoNight(): Boolean = getSharedPreferences("pulselock.ui", MODE_PRIVATE).getBoolean("autoNight", true)
        override fun saveAutoNight(on: Boolean) { getSharedPreferences("pulselock.ui", MODE_PRIVATE).edit().putBoolean("autoNight", on).apply() }
        override fun saveTheme(id: String) { getSharedPreferences("pulselock.ui", MODE_PRIVATE).edit().putString("theme", id).apply() }
        override fun exportBackup(state: State, passphrase: String) {
            lifecycleScope.launch {
                pendingExport = withContext(Dispatchers.Default) { vault.exportBytes(state, passphrase) }
                createDoc.launch("pulselock-${today()}.json")
            }
        }
        override fun importBackup(passphrase: String, onResult: (State?, String?) -> Unit) {
            pendingImport = passphrase to onResult; openDoc.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        secure(true) // captures d’écran et aperçu des tâches masqués par défaut
        enableEdgeToEdge()
        loadFonts()
        vault = AndroidVault(applicationContext)
        model = AppModel(platform)
        setContent {
            BackHandler(enabled = model.ask != null || model.sheets.isNotEmpty() || model.drawerOpen || (model.state != null && model.screen != Screen.HOME)) { model.back() }
            PulseApp(model)
        }
    }

    /** Polices intégrées (licence SIL OFL, textes dans assets/licences) : Plus Jakarta Sans, IBM Plex Mono, Instrument Serif. */
    @OptIn(ExperimentalTextApi::class)
    private fun loadFonts() {
        NovaFonts.sans = FontFamily(listOf(400, 500, 600, 700, 800).map { w ->
            Font(R.font.plus_jakarta_sans, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) })
        NovaFonts.mono = FontFamily(Font(R.font.ibm_plex_mono_medium, FontWeight.Normal), Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
            Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold), Font(R.font.ibm_plex_mono_semibold, FontWeight.Bold))
        NovaFonts.serif = FontFamily(Font(R.font.instrument_serif, FontWeight.Normal))
    }

    private fun secure(on: Boolean) {
        if (on) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    private fun autoLockMs() = (model.state?.settings?.autoLockMin ?: 3) * 60_000L

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean { lastTouch = System.currentTimeMillis(); return super.dispatchTouchEvent(ev) }
    private val idleCheck = object : Runnable {
        override fun run() {
            if (model.state != null && System.currentTimeMillis() - lastTouch > autoLockMs()) model.lockNow()
            ticker.postDelayed(this, 15_000)
        }
    }
    override fun onStart() {
        super.onStart()
        if (stoppedAt > 0 && model.state != null && System.currentTimeMillis() - stoppedAt > autoLockMs()) model.lockNow()
        lastTouch = System.currentTimeMillis(); ticker.post(idleCheck)
    }
    override fun onStop() {
        super.onStop(); stoppedAt = System.currentTimeMillis(); ticker.removeCallbacks(idleCheck)
        model.state?.let { vault.persist(it) }
    }
    override fun onPause() { super.onPause(); secure(true) } // masque l’aperçu dans le sélecteur d’applications
    override fun onResume() { super.onResume(); secure(model.state?.settings?.allowScreenshots != true) }
}
