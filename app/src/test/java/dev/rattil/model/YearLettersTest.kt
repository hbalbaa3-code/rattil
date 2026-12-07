package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.chrono.HijrahDate

/** The year's letter: its figures, from the logs alone, and when Home offers it. */
class YearLettersTest {
    private fun day(year: Int, month: Int, d: Int) = LocalDate.from(HijrahDate.of(year, month, d)).toEpochDay()

    private val ramadan1447 = (1..10).associate { day(1447, 9, it) to 20 }
    private val shawwal1447 = mapOf(day(1447, 10, 3) to 5, day(1447, 10, 5) to 5)
    private val sealed = CompletedKhatma(startedOn = day(1447, 8, 1), finishedOn = day(1447, 9, 10), log = ramadan1447)
    private val current = Plans.dailyPortion(day(1447, 10, 1), 5, 1).copy(log = shawwal1447 + mapOf(day(1448, 1, 2) to 3))

    @Test
    fun aYearIsToldByItsLogs() {
        val y = YearLetters.of(1447, listOf(sealed), current)!!
        assertEquals(1, y.khatmas)
        assertEquals(12, y.daysRead)
        assertEquals(10, y.longestRun)
        assertEquals(210, y.pages)
        assertEquals(9, y.dearestMonth)
        // Nothing read in a year: no letter.
        assertNull(YearLetters.of(1440, listOf(sealed), current))
    }

    @Test
    fun aDayReadInTwoKhatmasCountsOnce() {
        val other = CompletedKhatma(startedOn = day(1447, 9, 10), finishedOn = day(1447, 9, 20), log = mapOf(day(1447, 9, 10) to 4))
        val y = YearLetters.of(1447, listOf(sealed, other), null)!!
        assertEquals(10, y.daysRead)
        assertEquals(204, y.pages)
        // One month only: no "dearest" month to name.
        assertNull(y.dearestMonth)
    }

    @Test
    fun homeOffersTheLetterInMuharramOnce() {
        val muharram = day(1448, 1, 5)
        assertEquals(1447, YearLetters.due(muharram, 0, listOf(sealed), current))
        assertNull(YearLetters.due(muharram, 1447, listOf(sealed), current))
        assertNull(YearLetters.due(day(1448, 2, 5), 0, listOf(sealed), current))
        assertEquals(listOf(1447), YearLetters.ended(muharram, listOf(sealed), current))
    }
}
