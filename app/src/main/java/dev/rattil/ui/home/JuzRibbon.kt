package dev.rattil.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.rattil.ui.drawHizbStar
import dev.rattil.ui.theme.LocalPalette

/**
 * The Khatma as a ribbon, the kind kept in a Mushaf: a thin band with its ends cut in a swallow's
 * tail, filling as pages are read, with the hizb star resting on it where the juz' being read is
 * (design pass, 11 Dec 2026: a bar with a star at its middle read as a slider with its knob).
 * Thirty tiny segments read as noise at phone size (design audit P3), so it stays one band. Runs
 * right to left in Arabic, left to right in English. [fractions] is how much of each juz' is read.
 */
@Composable
fun JuzRibbon(fractions: FloatArray, current: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val band = with(density) { 4.dp.toPx() }
    val notch = with(density) { 5.dp.toPx() }
    val starRadius = with(density) { 7.dp.toPx() }
    val outline = with(density) { 1.dp.toPx() }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(24.dp),
    ) {
        val n = fractions.size.coerceAtLeast(1)
        val done = (fractions.sum() / n).coerceIn(0f, 1f)
        // The band low in its box; the star stands on it, its lower points just into it.
        val bottom = size.height - with(density) { 3.dp.toPx() }
        val top = bottom - band
        val ribbon = ribbonPath(0f, size.width, top, bottom, notch)
        if (p.eink) {
            drawPath(ribbon, p.ink, style = Stroke(outline))
        } else {
            drawPath(ribbon, p.track)
        }
        val filled = size.width * done
        if (filled > 0f) {
            clipRect(left = if (rtl) size.width - filled else 0f, right = if (rtl) size.width else filled) {
                drawPath(ribbon, p.accent)
            }
        }
        if (current in 1..n) {
            val centre = size.width * (current - 0.5f) / n
            val x = (if (rtl) size.width - centre else centre).coerceIn(starRadius + notch, size.width - starRadius - notch)
            drawHizbStar(Offset(x, top - starRadius * 0.72f), starRadius, p.accent, p.background)
        }
    }
}

/** A band from [start] to [end] whose two ends are cut in a swallow's tail [notch] deep. */
private fun ribbonPath(start: Float, end: Float, top: Float, bottom: Float, notch: Float) = Path().apply {
    val middle = (top + bottom) / 2f
    moveTo(start, top)
    lineTo(end, top)
    lineTo(end - notch, middle)
    lineTo(end, bottom)
    lineTo(start, bottom)
    lineTo(start + notch, middle)
    close()
}
