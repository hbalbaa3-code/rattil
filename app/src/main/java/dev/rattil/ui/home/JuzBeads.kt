package dev.rattil.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.rattil.ui.theme.LocalPalette

/**
 * The Khatma as thirty beads, one for each juz', in three tens like the card's sitting beads
 * (owner, 12 Dec 2026, round 11 of the progress mock-ups, over the ribbon): a juz' read whole is
 * gold, the one being read is gold with a ring round it, the rest are the track's colour (on
 * E-Ink: black, a ring, and outlines). Right to left in Arabic, left to right in English.
 * [fractions] is how much of each juz' is read; [current] is the juz' being read (1-based).
 * No ornament: the hizb star stays the only one.
 */
@Composable
fun JuzBeads(fractions: FloatArray, current: Int, description: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier
            .fillMaxWidth()
            .height(20.dp)
            .testTag("juz-beads")
            .semantics { contentDescription = description },
    ) {
        val n = fractions.size
        if (n == 0) return@Canvas
        val r = 3.4.dp.toPx()
        val ring = r + 2.2.dp.toPx()
        val ringWidth = 1.2.dp.toPx()
        val groupGap = 6.dp.toPx()
        val groups = (n - 1) / 10
        // The ring may reach past the first and last beads: keep it inside the row.
        val edge = ring + ringWidth / 2f
        val step = (size.width - 2f * edge - groups * groupGap) / (n - 1).coerceAtLeast(1)
        val y = size.height / 2f
        val gold = if (p.eink) p.ink else p.accent
        for (k in 0 until n) {
            val along = edge + k * step + (k / 10) * groupGap
            val c = Offset(if (rtl) size.width - along else along, y)
            when {
                k + 1 == current -> {
                    drawCircle(gold, ring, c, style = Stroke(ringWidth))
                    drawCircle(gold, r, c)
                }
                fractions[k] >= 1f -> drawCircle(gold, r, c)
                p.eink -> drawCircle(p.ink, r - 0.4.dp.toPx(), c, style = Stroke(0.8.dp.toPx()))
                else -> drawCircle(p.track, r, c)
            }
        }
    }
}
