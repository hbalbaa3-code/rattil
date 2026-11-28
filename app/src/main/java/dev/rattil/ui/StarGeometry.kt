package dev.rattil.ui

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The eight-pointed star of the Mushaf's hizb mark (۞): two squares, one turned 45°.
 * Its outline has 16 corners, alternating between the squares' corners (radius r) and the
 * points where their edges cross (radius r × cos 45° / cos 22.5°). Rattil's one ornament:
 * the app icon, the juz' ribbon marker, the day's seal and the reader's surah frames.
 */
object StarGeometry {
    const val CORNERS = 16
    val INNER: Float = (cos(PI / 4) / cos(PI / 8)).toFloat()

    /** x, y of the 16 corners, clockwise from the top point. */
    fun points(cx: Float, cy: Float, r: Float): FloatArray {
        val out = FloatArray(CORNERS * 2)
        for (k in 0 until CORNERS) {
            val angle = -PI / 2 + k * PI / 8
            val radius = if (k % 2 == 0) r else r * INNER
            out[2 * k] = cx + (radius * cos(angle)).toFloat()
            out[2 * k + 1] = cy + (radius * sin(angle)).toFloat()
        }
        return out
    }
}
