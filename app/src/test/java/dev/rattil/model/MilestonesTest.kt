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
        // The juz' finished with it is said on the same card (tester, build 218).
        assertEquals(Milestone.Streak(3, juz = 1), Milestones.reached(before, after, day + 2, starts))
    }

    @Test
    fun theStreakHadithComesAtTheFirstStreakAndEveryFourWeeks() {
        assertEquals(listOf(3, 28), (1..30).filter { Milestones.isStreakMoment(it) && Milestones.streakHadith(it) })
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

    @Test
    fun aJuzThatEndsPartwayDownAPageIsDoneOnlyWhenThatPageIsRead() {
        // Juz' 7 begins at 5:82, line 9 of page 121: juz' 6 ends on page 121, not 120.
        assertEquals(emptyList<Int>(), Milestones.juzFinished(starts, 119, 120))
        assertEquals(listOf(6), Milestones.juzFinished(starts, 120, 121))
        assertEquals(listOf(3), Milestones.juzFinished(starts, 61, 62))
        assertEquals(listOf(10), Milestones.juzFinished(starts, 200, 201))
        assertEquals(listOf(25), Milestones.juzFinished(starts, 501, 502))
        assertEquals(listOf(1), Milestones.juzFinished(starts, 20, 21)) // juz' 2 starts at the top of 22
    }

    @Test
    fun sharedJuzPagesMatchTheLayoutData() {
        // The first ayah of each juz' 2..30; a page is shared when the ayah before it ends there.
        val firsts = listOf(
            "2:142", "2:253", "3:93", "4:24", "4:148", "5:82", "6:111", "7:88", "8:41", "9:93",
            "11:6", "12:53", "15:1", "17:1", "18:75", "21:1", "23:1", "25:21", "27:56", "29:46",
            "33:31", "36:28", "39:32", "41:47", "46:1", "51:31", "58:1", "67:1", "78:1",
        )
        // ayat.txt: surah|ayah|page:line:words;page:line:words...
        val ayat = java.io.File("src/main/assets/ayat.txt").readLines().filter { it.isNotBlank() }.map { line ->
            val (s, a, rest) = line.split('|', limit = 3)
            "$s:$a" to rest.split(';').map { it.substringBefore(':').toInt() }
        }
        val at = ayat.withIndex().associate { (i, v) -> v.first to i }
        val shared = firsts.mapNotNull { key ->
            val i = at.getValue(key)
            val page = ayat[i].second.first()
            page.takeIf { ayat[i - 1].second.last() == it }
        }.toSet()
        assertEquals(SHARED_JUZ_PAGES, shared)
        assertEquals(starts.drop(1), firsts.map { ayat[at.getValue(it)].second.first() })
    }
}
