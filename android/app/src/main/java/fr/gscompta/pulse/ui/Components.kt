package fr.gscompta.pulse.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.gscompta.pulse.core.PayState

// ---------- icônes (tracés au trait, identiques au prototype web) ----------
private val PATHS = mapOf(
    "home" to "M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z", "journal" to "M5 4h14v16H5zM8 8h8M8 12h8M8 16h5", "plus" to "M12 5v14M5 12h14",
    "box" to "M3 7l9-4 9 4-9 4-9-4zM3 7v10l9 4 9-4V7M12 11v10", "chart" to "M4 20V10M10 20V4M16 20v-7M22 20H2", "menu" to "M4 7h16M4 12h16M4 17h16",
    "gear" to "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM19.4 12a7.4 7.4 0 0 0-.1-1.3l2-1.6-2-3.4-2.4 1a7.6 7.6 0 0 0-2.2-1.3L14.3 2h-4l-.4 2.5a7.6 7.6 0 0 0-2.2 1.3l-2.4-1-2 3.4 2 1.6a7.4 7.4 0 0 0 0 2.6l-2 1.6 2 3.4 2.4-1a7.6 7.6 0 0 0 2.2 1.3l.4 2.6h4l.4-2.6a7.6 7.6 0 0 0 2.2-1.3l2.4 1 2-3.4-2-1.6c.1-.4.1-.9.1-1.3z",
    "lock" to "M6 11h12v10H6zM8 11V7a4 4 0 0 1 8 0v4", "users" to "M16 20v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 10a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM22 20v-2a4 4 0 0 0-3-3.9M16 2.1a4 4 0 0 1 0 7.8",
    "truck" to "M1 4h14v12H1zM15 9h4l3 3v4h-7M5.5 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM18.5 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4z", "wallet" to "M3 6h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H3zM3 6l13-3v3M16 13h2",
    "receipt" to "M5 2h14v20l-3-2-2 2-2-2-2 2-2-2-3 2zM9 7h6M9 11h6M9 15h4", "trash" to "M3 6h18M8 6V4h8v2M6 6l1 15h10l1-15", "shield" to "M12 2l8 4v6c0 5-3.5 9-8 10-4.5-1-8-5-8-10V6z",
    "check" to "M4 12l5 5L20 6", "clock" to "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM12 6v6l4 2", "bag" to "M5 8h14l-1 13H6zM9 8V6a3 3 0 0 1 6 0v2", "chev" to "M9 6l6 6-6 6",
    "down" to "M6 9l6 6 6-6", "left" to "M15 6l-6 6 6 6", "x" to "M6 6l12 12M18 6L6 18", "cash" to "M2 6h20v12H2zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z",
    "info" to "M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20zM12 16v-5M12 8v.01", "download" to "M12 3v12M7 10l5 5 5-5M4 21h16", "arrows" to "M7 4v16M3 8l4-4 4 4M17 20V4M13 16l4 4 4-4"
)
private val iconCache = HashMap<String, ImageVector>()
fun ic(name: String): ImageVector = iconCache.getOrPut(name) {
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(pathData = addPathNodes(PATHS.getValue(name)), fill = null, stroke = SolidColor(Color.White), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }.build()
}
@Composable fun Ico(name: String, tint: Color = Nova.text, size: Dp = 20.dp, modifier: Modifier = Modifier) = Icon(ic(name), null, modifier.size(size), tint = tint)

// ---------- briques ----------
@Composable fun H1(t: String, sub: String? = null) {
    Text(t, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 4.dp))
    if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
}
@Composable fun H2(t: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) Text(action, color = Nova.cyan, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onAction))
    }
}
@Composable fun Card(modifier: Modifier = Modifier, highlight: Boolean = false, pad: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().glass(highlight = highlight, pad = pad), content = content)

@Composable fun Kpi(label: String, value: String, foot: String? = null, modifier: Modifier = Modifier, valueColor: Color = Nova.text, dot: Color? = null, big: Boolean = false, footColor: Color = Nova.muted, onClick: (() -> Unit)? = null) {
    Column(modifier.glass(16.dp, pad = 12.dp).let { if (onClick != null) it.clickable(onClick = onClick) else it }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot)).also { Spacer(Modifier.width(6.dp)) }
            Text(label, fontSize = 11.5.sp, color = Nova.muted, maxLines = 2, modifier = Modifier.padding(start = if (dot != null) 6.dp else 0.dp))
        }
        Text(value, fontSize = if (big) 22.sp else 18.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        if (foot != null) Text(foot, fontSize = 11.5.sp, color = footColor, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
    }
}
/** Grille de cartes à 2 (ou 3) colonnes, hauteurs alignées par rangée. */
@Composable fun Grid(cols: Int = 2, items: List<@Composable (Modifier) -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                row.forEach { it(Modifier.weight(1f).fillMaxSize()) }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
@Composable fun ChipRow(options: List<String>, selected: Int, wrap: Boolean = false, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o -> Chip(o, i == selected) { onSelect(i) } }
    }
}
@Composable fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(text, fontSize = 13.sp, modifier = Modifier.clip(shape)
        .background(if (on) Brush.linearGradient(listOf(Nova.blue.copy(alpha = .35f), Nova.violet.copy(alpha = .35f))) else SolidColor(Nova.glass))
        .border(1.dp, if (on) Nova.violet.copy(alpha = .6f) else Nova.edge, shape).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp))
}
@Composable fun Seg(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Nova.field).border(1.dp, Nova.edge, RoundedCornerShape(14.dp)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Text(o, fontSize = 13.sp, textAlign = TextAlign.Center, color = if (on) Nova.text else Nova.muted, maxLines = 1,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (on) Brush.linearGradient(listOf(Nova.blue.copy(alpha = .4f), Nova.violet.copy(alpha = .4f))) else SolidColor(Color.Transparent))
                    .clickable { onSelect(i) }.padding(vertical = 9.dp))
        }
    }
}
@Composable fun Badge(text: String, color: Color) =
    Text(text, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = color, modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = .14f)).padding(horizontal = 7.dp, vertical = 2.dp))
fun payColor(p: PayState) = when (p) { PayState.PAID -> Nova.ok; PayState.PARTIAL -> Nova.warn; PayState.UNPAID -> Nova.bad }
@Composable fun PayBadge(p: PayState) = Badge(p.label, payColor(p))

@Composable fun KV(k: String, v: String, total: Boolean = false, vColor: Color = Nova.text) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(k, color = if (total) Nova.text else Nova.muted, fontSize = if (total) 16.sp else 14.sp, fontWeight = if (total) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f).padding(end = 10.dp))
        Text(v, fontWeight = FontWeight.Bold, fontSize = if (total) 16.sp else 14.sp, color = vColor, textAlign = TextAlign.End)
    }
    if (!total) HorizontalDivider(color = Nova.divider)
}
@Composable fun Banner(text: String, icon: String = "info", tone: Color = Nova.blue, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(tone.copy(alpha = .1f)).border(1.dp, tone.copy(alpha = .3f), RoundedCornerShape(14.dp))
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(12.dp), verticalAlignment = Alignment.Top) {
        Ico(icon, tone, 18.dp); Spacer(Modifier.width(8.dp)); Text(text, fontSize = 13.sp, color = Nova.text)
    }
}
@Composable fun Btn(text: String, modifier: Modifier = Modifier, primary: Boolean = false, danger: Boolean = false, icon: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) { Ico(icon, if (primary) Nova.onAccent else if (danger) Nova.bad else Nova.text, 18.dp); Spacer(Modifier.width(8.dp)) }
        Text(text, fontWeight = FontWeight.SemiBold, color = if (primary) Nova.onAccent else if (danger) Nova.bad else Nova.text, maxLines = 1)
    }
    if (primary) Button(onClick, modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).background(Nova.grad), enabled = enabled, shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent), content = content)
    else OutlinedButton(onClick, modifier.height(48.dp), enabled = enabled, shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (danger) Nova.bad.copy(alpha = .4f) else Nova.edge2),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Nova.glass2), content = content)
}
@Composable fun Field(label: String, value: String, modifier: Modifier = Modifier, numeric: Boolean = false, secret: Boolean = false, placeholder: String? = null, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, modifier.fillMaxWidth().padding(vertical = 5.dp), label = { Text(label) }, singleLine = true,
        placeholder = placeholder?.let { { Text(it, color = Nova.faint) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else if (numeric) KeyboardType.Decimal else KeyboardType.Text),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None, shape = RoundedCornerShape(13.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Nova.violet, unfocusedBorderColor = Nova.edge2, focusedContainerColor = Nova.field, unfocusedContainerColor = Nova.field))
}
/** Liste déroulante simple (identique Android et bureau). */
@Composable fun <T> Picker(label: String, options: List<Pair<T, String>>, selected: T?, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Nova.field).border(1.dp, Nova.edge2, RoundedCornerShape(13.dp)).clickable { open = true }.padding(horizontal = 14.dp, vertical = 9.dp)) {
            Text(label, fontSize = 11.sp, color = Nova.muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(options.firstOrNull { it.first == selected }?.second ?: "— Choisir —", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Ico("down", Nova.muted, 18.dp)
            }
        }
        DropdownMenu(open, { open = false }) { options.forEach { (k, v) -> DropdownMenuItem({ Text(v) }, onClick = { onSelect(k); open = false }) } }
    }
}
@Composable fun Check(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(Nova.blue.copy(alpha = .08f)).border(1.dp, Nova.blue.copy(alpha = .3f), RoundedCornerShape(14.dp))
        .clickable { onChange(!checked) }.padding(12.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (checked) Nova.grad else SolidColor(Color.Transparent)).border(1.5.dp, if (checked) Color.Transparent else Nova.edge2, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
            if (checked) Ico("check", Nova.onAccent, 14.dp)
        }
        Spacer(Modifier.width(10.dp)); Text(text, fontSize = 13.5.sp)
    }
}
/** Ligne de liste : icône à gauche, titre + sous-titres, valeurs à droite. */
@Composable fun ListRow(icon: String, iconTint: Color, title: String, subs: List<String>, rightTop: String? = null, right: String? = null, rightColor: Color = Nova.text,
                        badge: (@Composable () -> Unit)? = null, struck: Boolean = false, trailing: (@Composable () -> Unit)? = null,
                        // onClick en DERNIER : un lambda final ouvre la fiche au toucher (et non à l’affichage).
                        onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Nova.glass2).border(1.dp, Nova.edge, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Ico(icon, iconTint, 18.dp) }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textDecoration = if (struck) TextDecoration.LineThrough else null, color = if (struck) Nova.muted else Nova.text)
            subs.forEachIndexed { i, s -> Text(s, fontSize = 12.sp, color = if (i == 0) Nova.muted else Nova.faint, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (rightTop != null) Text(rightTop, fontSize = 12.sp, color = Nova.muted)
            if (right != null) Text(right, fontWeight = FontWeight.Bold, color = rightColor, textDecoration = if (struck) TextDecoration.LineThrough else null)
            badge?.invoke(); trailing?.invoke()
        }
    }
}

// ---------- sphère de verre (reflets animés bleu-violet-cuivre) ----------
@Composable fun Sphere(size: Dp, modifier: Modifier = Modifier, hue: Float = 0f, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val spin by rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart), label = "a")
    val tintA = lerpHue(Nova.blue, hue); val tintB = lerpHue(Nova.violet, hue)
    Box(modifier.size(size).clip(CircleShape).let { if (onClick != null) it.clickable(onClick = onClick) else it }.drawBehind {
        val r = this.size.minDimension / 2; val c = center
        drawCircle(Brush.radialGradient(listOf(tintA.copy(alpha = .30f), tintB.copy(alpha = .45f), Nova.sphereCore), c, r), r)
        drawCircle(Brush.radialGradient(listOf(Nova.copper.copy(alpha = .55f), Color.Transparent), Offset(c.x + r * .4f, c.y + r * .7f), r * .9f), r)
        rotate(spin) { drawCircle(Brush.sweepGradient(listOf(Color.Transparent, Nova.cyan.copy(alpha = .18f), Color.Transparent, Nova.copper.copy(alpha = .2f), Color.Transparent, Nova.violet.copy(alpha = .22f), Color.Transparent), c), r) }
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .55f), Color.White.copy(alpha = .08f), Color.Transparent), Offset(c.x - r * .36f, c.y - r * .48f), r * .75f), r)
        drawCircle(Color.White.copy(alpha = .22f), r - 1f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
    }, contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp), content = content) }
}
private fun lerpHue(c: Color, shift: Float): Color = if (shift == 0f) c else androidx.compose.ui.graphics.lerp(c, if (shift > 0) Nova.copper else Nova.cyan, kotlin.math.abs(shift))

@Composable fun Empty(text: String) = Text(text, color = Nova.muted, textAlign = TextAlign.Center, fontSize = 13.5.sp, modifier = Modifier.fillMaxWidth().padding(24.dp))
@Composable fun Dot(c: Color) = Box(Modifier.size(8.dp).clip(CircleShape).background(c))
@Composable fun Gap(h: Dp = 10.dp) = Spacer(Modifier.height(h))
