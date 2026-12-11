package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Two or more Khatmas by a date of the reader's own (owner, 11 Dec 2026). */
class SpansTest {
    private fun day(iso: String) = LocalDate.parse(iso).toEpochDay()

    private val today = day("2026-12-01")
    private val end = day("2026-12-30") // thirty days

    @Test
    fun oneKhatmaIsTheUsualPlan() {
        val k = Spans.first(today, end, total = 1)
        assertNull(k.series)
        assertEquals(end, k.targetDay)
        assertEquals(Plans.finishBy(today, end), k)
    }

    @Test
    fun twoThisMonthShareTheDaysEvenly() {
        val k = Spans.first(today, end, total = 2)
        assertEquals(Series(2, 1, end, span = true), k.series)
        assertEquals(today, k.planStart)
        assertEquals(today + 14, k.targetDay) // fifteen days each
        assertEquals(41, k.portion(today).goal) // 604 over 15 days
    }

    @Test
    fun sealingOneStartsTheNextTheFollowingDayWithTheDaysLeft() {
        val k = Spans.first(today, end, total = 2)
        val sealedOn = today + 12 // read ahead
        val next = Ramadan.next(k, sealedOn)!!
        assertEquals(Series(2, 2, end, span = true), next.series)
        assertEquals(sealedOn + 1, next.planStart)
        assertEquals(end, next.targetDay)
        assertTrue(next.portion(sealedOn).waiting)
        assertNull(Ramadan.next(next, end))
    }

    @Test
    fun neverMoreKhatmasThanDays() {
        assertEquals(listOf(1, 2, 3), Spans.choices(3))
        assertTrue(Spans.others(3).isEmpty())
        assertEquals(listOf(1, 2), Spans.choices(2))
        assertEquals(listOf(1), Spans.choices(1))
        assertEquals(listOf(1, 2, 3), Spans.choices(30))
        assertEquals(4..10, Spans.others(30)) // never more than ten
        assertEquals(4..7, Spans.others(7)) // one a day at most
        assertEquals(1..10, Spans.range(30))
        val k = Spans.first(today, today + 2, total = 5)
        assertEquals(3, k.series!!.total)
        assertEquals(today, k.targetDay) // one a day
    }

    @Test
    fun aPlanUnderWayKeepsItsDaysWhenSplit() {
        val started = Plans.finishBy(today - 5, end).markRead(1, today - 5).markRead(2, today - 5)
        val two = Spans.edit(started, end, total = 2, today = today, fromPage = started.nextPage)
        assertEquals(started.startedOn, two.startedOn)
        assertEquals(started.log, two.log)
        assertEquals(2, two.pagesDone)
        assertEquals(Series(2, 1, end, span = true), two.series)
        assertEquals(today + 14, two.targetDay)
        // Back to one: the series goes, the date stays.
        val one = Spans.edit(two, end, total = 1, today = today, fromPage = two.nextPage)
        assertNull(one.series)
        assertEquals(end, one.targetDay)
    }

    @Test
    fun aLaterKhatmaOnlyChangesHowManyRemain() {
        val second = Ramadan.next(Spans.first(today - 10, end, total = 3), today - 1)!!
        assertEquals(2, second.series!!.number)
        val four = Spans.edit(second, end, total = 4, today = today, fromPage = second.nextPage)
        assertEquals(Series(4, 2, end, span = true), four.series)
        assertEquals(second.startedOn, four.startedOn)
        assertEquals(today + 9, four.targetDay) // thirty days for three more: ten each
        // Never fewer than the Khatmas already begun.
        val fewer = Spans.edit(second, end, total = 1, today = today, fromPage = second.nextPage)
        assertEquals(Series(2, 2, end, span = true), fewer.series)
        assertEquals(end, fewer.targetDay)
        assertEquals(listOf(2, 3), Spans.choices(30, number = 2))
        assertEquals(4..10, Spans.others(30, number = 2))
        // The fifth of a span: no preset is left, only a number of its own, from five.
        assertEquals(emptyList<Int>(), Spans.choices(30, number = 5))
        assertEquals(5..10, Spans.others(30, number = 5))
        // Two days left for the third and on: the third and a fourth at most.
        assertEquals(3..4, Spans.range(2, number = 3))
    }

    @Test
    fun ramadanIsNotTakenForASpan() {
        val month = Ramadan.Month(1447, day("2026-02-18"), day("2026-03-19"))
        val span = Spans.first(day("2026-02-18"), day("2026-02-27"), total = 2)
        val ramadan = Ramadan.edit(span, month, total = 3, today = month.first, fromPage = 1)
        assertFalse(ramadan.series!!.span)
        assertEquals(Series(3, 1, month.last), ramadan.series)
    }
}
