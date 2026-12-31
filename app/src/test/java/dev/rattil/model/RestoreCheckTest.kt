package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreCheckTest {
    private val day = 20_000L

    private fun Khatma.readPages(count: Int, day: Long): Khatma {
        var k = this
        repeat(count) { k = k.markRead(k.pagesDone + 1, day) }
        return k
    }

    @Test
    fun aSealedKhatmaNotInTheCopyIsNamed() {
        // Tester, build 218: save a copy, seal a Khatma, restore: the sealed one and its letter went.
        val copy = AppState(khatma = Plans.dailyPortion(day, 20).readPages(20, day))
        val sealed = CompletedKhatma(startedOn = day, finishedOn = day + 29)
        val here = AppState(khatma = Plans.dailyPortion(day + 30, 20), completed = listOf(sealed))
        val loss = RestoreCheck.of(here, copy)
        assertEquals(1, loss.lostKhatmas)
        assertTrue(loss.placeDiffers)
        assertEquals(1, loss.herePage)
        assertEquals(21, loss.copyPage)
        assertFalse(loss.none)
    }

    @Test
    fun theSameStateLosesNothing() {
        val sealed = CompletedKhatma(startedOn = day, finishedOn = day + 29)
        val k = Plans.dailyPortion(day + 30, 20).readPages(5, day + 30)
        val state = AppState(khatma = k, completed = listOf(sealed))
        assertTrue(RestoreCheck.of(state, state).none)
    }

    @Test
    fun daysReadSinceTheCopyAreCounted() {
        val k = Plans.dailyPortion(day, 20).readPages(20, day)
        val later = k.readPages(20, day + 1).readPages(20, day + 2)
        val loss = RestoreCheck.of(AppState(khatma = later), AppState(khatma = k))
        assertEquals(2, loss.lostDays)
        assertEquals(0, loss.lostKhatmas)
        assertEquals(61, loss.herePage)
        assertEquals(21, loss.copyPage)
    }
}
