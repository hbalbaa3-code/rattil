package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    // Cairo-like times: Fajr 4:50, sunrise 6:15, Dhuhr 11:40, Asr 14:40, Maghrib 17:02, Isha 18:22.
    private val t = DayTimes(fajr = 290, sunrise = 375, dhuhr = 700, asr = 880, maghrib = 1022, isha = 1102)

    @Test
    fun aLittleAfterEachPrayer() {
        assertEquals(290 + 20, Reminders.nextToday(t, 0, sittings = true))
        assertEquals(700 + 20, Reminders.nextToday(t, 400, sittings = true))
        assertEquals(1102 + 20, Reminders.nextToday(t, 1050, sittings = true))
        assertNull(Reminders.nextToday(t, 1130, sittings = true))
        assertEquals(310, Reminders.firstTomorrow(t, sittings = true))
    }

    @Test
    fun withoutSittingsOnceAfterAsr() {
        assertEquals(900, Reminders.nextToday(t, 0, sittings = false))
        assertNull(Reminders.nextToday(t, 900, sittings = false))
        assertEquals(900, Reminders.firstTomorrow(t, sittings = false))
    }

    @Test
    fun onlyWhenReadingIsDue() {
        val portion = DayPortion(firstPage = 1, lastPage = 20, goal = 20, read = 4, finishDay = 30, overdue = false, catchUp = false)
        val sittings = portion.sittings()!!
        assertFalse(Reminders.due(portion, sittings, Prayer.Fajr)) // the Fajr sitting (4 pages) is read
        assertTrue(Reminders.due(portion, sittings, Prayer.Dhuhr))
        assertTrue(Reminders.due(portion, null, Prayer.Asr))
        assertFalse(Reminders.due(portion.copy(read = 20), sittings, Prayer.Isha))
    }

    @Test
    fun onlyAfterThePrayersChosenForSittings() {
        val chosen = listOf(Prayer.Isha, Prayer.Fajr)
        assertEquals(290 + 20, Reminders.nextToday(t, 0, sittings = true, chosen = chosen))
        assertEquals(1102 + 20, Reminders.nextToday(t, 400, sittings = true, chosen = chosen))
        assertEquals(310, Reminders.firstTomorrow(t, sittings = true, chosen = chosen))
    }

    @Test
    fun withoutSittingsAtTheChosenTime() {
        assertEquals(21 * 60, Reminders.nextToday(t, 0, sittings = false, at = 21 * 60))
        assertNull(Reminders.nextToday(t, 21 * 60, sittings = false, at = 21 * 60))
    }

    @Test
    fun aPortionSharedOverTwoSittings() {
        val portion = DayPortion(firstPage = 1, lastPage = 20, goal = 20, read = 4, finishDay = 30, overdue = false, catchUp = false)
        val two = portion.sittings(listOf(Prayer.Fajr, Prayer.Isha))!!
        assertEquals(listOf(Prayer.Fajr, Prayer.Isha), two.map { it.prayer })
        assertEquals(listOf(10, 10), two.map { it.pages })
        assertTrue(Reminders.due(portion, two, Prayer.Fajr))
        assertNull(portion.copy(waiting = true).sittings())
        assertFalse(Reminders.due(portion.copy(waiting = true), null, Prayer.Asr))
    }

    @Test
    fun theDelayKeepsSummerTime() {
        val paris = java.time.ZoneId.of("Europe/Paris")
        // The night the clocks go forward: 22:00 to 05:00 the next morning is six hours, not seven.
        val evening = Reminders.instantOf(java.time.LocalDate.of(2026, 3, 28), 22 * 60, paris)
        val morning = Reminders.instantOf(java.time.LocalDate.of(2026, 3, 29), 5 * 60, paris)
        assertEquals(6L, java.time.Duration.between(evening, morning).toHours())
    }

    @Test
    fun aReminderLongAfterItsTimeIsLetGo() {
        val at = java.time.Instant.parse("2026-11-25T12:00:00Z")
        assertFalse(Reminders.tooLate(at, at.plusSeconds(60L * 90)))
        assertTrue(Reminders.tooLate(at, at.plusSeconds(60L * 91)))
        assertFalse("an old request without its time still comes", Reminders.tooLate(null, at))
    }

    @Test
    fun behindAtMostTwoADay() {
        assertTrue(Reminders.mayRemind(1, behind = true))
        assertFalse(Reminders.mayRemind(2, behind = true))
        assertTrue(Reminders.mayRemind(4, behind = false))
    }

    @Test
    fun remindersSentOnTimeNeverSilenceAReaderWhoFallsBehind() {
        // Five sittings: the first two go on time, then the reader falls behind (audit R206-01).
        val behindAt = listOf(false, false, true, true, true)
        var sentBehind = 0
        val went = behindAt.map { behind ->
            Reminders.mayRemind(sentBehind, behind).also { if (it) sentBehind = Reminders.sentBehindAfter(sentBehind, behind) }
        }
        // Two more while behind, then the day's limit for a reader who is behind.
        assertEquals(listOf(true, true, true, true, false), went)
    }

    @Test
    fun atSetTimes() {
        val t = DayTimes(fajr = 290, sunrise = 380, dhuhr = 700, asr = 940, maghrib = 1102, isha = 1180)
        val clock = listOf(21 * 60, 7 * 60)
        assertEquals(7 * 60, Reminders.nextToday(t, 0, sittings = true, clock = clock))
        assertEquals(21 * 60, Reminders.nextToday(t, 7 * 60, sittings = true, clock = clock))
        assertNull(Reminders.nextToday(t, 21 * 60, sittings = true, clock = clock))
        assertEquals(7 * 60, Reminders.firstTomorrow(t, sittings = true, clock = clock))
        val portion = DayPortion(firstPage = 1, lastPage = 20, goal = 20, read = 0, finishDay = 0, overdue = false, catchUp = false)
        val s = portion.sittingsAt(clock)!!
        assertFalse(Reminders.due(portion, s, Prayer.Fajr, 6 * 60)) // before the first time
        assertTrue(Reminders.due(portion, s, Prayer.Fajr, 7 * 60))
        val half = portion.copy(read = 10)
        val morningRead = half.sittingsAt(clock)!!
        assertFalse(Reminders.due(half, morningRead, Prayer.Asr, 15 * 60)) // the 7:00 sitting is read
        assertTrue(Reminders.due(half, morningRead, Prayer.Isha, 21 * 60))
    }

    @Test
    fun heldBackOnlyFromTwentyMinutes() {
        val at = java.time.Instant.parse("2026-12-11T12:00:00Z")
        assertFalse(Reminders.heldBack(at, at))
        assertFalse(Reminders.heldBack(at, at.plusSeconds(60L * 19 + 59)))
        assertTrue("the fallback, twenty minutes on, counts", Reminders.heldBack(at, at.plusSeconds(60L * 20)))
        assertTrue(Reminders.heldBack(at, at.plusSeconds(60L * 95)))
    }

    @Test
    fun heldDaysKeepAWeek() {
        assertEquals(listOf(100L), Reminders.addHeld(emptyList(), 100))
        assertEquals(listOf(95L, 100L), Reminders.addHeld(listOf(95L, 100L), 100))
        assertEquals("older than a week goes", listOf(94L, 99L, 100L), Reminders.addHeld(listOf(80L, 93L, 94L, 99L), 100))
    }

    @Test
    fun saidOnceTwoDaysInAWeek() {
        assertFalse(Reminders.heldOften(emptyList(), 100))
        assertFalse("one day is not a pattern", Reminders.heldOften(listOf(100L), 100))
        assertFalse("twice on one day is one day", Reminders.heldOften(listOf(100L, 100L), 100))
        assertTrue(Reminders.heldOften(listOf(94L, 100L), 100))
        assertFalse("a week ago and more does not count", Reminders.heldOften(listOf(93L, 100L), 100))
        assertFalse("a day ahead (the clock moved back) does not count", Reminders.heldOften(listOf(101L, 102L), 100))
    }

    @Test
    fun anAlarmComesCloserBeforeItRings() {
        val minute = 60_000L
        assertEquals(1_000L + 5 * minute, Reminders.nextRing(1_000L + 5 * minute, 1_000L))
        assertEquals(10 * minute, Reminders.nextRing(10 * minute, 0))
        assertEquals(4 * 60 * minute, Reminders.nextRing(8 * 60 * minute, 0))
        // From eight hours off: every ring, even as late as Android allows, lands before the time,
        // and the last is set within ten minutes of it.
        val at = 8 * 60 * minute
        var now = 0L
        var rings = 0
        while (Reminders.nextRing(at, now) != at) {
            val ring = Reminders.nextRing(at, now)
            val latest = ring + minOf((ring - now) * 3 / 4, 60 * minute)
            assertTrue(latest < at)
            now = latest
            rings++
        }
        assertTrue(at - now <= Reminders.APPROACH_MINUTES * minute)
        assertTrue("a handful of rings, not dozens", rings in 1..12)
        assertTrue(Reminders.ringIsDue(at, at))
        assertTrue(Reminders.ringIsDue(at, at + 3 * minute))
        assertFalse("not even half a minute early", Reminders.ringIsDue(at, at - 30_000))
        assertEquals("a ring just short of the time rings again at it", at, Reminders.nextRing(at, at - 30_000))
    }
}
