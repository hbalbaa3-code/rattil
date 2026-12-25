package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ribbon of where the reader stopped (owner, 25 Dec 2026; build 220). */
class RibbonTest {
    private val hand = Ribbon(page = 50, surah = 2, ayah = 286)
    private val page = Ribbon(page = 50)

    private fun portion(first: Int, last: Int, read: Int) =
        DayPortion(firstPage = first, lastPage = last, goal = last - first + 1, read = read, finishDay = 0L, overdue = false, catchUp = false)

    @Test
    fun aRibbonIsStoredAndReadBack() {
        assertEquals(hand, Ribbon.decode(hand.encode()))
        assertEquals(page, Ribbon.decode(page.encode()))
        assertTrue(hand.byHand)
        assertFalse(page.byHand)
    }

    @Test
    fun anythingElseReadsAsNoRibbon() {
        for (text in listOf(null, "", "50", "50:2", "x:2:3", "0:0:0", "605:0:0", "50:115:1", "50:2:0", "50:0:3", "50:2:3:4", "50:-1:-1")) {
            assertNull(text, Ribbon.decode(text))
        }
    }

    @Test
    fun oneRibbonOnlyANewOneTakesItsPlace() {
        assertEquals(hand, Ribbon.toggle(null, 50, 2, 286))
        assertEquals(Ribbon(51, 3, 1), Ribbon.toggle(hand, 51, 3, 1))
        // A page's own mark gives way to a hand ribbon, on that page or another.
        assertEquals(Ribbon(50, 2, 285), Ribbon.toggle(page, 50, 2, 285))
    }

    @Test
    fun onTheAyahThatHasItTheRibbonComesOff() {
        assertNull(Ribbon.toggle(hand, 50, 2, 286))
        assertTrue(hand.on(2, 286))
        assertFalse(hand.on(2, 285))
        assertFalse(page.on(0, 0))
    }

    @Test
    fun readingPastItsPageClearsIt() {
        assertNull(Ribbon.afterTurn(hand, from = 50, to = 51, leaves = 1, read = true))
        assertNull(Ribbon.afterTurn(page, from = 50, to = 51, leaves = 1, read = true))
        // An open spread turned on reads both its pages.
        assertNull(Ribbon.afterTurn(Ribbon(51, 2, 290), from = 50, to = 52, leaves = 2, read = true))
    }

    @Test
    fun aFlickATurnBackOrAnotherPageLeavesIt() {
        assertEquals(hand, Ribbon.afterTurn(hand, from = 50, to = 51, leaves = 1, read = false))
        assertEquals(hand, Ribbon.afterTurn(hand, from = 50, to = 49, leaves = 1, read = true))
        assertEquals(hand, Ribbon.afterTurn(hand, from = 48, to = 49, leaves = 1, read = true))
        assertEquals(hand, Ribbon.afterTurn(hand, from = 49, to = 50, leaves = 1, read = true))
        // A jump (the index, a search) is no reading past it.
        assertEquals(hand, Ribbon.afterTurn(hand, from = 50, to = 60, leaves = 1, read = true))
        assertNull(Ribbon.afterTurn(null, from = 50, to = 51, leaves = 1, read = true))
    }

    @Test
    fun partwayThroughASittingIsInOneBegunAndNotFinished() {
        val day = portion(41, 60, read = 12)
        val sittings = listOf(
            Sitting(Prayer.Fajr, 41, 50, read = 10),
            Sitting(Prayer.Dhuhr, 51, 55, read = 2),
            Sitting(Prayer.Asr, 56, 60, read = 0),
        )
        assertTrue(Ribbon.midSitting(day, sittings, 53))
        // The first sitting is done; the third not begun; outside today's portion.
        assertFalse(Ribbon.midSitting(day, sittings, 45))
        assertFalse(Ribbon.midSitting(day, sittings, 58))
        assertFalse(Ribbon.midSitting(day, sittings, 61))
        assertFalse(Ribbon.midSitting(day, sittings, 40))
    }

    @Test
    fun withNoSittingsTheDaysPortionIsTheSitting() {
        assertTrue(Ribbon.midSitting(portion(41, 60, read = 3), null, 44))
        assertFalse(Ribbon.midSitting(portion(41, 60, read = 0), null, 41))
        assertFalse(Ribbon.midSitting(portion(41, 60, read = 20), null, 60))
        assertFalse(Ribbon.midSitting(portion(41, 60, read = 3).copy(waiting = true), null, 44))
        assertFalse(Ribbon.midSitting(null, null, 44))
    }

    @Test
    fun leavingMidSittingMarksThePageUnlessAHandRibbonIsSet() {
        assertEquals(Ribbon(53), Ribbon.onLeave(null, 53, mid = true))
        assertEquals(Ribbon(53), Ribbon.onLeave(Ribbon(40), 53, mid = true))
        assertEquals(hand, Ribbon.onLeave(hand, 53, mid = true))
        assertEquals(hand, Ribbon.onLeave(hand, 53, mid = false))
        // Left at a sitting's end, or outside the day's reading: the page's old mark goes.
        assertNull(Ribbon.onLeave(Ribbon(40), 53, mid = false))
        assertNull(Ribbon.onLeave(null, 53, mid = false))
    }

    @Test
    fun thePageAHandRibbonIsOnIsNotCountedOnTheWayOut() {
        assertTrue(Ribbon.keepsUnread(hand, 50))
        assertFalse(Ribbon.keepsUnread(hand, 51))
        assertFalse(Ribbon.keepsUnread(page, 50))
        assertFalse(Ribbon.keepsUnread(null, 50))
    }

    @Test
    fun goingOnOpensOnTheRibbon() {
        assertEquals(hand, Ribbon.opening(hand, page = 51, nextPage = 51, lastPage = 52))
        assertEquals(hand, Ribbon.opening(hand, page = 52, nextPage = 51, lastPage = 52))
        assertEquals(hand, Ribbon.opening(hand, page = 52, nextPage = null, lastPage = 52))
        // A page picked in the index, or opened for its own sake, opens as asked.
        assertNull(Ribbon.opening(hand, page = 300, nextPage = 51, lastPage = 52))
        assertNull(Ribbon.opening(null, page = 51, nextPage = 51, lastPage = 52))
    }

    @Test
    fun aPagesOwnMarkLeadsOnlyWhileTheKhatmasPlaceIsNearIt() {
        // Left partway down page 50, which was counted on the way out: the place is 51.
        assertEquals(page, Ribbon.opening(page, page = 51, nextPage = 51, lastPage = 50))
        assertEquals(page, Ribbon.opening(page, page = 50, nextPage = 50, lastPage = 50))
        // The place has moved on, or back before it, or there is no Khatma: as asked.
        assertNull(Ribbon.opening(page, page = 81, nextPage = 50 + Ribbon.AUTO_REACH + 1, lastPage = 81))
        assertNull(Ribbon.opening(page, page = 40, nextPage = 40, lastPage = 40))
        assertNull(Ribbon.opening(page, page = 50, nextPage = null, lastPage = 50))
        // A hand ribbon is the reader's own word: it leads wherever it is.
        assertEquals(hand, Ribbon.opening(hand, page = 300, nextPage = 300, lastPage = 300))
    }
}
