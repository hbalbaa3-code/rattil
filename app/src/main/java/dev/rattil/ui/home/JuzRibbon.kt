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
 * The Khatma as 30 segments, one per juz', filling as pages are read, with the hizb star
 * over the juz' being read. Runs right to left in Arabic, left to right in English.
 */
@Composable
fun JuzRibbon(fractions: FloatArray, current: Int, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val gap = with(density) { 2.dp.toPx() }
    val bar = with(density) { 8.dp.toPx() }
    val starRadius = with(density) { 6.dp.toPx() }
    val outline = with(density) { 1.dp.toPx() }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(26.dp),
    ) {
        val n = fractions.size
        val segment = (size.width - gap * (n - 1)) / n
        val top = size.height - bar
        val radius = CornerRadius(bar / 2f)
        for (i in 0 until n) {
            val start = i * (segment + gap)
            val left = if (rtl) size.width - start - segment else start
            if (p.eink) {
                drawRoundRect(p.ink, Offset(left, top), Size(segment, bar), radius, style = Stroke(outline))
            } else {
                drawRoundRect(p.line, Offset(left, top), Size(segment, bar), radius)
            }
            val filled = segment * fractions[i]
            if (filled > 0f) {
                val fillLeft = if (rtl) left + segment - filled else left
                drawRoundRect(p.accent, Offset(fillLeft, top), Size(filled, bar), radius)
            }
            if (i == current - 1) {
                drawHizbStar(Offset(left + segment / 2f, starRadius), starRadius, p.accent, p.background)
            }
        }
    }
}
