package fr.gscompta.pulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Palette complète d’un thème. Tous les écrans lisent leurs couleurs ici (aucune couleur codée en dur),
 * avec des contrastes texte/fond visés ≥ 7:1 pour le texte principal et ≥ 4,5:1 pour le texte secondaire.
 */
data class Palette(
    val id: String, val name: String, val light: Boolean,
    val bg0: Color, val bg1: Color, val sheet: Color,
    val glass: Color, val glass2: Color, val edge: Color, val edge2: Color,
    val text: Color, val muted: Color, val faint: Color,
    val blue: Color, val violet: Color, val copper: Color, val cyan: Color,
    val ok: Color, val warn: Color, val bad: Color,
    val field: Color, val bar: Color, val toast: Color, val divider: Color, val track: Color, val ghost: Color,
    val sphereCore: Color, val onSphere: Color, val onSphereMuted: Color, val onAccent: Color
)

object Palettes {
    /** Graphite Nova : graphite profond, reflets bleu-violet-cuivre (identité d’origine, contrastes renforcés). */
    val GRAPHITE = Palette("graphite", "Graphite Nova", false,
        bg0 = Color(0xFF07090E), bg1 = Color(0xFF0D1119), sheet = Color(0xFF131A27),
        glass = Color(0x12FFFFFF), glass2 = Color(0x1CFFFFFF), edge = Color(0x24FFFFFF), edge2 = Color(0x38FFFFFF),
        text = Color(0xFFF5F7FB), muted = Color(0xFFB9C3D4), faint = Color(0xFF8F9AB0),
        blue = Color(0xFF6E9BFF), violet = Color(0xFFA884FF), copper = Color(0xFFE5A274), cyan = Color(0xFF6FDCFF),
        ok = Color(0xFF6BE3AA), warn = Color(0xFFF5C76E), bad = Color(0xFFFF8E95),
        field = Color(0xFF0B0F17), bar = Color(0xF2121722), toast = Color(0xFA171E2C), divider = Color(0x1AFFFFFF), track = Color(0x1AFFFFFF), ghost = Color(0x33FFFFFF),
        sphereCore = Color(0xF0151330), onSphere = Color(0xFFFFFFFF), onSphereMuted = Color(0xFFDCE3F5), onAccent = Color(0xFFFFFFFF))

    /** Onyx Or : verre noir et champagne, sobriété joaillière. */
    val ONYX = Palette("onyx", "Onyx Or", false,
        bg0 = Color(0xFF050505), bg1 = Color(0xFF0C0C0D), sheet = Color(0xFF141414),
        glass = Color(0x10FFFFFF), glass2 = Color(0x1AFFFFFF), edge = Color(0x22F3E3C3), edge2 = Color(0x3DF3E3C3),
        text = Color(0xFFF7F2E8), muted = Color(0xFFCFC5B2), faint = Color(0xFF9F9583),
        blue = Color(0xFFE2BE7C), violet = Color(0xFFC79A52), copper = Color(0xFFF3E3C3), cyan = Color(0xFFEBCF94),
        ok = Color(0xFF8FD9A8), warn = Color(0xFFF0C674), bad = Color(0xFFF2958B),
        field = Color(0xFF0A0A0A), bar = Color(0xF20F0F10), toast = Color(0xFA19181A), divider = Color(0x1AF3E3C3), track = Color(0x1AF3E3C3), ghost = Color(0x33F3E3C3),
        sphereCore = Color(0xF0161208), onSphere = Color(0xFFFFFBF2), onSphereMuted = Color(0xFFEDE2CA), onAccent = Color(0xFF16120A))

    /** Porcelaine : thème clair à fort contraste, lisible en plein soleil. */
    val PORCELAINE = Palette("porcelaine", "Porcelaine", true,
        bg0 = Color(0xFFF2F3F7), bg1 = Color(0xFFFFFFFF), sheet = Color(0xFFFFFFFF),
        glass = Color(0xFFFFFFFF), glass2 = Color(0xFFF7F8FC), edge = Color(0xFFDDE1EA), edge2 = Color(0xFFC6CCDA),
        text = Color(0xFF10131A), muted = Color(0xFF465063), faint = Color(0xFF66708A),
        blue = Color(0xFF2F5BD8), violet = Color(0xFF6A3FD6), copper = Color(0xFFB4592A), cyan = Color(0xFF0B76A8),
        ok = Color(0xFF137A4B), warn = Color(0xFF9A6200), bad = Color(0xFFC22F3A),
        field = Color(0xFFF7F8FB), bar = Color(0xF7FFFFFF), toast = Color(0xFF1A1E28), divider = Color(0xFFE6E9F0), track = Color(0xFFE3E7EF), ghost = Color(0xFFCBD1DD),
        sphereCore = Color(0xF21C1F4A), onSphere = Color(0xFFFFFFFF), onSphereMuted = Color(0xFFE3E7FF), onAccent = Color(0xFFFFFFFF))

    val ALL = listOf(GRAPHITE, ONYX, PORCELAINE)
    fun byId(id: String?) = ALL.firstOrNull { it.id == id } ?: GRAPHITE
}

/** Couleurs du thème actif ; changer [palette] recompose toute l’interface. */
object Nova {
    var palette by mutableStateOf(Palettes.GRAPHITE)
    val p: Palette get() = palette
    val bg0 get() = p.bg0; val bg1 get() = p.bg1; val sheet get() = p.sheet
    val glass get() = p.glass; val glass2 get() = p.glass2; val edge get() = p.edge; val edge2 get() = p.edge2
    val text get() = p.text; val muted get() = p.muted; val faint get() = p.faint
    val blue get() = p.blue; val violet get() = p.violet; val copper get() = p.copper; val cyan get() = p.cyan
    val ok get() = p.ok; val warn get() = p.warn; val bad get() = p.bad
    val field get() = p.field; val bar get() = p.bar; val toastBg get() = p.toast; val divider get() = p.divider
    val track get() = p.track; val ghost get() = p.ghost; val sphereCore get() = p.sphereCore
    val onSphere get() = p.onSphere; val onSphereMuted get() = p.onSphereMuted; val onAccent get() = p.onAccent
    /** Texte des toasts : toujours clair, le fond du toast étant sombre dans les trois thèmes. */
    val onToast get() = Color(0xFFF5F7FB)
    val grad get() = Brush.linearGradient(listOf(p.blue, p.violet, p.copper))
    val backdrop get() = Brush.radialGradient(listOf(p.violet.copy(alpha = if (p.light) .10f else .16f), Color.Transparent), radius = 1400f)
}

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    val p = Nova.palette
    val scheme = if (p.light) lightColorScheme(
        primary = p.violet, onPrimary = p.onAccent, secondary = p.cyan, tertiary = p.copper, background = p.bg0, onBackground = p.text,
        surface = p.bg1, onSurface = p.text, surfaceVariant = p.glass2, onSurfaceVariant = p.muted, outline = p.edge2, error = p.bad,
        surfaceContainer = p.sheet, surfaceContainerHigh = p.sheet, surfaceContainerLow = p.bg1)
    else darkColorScheme(
        primary = p.violet, onPrimary = p.onAccent, secondary = p.cyan, tertiary = p.copper, background = p.bg0, onBackground = p.text,
        surface = p.bg1, onSurface = p.text, surfaceVariant = p.glass2, onSurfaceVariant = p.muted, outline = p.edge2, error = p.bad,
        surfaceContainer = p.sheet, surfaceContainerHigh = p.sheet, surfaceContainerLow = p.bg1)
    val t = Typography(
        headlineMedium = TextStyle(fontSize = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp, color = p.text),
        titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = p.text),
        titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.text),
        bodyLarge = TextStyle(fontSize = 15.sp, color = p.text), bodyMedium = TextStyle(fontSize = 14.sp, color = p.text),
        bodySmall = TextStyle(fontSize = 13.sp, color = p.muted), labelSmall = TextStyle(fontSize = 11.sp, letterSpacing = 0.6.sp, color = p.muted)
    )
    // Couleur de texte par défaut = texte du thème (sinon Compose retombe sur du noir, illisible sur fond sombre).
    MaterialTheme(colorScheme = scheme, typography = t) { CompositionLocalProvider(LocalContentColor provides p.text, content = content) }
}

fun Modifier.glass(radius: Dp = 18.dp, highlight: Boolean = false, pad: Dp = 14.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val bg = if (Nova.palette.light) Brush.linearGradient(listOf(Nova.glass, Nova.glass2)) else Brush.linearGradient(listOf(Nova.glass2, Nova.glass))
    return this.clip(shape).background(bg)
        .border(1.dp, if (highlight) Nova.grad else Brush.linearGradient(listOf(Nova.edge, Nova.edge)), shape)
        .padding(pad)
}
