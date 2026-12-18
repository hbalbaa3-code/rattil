package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class KhatmaTest {
    private val day0 = 20_000L

    private fun Khatma.readPages(count: Int, day: Long): Khatma {
        var k = this
        repeat(count) { k = k.markRead(k.pagesDone + 1, day) }
        return k
    }

    @Test
    fun thirtyDayPlanAsksForTwentyOnePagesADay() {
        val k = Plans.finishBy(day0, day0 + 29)
        val today = k.portion(day0)
        assertEquals(21, today.goal)
        assertEquals(1, today.firstPage)
        assertEquals(21, today.lastPage)
        assertEquals(0, today.read)
        assertEquals(day0 + 29, today.finishDay)
        assertEquals(30, today.daysLeft(day0))
        assertFalse(today.catchUp)
    }

    @Test
    fun readingForwardCountsTowardsToday() {
        val k = Plans.finishBy(day0, day0 + 29).readPages(21, day0)
        val today = k.portion(day0)
        assertEquals(21, k.pagesDone)
        assertEquals(21, today.read)
        assertTrue(today.done)
        assertEquals(mapOf(day0 to 21), k.log)
    }

    @Test
    fun todaysPortionStaysFixedWhileReading() {
        val k = Plans.finishBy(day0, day0 + 29).readPages(10, day0)
        val today = k.portion(day0)
        assertEquals(1, today.firstPage)
        assertEquals(21, today.lastPage)
        assertEquals(10, today.read)
    }

    @Test
    fun nextDayStartsWhereYesterdayEnded() {
        val k = Plans.finishBy(day0, day0 + 29).readPages(21, day0)
        val tomorrow = k.portion(day0 + 1)
        assertEquals(22, tomorrow.firstPage)
        assertEquals(0, tomorrow.read)
        assertEquals(21, tomorrow.goal) // ceil(583 / 29)
    }

    @Test
    fun missedDaysAreSpreadOverTheDaysLeft() {
        val k = Plans.finishBy(day0, day0 + 59) // 11 pages a day
        assertEquals(11, k.basePace)
        val later = k.portion(day0 + 10) // nothing read for 10 days
        assertEquals(13, later.goal) // ceil(604 / 50)
        assertTrue(later.catchUp)
        assertEquals(day0 + 59, later.finishDay)
    }

    @Test
    fun overdueFinishByFallsBackToItsPace() {
        val k = Plans.finishBy(day0, day0 + 1).readPages(4, day0)
        val late = k.portion(day0 + 5)
        assertTrue(late.overdue)
        assertEquals(k.basePace, late.goal)
        assertFalse(late.catchUp)
        assertEquals(day0 + 6, late.finishDay) // 600 pages at 302 a day
    }

    @Test
    fun dailyPortionMovesTheFinishDateInstead() {
        val k = Plans.dailyPortion(day0, 20)
        assertEquals(day0 + 30, k.portion(day0).finishDay) // ceil(604 / 20) = 31 days
        val missed = k.portion(day0 + 1)
        assertEquals(20, missed.goal)
        assertEquals(day0 + 31, missed.finishDay)
    }

    @Test
    fun onlyTheNextUnreadPageCounts() {
        val k = Plans.finishBy(day0, day0 + 29)
        assertSame(k, k.markRead(50, day0))
        assertSame(k, k.markRead(0, day0))
        assertEquals(1, k.markRead(1, day0).pagesDone)
    }

    @Test
    fun movingForwardCountsAsReadToday() {
        val k = Plans.finishBy(day0, day0 + 29).moveTo(31, day0)
        assertEquals(30, k.pagesDone)
        assertEquals(31, k.nextPage)
        assertEquals(30, k.portion(day0).read)
    }

    @Test
    fun movingBackwardCountsOnlyWhatIsLeftOfToday() {
        val day1 = day0 + 1
        val k = Plans.finishBy(day0, day0 + 29).readPages(21, day0).readPages(10, day1)
        val partly = k.moveTo(25, day1)
        assertEquals(24, partly.pagesDone)
        assertEquals(3, partly.portion(day1).read)

        val beforeToday = k.moveTo(15, day1)
        assertEquals(14, beforeToday.pagesDone)
        assertEquals(0, beforeToday.portion(day1).read)
        assertEquals(mapOf(day0 to 21), beforeToday.log)
    }

    @Test
    fun replanKeepsProgressAndStartDay() {
        val k = Plans.finishBy(day0, day0 + 29).readPages(21, day0)
        val re = k.replan(PlanMode.DailyPortion, day0, 10, day0 + 3)
        assertEquals(21, re.pagesDone)
        assertEquals(day0, re.startedOn)
        assertEquals(10, re.portion(day0 + 3).goal)
    }

    @Test
    fun startingMidwayPlansOnlyTheRest() {
        val k = Plans.finishBy(day0, day0 + 9, fromPage = 505)
        assertEquals(504, k.pagesDone)
        assertEquals(10, k.portion(day0).goal) // 100 pages over 10 days
    }

    @Test
    fun lastPageCompletesTheKhatma() {
        val k = Plans.dailyPortion(day0, 20).moveTo(TOTAL_PAGES, day0)
        assertEquals(TOTAL_PAGES - 1, k.pagesDone)
        val done = k.markRead(TOTAL_PAGES, day0)
        assertTrue(done.isComplete)
        assertEquals(0, done.portion(day0 + 1).goal)
    }

    @Test
    fun todayReadOnPaperInOneTap() {
        val day = 20_000L
        val k = Plans.dailyPortion(day, pace = 20).readPages(5, day)
        val paper = k.readOnPaper(day)
        assertEquals(20, paper.pagesDone)
        assertTrue(paper.portion(day).done)
        assertTrue(day in paper.daysDone)
        assertEquals(20, paper.log[day])
        assertSame(paper, paper.readOnPaper(day)) // already done: nothing more
        // Never onto the last page itself: the Khatma is sealed in the reader.
        val nearEnd = Plans.dailyPortion(day, pace = 20, fromPage = 595)
        assertEquals(TOTAL_PAGES - 1, nearEnd.readOnPaper(day).pagesDone)
        // A plan that has not begun asks nothing.
        val waiting = Plans.finishBy(day + 5, day + 30)
        assertSame(waiting, waiting.readOnPaper(day))
    }

    @Test
    fun aFinishDateNeverGivesMoreDaysThanPagesLeft() {
        // Page 600 with a month to go: five pages, one a day, ending on the fifth day.
        val k = Plans.finishBy(100L, 129L, 600)
        assertEquals(104L, k.targetDay)
        assertEquals(1, k.pace)
        // Enough pages for the days asked: the date is kept.
        assertEquals(129L, Plans.finishBy(100L, 129L, 1).targetDay)
        // Today only, on the last page.
        assertEquals(100L, Plans.finishBy(100L, 129L, 604).targetDay)
    }

    @Test
    fun aQuickLastTurnStillLetsTheKhatmaBeSealed() {
        // Page 603 flicked past onto 604: it never counted, and the seal stayed out of reach (R206-06).
        val k = Plans.finishBy(day0, day0 + 29).readPages(TOTAL_PAGES - 2, day0)
        assertEquals(TOTAL_PAGES, k.readToEnd(TOTAL_PAGES - 1, day0).pagesDone)
        // Every page read but the last: only the last is left to count.
        assertEquals(TOTAL_PAGES, k.readPages(1, day0).readToEnd(TOTAL_PAGES, day0).pagesDone)
        // An open spread (601-602 to 603-604): all four from the spread turned on from.
        val spread = Plans.finishBy(day0, day0 + 29).readPages(TOTAL_PAGES - 4, day0)
        assertEquals(TOTAL_PAGES, spread.readToEnd(TOTAL_PAGES - 3, day0).pagesDone)
    }

    @Test
    fun turningPastTheEndCountsNothingWithPagesUnreadBeforeIt() {
        val k = Plans.finishBy(day0, day0 + 29).readPages(TOTAL_PAGES - 3, day0)
        assertSame(k, k.readToEnd(TOTAL_PAGES - 1, day0))
    }
}
