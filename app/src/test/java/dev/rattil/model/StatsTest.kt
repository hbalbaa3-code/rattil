package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsTest {
    private val today = LocalDate.of(2026, 11, 25).toEpochDay()
    private val atPrayer: (Int) -> Prayer = { m -> if (m < 12 * 60) Prayer.Fajr else Prayer.Isha }

    @Test
    fun everyDayFromTheRunningKhatmaAndTheSealedOnes() {
        val done = CompletedKhatma(today - 40, today - 20, log = mapOf(today - 30 to 20, today - 21 to 4))
        val running = Plans.dailyPortion(today - 2, pace = 10).copy(log = mapOf(today - 1 to 10, today to 3))
        val all = Stats.allDays(running, listOf(done))
        assertEquals(mapOf(today - 30 to 20, today - 21 to 4, today - 1 to 10, today to 3), all)
    }

    @Test
    fun daysThisMonthAndAnOrdinaryDay() {
        // 25 November: the 24th and 25th, and the 1st, are this month; 31 October is not.
        val first = LocalDate.of(2026, 11, 1).toEpochDay()
        val days = mapOf(today to 3, today - 1 to 10, first to 20, first - 1 to 6, today - 200 to 50)
        val v = Stats.of(days, today, emptyMap(), atPrayer, null)
        assertEquals(3, v.daysThisMonth)
        assertEquals(10, v.usualPages) // 3, 6, 10, 20: the day long ago is not counted
        assertNull(v.mostlyAfter) // too few sessions to say
        assertNull(v.juzMinutes) // pace not learnt yet
        assertFalse(v.empty)
    }

    @Test
    fun whenAndHowFast() {
        val times = mapOf(today to listOf(5 * 60, 21 * 60), today - 1 to listOf(5 * 60 + 10), today - 2 to listOf(4 * 60 + 50, 6 * 60))
        val v = Stats.of(mapOf(today to 5), today, times, atPrayer, 90f)
        assertEquals(Prayer.Fajr, v.mostlyAfter)
        assertEquals(5 * 60, v.mostlyAround) // starts 4:50, 5:00, 5:10, 6:00, 21:00: about five
        assertEquals(30, v.juzMinutes) // twenty pages at a minute and a half
    }

    @Test
    fun nothingReadIsEmpty() {
        assertTrue(Stats.of(emptyMap(), today, emptyMap(), atPrayer, null).empty)
    }
}
