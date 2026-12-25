package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reading past the day's portion (owner, 20 Dec 2026): the reader's stretches and Home's question. */
class AheadTest {
    private val day = 20_000L

    private fun Khatma.read(pages: Int, on: Long): Khatma {
        var k = this
        repeat(pages) { k = k.markRead(k.pagesDone + 1, on) }
        return k
    }

    private fun Khatma.readTo(page: Int, on: Long): Khatma = read(page - pagesDone, on)

    // 340 pages left over 17 days: 20 a day, the finish on day + 16.
    private fun byDate() = Plans.finishBy(day, day + 16, fromPage = 265)

    private fun byPace() = Plans.dailyPortion(day, 20, fromPage = 265)

    @Test
    fun aFinishDateAsksOnceTwoDaysAreRead() {
        val k = byDate().read(60, day)
        val offer = Ahead.question(k, day)!!
        assertEquals(40, offer.extra)
        assertFalse(offer.quarters)
        assertEquals(day + 16, offer.keepDate)
        assertEquals(18, offer.lighter) // 280 pages over the 16 days left
        assertEquals(20, offer.usual)
        assertEquals(day + 14, offer.sooner)
        assertEquals(2, offer.days)
        assertTrue(offer.dateFirst)
    }

    @Test
    fun keepingTheDateLeavesAFinishByPlanAsItIs() {
        val k = byDate().read(60, day)
        val kept = Ahead.keepDate(k, Ahead.question(k, day)!!, day)
        assertEquals(k.copy(aheadAnswered = DayMark(day, k.pagesDone)), kept)
        assertNull(Ahead.question(kept, day))
        assertEquals(18, kept.portion(day + 1).goal)
        assertEquals(day + 16, kept.portion(day + 1).finishDay)
    }

    @Test
    fun finishingSoonerKeepsTodayAsItWasRead() {
        val k = byDate().read(60, day)
        val before = k.portion(day)
        val sooner = Ahead.finishSooner(k, Ahead.question(k, day)!!, day)
        assertEquals(day + 14, sooner.targetDay)
        val today = sooner.portion(day)
        // Today keeps the portion it was read against: 20 pages, done, 60 read.
        assertEquals(before.goal, today.goal)
        assertEquals(before.lastPage, today.lastPage)
        assertEquals(60, today.read)
        assertTrue(today.done)
        assertFalse(today.catchUp)
        assertEquals(day + 14, today.finishDay)
        assertTrue(day in sooner.daysDone)
        // From tomorrow: the same 20 a day, ending two days sooner.
        val tomorrow = sooner.portion(day + 1)
        assertEquals(20, tomorrow.goal)
        assertFalse(tomorrow.catchUp)
        assertEquals(day + 14, tomorrow.finishDay)
        assertNull(Ahead.question(sooner, day))
        assertNull(Ahead.question(sooner, day + 1))
    }

    @Test
    fun readingOnAfterAnAnswerAsksAboutTheNewPagesOnly() {
        val k = byDate().read(60, day)
        val answered = Ahead.keepDate(k, Ahead.question(k, day)!!, day).read(25, day)
        val again = Ahead.question(answered, day)!!
        assertEquals(25, again.extra)
        assertEquals(day + 16, again.keepDate)
        // Too little to save a whole day: nothing asked.
        assertNull(Ahead.question(Ahead.finishSooner(k, Ahead.question(k, day)!!, day).read(5, day), day))
    }

    @Test
    fun lessThanADaysWorthAsksNothing() {
        assertNull(Ahead.question(byDate().read(25, day), day))
        assertNull(Ahead.question(byDate().read(20, day), day)) // just the portion
        assertNull(Ahead.question(byDate().read(5, day), day)) // not yet done
        assertNull(Ahead.question(byPace().read(35, day), day))
    }

    @Test
    fun aDailyPaceOffersTheDateFirstTheOtherWay() {
        val k = byPace().read(60, day)
        val offer = Ahead.question(k, day)!!
        assertEquals(40, offer.extra)
        assertEquals(day + 16, offer.keepDate)
        assertEquals(day + 14, offer.sooner)
        assertEquals(2, offer.days)
        assertEquals(18, offer.lighter)
        assertEquals(20, offer.usual)
        assertFalse(offer.dateFirst)
        // Finishing sooner is what a daily pace does already.
        val sooner = Ahead.finishSooner(k, offer, day)
        assertEquals(k.copy(aheadAnswered = DayMark(day, k.pagesDone)), sooner)
        assertEquals(day + 14, sooner.portion(day + 1).finishDay)
        // Keeping the date: lighter days from tomorrow, today as it was read.
        val kept = Ahead.keepDate(k, offer, day)
        assertEquals(PlanMode.DailyPortion, kept.mode)
        assertEquals(18, kept.pace)
        assertEquals(20, kept.portion(day).goal)
        assertTrue(kept.portion(day).done)
        assertEquals(day + 16, kept.portion(day).finishDay)
        assertEquals(18, kept.portion(day + 1).goal)
        assertEquals(day + 16, kept.portion(day + 1).finishDay)
        assertNull(Ahead.question(kept, day))
    }

    @Test
    fun notForASeriesABreakAPlanPastItsDateOrOneNotBegun() {
        val read = byDate().read(60, day)
        assertNull(Ahead.question(read.copy(series = Series(2, 1, day + 30)), day))
        assertNull(Ahead.question(read.copy(series = Series(2, 1, day + 30, span = true)), day))
        assertNull(Ahead.question(Plans.finishBy(day - 30, day - 1, 265).read(60, day), day)) // overdue
        assertNull(Ahead.question(read.copy(pause = Pause(day, day + 2)), day))
        assertNull(Ahead.question(read.copy(planStart = day + 1), day))
        assertNull(Ahead.question(null, day))
        // The Khatma sealed: nothing to plan.
        assertNull(Ahead.question(Plans.dailyPortion(day, 5, fromPage = 590).read(15, day), day))
    }

    @Test
    fun theQuestionEndsWithTheReadingDay() {
        val k = byDate().read(60, day)
        assertNotNull(Ahead.question(k, day))
        assertNull(Ahead.question(k, day + 1))
    }

    @Test
    fun inQuartersEverythingCountsInQuarters() {
        // 8 quarters a day from the start; read 24 quarters today: 16 past the day, two days, but
        // keeping the date would still be 8 a day (216 over 29 days): no lighter days to offer.
        val k0 = Plans.dailyPortion(day, 20, fromPage = 1).copy(quarters = true)
        assertTrue(k0.inQuarters)
        assertEquals(8, k0.baseQuarters)
        assertNull(Ahead.question(k0.readTo(Quarters.endPage(24), day), day))
        // 48 read today: 40 past the day; keeping the date is 7 a day, finishing sooner five days early.
        val k = k0.readTo(Quarters.endPage(48), day)
        val offer = Ahead.question(k, day)!!
        assertTrue(offer.quarters)
        assertEquals(40, offer.extra)
        assertEquals(8, offer.usual)
        assertEquals(7, offer.lighter)
        assertEquals(day + 29, offer.keepDate)
        assertEquals(day + 24, offer.sooner)
        assertEquals(5, offer.days)
        val kept = Ahead.keepDate(k, offer, day)
        assertTrue(kept.inQuarters)
        assertEquals(8, kept.portion(day).quarters)
        assertTrue(kept.portion(day).done)
        assertTrue(kept.portion(day + 1).finishDay <= day + 29)
        // A finish date read in quarters: sooner keeps the day's quarters.
        val byDate = Plans.finishBy(day, day + 29, fromPage = 1).copy(quarters = true).readTo(Quarters.endPage(48), day)
        val o = Ahead.question(byDate, day)!!
        val sooner = Ahead.finishSooner(byDate, o, day)
        assertTrue(sooner.inQuarters)
        assertEquals(byDate.portion(day).quarters, sooner.portion(day).quarters)
        assertEquals(o.sooner, sooner.portion(day + 1).finishDay)
    }

    @Test
    fun aPaceInQuartersTurnsIntoPagesAndBack() {
        for (q in Quarters.MIN_A_DAY..60) assertEquals(q, PaceUnit.Quarter.countOf(PaceUnit.Quarter.pages(q)))
    }

    @Test
    fun aStretchIsTheSizeOfTheReadersSittings() {
        val p = byDate().portion(day) // 20 pages
        assertEquals(4, Ahead.stretch(p, p.sittings()))
        assertEquals(7, Ahead.stretch(p, p.sittings(listOf(Prayer.Fajr, Prayer.Asr, Prayer.Isha))))
        assertEquals(20, Ahead.stretch(p, null))
        val q = Plans.dailyPortion(day, 20, fromPage = 1).copy(quarters = true).portion(day) // 8 quarters
        assertEquals(2, Ahead.stretch(q, q.sittings()))
        assertEquals(8, Ahead.stretch(q, null))
    }

    @Test
    fun pagesPastTheDayAndWhereEachStretchEnds() {
        val k = byDate()
        assertEquals(0, Ahead.extra(k.read(19, day), day))
        assertEquals(0, Ahead.extra(k.read(20, day), day))
        assertEquals(9, Ahead.extra(k.read(29, day), day))
        assertEquals(0, Ahead.extra(k.read(29, day), day + 1))
        assertEquals(284 + 8, Ahead.stretchEnd(k.read(29, day), day, 2, 4))
        val q = Plans.dailyPortion(day, 20, fromPage = 1).copy(quarters = true)
        val read = q.readTo(Quarters.endPage(11), day)
        assertEquals(3, Ahead.extra(read, day))
        assertEquals(Quarters.endPage(12), Ahead.stretchEnd(read, day, 2, 2))
    }

    @Test
    fun aPlanMadeAnewKeepsNoDay() {
        val k = byDate().read(60, day)
        val sooner = Ahead.finishSooner(k, Ahead.question(k, day)!!, day)
        assertNotNull(sooner.kept)
        assertNull(sooner.replan(PlanMode.FinishBy, day + 20, 1, day).kept)
    }

    @Test
    fun lighterDaysAreAlwaysLighter() {
        // Tester, build 218: the "lighter" answer offered the day's own four quarters.
        val day = 20_000L
        for (days in listOf(10, 20, 29, 30, 45, 60)) for (extra in 1..40) for (q in listOf(false, true)) {
            var k = Plans.finishBy(day, day + days - 1).copy(quarters = q)
            val goal = k.portion(day).goal
            repeat(goal + extra) { k = k.markRead(k.pagesDone + 1, day) }
            val offer = Ahead.question(k, day) ?: continue
            assertTrue("$days days, $extra extra, quarters $q", offer.lighter < offer.usual)
        }
    }
}
