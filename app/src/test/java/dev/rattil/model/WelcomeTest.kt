package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeTest {
    private val day = 20_000L
    private val hour = 60 * 60 * 1000L
    private val now = 1_000_000 * hour

    private fun Khatma.read(pages: Int, day: Long): Khatma {
        var k = this
        repeat(pages) { k = k.markRead(k.pagesDone + 1, day) }
        return k
    }

    private fun line(k: Khatma?, today: Long = day, lastDay: Long? = day) =
        Welcome.line(k, k?.portion(today), k?.portion(today)?.sittings(), today, lastDay)

    @Test
    fun greetsAfterThreeHoursOrOnANewDayButNeverAtTheFirstOpening() {
        assertFalse(Welcome.due(null, now, null, day))
        assertFalse(Welcome.due(now - hour, now, day, day))
        assertTrue(Welcome.due(now - 3 * hour, now, day, day))
        assertTrue(Welcome.due(now - hour, now, day - 1, day)) // just past midnight
    }

    @Test
    fun noKhatmaMeansTheGreetingAlone() {
        assertEquals(Welcome.Line.None, line(null))
    }

    @Test
    fun saysWhatIsLeftToday() {
        val k = Plans.dailyPortion(day, pace = 10).read(4, day)
        // Ten pages: two each after the five prayers; four read means two sittings done.
        assertEquals(Welcome.Line.Left(sittings = 3, pages = 6), line(k))
    }

    @Test
    fun todayDoneComesFirst() {
        val k = Plans.dailyPortion(day - 5, pace = 5).read(5, day)
        assertEquals(Welcome.Line.DayDone, line(k, lastDay = day - 9))
    }

    @Test
    fun aLongAbsenceSaysWhereReadingGoesOn() {
        val k = Plans.finishBy(day - 10, targetDay = day + 20).read(30, day - 10)
        // While Home asks about the missed days, the greeting does not answer for the reader.
        assertEquals(Welcome.Line.Back(page = 31, days = 10, spread = null), line(k, lastDay = day - 10))
        assertEquals(Welcome.Line.Back(page = 31, days = 10, spread = true), line(Gaps.spread(k, day), lastDay = day - 10))
        val pace = Plans.dailyPortion(day - 3, pace = 5).read(5, day - 3)
        assertEquals(Welcome.Line.Back(page = 6, days = 3, spread = false), line(pace, lastDay = day - 3))
    }

    @Test
    fun aStreakCountsTodayAsTheNextDay() {
        var k = Plans.dailyPortion(day - 3, pace = 5)
        for (d in day - 3 until day) k = k.read(5, d)
        assertEquals(Welcome.Line.Streak(day = 4), line(k, lastDay = day - 1))
    }

    @Test
    fun oneDayDoneIsNotYetAStreak() {
        val k = Plans.dailyPortion(day - 1, pace = 5).read(5, day - 1)
        assertEquals(Welcome.Line.Left(sittings = 5, pages = 5), line(k, lastDay = day - 1))
    }

    @Test
    fun aKhatmaNotYetBegunSaysWhen() {
        val k = Plans.finishBy(day + 12, targetDay = day + 40)
        assertEquals(Welcome.Line.Waiting(12), line(k))
    }
}
