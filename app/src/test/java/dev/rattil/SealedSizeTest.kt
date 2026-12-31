package dev.rattil

import dev.rattil.ui.khatma.sealedHeight
import dev.rattil.ui.khatma.sealedSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The envelope on the finish screen gives way to the words under it, and only as far as they need. */
class SealedSizeTest {
    @Test
    fun `the envelope keeps its size while it fits, and the air gives way`() {
        // Room for the whole letter: all of it kept.
        assertEquals(1f, sealedSize(space = 1000, envelope = 400f, words = 300), 0f)
        assertEquals(700f, sealedHeight(space = 1000, letter = 700f, envelope = 400f, words = 300), 0f)
        // Short by 100: the air gives 100, the envelope nothing.
        assertEquals(1f, sealedSize(space = 900, envelope = 400f, words = 300), 0f)
        assertEquals(600f, sealedHeight(space = 900, letter = 700f, envelope = 400f, words = 300), 0f)
    }

    @Test
    fun `then smaller by just what the words need`() {
        val size = sealedSize(space = 600, envelope = 400f, words = 300)
        assertTrue(size in 0.6f..0.7f)
        assertTrue(sealedHeight(600, 700f * size, 400f * size, 300).toInt() + 300 <= 600)
        assertTrue(sealedHeight(600, 700f * size, 400f * size, 300) > 400f * size)
    }

    @Test
    fun `never under half, the screen scrolls instead`() {
        assertEquals(0.5f, sealedSize(space = 300, envelope = 400f, words = 900), 0f)
        assertTrue(sealedHeight(space = 300, letter = 350f, envelope = 200f, words = 900) > 200f)
    }

    @Test
    fun `nothing measured yet`() {
        assertEquals(1f, sealedSize(space = 1000, envelope = 0f, words = 0), 0f)
        assertEquals(0f, sealedHeight(space = 1000, letter = 0f, envelope = 0f, words = 0), 0f)
    }
}
