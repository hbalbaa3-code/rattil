package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitsTest {
    private val day = 20_000L

    private fun Khatma.read(pages: Int, on: Long): Khatma {
        var k = this
        repeat(pages) { k = k.markRead(k.pagesDone + 1, on) }
        return k
    }

    // ---- Pace

    @Test
    fun aPageTakesWhatThisReaderTakes() {
        var s: Float? = null
        s = Pace.learn(s, 60f)
        assertEquals(60f, s!!, 0.01f)
        s = Pace.learn(s, 5f) // a skip: not learnt
        assertEquals(60f, s!!, 0.01f)
        s = Pace.learn(s, 20 * 60f) // a pause: not learnt
        assertEquals(60f, s!!, 0.01f)
        repeat(40) { s = Pace.learn(s, 120f) }
        assertEquals(120f, s!!, 1f)
    }

    @Test
    fun aSittingIsSaidInWholeMinutes() {
        assertEquals(6, Pace.minutes(4, null)) // 4 × 90 s
        assertEquals(2, Pace.minutes(4, 30f))
        assertEquals(1, Pace.minutes(1, 20f))
        assertEquals(0, Pace.minutes(0, 60f))
    }

    // ---- Missed days

    @Test
    fun aKhatmaLeftUnreadTheDayItBeganMissesNothing() {
        // Begun late at night and opened the next day (tester 218 #76): no day missed, no catching up.
        val k = Plans.finishBy(day, day + 29)
        assertEquals(0, Gaps.missedDays(k, day + 1))
        assertNull(Gaps.question(k, day + 1))
        assertFalse(k.portion(day + 1).catchUp)
        // Read the next day, it stays so.
        val read = k.read(5, day + 1)
        assertFalse(read.portion(day + 1).catchUp)
        assertEquals(0, Gaps.missedDays(read, day + 2))
        // A day after that, unread, is missed as usual.
        assertEquals(1, Gaps.missedDays(k, day + 2))
    }

    @Test
    fun missedDaysAskOnceWhatToDo() {
        val k = Plans.finishBy(day, day + 29).read(21, day) // day one read, then three days missed
        val today = day + 4
        assertEquals(3, Gaps.missedDays(k, today))
        val gap = Gaps.question(k, today)!!
        assertEquals(3, gap.days)
        assertEquals(day + 29 + 3, gap.extendTo)
        assertTrue(!gap.long)
        // Answered: not asked again for these days.
        assertNull(Gaps.question(Gaps.spread(k, today), today))
        assertNull(Gaps.question(Gaps.spread(k, today), today + 1))
    }

    @Test
    fun addingTheDaysGoesOnAtTheUsualPortion() {
        val k = Plans.finishBy(day, day + 29).read(21, day)
        val today = day + 4
        val gap = Gaps.question(k, today)!!
        val longer = Gaps.extend(k, gap, today)
        assertEquals(day + 32, longer.targetDay)
        assertEquals(21, longer.portion(today).goal)
        // The spread answer says the rise only: 23 pages a day against the 21 of the longer plan.
        assertEquals(23, gap.spreadPace)
        assertEquals(2, gap.spreadMore)
        assertTrue(!longer.portion(today).catchUp)
        assertNull(Gaps.question(longer, today))
    }

    @Test
    fun aLongAbsenceIsSaidSo() {
        val k = Plans.finishBy(day, day + 59).read(11, day)
        assertTrue(Gaps.question(k, day + 9)!!.long)
    }

    @Test
    fun noQuestionWithoutAGapOrOnceReadingHasBegun() {
        val k = Plans.finishBy(day, day + 29).read(21, day)
        assertNull(Gaps.question(k.read(21, day + 1), day + 2)) // nothing missed
        assertNull(Gaps.question(k.read(3, day + 4), day + 4)) // reading again today
        assertNull(Gaps.question(Plans.dailyPortion(day, 10).read(10, day), day + 4)) // the end just moves
    }

    // ---- Streaks forgive a day a week

    @Test
    fun oneMissedDayDoesNotUndoTheStreak() {
        var k = Plans.dailyPortion(day, pace = 5)
        for (d in 0L..5L) k = k.read(5, day + d)
        // day + 6 missed, then two more days.
        k = k.read(5, day + 7).read(5, day + 8)
        assertEquals(8, k.streak(day + 8))
        assertEquals(8, k.longestStreak())
    }

    @Test
    fun whileTodayIsStillToBeReadYesterdaysMissIsForgiven() {
        var k = Plans.dailyPortion(day, pace = 5)
        for (d in 0L..3L) k = k.read(5, day + d)
        assertEquals(4, k.streak(day + 5)) // day + 4 missed, day + 5 not read yet
    }

    @Test
    fun butOnlyOneInAWeek() {
        var k = Plans.dailyPortion(day, pace = 5)
        k = k.read(5, day).read(5, day + 2).read(5, day + 4) // two misses three days apart
        assertEquals(2, k.streak(day + 4))
        assertEquals(2, k.longestStreak())
    }

    @Test
    fun twoMissedDaysInARowEndIt() {
        var k = Plans.dailyPortion(day, pace = 5)
        k = k.read(5, day).read(5, day + 1).read(5, day + 4)
        assertEquals(1, k.streak(day + 4))
    }

    // ---- When the reader reads

    private val times = DayTimes(fajr = 300, sunrise = 380, dhuhr = 720, asr = 930, maghrib = 1060, isha = 1140)

    @Test
    fun readingAgainSoonIsTheSameSession() {
        var t = Habits.record(emptyMap(), day, 600)
        t = Habits.record(t, day, 620)
        t = Habits.record(t, day, 700)
        assertEquals(listOf(600, 700), t[day])
        // Two weeks on, the old days are let go.
        assertEquals(setOf(day + 14), Habits.record(t, day + 14, 600).keys)
    }

    @Test
    fun theReminderCanMoveToWhenTheReaderReads() {
        val settings = Settings(sittings = false, reminders = true)
        val t = (1L..7L).associate { day - it to listOf(1290 + (it % 3).toInt() * 5) } // about 21:30 every night
        val hint = Habits.hint(settings, times, t, day, answered = null)
        assertEquals(Habits.Hint.MoveReminder(1275), hint) // 21:15
        assertNull(Habits.hint(settings, times, t, day, answered = day - 3))
        assertNull(Habits.hint(settings.copy(reminders = false), times, t, day, answered = null))
    }

    @Test
    fun aSittingNeverKeptCanBeDropped() {
        val settings = Settings(sittings = true)
        // Reading after Fajr, Asr and Isha; never after Dhuhr or Maghrib.
        val t = (1L..6L).associate { day - it to listOf(330, 960, 1200) }
        assertEquals(Habits.Hint.DropSitting(Prayer.Dhuhr), Habits.hint(settings, times, t, day, answered = null))
        // Too few days to tell.
        assertNull(Habits.hint(settings, times, t.filterKeys { it > day - 4 }, day, answered = null))
    }

    @Test
    fun theLastPageCountsAfterLongEnoughOnIt() {
        assertEquals(0, Pace.pagesStayed(19f, null))
        assertEquals(1, Pace.pagesStayed(20f, null))
        assertEquals(1, Pace.pagesStayed(300f, null)) // one page on screen, one page counted
        // A slow reader: half their usual minute and a half.
        assertEquals(0, Pace.pagesStayed(40f, 90f))
        assertEquals(1, Pace.pagesStayed(45f, 90f))
        // An open spread: each page needs its time.
        assertEquals(1, Pace.pagesStayed(30f, null, leaves = 2))
        assertEquals(2, Pace.pagesStayed(40f, null, leaves = 2))
    }
}
