package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Test

class JuzProgressTest {
    private val starts = listOf(
        1, 22, 42, 62, 82, 102, 121, 142, 162, 182, 201, 222, 242, 262, 282,
        302, 322, 342, 362, 382, 402, 422, 442, 462, 482, 502, 522, 542, 562, 582,
    )

    @Test
    fun nothingRead() {
        assertEquals(0f, juzFractions(starts, 0).sum(), 0f)
    }

    @Test
    fun firstJuzDone() {
        val f = juzFractions(starts, 21)
        assertEquals(1f, f[0], 0f)
        assertEquals(0f, f[1], 0f)
    }

    @Test
    fun halfwayThroughTheSecond() {
        val f = juzFractions(starts, 31) // juz' 2 is pages 22..41
        assertEquals(0.5f, f[1], 0.0001f)
    }

    @Test
    fun lastJuzRunsToTheLastPage() {
        assertEquals(23f / 23f, juzFractions(starts, 604)[29], 0f) // pages 582..604
        assertEquals(30f, juzFractions(starts, 604).sum(), 0f)
        assertEquals(1f / 23f, juzFractions(starts, 582)[29], 0.0001f)
    }

    @Test
    fun juzOfAPage() {
        assertEquals(1, juzOf(starts, 1))
        assertEquals(1, juzOf(starts, 21))
        assertEquals(2, juzOf(starts, 22))
        assertEquals(30, juzOf(starts, 604))
    }
}
