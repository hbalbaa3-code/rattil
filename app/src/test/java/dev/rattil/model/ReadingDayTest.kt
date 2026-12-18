package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingDayTest {
    private val day = 20_000L
    private val t = DayTimes(fajr = 290, sunrise = 380, dhuhr = 700, asr = 940, maghrib = 1102, isha = 1180)
    private val prayers = Settings()

    private fun dayAt(minute: Int, settings: Settings = prayers) = ReadingDay.day(day, minute, ReadingDay.start(t, settings))

    @Test
    fun theNightBeforeFajrIsStillTheDayBefore() {
        // 00:30 and 03:30, after midnight and before Fajr (04:50): the night's reading (R206-02).
        assertEquals(day - 1, dayAt(30))
        assertEquals(day - 1, dayAt(210))
        assertEquals(day - 1, dayAt(t.fajr - 1))
        // From Fajr, the new day.
        assertEquals(day, dayAt(t.fajr))
        assertEquals(day, dayAt(t.fajr + 1))
        assertEquals(day, dayAt(23 * 60 + 59))
    }

    @Test
    fun theNightRunsOnPastTheDaysEnd() {
        val start = ReadingDay.start(t, prayers)
        assertEquals(24 * 60 + 30, ReadingDay.minute(30, start))
        assertEquals(t.fajr, ReadingDay.minute(t.fajr, start))
        assertEquals(1300, ReadingDay.minute(1300, start))
    }

    @Test
    fun aSittingSetBeforeFajrBeginsTheDay() {
        // A sitting at 03:30, before dawn: it is the new day's first, not the night's last.
        val times = Settings().withMode(ReadingMode.Times).copy(sittingTimes = listOf(210, 21 * 60))
        assertEquals(210, ReadingDay.start(t, times))
        assertEquals(day - 1, dayAt(30, times))
        assertEquals(day, dayAt(210, times))
        // The one reminder before Fajr does the same; after it, Fajr stays the line.
        assertEquals(day, dayAt(200, Settings().withMode(ReadingMode.Once).copy(reminderMinute = 180)))
        assertEquals(t.fajr, ReadingDay.start(t, Settings().withMode(ReadingMode.Once).copy(reminderMinute = 600)))
        assertEquals(t.fajr, ReadingDay.start(t, Settings().withMode(ReadingMode.Times).copy(sittingTimes = listOf(420, 1260))))
        assertEquals(t.fajr, ReadingDay.start(t, null))
    }
}
