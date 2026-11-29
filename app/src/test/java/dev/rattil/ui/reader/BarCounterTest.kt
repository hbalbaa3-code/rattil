package dev.rattil.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarCounterTest {
    // A monospace stand-in: each character 10 px; lines as a greedy word wrap would make them.
    private fun width(s: String) = s.length * 10f
    private fun lines(s: String, room: Float): Int {
        var lines = 1
        var used = 0f
        for (w in s.split(' ')) {
            val need = if (used == 0f) width(w) else used + 10f + width(w)
            if (need <= room) used = need else { lines++; used = width(w) }
        }
        return lines
    }
    private fun fits(room: Float) = { s: String -> BarCounter.fits(s, room, 2, ::width) { lines(it, room) } }

    @Test
    fun longestFormThatFits() {
        val forms = listOf("4 of 11 today", "4 of 11", "4/11")
        assertEquals("4 of 11 today", BarCounter.pick(forms, fits(130f))) // one line
        assertEquals("4 of 11 today", BarCounter.pick(forms, fits(70f))) // "4 of 11" / "today"
        assertEquals("4 of 11", BarCounter.pick(forms, fits(40f))) // "today" alone is 50 px: never split
        assertEquals("4/11", BarCounter.pick(forms, fits(20f))) // nothing fits: the shortest anyway
    }

    @Test
    fun aWordIsNeverSplit() {
        assertFalse(BarCounter.fits("وِرد اليوم: ٤ من ١١", 30f, 2, ::width) { 2 })
        assertTrue(BarCounter.fits("٤ من ١١", 30f, 2, ::width) { 2 })
        assertFalse("three lines is too many", BarCounter.fits("a b c", 10f, 2, ::width) { 3 })
    }
}
