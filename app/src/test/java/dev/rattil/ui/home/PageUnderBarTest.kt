package dev.rattil.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The strip under the status bar and the icons' colour turn at one point (owner, 21 Dec 2026:
 * light icons on a cream band over the night sky while Home was part scrolled).
 */
class PageUnderBarTest {
    private val header = 600
    private val lead = 31.5f // 12 dp at 2.625 (Pixel 6)

    @Test
    fun theSkyWhileOnlyTheSkyIsBehindTheBar() {
        assertFalse(pageUnderBar(0, header, lead))
        assertFalse(pageUnderBar(63, header, lead)) // the old strip was whole after 24 dp
        assertFalse(pageUnderBar(568, header, lead))
    }

    @Test
    fun thePageOnceTheFirstCardIsNearTheBar() {
        assertTrue(pageUnderBar(569, header, lead))
        assertTrue(pageUnderBar(header, header, lead)) // the card's top at the bar's bottom
        assertTrue(pageUnderBar(header + 900, header, lead))
    }

    @Test
    fun beforeTheHeaderIsMeasuredTheSky() {
        assertFalse(pageUnderBar(0, 0, lead))
        assertFalse(pageUnderBar(100, 0, lead))
    }

    @Test
    fun atTheTopAlwaysTheSky() {
        assertFalse(pageUnderBar(0, 20, lead))
        assertTrue(pageUnderBar(1, 20, lead))
    }
}
