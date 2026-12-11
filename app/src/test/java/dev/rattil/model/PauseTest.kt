package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseTest {
    private val d = 20_000L

    private fun Khatma.readPages(count: Int, day: Long): Khatma {
        var k = this
        repeat(count) { k = k.markRead(k.pagesDone + 1, day) }
        return k
    }

    @Test
    fun aFinishByPlanKeepsItsPaceAndFinishesLaterByTheDaysPaused() {
        val k = Plans.finishBy(d, d + 29, 1).readPages(20, d)
        val before = k.portion(d + 1).goal
        val paused = k.pauseFor(7, d + 1)
        assertEquals(k.targetDay + 7, paused.targetDay)
        assertEquals(Pause(d + 1, d + 7), paused.pause)
        // Nothing is asked during the break, and no reminder is due.
        for (day in d + 1..d + 7) {
            assertTrue(paused.pausedOn(day))
            assertTrue(paused.portion(day).waiting)
            assertFalse(Reminders.due(paused.portion(day), null, Prayer.Isha, 22 * 60))
        }
        // The day after, the same pace as before.
        assertFalse(paused.pausedOn(d + 8))
        assertEquals(before, paused.portion(d + 8).goal)
    }

    @Test
    fun whatIsReadDuringTheBreakStillCounts() {
        val k = Plans.dailyPortion(d, pace = 10).pauseFor(3, d)
        val read = k.readPages(4, d + 1)
        assertEquals(4, read.pagesDone)
        assertEquals(4, read.log[d + 1])
    }

    @Test
    fun aDailyPortionKeepsItsPace() {
        val k = Plans.dailyPortion(d, pace = 10).readPages(10, d)
        val paused = k.pauseFor(3, d + 1)
        assertEquals(10, paused.portion(d + 4).goal)
        assertEquals(k.portion(d + 1).finishDay + 3, paused.portion(d + 4).finishDay)
    }

    @Test
    fun resumingEarlyGivesBackTheUnusedDays() {
        val k = Plans.finishBy(d, d + 29, 1).pauseFor(7, d + 1)
        val back = k.resume(d + 3)
        assertEquals(d + 29 + 2, back.targetDay)
        assertEquals(d + 3, back.planStart)
        assertFalse(back.portion(d + 3).waiting)
        assertEquals(Pause(d + 1, d + 2), back.pause)
        // Resumed on its first day: as if there had been no break.
        val same = k.resume(d + 1)
        assertNull(same.pause)
        assertEquals(d + 29, same.targetDay)
    }

    @Test
    fun aBreakDoesNotBreakAStreak() {
        var k = Plans.dailyPortion(d, pace = 2)
        for (day in d until d + 5) k = k.readPages(2, day)
        k = k.pauseFor(10, d + 5)
        for (day in d + 15 until d + 17) k = k.readPages(2, day)
        assertEquals(7, k.streak(d + 16))
        assertEquals(7, k.longestStreak())
        // During the break the streak stands.
        val during = Plans.dailyPortion(d, pace = 2).readPages(2, d).readPages(2, d + 1).pauseFor(5, d + 2)
        assertEquals(2, during.streak(d + 4))
    }

    @Test
    fun noMissedDaysQuestionAfterABreak() {
        val k = Plans.finishBy(d, d + 29, 1).readPages(20, d).pauseFor(5, d + 1)
        assertNull(Gaps.question(k, d + 6))
    }

    @Test
    fun overduePlanGoesOnAtItsPace() {
        val k = Plans.finishBy(d, d + 9, 1).readPages(30, d)
        val paused = k.pauseFor(3, d + 20)
        assertTrue(paused.targetDay > d + 23)
        assertTrue(paused.portion(d + 23).goal <= k.basePace + 1)
    }

    @Test
    fun notForARamadanSeries() {
        val k = Plans.finishBy(d, d + 29, 1).copy(series = Series(1, 1, d + 29))
        assertSame(k, k.pauseFor(3, d))
    }

    @Test
    fun theWelcomeSaysUntilWhen() {
        val k = Plans.dailyPortion(d, pace = 10).pauseFor(4, d)
        assertEquals(Welcome.Line.Paused(d + 3), Welcome.line(k, k.portion(d + 1), null, d + 1, d))
    }

    @Test
    fun homeOffersTheBreakOnlyToAReaderWhoIsBehind() {
        val k = Plans.finishBy(d, d + 29, 1).readPages(20, d)
        // On time: the break stays on the plan screen.
        assertFalse(k.breakOffered(d + 1))
        // Two days unread: Home's card offers it.
        assertTrue(k.breakOffered(d + 3))
        // Not once today's share is read, nor during a break, nor for a series.
        val read = k.readPages(k.portion(d + 3).goal, d + 3)
        assertFalse(read.breakOffered(d + 3))
        assertFalse(k.pauseFor(3, d + 3).breakOffered(d + 4))
        assertFalse(k.copy(series = Series(2, 1, d + 29)).breakOffered(d + 3))
    }

    @Test
    fun aDailyPortionWithMissedDaysIsOfferedTheBreak() {
        val k = Plans.dailyPortion(d, pace = 10).readPages(10, d)
        assertFalse(k.breakOffered(d + 1))
        assertTrue(k.breakOffered(d + 2))
    }
}
