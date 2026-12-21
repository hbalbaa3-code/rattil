package dev.rattil.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The strip under the status bar and the icons' colour follow one point (owner, 21 Dec 2026:
 * light icons on a cream band over the night sky while Home was part scrolled).
 */
class BarCoverTest {
    private val header = 600
    private val fade = 63f // 24 dp at 2.625 (Pixel 6)

    @Test
    fun noStripWhileOnlyTheSkyIsBehindTheBar() {
        assertEquals(0f, barCover(0, header, fade), 0f)
        assertEquals(0f, barCover(24, header, fade), 0f) // the old strip was whole here
        assertEquals(0f, barCover(header - fade.toInt() - 1, header, fade), 0f)
    }

    @Test
    fun wholeOnceTheFirstCardReachesTheBar() {
        assertEquals(1f, barCover(header, header, fade), 0f)
        assertEquals(1f, barCover(header + 500, header, fade), 0f)
    }

    @Test
    fun fadesOverTheLastStretchAndTurnsAtItsMiddle() {
        val start = header - fade
        assertEquals(0.5f, barCover((start + fade / 2).toInt(), header, fade), 0.02f)
        var last = 0f
        for (s in start.toInt()..header) {
            val t = barCover(s, header, fade)
            assertTrue(t >= last)
            last = t
        }
        // The icons turn (light to dark) at the same scroll where E-Ink's strip appears in one step.
        val turn = (start.toInt()..header).first { barCover(it, header, fade) >= 0.5f }
        assertTrue(turn > start && turn < header)
    }

    @Test
    fun beforeTheHeaderIsMeasuredNothingShows() {
        assertEquals(0f, barCover(0, 0, fade), 0f)
        assertEquals(0f, barCover(100, 0, fade), 0f)
    }

    @Test
    fun aHeaderShorterThanTheFadeStartsAtTheTop() {
        assertEquals(0f, barCover(0, 40, fade), 0f)
        assertEquals(0.5f, barCover(20, 40, fade), 0f)
        assertEquals(1f, barCover(40, 40, fade), 0f)
    }
}
