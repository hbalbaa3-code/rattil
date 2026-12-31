package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ribbon of where the reader stopped (owner, 31 Dec 2026; build 225). */
class RibbonTest {
    private val hand = Ribbon(page = 50, surah = 2, ayah = 286)
    private val page = Ribbon(page = 50)

    private fun portion(first: Int, last: Int, read: Int) =
        DayPortion(firstPage = first, lastPage = last, goal = last - first + 1, read = read, finishDay = 0L, overdue = false, catchUp = false)

    private fun khatma(done: Int, quarters: Boolean = false, pace: Int = 20) = Khatma(
        mode = PlanMode.DailyPortion, planStart = DAY, planStartDone = done, targetDay = DAY + 30, pace = pace,
        pagesDone = done, startedOn = DAY, quarters = quarters,
    )

    /** Pages 41 to 60 today, 12 read: Fajr done, Dhuhr begun (53 is next), Asr not begun. */
    private val day = portion(41, 60, read = 12)
    private val sittings = listOf(
        Sitting(Prayer.Fajr, 41, 50, read = 10),
        Sitting(Prayer.Dhuhr, 51, 55, read = 2),
        Sitting(Prayer.Asr, 56, 60, read = 0),
    )

    @Test
    fun aRibbonIsStoredAndReadBack() {
        assertEquals(hand, Ribbon.decode(hand.encode()))
        assertEquals(page, Ribbon.decode(page.encode()))
        assertTrue(hand.byHand)
        assertFalse(page.byHand)
    }

    @Test
    fun anythingElseReadsAsNoRibbon() {
        for (text in listOf(null, "", "50", "50:2", "x:2:3", "0:0:0", "605:0:0", "50:115:1", "50:2:0", "50:0:3", "50:2:3:4", "50:-1:-1", "50:2:287")) {
            assertNull(text, Ribbon.decode(text))
        }
    }

    @Test
    fun oneRibbonOnlyANewOneTakesItsPlace() {
        assertEquals(hand, Ribbon.toggle(null, 50, 2, 286))
        assertEquals(Ribbon(51, 3, 1), Ribbon.toggle(hand, 51, 3, 1))
        // A page's own mark gives way to a hand ribbon.
        assertEquals(Ribbon(50, 2, 285), Ribbon.toggle(page, 50, 2, 285))
    }

    @Test
    fun onTheAyahThatHasItTheRibbonComesOff() {
        assertNull(Ribbon.toggle(hand, 50, 2, 286))
        // Held from the other page of an ayah over two pages, it is the same ayah.
        assertNull(Ribbon.toggle(hand, 49, 2, 286))
        assertTrue(hand.on(2, 286))
        assertFalse(hand.on(2, 285))
        assertFalse(page.on(0, 0))
    }

    @Test
    fun readingPastItClearsIt() {
        for (ribbon in listOf(hand, page)) {
            assertNull(Ribbon.afterTurn(ribbon, from = 50, to = 51, leaves = 1, read = true))
            // Its page flicked past, or gone on from the page after it in the index: read past all the same.
            assertNull(Ribbon.afterTurn(ribbon, from = 51, to = 52, leaves = 1, read = true))
        }
        // An open spread turned on reads both its pages.
        assertNull(Ribbon.afterTurn(Ribbon(51, 2, 290), from = 50, to = 52, leaves = 2, read = true))
    }

    @Test
    fun aFlickATurnBackAJumpOrAnotherPageLeavesIt() {
        assertEquals(hand, Ribbon.afterTurn(hand, from = 50, to = 51, leaves = 1, read = false))
        assertEquals(hand, Ribbon.afterTurn(hand, from = 50, to = 49, leaves = 1, read = true))
        assertEquals(hand, Ribbon.afterTurn(hand, from = 48, to = 49, leaves = 1, read = true))
        assertEquals(hand, Ribbon.afterTurn(hand, from = 49, to = 50, leaves = 1, read = true))
        assertEquals(hand, Ribbon.afterTurn(hand, from = 50, to = 60, leaves = 1, read = true))
        assertEquals(hand, Ribbon.afterTurn(hand, from = 300, to = 301, leaves = 1, read = true))
        assertNull(Ribbon.afterTurn(null, from = 50, to = 51, leaves = 1, read = true))
    }

    @Test
    fun partwayThroughASittingIsInOneBegunAndNotFinished() {
        assertTrue(Ribbon.midSitting(day, sittings, 53))
        // Looked back within the sitting: still in it.
        assertTrue(Ribbon.midSitting(day, sittings, 51))
        // Flicked ahead of the reading: nothing to go on from there.
        assertFalse(Ribbon.midSitting(day, sittings, 54))
        // The first sitting is done; the third not begun; outside today's portion.
        for (other in listOf(45, 58, 61, 40, 300)) assertFalse("$other", Ribbon.midSitting(day, sittings, other))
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
        assertEquals(Ribbon(53), Ribbon.onLeave(null, day, sittings, 53))
        assertEquals(Ribbon(53), Ribbon.onLeave(Ribbon(51), day, sittings, 53))
        assertEquals(hand, Ribbon.onLeave(hand, day, sittings, 53))
        assertEquals(hand, Ribbon.onLeave(hand, null, null, 300))
    }

    @Test
    fun aSittingDoneLeavesNoMark() {
        val done = portion(41, 60, read = 15)
        val after = listOf(sittings[0], sittings[1].copy(read = 5), sittings[2])
        assertNull(Ribbon.onLeave(null, done, after, 55))
        assertNull(Ribbon.onLeave(null, done, after, 56))
        // The mark that sitting had goes with it.
        assertNull(Ribbon.onLeave(Ribbon(53), done, after, 56))
        assertNull(Ribbon.onLeave(Ribbon(53), portion(41, 60, read = 20), null, 60))
        // No Khatma: nothing to be partway through.
        assertNull(Ribbon.onLeave(page, null, null, 50))
    }

    @Test
    fun lookingSomethingUpNeitherMarksNorClears() {
        assertNull(Ribbon.onLeave(null, day, sittings, 53, looking = true))
        assertEquals(Ribbon(53), Ribbon.onLeave(Ribbon(53), day, sittings, 300, looking = true))
        // Another page from the index leaves the mark of a sitting still open.
        assertEquals(Ribbon(53), Ribbon.onLeave(Ribbon(53), day, sittings, 300))
    }

    @Test
    fun yesterdaysMarkStaysUntilItIsReadPast() {
        // Opened the next morning on page 53, today's portion from 54, and left again at once.
        assertEquals(Ribbon(53), Ribbon.onLeave(Ribbon(53), portion(54, 73, read = 0), listOf(Sitting(Prayer.Fajr, 54, 60, read = 0)), 53))
    }

    @Test
    fun aHandRibbonLeadsWhereverItIs() {
        assertEquals(hand, Ribbon.leading(hand, khatma(50)))
        assertEquals(hand, Ribbon.leading(hand, khatma(300)))
        assertEquals(hand, Ribbon.leading(hand, null))
        assertNull(Ribbon.leading(null, khatma(50)))
    }

    @Test
    fun aPagesOwnMarkLeadsOnlyFromAtOrJustBehindTheKhatmasPlace() {
        assertEquals(page, Ribbon.leading(page, khatma(49)))
        // Counted on the way out: the place is 51, the page left on 50.
        assertEquals(page, Ribbon.leading(page, khatma(50)))
        assertNull(Ribbon.leading(page, khatma(50 + Ribbon.AUTO_REACH)))
        // The place is before it: never opened past pages still unread.
        assertNull(Ribbon.leading(page, khatma(40)))
        assertNull(Ribbon.leading(page, null))
    }

    @Test
    fun theSurahNamedIsTheAyahsOrThePlaces() {
        assertEquals(2, hand.surahIn(khatma(300)))
        assertNull(page.surahIn(khatma(49)))
        assertNull(page.surahIn(null))
        // Read in quarters, a page the next quarter begins partway down is named by that quarter.
        val inQuarters = (1..603).map { khatma(it, quarters = true) }.first { it.resumeAyah() != null }
        assertEquals(inQuarters.resumeSurah, Ribbon(inQuarters.pagesDone).surahIn(inQuarters))
    }

    private companion object {
        const val DAY = 20_800L
    }
}
