package bg.anastasov.tsenomer.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.anastasov.tsenomer.data.PricePoint

/** Clickable with a springy press-down. */
@Composable
fun Modifier.tap(enabled: Boolean = true, scaleTo: Float = 0.95f, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) scaleTo else 1f, spring(dampingRatio = 0.45f, stiffness = 700f), label = "press")
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** The flat offset shadow of the "Етикет" look. */
fun Modifier.hardShadow(shape: Shape, offset: Dp, color: Color): Modifier =
    if (offset == 0.dp) this else drawBehind {
        val o = shape.createOutline(size, layoutDirection, this)
        translate(offset.toPx(), offset.toPx()) {
            when (o) {
                is androidx.compose.ui.graphics.Outline.Rounded -> drawPath(Path().apply { addRoundRect(o.roundRect) }, color)
                is androidx.compose.ui.graphics.Outline.Rectangle -> drawRect(color, o.rect.topLeft, o.rect.size)
                is androidx.compose.ui.graphics.Outline.Generic -> drawPath(o.path, color)
            }
        }
    }

/** Card surface in the current look. */
fun Modifier.card(skin: Skin, shape: Shape, color: Color = skin.surface): Modifier =
    this.hardShadow(shape, skin.shadow, skin.ink)
        .clip(shape)
        .background(color)
        .then(if (skin.border > 0.dp) Modifier.border(skin.border, if (skin.edge != Color.Unspecified) skin.edge else skin.ink, shape) else Modifier)

@Composable
fun Spinner(color: Color, size: Dp = 20.dp) {
    val t = rememberInfiniteTransition(label = "spin")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "a")
    Canvas(Modifier.size(size).rotate(a)) {
        drawArc(color, 0f, 270f, false, style = Stroke(size.toPx() * 0.12f, cap = StrokeCap.Round))
    }
}

@Composable
fun Spinning(on: Boolean, content: @Composable () -> Unit) {
    val t = rememberInfiniteTransition(label = "rot")
    val a by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart), label = "r")
    Box(Modifier.rotate(if (on) a else 0f)) { content() }
}

/** Round icon button in the current look. */
@Composable
fun RoundButton(ico: Ico, label: String, onClick: () -> Unit, spinning: Boolean = false, filled: Boolean = false) {
    val s = LocalSkin.current
    val shape = CircleShape
    val size = if (s.isTag) 48.dp else 44.dp
    val bg = when {
        s.isTag && filled -> s.accent
        s.isTag -> s.surface
        s.isNight -> Color.Transparent
        else -> s.soft
    }
    val fg = when {
        s.isTag -> if (filled) s.onAccent else s.text
        s.isNight -> s.text
        s.dark -> s.downText
        else -> s.ink
    }
    Box(
        Modifier
            .size(size)
            .tap(onClick = onClick)
            .semantics { contentDescription = label }
            .clip(shape)
            .background(bg)
            .then(if (s.isTag) Modifier.border(2.dp, s.ink, shape) else if (s.isNight) Modifier.border(1.dp, s.ink.copy(alpha = 0.35f), shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Spinning(spinning) { Icon(ico, fg, 20.dp, stroke = if (s.isTag) 2.4f else 2f) }
    }
}

/** Main action button: coral pill in "Спокоен", yellow block with a hard shadow in "Етикет". */
@Composable
fun ActionButton(
    text: String, ico: Ico?, onClick: () -> Unit, modifier: Modifier = Modifier,
    loading: Boolean = false, enabled: Boolean = true, fill: Boolean = false
) {
    val s = LocalSkin.current
    if (s.isTag) {
        val shape = RoundedCornerShape(18.dp)
        Row(
            modifier
                .fillMaxWidth()
                .height(58.dp)
                .tap(enabled = enabled && !loading, onClick = onClick)
                .hardShadow(shape, 4.dp, s.ink)
                .clip(shape)
                .background(if (enabled) s.accent else s.soft)
                .border(2.dp, s.ink, shape)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            if (loading) Spinner(s.onAccent) else if (ico != null) Icon(ico, s.onAccent, 20.dp, stroke = 2.8f)
            Text(text, style = TextStyle(fontFamily = s.display, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = if (s.dark && !enabled) s.muted else Color(0xFF1B1B1B)))
        }
    } else {
        val shape = RoundedCornerShape(999.dp)
        Row(
            modifier
                .then(if (fill) Modifier.fillMaxWidth() else Modifier)
                .height(56.dp)
                .tap(enabled = enabled && !loading, onClick = onClick)
                .shadow(if (enabled) 14.dp else 0.dp, shape, ambientColor = s.accent, spotColor = s.accent)
                .clip(shape)
                .background(if (enabled) s.accent else s.soft)
                .padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            if (loading) Spinner(s.onAccent) else if (ico != null) Icon(ico, s.onAccent, 20.dp, stroke = 2.6f)
            Text(text, style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (enabled) s.onAccent else s.muted))
        }
    }
}

/** Secondary, outlined button. */
@Composable
fun GhostButton(text: String, ico: Ico?, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color? = null) {
    val s = LocalSkin.current
    val c = color ?: s.text
    val shape = if (s.isTag) RoundedCornerShape(14.dp) else RoundedCornerShape(999.dp)
    Row(
        modifier
            .height(50.dp)
            .tap(onClick = onClick)
            .clip(shape)
            .border(if (s.isTag) 2.dp else 1.5.dp, if (s.isTag) s.ink else s.soft, shape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (ico != null) Icon(ico, c, 18.dp)
        Text(text, style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = c))
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    val s = LocalSkin.current
    Box(modifier.clip(RoundedCornerShape(if (s.isTag) 10.dp else 999.dp)).background(bg).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(text, style = TextStyle(fontFamily = s.body, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = fg))
    }
}

/**
 * Price history as a gently stepped line: the price holds until it changes.
 * [from]..[to] is the time window shown.
 */
@Composable
fun PriceChart(
    history: List<PricePoint>, from: Long, to: Long, line: Color, fill: Color, modifier: Modifier = Modifier,
    dot: Color? = null, strokeWidth: Dp = 2.5.dp
) {
    Canvas(modifier) {
        if (history.isEmpty() || to <= from) return@Canvas
        val before = history.lastOrNull { it.t <= from }
        val inside = history.filter { it.t > from && it.t <= to }
        val startPrice = before?.p ?: history.first().p
        val pts = ArrayList<Pair<Long, Double>>()
        val first = if (before == null) history.first().t.coerceAtLeast(from) else from
        pts.add(first to startPrice)
        val span = (to - from).toDouble()
        val slant = (span * 0.025).toLong()
        var last = startPrice
        for (p in inside) {
            if (p.t <= first) { last = p.p; pts[0] = first to p.p; continue }
            pts.add((p.t - slant).coerceAtLeast(pts.last().first) to last)
            pts.add(p.t to p.p)
            last = p.p
        }
        pts.add(to to last)
        val lo = pts.minOf { it.second }
        val hi = pts.maxOf { it.second }
        val pad = size.height * 0.16f
        fun x(t: Long) = ((t - from) / span * size.width).toFloat()
        fun y(v: Double) = if (hi - lo < 1e-9) size.height * 0.45f
        else (pad + (1 - (v - lo) / (hi - lo)) * (size.height - pad * 2)).toFloat()
        val path = Path()
        pts.forEachIndexed { i, (t, v) -> if (i == 0) path.moveTo(x(t), y(v)) else path.lineTo(x(t), y(v)) }
        val area = Path().apply {
            addPath(path)
            lineTo(size.width, size.height); lineTo(x(pts.first().first), size.height); close()
        }
        drawPath(area, Brush.verticalGradient(listOf(fill, fill.copy(alpha = 0f))))
        drawPath(path, line, style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (dot != null) {
            val e = pts.last()
            drawCircle(dot, 5.dp.toPx(), Offset(x(e.first) - 6.dp.toPx(), y(e.second)))
        }
    }
}

@Composable
fun Label(text: String, color: Color, size: Int = 12, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier) {
    val s = LocalSkin.current
    Text(text, modifier = modifier, style = TextStyle(fontFamily = s.body, fontSize = size.sp, fontWeight = weight, color = color))
}
