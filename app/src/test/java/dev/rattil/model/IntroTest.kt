package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class IntroTest {
    private val day = LocalDate.of(2026, 11, 28).toEpochDay()

    @Test
    fun aMonthFromTheTwelfthJuz() {
        val k = IntroPlan.Month.khatma(day, startPage = 222, month = null)
        assertEquals(day + 29, k.targetDay)
        assertEquals(221, k.pagesDone)
        assertEquals(13, k.portion(day).goal) // 383 pages left over thirty days
    }

    @Test
    fun byADateAndByPages() {
        assertEquals(day + 59, IntroPlan.ByDate(day + 59).khatma(day, 1, null).targetDay)
        val k = IntroPlan.Pages(20).khatma(day, 1, null)
        assertEquals(PlanMode.DailyPortion, k.mode)
        assertEquals(day + 30, k.targetDay) // 604 pages at 20 a day: 31 days
    }

    @Test
    fun ramadanOnlyDuringTheMonth() {
        val month = Ramadan.Month(1448, day - 3, day + 26)
        assertTrue(month.isNow(day))
        assertFalse(month.isNow(day - 4))
        assertFalse((null as Ramadan.Month?).isNow(day))
        val k = IntroPlan.Ramadan.khatma(day, 1, month)
        assertEquals(month.last, k.series!!.endDay)
        // Outside the month the answer cannot be given; if it were, it reads as a month's plan.
        assertEquals(day + 29, IntroPlan.Ramadan.khatma(day, 1, null).targetDay)
    }
}
