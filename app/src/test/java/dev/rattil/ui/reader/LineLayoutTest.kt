package dev.rattil.ui.reader

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LineLayoutTest {
    @Test
    fun justifiedLineRunsRightToLeftEdgeToEdge() {
        val xs = LineLayout.place(floatArrayOf(30f, 20f, 10f), left = 0f, right = 100f, gap = 2f, justify = true)
        // Space is (100 - 60) / 2 = 20 between words.
        assertArrayEquals(floatArrayOf(70f, 30f, 0f), xs, 0.001f)
    }

    @Test
    fun centredLineIsSymmetric() {
        val xs = LineLayout.place(floatArrayOf(10f, 10f), left = 0f, right = 100f, gap = 4f, justify = false)
        // Block of 24 centred in 100: 38..62. First word on the right.
        assertArrayEquals(floatArrayOf(52f, 38f), xs, 0.001f)
    }

    @Test
    fun singleWordIsCentredEvenWhenJustifying() {
        val xs = LineLayout.place(floatArrayOf(20f), left = 0f, right = 100f, gap = 4f, justify = true)
        assertEquals(1, xs.size)
        assertEquals(80f, xs[0], 0.001f) // a lone justified token sits at the right edge
    }

    @Test
    fun fullLinesJustifyShortOnesCentre() {
        val full = FloatArray(9) { 10.5f }
        val short = FloatArray(4) { 10f }
        assertTrue(LineLayout.shouldJustify(full, 100f, 0.5f, openingPage = false))
        assertFalse(LineLayout.shouldJustify(short, 100f, 0.5f, openingPage = false))
        assertFalse(LineLayout.shouldJustify(full, 100f, 0.5f, openingPage = true))
    }
}
