package fr.gscompta.pulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Nova Pulse : graphite profond, verre, reflets bleu-violet-cuivre.
object Nova {
    val bg0 = Color(0xFF05070B); val bg1 = Color(0xFF0B0F16); val sheet = Color(0xFF121826)
    val glass = Color(0x0BFFFFFF); val glass2 = Color(0x14FFFFFF); val edge = Color(0x17FFFFFF); val edge2 = Color(0x29FFFFFF)
    val text = Color(0xFFEEF1F7); val muted = Color(0xFF98A3B6); val faint = Color(0xFF66718A)
    val blue = Color(0xFF5D8DFF); val violet = Color(0xFF9A6CFF); val copper = Color(0xFFD99163); val cyan = Color(0xFF5FD4FF)
    val ok = Color(0xFF5FDAA0); val warn = Color(0xFFF2C063); val bad = Color(0xFFFF7F86)
    val grad = Brush.linearGradient(listOf(blue, violet, copper))
    val backdrop = Brush.radialGradient(listOf(Color(0x299A6CFF), Color.Transparent), radius = 1400f)
}

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Nova.violet, onPrimary = Color.White, secondary = Nova.cyan, tertiary = Nova.copper,
        background = Nova.bg0, onBackground = Nova.text, surface = Nova.bg1, onSurface = Nova.text,
        surfaceVariant = Color(0xFF151B27), onSurfaceVariant = Nova.muted, outline = Nova.edge2, error = Nova.bad,
        surfaceContainer = Nova.sheet, surfaceContainerHigh = Color(0xFF171E2C), surfaceContainerLow = Nova.bg1
    )
    val t = Typography(
        headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 15.sp), bodyMedium = TextStyle(fontSize = 14.sp),
        bodySmall = TextStyle(fontSize = 12.sp, color = Nova.muted), labelSmall = TextStyle(fontSize = 11.sp, letterSpacing = 0.6.sp)
    )
    MaterialTheme(colorScheme = scheme, typography = t, content = content)
}

fun Modifier.glass(radius: Dp = 18.dp, highlight: Boolean = false, pad: Dp = 14.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape)
        .background(Brush.linearGradient(listOf(Nova.glass2, Nova.glass)))
        .border(1.dp, if (highlight) Nova.grad else Brush.linearGradient(listOf(Nova.edge, Nova.edge)), shape)
        .padding(pad)
}
