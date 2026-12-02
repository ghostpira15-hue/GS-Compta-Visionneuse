package fr.gscompta.pulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.gscompta.pulse.core.State
import fr.gscompta.pulse.core.demoState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Racine de l’application : verrou PulseLock, puis navigation native (barre basse + tiroir + feuilles). */
@Composable fun PulseApp(m: AppModel) {
    // Thème effectif : variante de jour choisie, ou « Nuit » si le téléphone est en mode sombre et que l’option est active.
    val eff = if (m.autoNight && androidx.compose.foundation.isSystemInDarkTheme()) Palettes.NUIT else Palettes.byId(m.themeId)
    if (Nova.palette != eff) Nova.palette = eff
    NovaTheme { PulseRoot(m) }
}
@Composable private fun PulseRoot(m: AppModel) {
    Box(Modifier.fillMaxSize().background(Nova.bg0)) {
        if (m.state == null) LockScreen(m) else MainShell(m)
        AskDialog(m)
        ToastHost(m)
    }
}

@Composable private fun MainShell(m: AppModel) {
    val drawer = rememberDrawerState(if (m.drawerOpen) DrawerValue.Open else DrawerValue.Closed)
    LaunchedEffect(m.drawerOpen) { if (m.drawerOpen) drawer.open() else drawer.close() }
    LaunchedEffect(drawer.currentValue) { if (drawer.currentValue == DrawerValue.Closed) m.drawerOpen = false }
    ModalNavigationDrawer(drawerState = drawer, drawerContent = { Drawer(m) }) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                TopBar(m)
                key(m.screen) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 110.dp)) {
                        when (m.screen) {
                            Screen.HOME -> HomeScreen(m); Screen.JOURNAL -> JournalScreen(m); Screen.ADD -> AddScreen(m); Screen.STOCKS -> StocksScreen(m); Screen.STATS -> StatsScreen(m)
                            Screen.CLIENTS -> ClientsScreen(m); Screen.SUPPLIERS -> SuppliersScreen(m); Screen.EXPENSES -> ExpensesScreen(m); Screen.TREASURY -> TreasuryScreen(m)
                            Screen.TRASH -> TrashScreen(m); Screen.BACKUP -> BackupScreen(m); Screen.INTEGRITY -> IntegrityScreen(m); Screen.ABOUT -> AboutScreen()
                        }
                    }
                }
            }
            BottomBar(m, Modifier.align(Alignment.BottomCenter))
            SheetHost(m)
        }
    }
}

@Composable private fun TopBar(m: AppModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconBtn("menu", "Menu des rubriques") { m.drawerOpen = true }
        Column(Modifier.weight(1f)) {
            Text(buildAnnotatedString { append("GS Compta "); withStyle(SpanStyle(brush = Nova.grad)) { append("PulseLock") } }, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("NOVA PULSE", fontSize = 10.sp, letterSpacing = 2.sp, color = Nova.muted)
        }
        IconBtn("gear", "Paramètres") { m.open(Sheet.SettingsS) }
        IconBtn("lock", "Verrouiller") { m.lockNow() }
    }
}
@Composable fun IconBtn(icon: String, desc: String, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).relief(RoundedCornerShape(14.dp), SolidColor(Nova.card), 4.dp, Nova.edge).clickable(onClickLabel = desc, onClick = onClick), contentAlignment = Alignment.Center) { Ico(icon, Nova.text) }

/** Barre d’onglets flottante en relief : onglet actif = pastille couleur du solde, « Ajouter » = tuile colorée. */
@Composable private fun BottomBar(m: AppModel, modifier: Modifier) {
    val tabs = listOf(Screen.HOME to "home", Screen.JOURNAL to "journal", Screen.ADD to "plus", Screen.STOCKS to "box", Screen.STATS to "chart")
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().height(72.dp).relief(RoundedCornerShape(26.dp), SolidColor(Nova.card), 14.dp, Nova.edge, inner = false),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceAround) {
            tabs.forEach { (sc, icon) ->
                val on = m.screen == sc
                val shape = RoundedCornerShape(16.dp)
                val mod = Modifier.size(52.dp).let {
                    when { sc == Screen.ADD -> it.relief(shape, Nova.tile(1), 6.dp); on -> it.relief(shape, Nova.hero, 6.dp); else -> it.clip(shape) }
                }.clickable(onClickLabel = sc.label) { m.go(sc) }
                Box(mod, contentAlignment = Alignment.Center) {
                    Ico(icon, when { sc == Screen.ADD -> Nova.onTile; on -> Nova.heroInk; else -> Nova.muted }, if (sc == Screen.ADD) 26.dp else 23.dp)
                }
            }
        }
    }
}

@Composable private fun Drawer(m: AppModel) {
    ModalDrawerSheet(drawerContainerColor = Nova.sheet, modifier = Modifier.widthIn(max = 300.dp)) {
        Column(Modifier.padding(12.dp).statusBarsPadding()) {
            Text(buildAnnotatedString { append("GS Compta "); withStyle(SpanStyle(brush = Nova.grad)) { append("PulseLock") } }, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(12.dp, 4.dp))
            Text("Rubriques complémentaires", fontSize = 12.sp, color = Nova.muted, modifier = Modifier.padding(horizontal = 12.dp))
            listOf("GESTION" to listOf(Screen.CLIENTS to "users", Screen.SUPPLIERS to "truck", Screen.EXPENSES to "receipt", Screen.TREASURY to "wallet"),
                "DONNÉES" to listOf(Screen.TRASH to "trash", Screen.BACKUP to "download", Screen.INTEGRITY to "shield", Screen.ABOUT to "info")).forEach { (title, items) ->
                Text(title, fontSize = 11.sp, letterSpacing = 2.sp, color = Nova.faint, modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 6.dp))
                items.forEach { (sc, icon) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (m.screen == sc) Nova.glass2 else Color.Transparent).clickable { m.go(sc) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).relief(RoundedCornerShape(11.dp), Nova.tile(Screen.entries.indexOf(sc)), 4.dp), contentAlignment = Alignment.Center) { Ico(icon, Nova.onTile, 19.dp) }; Spacer(Modifier.width(12.dp)); Text(sc.label, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun SheetHost(m: AppModel) {
    val top = m.sheets.lastOrNull() ?: return
    val title = sheetTitle(m, top)
    if (title == null) { LaunchedEffect(top) { m.close(top) }; return }
    key(top) {
        val st = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { m.close(top) }, sheetState = st, containerColor = Nova.sheet, contentWindowInsets = { WindowInsets(0, 0, 0, 0) }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp).navigationBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                    Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); IconBtn("x", "Fermer") { m.close(top) }
                }
                SheetBody(m, top)
            }
        }
    }
}

@Composable private fun AskDialog(m: AppModel) {
    val a = m.ask ?: return
    var v by remember(a) { mutableStateOf(a.inputValue) }
    AlertDialog(onDismissRequest = { m.ask = null }, containerColor = Nova.sheet,
        title = { Text(a.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = { Column { if (a.text != null) Text(a.text, color = Nova.muted); if (a.inputLabel != null) Field(a.inputLabel, v, numeric = a.numeric, secret = a.secret) { v = it } } },
        confirmButton = { TextButton({ m.ask = null; a.onOk(v) }) { Text(a.ok, color = if (a.danger) Nova.bad else Nova.cyan, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton({ m.ask = null }) { Text("Annuler", color = Nova.muted) } })
}

@Composable private fun ToastHost(m: AppModel) {
    val t = m.toast ?: return
    LaunchedEffect(t.id) { delay(if (t.bad) 4500 else 2500); if (m.toast?.id == t.id) m.toast = null }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 104.dp, start = 20.dp, end = 20.dp), contentAlignment = Alignment.BottomCenter) {
        Text(t.text, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Nova.toastBg).border(1.dp, if (t.bad) Nova.bad.copy(alpha = .5f) else Nova.ok.copy(alpha = .45f), RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
            color = Nova.onToast)
    }
}

// ===== Verrou PulseLock =====
@Composable private fun LockScreen(m: AppModel) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(if (m.platform.vaultExists) 2 else 0) } // 0 accueil, 1 création, 2 déverrouillage
    var initial by remember { mutableStateOf<State?>(null) }
    var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Spacer(Modifier.height(40.dp))
        Box(Modifier.size(112.dp).relief(RoundedCornerShape(32.dp), Nova.hero, 16.dp, Nova.p.heroBorder), contentAlignment = Alignment.Center) { Ico("lock", Nova.heroInk, 46.dp) }
        Spacer(Modifier.height(18.dp))
        Text(when (mode) { 0 -> "GS Compta PulseLock"; 1 -> "Créez votre coffre"; else -> "Déverrouiller" }, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(when (mode) { 0 -> "Comptabilité de terrain, 100 % locale et chiffrée. Aucune donnée ne quitte cet appareil."
            1 -> "Phrase de passe de 12 caractères minimum. Elle ne peut pas être récupérée : exportez des sauvegardes."
            else -> "Les données sont chiffrées sur cet appareil." }, color = Nova.muted, textAlign = TextAlign.Center, fontSize = 13.5.sp, modifier = Modifier.padding(vertical = 10.dp).widthIn(max = 340.dp))
        Column(Modifier.widthIn(max = 340.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (mode) {
                0 -> {
                    Btn("Commencer (données vierges)", Modifier.fillMaxWidth(), primary = true) { initial = State().also { it.settings.openingDate = m.today() }; mode = 1 }
                    Btn("Découvrir avec le jeu d’essai", Modifier.fillMaxWidth()) { initial = demoState(m.today()); mode = 1 }
                }
                1 -> {
                    Field("Phrase de passe", p1, secret = true) { p1 = it }; Field("Confirmer", p2, secret = true) { p2 = it }
                    Btn(if (busy) "Chiffrement…" else "Créer le coffre chiffré", Modifier.fillMaxWidth(), primary = true, enabled = !busy) {
                        msg = when { p1.length < 12 -> "12 caractères minimum (idéalement 16 ou plus)."; p1 != p2 -> "Les phrases de passe ne correspondent pas."; else -> null }
                        if (msg == null) { busy = true; scope.launch { try { val st = initial ?: State(); m.platform.create(p1, st); p1 = ""; p2 = ""; m.state = st; m.platform.setSecureScreen(!st.settings.allowScreenshots) } catch (e: Exception) { msg = e.message } finally { busy = false } } }
                    }
                    Btn("Retour", Modifier.fillMaxWidth()) { mode = 0 }
                }
                else -> {
                    Field("Phrase de passe", p1, secret = true) { p1 = it }
                    Btn(if (busy) "Déchiffrement…" else "Déverrouiller", Modifier.fillMaxWidth(), primary = true, enabled = !busy) {
                        busy = true; scope.launch { try { val st = m.platform.unlock(p1); p1 = ""; m.state = st; m.platform.setSecureScreen(!st.settings.allowScreenshots) } catch (e: Exception) { msg = e.message; p1 = "" } finally { busy = false } }
                    }
                }
            }
            if (msg != null) Text(msg!!, color = Nova.bad, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}
