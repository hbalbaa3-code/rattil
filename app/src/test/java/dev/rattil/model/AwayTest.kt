package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AwayTest {
    private val d = 20_000L
    private val reading = AppState(settings = Settings(reminders = true), khatma = Plans.dailyPortion(d, pace = 5))

    @Test
    fun afterThreeDaysThenSevenThenSilence() {
        assertEquals(listOf(3, 7), Away.STAGES)
        assertEquals(7, Away.next(3))
        assertNull(Away.next(7))
        assertFalse(Away.due(reading, d + 2, d, 3))
        assertTrue(Away.due(reading, d + 3, d, 3))
        assertFalse(Away.due(reading, d + 6, d, 7))
        assertTrue(Away.due(reading, d + 7, d, 7))
    }

    @Test
    fun neverDuringABreakWithoutAKhatmaOrWithRemindersOff() {
        val paused = reading.copy(khatma = reading.khatma!!.pauseFor(7, d + 1))
        assertFalse(Away.due(paused, d + 3, d, 3))
        assertFalse(Away.due(reading.copy(khatma = null), d + 3, d, 3))
        assertFalse(Away.due(reading.copy(settings = Settings(reminders = false)), d + 3, d, 3))
    }

    @Test
    fun keepGoingThenWhatIsLeft() {
        assertEquals(Hadith.Consistency, Away.hadith(3))
        assertEquals(Hadith.Intercessor, Away.hadith(7))
    }

    @Test
    fun theUsualTimeIsTheMiddleOfTheFirstSessions() {
        assertNull(Away.usualMinute(mapOf(d to listOf(300))))
        val times = mapOf(d to listOf(330, 1200), d + 1 to listOf(340), d + 2 to listOf(900), d + 3 to listOf(335))
        assertEquals(340, Away.usualMinute(times))
    }
}
