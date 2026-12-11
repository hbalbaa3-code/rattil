package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RamadanTest {
    private fun day(iso: String) = LocalDate.parse(iso).toEpochDay()

    // Ramadan 1447 by Umm al-Qura: 18 February to 19 March 2026 (30 days).
    private val month = Ramadan.Month(1447, day("2026-02-18"), day("2026-03-19"))

    @Test
    fun findsTheRamadanUnderWayOrTheNext() {
        assertEquals(month, Ramadan.of(day("2026-01-10")))
        assertEquals(month, Ramadan.of(day("2026-03-01")))
        assertEquals(1448, Ramadan.of(day("2026-03-20"))!!.year)
        assertEquals(30, month.days)
    }

    @Test
    fun offersOneANightAsTheLastChoice() {
        assertEquals(listOf(1, 2, 3, 4, 5, 10), Ramadan.choices(month)) // not one a night
    }

    @Test
    fun setUpBeforeRamadanItWaitsAndAsksNothing() {
        val today = day("2026-02-01")
        val k = Ramadan.first(month, total = 2, today = today)
        assertEquals(month.first, k.planStart)
        assertEquals(day("2026-03-04"), k.targetDay) // fifteen days each
        val before = k.portion(today)
        assertTrue(before.waiting)
        assertFalse(before.done)
        assertEquals(0, k.markRead(1, today).pagesDone) // reading before Ramadan does not count
        assertFalse(k.portion(month.first).waiting)
        assertEquals(41, k.portion(month.first).goal) // 604 over 15 days
    }

    @Test
    fun sealingOneStartsTheNextTheFollowingDay() {
        val k = Ramadan.first(month, total = 2, today = month.first)
        val sealedOn = day("2026-03-04")
        val next = Ramadan.next(k, sealedOn)!!
        assertEquals(Series(2, 2, month.last), next.series)
        assertEquals(sealedOn + 1, next.planStart)
        assertEquals(month.last, next.targetDay)
        assertTrue(next.portion(sealedOn).waiting) // the rest of tonight is rest
        assertNull(Ramadan.next(next, month.last))
    }

    @Test
    fun oneANightIsAWholeMushafEachDay() {
        val k = Ramadan.first(month, total = 30, today = month.first)
        assertEquals(month.first, k.targetDay)
        assertEquals(604, k.portion(month.first).goal)
        val second = Ramadan.next(k, month.first)!!
        assertEquals(month.first + 1, second.targetDay)
    }

    @Test
    fun startedMidRamadanItSharesWhatIsLeft() {
        val today = day("2026-03-05") // fifteen days left
        val k = Ramadan.first(month, total = 3, today = today)
        assertEquals(today + 4, k.targetDay)
    }

    @Test
    fun resizingMovesTheCurrentFinish() {
        val k = Ramadan.first(month, total = 1, today = month.first)
        val three = Ramadan.resize(k, 3, month.first)
        assertEquals(3, three.series!!.total)
        assertEquals(month.first + 9, three.targetDay)
    }

    @Test
    fun paceUnitsAreTheMushafsAverage() {
        assertEquals(20, PaceUnit.Juz.pages(1))
        assertEquals(10, PaceUnit.Hizb.pages(1))
        assertEquals(3, PaceUnit.Quarter.pages(1))
        assertEquals(5, PaceUnit.Quarter.pages(2))
        assertEquals(2, PaceUnit.Hizb.countOf(20))
    }

    @Test
    fun theLongestRunOfWholeDays() {
        val k = Plans.dailyPortion(100, 5).copy(daysDone = setOf(100, 101, 102, 105, 106))
        assertEquals(3, k.longestStreak())
    }

    @Test
    fun theRecordLooksBackOverWhatWasKept() {
        assertNull(readingRecord(emptyList()))
        val r = readingRecord(listOf(CompletedKhatma(0, 29), CompletedKhatma(100, 159, daysRead = 55, longestStreak = 21)))!!
        assertEquals(ReadingRecord(khatmas = 2, pages = 2 * TOTAL_PAGES, averageDays = 45, daysRead = 55, longestStreak = 21), r)
        assertEquals(null, readingRecord(listOf(CompletedKhatma(0, 29)))!!.daysRead)
    }

    @Test
    fun changingTheCountOfTheFirstKhatmaKeepsItsDays() {
        val month = Ramadan.of(LocalDate.of(2027, 2, 10).toEpochDay())!!
        val start = month.first
        var k = Ramadan.first(month, 1, start)
        for (d in 0L..2L) {
            repeat(k.portion(start + d).goal) { k = k.markRead(k.pagesDone + 1, start + d) }
        }
        val edited = Ramadan.edit(k, month, 3, start + 3, k.nextPage)
        assertEquals(3, edited.series!!.total)
        assertEquals(1, edited.series!!.number)
        assertEquals(k.log, edited.log)
        assertEquals(k.daysDone, edited.daysDone)
        assertEquals(k.pagesDone, edited.pagesDone)
        // A new place given on the plan screen is taken.
        assertEquals(301, Ramadan.edit(k, month, 3, start + 3, 301).nextPage)
    }

    @Test
    fun theMonthMovesADayWhereTheMoonIsSightedApart() {
        val later = Ramadan.of(day("2026-01-10"), shift = 1)!!
        assertEquals(month.first + 1, later.first)
        assertEquals(month.last + 1, later.last)
        assertEquals(month.first - 1, Ramadan.of(day("2026-01-10"), shift = -1)!!.first)
        // Umm al-Qura's last day, a day later here: still Ramadan, not yet the next one.
        assertEquals(later, Ramadan.of(month.last + 1, shift = 1))
        assertEquals(1, Ramadan.of(day("2026-01-10"), shift = 5)!!.first - month.first) // a day at most
    }

    @Test
    fun aMovedMonthMovesTheSeriesEnd() {
        val k = Ramadan.first(month, 2, month.first)
        val later = Ramadan.of(month.first, shift = 1)!!
        val edited = Ramadan.edit(k, later, 2, month.first + 1, k.nextPage)
        assertEquals(later.last, edited.series!!.endDay)
    }

    // ---- Set ahead from the middle of Sha'ban (owner, 11 Dec 2026: "It goes on, Ramadan's waits").

    private val underWay = Plans.finishBy(day("2026-01-20"), day("2026-03-30"))
        .copy(pagesDone = 300, log = mapOf(day("2026-01-20") to 300), daysDone = setOf(day("2026-01-20")), intention = "للوالدين")

    private fun ahead(khatma: Khatma?, total: Int = 2) =
        AppState(khatma = khatma, lastPage = 300, ramadanAhead = RamadanAhead(1447, total, quarters = true))

    @Test
    fun theMonthOfAYear() {
        assertEquals(month, Ramadan.ofYear(1447))
        assertEquals(month.first + 1, Ramadan.ofYear(1447, shift = 1)!!.first)
    }

    @Test
    fun offeredAheadFromTheMiddleOfShaban() {
        assertNull(Ramadan.ahead(day("2026-02-02")))
        assertEquals(month, Ramadan.ahead(day("2026-02-03"))) // fifteen days before
        assertEquals(month, Ramadan.ahead(day("2026-02-17"))) // its eve
        assertNull("during Ramadan its plan is set as always", Ramadan.ahead(month.first))
        assertNull(Ramadan.ahead(day("2026-03-20")))
    }

    @Test
    fun nothingSetAheadNothingChanges() {
        val s = AppState(khatma = underWay)
        assertTrue(s === Ramadan.settle(s, month.first))
    }

    @Test
    fun theKhatmaUnderWayGoesOnUntilRamadan() {
        val s = ahead(underWay)
        assertTrue(s === Ramadan.settle(s, day("2026-02-10")))
        assertTrue(s === Ramadan.settle(s, month.first - 1))
    }

    @Test
    fun onItsFirstDayTheKhatmaCarriesOnAsRamadansFirst() {
        val s = Ramadan.settle(ahead(underWay), month.first)
        val k = s.khatma!!
        assertNull(s.ramadanAhead)
        assertEquals(Series(2, 1, month.last), k.series)
        assertEquals(month.first, k.planStart)
        assertEquals(month.first + 14, k.targetDay) // fifteen days each
        assertEquals(300, k.pagesDone) // nothing read is lost
        assertEquals(301, k.nextPage)
        assertEquals(underWay.log, k.log)
        assertEquals(underWay.daysDone, k.daysDone)
        assertEquals(underWay.startedOn, k.startedOn)
        assertEquals("للوالدين", k.intention)
        assertTrue(k.quarters)
        assertEquals("Home's Mushaf row stays where reading stopped", 300, s.lastPage)
        assertFalse(k.portion(month.first).waiting)
        // Sealing it starts the second the following day.
        val second = Ramadan.next(k, month.first + 10)!!
        assertEquals(Series(2, 2, month.last), second.series)
        assertEquals(month.first + 11, second.planStart)
    }

    @Test
    fun openedLateInRamadanItBeginsThatDay() {
        val k = Ramadan.settle(ahead(underWay), month.first + 3).khatma!!
        assertEquals(month.first + 3, k.planStart)
        assertEquals(300, k.pagesDone)
    }

    @Test
    fun withNoKhatmaUnderWayItBeginsAtOnceAndWaits() {
        val today = day("2026-02-10")
        for (before in listOf(null, underWay.copy(pagesDone = TOTAL_PAGES))) {
            val s = Ramadan.settle(ahead(before, total = 1), today)
            val k = s.khatma!!
            assertNull(s.ramadanAhead)
            assertEquals(month.first, k.planStart)
            assertEquals(0, k.pagesDone)
            assertEquals(Series(1, 1, month.last), k.series)
            assertTrue(k.portion(today).waiting)
            assertEquals(1, s.lastPage)
        }
    }

    @Test
    fun theMonthAsTheReaderSightsIt() {
        val s = ahead(underWay).let { it.copy(settings = it.settings.copy(hijriShift = 1)) }
        assertTrue("a day later where the moon is seen later", s === Ramadan.settle(s, month.first))
        assertEquals(month.first + 1, Ramadan.settle(s, month.first + 1).khatma!!.planStart)
    }

    @Test
    fun aMonthGoneByUnopenedIsLetGo() {
        val s = Ramadan.settle(ahead(underWay), month.last + 1)
        assertNull(s.ramadanAhead)
        assertEquals(underWay, s.khatma)
    }
}
