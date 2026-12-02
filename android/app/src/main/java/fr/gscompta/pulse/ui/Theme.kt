package fr.gscompta.pulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Famille Porcelaine (pack C) × interface Obsidienne (cartes et tuiles en relief).
 * Tous les écrans lisent leurs couleurs ici ; contrastes texte/fond ≥ 15:1 (texte) et ≥ 7:1 (secondaire).
 */
data class Palette(
    val id: String, val name: String, val light: Boolean,
    val bg0: Color, val bg1: Color, val sheet: Color, val card: Color,
    val edge: Color, val edge2: Color,
    val text: Color, val muted: Color, val faint: Color,
    val blue: Color, val violet: Color, val copper: Color, val cyan: Color,
    val ok: Color, val warn: Color, val bad: Color,
    val heroA: Color, val heroB: Color, val heroInk: Color, val heroSub: Color, val heroBorder: Color?,
    /** Six dégradés de tuiles : Journal, Stocks, Stats, Créances, Dettes, Caisse. */
    val tiles: List<Pair<Color, Color>>,
    val shadow: Color, val highlight: Color,
    val field: Color, val toast: Color, val divider: Color, val track: Color, val ghost: Color,
    val serifDisplay: Boolean = false
)

private fun c(v: Long) = Color(v)
private fun t(a: Long, b: Long) = c(a) to c(b)

object Palettes {
    val PORCELAINE = Palette("porcelaine", "Porcelaine", true,
        bg0 = c(0xFFF2F3F7), bg1 = c(0xFFFFFFFF), sheet = c(0xFFFFFFFF), card = c(0xFFFFFFFF), edge = c(0xFFDDE1EA), edge2 = c(0xFFC6CCDA),
        text = c(0xFF10131A), muted = c(0xFF465063), faint = c(0xFF66708A),
        blue = c(0xFF2F5BD8), violet = c(0xFF6A3FD6), copper = c(0xFFB4592A), cyan = c(0xFF0B76A8), ok = c(0xFF137A4B), warn = c(0xFF9A6200), bad = c(0xFFC22F3A),
        heroA = c(0xFF2A2E66), heroB = c(0xFF1C1F4A), heroInk = c(0xFFFFFFFF), heroSub = c(0xFFE3E7FF), heroBorder = null,
        tiles = listOf(t(0xFF4A74E8, 0xFF2442B8), t(0xFF8A5FF0, 0xFF5A2FC2), t(0xFF1E9DD0, 0xFF0B5F86), t(0xFFD07443, 0xFF8E3E16), t(0xFF6B7387, 0xFF2E3443), t(0xFF2BAA72, 0xFF0E6B45)),
        shadow = c(0x2410131A), highlight = c(0xFFFFFFFF),
        field = c(0xFFF7F8FB), toast = c(0xFF1A1E28), divider = c(0xFFE6E9F0), track = c(0xFFE3E7EF), ghost = c(0xFFCBD1DD))

    val IVOIRE = Palette("ivoire", "Ivoire", true,
        bg0 = c(0xFFF6F2EA), bg1 = c(0xFFFFFDF9), sheet = c(0xFFFFFDF9), card = c(0xFFFFFDF9), edge = c(0xFFE6DDCE), edge2 = c(0xFFD5CAB8),
        text = c(0xFF17130F), muted = c(0xFF574E44), faint = c(0xFF6E6457),
        blue = c(0xFFB04E22), violet = c(0xFF5A4B3C), copper = c(0xFF8E6A1C), cyan = c(0xFF3C6E8A), ok = c(0xFF2F7A4B), warn = c(0xFF8E6A1C), bad = c(0xFFB3261E),
        heroA = c(0xFF3A3027), heroB = c(0xFF1F1A14), heroInk = c(0xFFFFFDF9), heroSub = c(0xFFF3E7D7), heroBorder = null,
        tiles = listOf(t(0xFFC9703F, 0xFF8A3C14), t(0xFF8C9A46, 0xFF4D5A1C), t(0xFFD2A548, 0xFF8E6A1C), t(0xFFB5523B, 0xFF7A2A1A), t(0xFF5A4B3C, 0xFF1F1A14), t(0xFF3C8A58, 0xFF1C4E2F)),
        shadow = c(0x291F1A14), highlight = c(0xFFFFFFFF),
        field = c(0xFFFBF8F2), toast = c(0xFF1F1A14), divider = c(0xFFEFE8DC), track = c(0xFFEBE3D5), ghost = c(0xFFD9CFBF))

    val CELADON = Palette("celadon", "Céladon", true,
        bg0 = c(0xFFEEF3F0), bg1 = c(0xFFFFFFFF), sheet = c(0xFFFFFFFF), card = c(0xFFFFFFFF), edge = c(0xFFD6E1DC), edge2 = c(0xFFC4D2CC),
        text = c(0xFF0F1A17), muted = c(0xFF43544E), faint = c(0xFF5E6E68),
        blue = c(0xFF1F7A6C), violet = c(0xFF13584E), copper = c(0xFF9E4A20), cyan = c(0xFF2E6F8A), ok = c(0xFF1F7A4B), warn = c(0xFF8A6200), bad = c(0xFFB3261E),
        heroA = c(0xFF165049), heroB = c(0xFF0F3B36), heroInk = c(0xFFFFFFFF), heroSub = c(0xFFD7EDE7), heroBorder = null,
        tiles = listOf(t(0xFF2A9584, 0xFF13584E), t(0xFF5FA58A, 0xFF2E6B54), t(0xFF7C9C8F, 0xFF41594F), t(0xFFB9663A, 0xFF7A3A18), t(0xFF4F6670, 0xFF25343A), t(0xFF2F8F5F, 0xFF165C3A)),
        shadow = c(0x290F3B36), highlight = c(0xFFFFFFFF),
        field = c(0xFFF6F9F7), toast = c(0xFF0F2A26), divider = c(0xFFE5ECE8), track = c(0xFFDDE7E2), ghost = c(0xFFC2D1CA))

    val SEVRES = Palette("sevres", "Bleu de Sèvres", true,
        bg0 = c(0xFFF4F6FB), bg1 = c(0xFFFFFFFF), sheet = c(0xFFFFFFFF), card = c(0xFFFFFFFF), edge = c(0xFFDCE0EC), edge2 = c(0xFFC9CFE0),
        text = c(0xFF0E1330), muted = c(0xFF444C6B), faint = c(0xFF5F6786),
        blue = c(0xFF1D2E9B), violet = c(0xFF3B52D0), copper = c(0xFF8A6516), cyan = c(0xFF1F5FA8), ok = c(0xFF137A4B), warn = c(0xFF8A6516), bad = c(0xFFC22F3A),
        heroA = c(0xFF2A3DB8), heroB = c(0xFF1D2E9B), heroInk = c(0xFFFFFFFF), heroSub = c(0xFFDCE3FF), heroBorder = c(0xFFC9A447),
        tiles = listOf(t(0xFF3B52D0, 0xFF1D2E9B), t(0xFF5A6FE0, 0xFF2A3A9E), t(0xFFD4B05A, 0xFF8A6516), t(0xFF2F4AA8, 0xFF16246E), t(0xFF6A7290, 0xFF343A55), t(0xFF2A9A68, 0xFF137A4B)),
        shadow = c(0x291D2E9B), highlight = c(0xFFFFFFFF),
        field = c(0xFFF7F8FC), toast = c(0xFF0E1330), divider = c(0xFFE8EBF3), track = c(0xFFE2E6F0), ghost = c(0xFFC9CFE0), serifDisplay = true)

    val NUIT = Palette("nuit", "Nuit", false,
        bg0 = c(0xFF0F1220), bg1 = c(0xFF171B2C), sheet = c(0xFF171B2C), card = c(0xFF171B2C), edge = c(0xFF262B42), edge2 = c(0xFF3A4060),
        text = c(0xFFF2F4FA), muted = c(0xFFB4BBD0), faint = c(0xFF8D95AE),
        blue = c(0xFF8FA8FF), violet = c(0xFFB69CFF), copper = c(0xFFE9A27A), cyan = c(0xFF7FD0F0), ok = c(0xFF7FDDA8), warn = c(0xFFF2C46E), bad = c(0xFFFF9499),
        heroA = c(0xFFF4F6FB), heroB = c(0xFFD9DEEC), heroInk = c(0xFF10131A), heroSub = c(0xFF3B4260), heroBorder = null,
        tiles = listOf(t(0xFF5E85F5, 0xFF2C4BC4), t(0xFF9670F5, 0xFF5A35C8), t(0xFF2AA9DA, 0xFF0F6C96), t(0xFFE08A5A, 0xFFA04A20), t(0xFF5A6380, 0xFF2A3045), t(0xFF38B47E, 0xFF137A4B)),
        shadow = c(0x8C000000), highlight = c(0x1AFFFFFF),
        field = c(0xFF12162A), toast = c(0xFF262B42), divider = c(0xFF22273B), track = c(0xFF262B42), ghost = c(0xFF3A4060))

    val ALL = listOf(PORCELAINE, IVOIRE, CELADON, SEVRES, NUIT)
    val DAY = ALL.filter { it.light }
    fun byId(id: String?) = ALL.firstOrNull { it.id == id } ?: PORCELAINE
}

/** Polices : fournies par la plateforme (Android : fichiers intégrés ; aperçu : polices système). */
object NovaFonts {
    var sans: FontFamily = FontFamily.SansSerif
    var mono: FontFamily = FontFamily.Monospace
    var serif: FontFamily = FontFamily.Serif
}

/** Couleurs du thème actif ; changer [palette] recompose toute l’interface. */
object Nova {
    var palette by mutableStateOf(Palettes.PORCELAINE)
    val p: Palette get() = palette
    val bg0: Color get() = p.bg0; val bg1: Color get() = p.bg1; val sheet: Color get() = p.sheet; val card: Color get() = p.card
    val edge: Color get() = p.edge; val edge2: Color get() = p.edge2
    val text: Color get() = p.text; val muted: Color get() = p.muted; val faint: Color get() = p.faint
    val blue: Color get() = p.blue; val violet: Color get() = p.violet; val copper: Color get() = p.copper; val cyan: Color get() = p.cyan
    val ok: Color get() = p.ok; val warn: Color get() = p.warn; val bad: Color get() = p.bad
    val field: Color get() = p.field; val toastBg: Color get() = p.toast; val divider: Color get() = p.divider
    val track: Color get() = p.track; val ghost: Color get() = p.ghost
    val heroInk: Color get() = p.heroInk; val heroSub: Color get() = p.heroSub
    /** Texte sur fond d’accent (boutons principaux = couleur de la carte de solde). */
    val onAccent: Color get() = p.heroInk
    val onTile: Color get() = Color.White
    val onToast: Color get() = Color(0xFFF5F7FB)
    // compatibilité avec les écrans existants
    val glass: Color get() = p.card
    val glass2: Color get() = p.field
    val hero: Brush get() = Brush.linearGradient(listOf(p.heroA, p.heroB), Offset.Zero, Offset(600f, 900f))
    val grad: Brush get() = hero
    fun tile(i: Int): Brush = p.tiles[i % p.tiles.size].let { (a, b) -> Brush.linearGradient(listOf(a, b), Offset.Zero, Offset(220f, 260f)) }
    val backdrop: Brush get() = Brush.verticalGradient(listOf(p.bg0, p.bg0))
}

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    val p = Nova.palette
    val scheme = if (p.light) lightColorScheme(
        primary = p.blue, onPrimary = Color.White, secondary = p.cyan, tertiary = p.copper, background = p.bg0, onBackground = p.text,
        surface = p.bg1, onSurface = p.text, surfaceVariant = p.field, onSurfaceVariant = p.muted, outline = p.edge2, error = p.bad,
        surfaceContainer = p.sheet, surfaceContainerHigh = p.sheet, surfaceContainerLow = p.bg1)
    else darkColorScheme(
        primary = p.blue, onPrimary = p.heroInk, secondary = p.cyan, tertiary = p.copper, background = p.bg0, onBackground = p.text,
        surface = p.bg1, onSurface = p.text, surfaceVariant = p.field, onSurfaceVariant = p.muted, outline = p.edge2, error = p.bad,
        surfaceContainer = p.sheet, surfaceContainerHigh = p.sheet, surfaceContainerLow = p.bg1)
    val display = if (p.serifDisplay) NovaFonts.serif else NovaFonts.sans
    val sans = NovaFonts.sans
    val t = Typography(
        headlineMedium = TextStyle(fontFamily = display, fontSize = if (p.serifDisplay) 34.sp else 27.sp, fontWeight = if (p.serifDisplay) FontWeight.Normal else FontWeight.ExtraBold, letterSpacing = (-0.4).sp, color = p.text),
        titleLarge = TextStyle(fontFamily = sans, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.text),
        titleMedium = TextStyle(fontFamily = sans, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.text),
        bodyLarge = TextStyle(fontFamily = sans, fontSize = 15.sp, color = p.text), bodyMedium = TextStyle(fontFamily = sans, fontSize = 14.sp, color = p.text),
        bodySmall = TextStyle(fontFamily = sans, fontSize = 13.sp, color = p.muted),
        labelLarge = TextStyle(fontFamily = sans, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = TextStyle(fontFamily = sans, fontSize = 12.sp), labelSmall = TextStyle(fontFamily = sans, fontSize = 11.sp, letterSpacing = 0.6.sp, color = p.muted)
    )
    // Couleur et police par défaut de tout texte = celles du thème (évite le texte noir sur fond sombre).
    MaterialTheme(colorScheme = scheme, typography = t) {
        CompositionLocalProvider(LocalContentColor provides p.text, LocalTextStyle provides TextStyle(fontFamily = sans, color = p.text), content = content)
    }
}

/**
 * Relief Obsidienne : ombre portée douce, reflet en haut, ombre interne en bas.
 * [fill] = fond (couleur unie ou dégradé). Utilisé pour les cartes, tuiles et boutons.
 */
fun Modifier.relief(shape: Shape, fill: Brush, elevation: Dp = 8.dp, border: Color? = null, inner: Boolean = true): Modifier {
    val p = Nova.palette
    var m = this.shadow(elevation, shape, clip = false, ambientColor = p.shadow, spotColor = p.shadow).clip(shape).background(fill)
    if (inner) m = m.drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (p.light) .38f else .16f), Color.Transparent), 0f, size.height * .18f))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (p.light) .12f else .25f)), size.height * .72f, size.height))
    }
    if (border != null) m = m.border(1.dp, border, shape)
    return m
}

/** Carte standard : surface légèrement en relief (ombre douce + liseré). */
fun Modifier.glass(radius: Dp = 18.dp, highlight: Boolean = false, pad: Dp = 14.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.relief(shape, Brush.verticalGradient(listOf(Nova.card, Nova.card)), elevation = 3.dp, border = if (highlight) Nova.blue else Nova.edge, inner = false).padding(pad)
}
