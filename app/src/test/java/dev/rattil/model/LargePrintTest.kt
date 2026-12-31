package dev.rattil.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LargePrintTest {
    @Test
    fun offeredToAReaderWhoKeepsEnlargingPages() {
        assertFalse(LargePrint.offer(zooms = 0, fontScale = 1f, known = false, answered = false))
        assertFalse("a pinch or two is not a need", LargePrint.offer(zooms = 2, fontScale = 1f, known = false, answered = false))
        assertTrue(LargePrint.offer(zooms = 3, fontScale = 1f, known = false, answered = false))
    }

    @Test
    fun offeredAtLargeText() {
        assertFalse(LargePrint.offer(zooms = 0, fontScale = 1.15f, known = false, answered = false))
        assertTrue(LargePrint.offer(zooms = 0, fontScale = 1.3f, known = false, answered = false))
        assertTrue(LargePrint.offer(zooms = 0, fontScale = 2f, known = false, answered = false))
    }

    @Test
    fun neverOnceKnownOrAnswered() {
        assertFalse("already knows where", LargePrint.offer(zooms = 9, fontScale = 2f, known = true, answered = false))
        assertFalse("said once only", LargePrint.offer(zooms = 9, fontScale = 2f, known = false, answered = true))
    }
}
