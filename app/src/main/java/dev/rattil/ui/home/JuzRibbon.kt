package dev.rattil.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.rattil.ui.drawHizbStar
import dev.rattil.ui.theme.LocalPalette

/**
 * The Khatma as one thin line, filling as pages are read, with the hizb star where the juz'
 * being read is (design audit P3: thirty tiny segments read as noise at phone size). Runs right
 * to left in Arabic, left to right in English. [fractions] is how much of each juz' is read.
 */
@Composable
fun JuzRibbon(fractions: FloatArray, current: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val bar = with(density) { 6.dp.toPx() }
    val starRadius = with(density) { 8.dp.toPx() }
    val outline = with(density) { 1.dp.toPx() }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(20.dp),
    ) {
        val n = fractions.size.coerceAtLeast(1)
        val done = (fractions.sum() / n).coerceIn(0f, 1f)
        // The star sits on the line, not above it.
        val top = (size.height - bar) / 2f
        val radius = CornerRadius(bar / 2f)
        if (p.eink) {
            drawRoundRect(p.ink, Offset(0f, top), Size(size.width, bar), radius, style = Stroke(outline))
        } else {
            drawRoundRect(p.track, Offset(0f, top), Size(size.width, bar), radius)
        }
        val filled = size.width * done
        if (filled > 0f) {
            drawRoundRect(p.accent, Offset(if (rtl) size.width - filled else 0f, top), Size(filled, bar), radius)
        }
        if (current in 1..n) {
            val centre = size.width * (current - 0.5f) / n
            val x = (if (rtl) size.width - centre else centre).coerceIn(starRadius, size.width - starRadius)
            drawHizbStar(Offset(x, size.height / 2f), starRadius, p.accent, p.background)
        }
    }
}
