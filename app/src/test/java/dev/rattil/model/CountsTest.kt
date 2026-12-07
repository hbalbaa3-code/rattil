package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One unit for a share of the day, and the turn that is too quick to count (owner, 7 Dec 2026). */
class CountsTest {
    @Test
    fun aSittingInQuartersCountsWholeQuartersRead() {
        // Quarters 5 and 6, from the page quarter 5 begins on to the page quarter 6 ends on.
        val first = Quarters.startPage(5)
        val last = Quarters.endPage(6)
        fun after(pagesRead: Int) = Sitting(Slot.After(Prayer.Fajr), first, last, pagesRead, quarters = 2).count
        assertEquals(Count(0, 2, quarters = true), after(0))
        // Quarter 5 is whole once the page it ends on is read, not before.
        val endOf5 = Quarters.endPage(5) - first + 1
        assertEquals(0, after(endOf5 - 1).read)
        assertEquals(1, after(endOf5).read)
        assertEquals(Count(2, 2, quarters = true), after(last - first + 1))
    }

    @Test
    fun aSittingInPagesCountsPages() {
        assertEquals(Count(3, 7, quarters = false), Sitting(Prayer.Asr, 10, 16, 3).count)
    }

    @Test
    fun theDaysPortionCountsInItsOwnUnit() {
        val khatma = Plans.dailyPortion(0, 20, 1).copy(quarters = true)
        val portion = khatma.portion(0)
        assertTrue(portion.quarters > 0)
        val count = portion.count
        assertTrue(count.quarters)
        assertEquals(portion.quarters, count.goal)
        assertEquals(0, count.read)
        // Every page of the day read: every quarter of it read.
        val read = (portion.firstPage..portion.lastPage).fold(khatma) { k, page -> k.markRead(page, 0) }
        assertEquals(portion.quarters, read.portion(0).count.read)
        // In pages, pages.
        val pages = Plans.dailyPortion(0, 5, 1).copy(quarters = false).portion(0).count
        assertEquals(Count(0, 5, quarters = false), pages)
    }

    @Test
    fun quartersReadNeverLeaveTheShare() {
        assertEquals(0, Quarters.readOf(10, 2, 1))
        assertEquals(2, Quarters.readOf(10, 2, TOTAL_PAGES))
        assertEquals(0, Quarters.readOf(10, 0, TOTAL_PAGES))
    }

    @Test
    fun aQuickTurnMovesThePageButDoesNotReadIt() {
        assertFalse(Pace.turnCounts(0))
        assertFalse(Pace.turnCounts(Pace.MIN_TURN_MILLIS - 1))
        assertTrue(Pace.turnCounts(Pace.MIN_TURN_MILLIS))
        assertTrue(Pace.turnCounts(60_000))
        // Not timed (the reader opened where this could not be told): counted, as before.
        assertTrue(Pace.turnCounts(null))
    }
}
