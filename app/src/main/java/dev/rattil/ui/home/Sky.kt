package dev.rattil.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import dev.rattil.model.sunAt
import dev.rattil.model.arcAngle
import dev.rattil.model.SkyPhase
import dev.rattil.model.skyAt
import dev.rattil.model.SkyBlend
import dev.rattil.model.skyBlendAt
import androidx.compose.ui.graphics.lerp
import dev.rattil.ui.DayClock
import dev.rattil.ui.theme.Palette
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The home screen's sky: a soft gradient that follows the light outside through the day (dawn
 * after Fajr, day, warmer towards Maghrib, night after it, deeper before Fajr) without steps,
 * and melts into the page. On E-Ink, where there
 * is no colour, a drawn horizon with the sun (or the crescent) along its arc instead.
 * The sun rises in the east, on the right, and sets on the left, in Arabic and English alike
 * ([arcAngle]; owner, 14 Dec 2026): nothing here follows the layout's direction.
 */
@Composable
fun Sky(clock: DayClock, palette: Palette, modifier: Modifier = Modifier, name: () -> Rect = { Rect.Zero }) {
    val phase = clock.times.skyAt(clock.minute)
    // The sky's own place in the window, so the name's (also in the window) can be told in the
    // sky's terms. Both are read only while drawing: placing them never recomposes Home.
    var origin by remember { mutableStateOf(Offset.Zero) }
    val placed = Modifier.onGloballyPositioned { origin = it.positionInRoot() }
    // The name's box in the sky's own terms, or null before it is laid out.
    val nameHere = { val n = name(); if (n == Rect.Zero) null else n.translate(-origin.x, -origin.y) }
    if (palette.eink) {
        val position = remember(clock.times, clock.minute) { clock.times.sunAt(clock.minute) }
        val top = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
        Box(modifier.then(placed).drawBehind { drawInkSky(position, phase, palette, top, nameHere()) })
        return
    }
    // The coloured sky moves through the day without steps: its colours melt from one look into
    // the next between the prayer times, and its light travels along an arc, the way the E-Ink
    // sun does (design pass, 11 Dec 2026: four looks read as four slides).
    val blend = remember(clock.times, clock.minute) { clock.times.skyBlendAt(clock.minute) }
    val position = remember(clock.times, clock.minute) { clock.times.sunAt(clock.minute) }
    val (top, middle, low) = blendedSky(blend, palette.dark)
    val inset = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    // The sky keeps its colour behind the name and the verse, then melts into the page
    // behind the card.
    // A short melt (design pass, 6 Dec 2026): a long one left a grey haze beside the card.
    val gradient = skyGradient(top, middle, low, palette.background)
    Box(
        modifier
            .then(placed)
            .background(gradient)
            .drawBehind {
                val night = blend.night
                if (night < 1f) {
                    // The day's light, rising in the east on the right and setting on the left,
                    // in both languages; its colour is the hour's (dawn, day or dusk).
                    val sun = blendedGlow(blend, palette.dark)
                    drawGlow(Glow(sunX(position), sunY(position), sun.radius, sun.color.copy(alpha = sun.color.alpha * (1f - night))))
                }
                if (night > 0f) {
                    // The moon in the open sky left of the name, level with its middle, so it is
                    // wherever the name is and never under the Settings button above it. It comes
                    // in as the dusk goes and leaves as the dawn comes.
                    val moon = moonAt(inset, nameHere())
                    val glow = glowOf(SkyPhase.Night, palette.dark)
                    drawGlow(Glow(glow.x, glow.y, glow.radius, glow.color.copy(alpha = glow.color.alpha * night)), moon)
                    drawCrescent(moon, size.width * 0.028f, MOON.copy(alpha = 0.95f * night))
                }
            },
    )
}

// The sky's colours down its height, melting into the page behind the card.
private fun skyGradient(top: Color, middle: Color, low: Color, page: Color, startY: Float = 0f, endY: Float = Float.POSITIVE_INFINITY) =
    Brush.verticalGradient(
        0f to top,
        0.55f to middle,
        0.84f to low,
        0.96f to page,
        1f to page,
        startY = startY,
        endY = endY,
    )

// Where the day's light is, in fractions of the sky's box: rising on the right, setting on the left.
private fun sunX(position: Float) = 0.82f - 0.64f * position
private fun sunY(position: Float) = 0.62f - 0.46f * sin(Math.PI * position).toFloat()

/**
 * The coloured sky as it stands behind the status bar with Home scrolled [shift] px up: its
 * colours and the day's light, exactly where [Sky] draws them in a sky [skyHeight] px tall, but
 * not the moon. Home lays it under the clock and the icons while the sky is behind them, so
 * nothing written or drawn on the sky (the name, the verse, the moon) passes under them (owner,
 * 21 Dec 2026). [position] is the day's [sunAt].
 */
internal fun DrawScope.drawSkyBehindBar(blend: SkyBlend, position: Float, palette: Palette, skyHeight: Float, shift: Float) {
    val (top, middle, low) = blendedSky(blend, palette.dark)
    drawRect(skyGradient(top, middle, low, palette.background, startY = -shift, endY = skyHeight - shift))
    val night = blend.night
    if (night < 1f) {
        val sun = blendedGlow(blend, palette.dark)
        val color = sun.color.copy(alpha = sun.color.alpha * (1f - night))
        val center = Offset(size.width * sunX(position), skyHeight * sunY(position) - shift)
        val radius = size.width * sun.radius
        drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius), radius, center)
    }
}

/** The sky's three colours at [blend]: each look's melted into the next, the night deepened. */
internal fun blendedSky(blend: SkyBlend, dark: Boolean): List<Color> {
    fun look(phase: SkyPhase): List<Color> {
        val colors = skyColors(phase, dark)
        if (phase != SkyPhase.Night || blend.deep <= 0f) return colors
        val deep = deepNight(dark)
        return colors.zip(deep) { a, b -> lerp(a, b, blend.deep) }
    }
    val from = look(blend.from)
    if (blend.from == blend.to || blend.t <= 0f) return from
    return from.zip(look(blend.to)) { a, b -> lerp(a, b, blend.t) }
}

/** The day's light at [blend], between dawn, day and dusk (the night's is the moon's). */
internal fun blendedGlow(blend: SkyBlend, dark: Boolean): Glow {
    val lights = listOf(SkyPhase.Dawn, SkyPhase.Day, SkyPhase.Dusk)
    val weights = lights.map { blend.weight(it) }
    val total = weights.sum()
    // At night alone there is no sun; its glow is faded out by the caller, so any light will do.
    if (total <= 0f) return glowOf(if (blend.to == SkyPhase.Night) SkyPhase.Dusk else SkyPhase.Dawn, dark)
    var radius = 0f
    var r = 0f; var g = 0f; var b = 0f; var a = 0f
    lights.forEachIndexed { i, phase ->
        val w = weights[i] / total
        val glow = glowOf(phase, dark)
        radius += glow.radius * w
        r += glow.color.red * w; g += glow.color.green * w; b += glow.color.blue * w; a += glow.color.alpha * w
    }
    return Glow(0f, 0f, radius, Color(r, g, b, a))
}

/** The night's colours in its last hours, deeper than at Isha. */
private fun deepNight(dark: Boolean): List<Color> = if (dark) {
    listOf(Color(0xFF070D18), Color(0xFF0C162A), Color(0xFF141A28))
} else {
    listOf(Color(0xFF121A30), Color(0xFF1D2640), Color(0xFF2E3852))
}

/** Whether text on the sky should be light (night, or a dark look). */
fun skyIsDark(phase: SkyPhase, palette: Palette) = !palette.eink && (palette.dark || phase == SkyPhase.Night)

/** Whether text on the moving sky should be light: once the night is the larger part of it. */
fun skyIsDark(blend: SkyBlend, palette: Palette) = !palette.eink && (palette.dark || blend.dark)

internal class Glow(val x: Float, val y: Float, val radius: Float, val color: Color)

internal fun skyColors(phase: SkyPhase, dark: Boolean): List<Color> = if (dark) {
    when (phase) {
        SkyPhase.Dawn -> listOf(Color(0xFF3B3142), Color(0xFF3A3036), Color(0xFF26232A))
        SkyPhase.Day -> listOf(Color(0xFF1E2C38), Color(0xFF1D252E), Color(0xFF1B1E23))
        SkyPhase.Dusk -> listOf(Color(0xFF4A2B24), Color(0xFF34231F), Color(0xFF221C1C))
        SkyPhase.Night -> listOf(Color(0xFF0B1322), Color(0xFF12203A), Color(0xFF1A2233))
    }
} else {
    when (phase) {
        SkyPhase.Dawn -> listOf(Color(0xFFE9C9A6), Color(0xFFF2DCC2), Color(0xFFF8EBDB))
        SkyPhase.Day -> listOf(Color(0xFFCBDDE8), Color(0xFFE2EBEE), Color(0xFFF4F1EA))
        SkyPhase.Dusk -> listOf(Color(0xFFD88B5A), Color(0xFFE8AE7F), Color(0xFFF3D3B2))
        SkyPhase.Night -> listOf(Color(0xFF1C2742), Color(0xFF2C3753), Color(0xFF465069))
    }
}

internal fun glowOf(phase: SkyPhase, dark: Boolean): Glow = when (phase) {
    SkyPhase.Dawn -> Glow(0.22f, 0.30f, 0.45f, Color(0xFFFFF4DE).copy(alpha = if (dark) 0.25f else 0.9f))
    SkyPhase.Day -> Glow(0.25f, 0.18f, 0.40f, Color.White.copy(alpha = if (dark) 0.08f else 0.7f))
    SkyPhase.Dusk -> Glow(0.78f, 0.70f, 0.45f, Color(0xFFFFD3A0).copy(alpha = if (dark) 0.28f else 0.9f))
    // The moon's soft light, in the open sky between the name and the buttons; the crescent
    // itself is drawn on it (drawCrescent). Owner, 1 Dec 2026: the big glow read as a smudge.
    SkyPhase.Night -> Glow(0.43f, 0.27f, 0.11f, MOON.copy(alpha = 0.30f))
}

/**
 * The E-Ink sky, in ink only: a hairline horizon and a dotted arc between the name and the
 * settings button, with a solid sun by day, a half-risen sun at dawn and dusk, and a crescent
 * by night. It rises on the right, the east, and sets on the left, in both languages ([arcAngle]).
 */
private fun DrawScope.drawInkSky(position: Float, phase: SkyPhase, palette: Palette, top: Float, name: Rect?) {
    // In the open sky left of the name, the horizon near the name's foot: the arc's top (the
    // horizon less its radius, less the sun's) stays within the name's height, below the Settings
    // button's row at every hour (owner, 8 Dec 2026: at noon it ran into the index button).
    val cx = size.width * MOON_X
    val horizon = name?.let { it.bottom - 14.dp.toPx() } ?: (top + 140.dp.toPx())
    val room = name?.let { horizon - it.top - 10.dp.toPx() - 2.dp.toPx() } ?: Float.MAX_VALUE
    val radius = minOf(size.width * 0.1f, room)
    val line = 1.dp.toPx()

    drawLine(palette.muted, Offset(cx - radius * 1.25f, horizon), Offset(cx + radius * 1.25f, horizon), strokeWidth = line)
    drawArc(
        palette.muted,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - radius, horizon - radius),
        size = Size(2 * radius, 2 * radius),
        style = Stroke(width = line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(line * 1.5f, line * 5f))),
    )
    // Angle 0 is the arc's right end (the east), PI its left end.
    val angle = arcAngle(position)
    val body = Offset(cx + radius * cos(angle).toFloat(), horizon - radius * sin(angle).toFloat())
    val r = 10.dp.toPx()
    val ink = palette.ink
    when (phase) {
        SkyPhase.Day -> drawCircle(ink, r, body)
        SkyPhase.Dawn, SkyPhase.Dusk -> {
            drawCircle(palette.background, r, body)
            drawCircle(ink, r - line, body, style = Stroke(width = 2 * line))
            // The lower half filled: a sun at the edge of the day.
            drawArc(ink, 0f, 180f, true, Offset(body.x - r, body.y - r), Size(2 * r, 2 * r))
        }
        SkyPhase.Night -> {
            drawCircle(ink, r, body)
            // Opening to the right in both languages, as the coloured sky's crescent.
            drawCircle(palette.background, r * 0.86f, Offset(body.x + r * 0.42f, body.y - r * 0.18f))
        }
    }
}

private val MOON = Color(0xFFECE8D6)

// Where the moon sits on Home: a fifth of the way in from the left, level with the name's middle.
private const val MOON_X = 0.2f

private fun DrawScope.moonAt(statusBar: Float, name: Rect?) =
    Offset(size.width * MOON_X, name?.center?.y ?: (statusBar + 102.dp.toPx()))

/** A crescent opening to the right, in Arabic and English alike (owner, 1 Dec 2026). */
private fun DrawScope.drawCrescent(center: Offset, r: Float, color: Color) {
    val moon = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, r)) }
    val bite = androidx.compose.ui.graphics.Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(Offset(center.x + r * 0.42f, center.y - r * 0.18f), r * 0.86f))
    }
    drawPath(androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, moon, bite), color)
}

// The glow at [at], or where [glow] says (fractions of the box), in both languages alike.
private fun DrawScope.drawGlow(glow: Glow, at: Offset? = null) {
    val center = at ?: Offset(size.width * glow.x, size.height * glow.y)
    val radius = size.width * glow.radius
    drawCircle(
        Brush.radialGradient(listOf(glow.color, glow.color.copy(alpha = 0f)), center, radius),
        radius,
        center,
    )
}
