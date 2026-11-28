package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestonesTest {
    private val starts = listOf(
        1, 22, 42, 62, 82, 102, 121, 142, 162, 182, 201, 222, 242, 262, 282,
        302, 322, 342, 362, 382, 402, 422, 442, 462, 482, 502, 522, 542, 562, 582,
    )
    private val day = 20_000L

    /** Reads [pages] pages on [day], one turn at a time, as the reader does. */
    private fun Khatma.read(pages: Int, day: Long): Khatma {
        var k = this
        repeat(pages) { k = k.markRead(k.pagesDone + 1, day) }
        return k
    }

    @Test
    fun aDayWithItsWholePortionReadCountsTowardsTheStreak() {
        val k = Plans.dailyPortion(day, pace = 5).read(5, day)
        assertTrue(day in k.daysDone)
        assertEquals(1, k.streak(day))
    }

    @Test
    fun aDayNotFinishedYetDoesNotBreakTheStreakUntilItIsOver() {
        var k = Plans.dailyPortion(day, pace = 5)
        k = k.read(5, day).read(5, day + 1).read(2, day + 2)
        assertFalse(day + 2 in k.daysDone)
        assertEquals(2, k.streak(day + 2))
        assertEquals(0, k.streak(day + 4))
    }

    @Test
    fun movingBackBelowTheDaysPortionUndoesTheDay() {
        val k = Plans.dailyPortion(day, pace = 5).read(5, day).moveTo(3, day)
        assertFalse(day in k.daysDone)
    }

    @Test
    fun streakMomentsAreThreeDaysThenEveryWeek() {
        assertEquals(listOf(3, 7, 14, 21, 28), (1..30).filter(Milestones::isStreakMoment))
    }

    @Test
    fun juzFinishedOnlyWhenItsLastPageIsCrossed() {
        assertEquals(emptyList<Int>(), Milestones.juzFinished(starts, 0, 20))
        assertEquals(listOf(1), Milestones.juzFinished(starts, 20, 21))
        assertEquals(listOf(1, 2), Milestones.juzFinished(starts, 15, 45))
        // The last juz' ends the Khatma: that has its own ceremony.
        assertEquals(emptyList<Int>(), Milestones.juzFinished(starts, 590, 604))
    }

    @Test
    fun theDaysPortionIsAMoment() {
        val before = Plans.dailyPortion(day, pace = 5).read(4, day)
        val after = before.read(1, day)
        assertEquals(Milestone.DayDone, Milestones.reached(before, after, day, starts))
        assertNull(Milestones.reached(after, after, day, starts))
    }

    @Test
    fun aFinishedJuzOutranksTheDay() {
        val before = Plans.dailyPortion(day, pace = 21).read(20, day)
        val after = before.read(1, day)
        assertEquals(Milestone.JuzDone(1), Milestones.reached(before, after, day, starts))
    }

    @Test
    fun aStreakOutranksEverything() {
        var k = Plans.dailyPortion(day, pace = 7)
        k = k.read(7, day).read(7, day + 1)
        val before = k.read(6, day + 2)
        val after = before.read(1, day + 2)
        assertEquals(Milestone.Streak(3), Milestones.reached(before, after, day + 2, starts))
    }

    @Test
    fun nothingWhenReadingGoesBackOrTheKhatmaIsDone() {
        val k = Plans.dailyPortion(day, pace = 5).read(10, day)
        assertNull(Milestones.reached(k, k.moveTo(3, day), day, starts))
        val nearly = Plans.dailyPortion(day, pace = 604, fromPage = 600)
        assertNull(Milestones.reached(nearly, nearly.read(5, day), day, starts))
    }

    @Test
    fun storedKhatmasFromBeforeStreaksStillRead() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val old = json.decodeFromString<Khatma>(
            """{"mode":"DailyPortion","planStart":20000,"planStartDone":0,"targetDay":20100,"pace":5,"pagesDone":12}""",
        )
        assertEquals(emptySet<Long>(), old.daysDone)
        val record = json.decodeFromString<CompletedKhatma>("""{"startedOn":1,"finishedOn":30}""")
        assertEquals("", record.name)
        assertNull(record.seal)
    }
}
