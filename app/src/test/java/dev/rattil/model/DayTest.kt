package dev.rattil.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class DayTest {
    private fun hm(h: Int, m: Int) = h * 60 + m

    private fun assertNear(expected: Int, actual: Int, what: String) =
        assertTrue("$what: expected ~$expected, got $actual", abs(expected - actual) <= 4)

    @Test
    fun cairoInNovember() {
        // Cairo, 17 November 2026 (UTC+2). Expected values worked by hand from the sun's
        // declination (-18.9°) with the Egyptian angles: Fajr 19.5°, Isha 17.5°.
        val t = PrayerTimes.forDay(LocalDate.of(2026, 11, 17).toEpochDay(), 30.0444, 31.2357, 2.0)
        assertNear(hm(4, 52), t.fajr, "fajr")
        assertNear(hm(6, 21), t.sunrise, "sunrise")
        assertNear(hm(11, 40), t.dhuhr, "dhuhr")
        assertNear(hm(14, 38), t.asr, "asr")
        assertNear(hm(16, 59), t.maghrib, "maghrib")
        assertNear(hm(18, 19), t.isha, "isha")
    }

    @Test
    fun timesComeInOrderAcrossTheYear() {
        for (day in 0L until 365L step 15) {
            val t = PrayerTimes.forDay(LocalDate.of(2026, 1, 1).toEpochDay() + day, 21.4225, 39.8262, 3.0)
            assertTrue(t.toString(), t.fajr < t.sunrise && t.sunrise < t.dhuhr && t.dhuhr < t.asr)
            assertTrue(t.toString(), t.asr < t.maghrib && t.maghrib < t.isha)
        }
    }

    @Test
    fun farNorthInSummerKeepsASeventhOfTheNight() {
        val t = PrayerTimes.forDay(LocalDate.of(2026, 6, 21).toEpochDay(), 59.9139, 10.7522, 2.0) // Oslo
        val seventh = (24 * 60 - (t.maghrib - t.sunrise)) / 7
        assertNear(t.sunrise - seventh, t.fajr, "fajr a seventh of the night before sunrise")
        assertNear(t.maghrib + seventh, t.isha, "isha a seventh of the night after sunset")
    }

    private val day = DayTimes(fajr = hm(4, 50), sunrise = hm(6, 17), dhuhr = hm(11, 40), asr = hm(14, 38), maghrib = hm(17, 2), isha = hm(18, 20))

    @Test
    fun prayerPeriods() {
        assertEquals(Prayer.Isha, day.prayerAt(hm(2, 0)))
        assertEquals(Prayer.Fajr, day.prayerAt(hm(4, 50)))
        assertEquals(Prayer.Dhuhr, day.prayerAt(hm(12, 0)))
        assertEquals(Prayer.Asr, day.prayerAt(hm(15, 0)))
        assertEquals(Prayer.Maghrib, day.prayerAt(hm(17, 30)))
        assertEquals(Prayer.Isha, day.prayerAt(hm(22, 0)))
    }

    @Test
    fun skyMovesThroughTheDayWithoutSteps() {
        val looks = SkyPhase.entries
        var before = day.skyBlendAt(0)
        for (minute in 1 until 24 * 60) {
            val now = day.skyBlendAt(minute)
            for (look in looks) {
                assertTrue("$look jumps at $minute", abs(now.weight(look) - before.weight(look)) < 0.06f)
            }
            assertTrue("night deepens in a step at $minute", abs(now.deep * now.weight(SkyPhase.Night) - before.deep * before.weight(SkyPhase.Night)) < 0.06f)
            assertEquals(1f, looks.sumOf { now.weight(it).toDouble() }.toFloat(), 0.001f)
            before = now
        }
    }

    @Test
    fun skyLooksAtTheirHours() {
        assertEquals(1f, day.skyBlendAt(hm(12, 0)).weight(SkyPhase.Day), 0.001f)
        assertEquals(1f, day.skyBlendAt(hm(6, 17)).weight(SkyPhase.Dawn), 0.001f)
        assertEquals(1f, day.skyBlendAt(hm(17, 2)).weight(SkyPhase.Dusk), 0.001f)
        assertEquals(1f, day.skyBlendAt(hm(21, 0)).weight(SkyPhase.Night), 0.001f)
        // Warmer before Maghrib, and the night deeper before Fajr than after Isha.
        assertTrue(day.skyBlendAt(hm(16, 30)).weight(SkyPhase.Dusk) > 0.3f)
        assertTrue(day.skyBlendAt(hm(4, 30)).deep > day.skyBlendAt(hm(19, 0)).deep)
        // Words turn light once the night is the larger part of the sky.
        assertTrue(day.skyBlendAt(hm(18, 15)).dark)
        assertTrue(!day.skyBlendAt(hm(17, 10)).dark)
    }

    @Test
    fun skyAndMoment() {
        assertEquals(SkyPhase.Night, day.skyAt(hm(3, 0)))
        assertEquals(SkyPhase.Dawn, day.skyAt(hm(6, 0)))
        assertEquals(SkyPhase.Day, day.skyAt(hm(13, 0)))
        assertEquals(SkyPhase.Dusk, day.skyAt(hm(16, 40)))
        assertEquals(SkyPhase.Night, day.skyAt(hm(20, 0)))
        assertEquals(Moment.Fajr, day.momentAt(hm(5, 0)))
        assertEquals(Moment.Night, day.momentAt(hm(23, 0)))
    }

    @Test
    fun fajrLineEndsAtSunrise() {
        // Owner, 22 Dec 2026: the Fajr line still showed after shurooq. The sky keeps dawn's glow
        // for an hour after sunrise; the line does not.
        assertEquals(Moment.Night, day.momentAt(day.fajr - 1))
        assertEquals(Moment.Fajr, day.momentAt(day.fajr))
        assertEquals(Moment.Fajr, day.momentAt(day.sunrise - 1))
        assertEquals(Moment.Day, day.momentAt(day.sunrise))
        assertEquals(Moment.Day, day.momentAt(day.sunrise + 1))
        assertEquals(Moment.Day, day.momentAt(day.sunrise + 59))
        assertEquals(SkyPhase.Dawn, day.skyAt(day.sunrise + 30)) // the sky still glows
        // The other lines keep their hours: dusk from 40 minutes before Maghrib until Isha.
        assertEquals(Moment.Day, day.momentAt(day.maghrib - 41))
        assertEquals(Moment.Dusk, day.momentAt(day.maghrib - 40))
        assertEquals(Moment.Dusk, day.momentAt(day.isha - 1))
        assertEquals(Moment.Night, day.momentAt(day.isha))
    }

    @Test
    fun fajrLineInCairoToday() {
        // Cairo, 22 December 2026 (the morning it was reported), Alexandria a minute or two off.
        val t = PrayerTimes.forDay(LocalDate.of(2026, 12, 22).toEpochDay(), 30.0444, 31.2357, 2.0)
        assertEquals(Moment.Fajr, t.momentAt(t.sunrise - 1))
        assertEquals(Moment.Day, t.momentAt(t.sunrise))
        assertEquals(Moment.Day, t.momentAt(t.sunrise + 45))
        // Every minute of the day: the Fajr line only between Fajr and sunrise.
        for (minute in 0 until 24 * 60) {
            val fajrTime = minute >= t.fajr && minute < t.sunrise
            assertEquals("minute $minute", fajrTime, t.momentAt(minute) == Moment.Fajr)
        }
    }

    @Test
    fun splittingPortions() {
        assertArrayEquals(intArrayOf(5, 4, 4, 4, 4), splitIntoSittings(21))
        assertArrayEquals(intArrayOf(4, 4, 4, 4, 4), splitIntoSittings(20))
        assertArrayEquals(intArrayOf(2, 2, 1, 1, 1), splitIntoSittings(7))
    }

    @Test
    fun sittingsFollowTheReading() {
        val portion = DayPortion(firstPage = 45, lastPage = 65, goal = 21, read = 7, finishDay = 0, overdue = false, catchUp = false)
        val s = portion.sittings()!!
        assertEquals(listOf(45, 50, 54, 58, 62), s.map { it.firstPage })
        assertEquals(65, s.last().lastPage)
        assertTrue(s[0].done)
        assertEquals(2, s[1].read)
        assertEquals(0, s[2].read)
    }

    @Test
    fun smallPortionsAreNotSplit() {
        assertNull(DayPortion(1, 4, 4, 0, 0, false, false).sittings())
    }

    @Test
    fun nextShareIsNamedForNowWhenBehindAndForItselfWhenAhead() {
        val portion = DayPortion(firstPage = 1, lastPage = 20, goal = 20, read = 4, finishDay = 0, overdue = false, catchUp = false)
        val s = portion.sittings()!!
        assertEquals(Slot.After(Prayer.Dhuhr), s.nextShare(Prayer.Fajr)!!.nameAfter) // ahead of the day
        assertEquals(Slot.After(Prayer.Dhuhr), s.nextShare(Prayer.Dhuhr)!!.nameAfter)
        assertEquals(Slot.After(Prayer.Isha), s.nextShare(Prayer.Isha)!!.nameAfter) // behind: named for now
        assertTrue(s.nextShare(Prayer.Isha)!!.behind)
        assertEquals(5, s.nextShare(Prayer.Isha)!!.sitting.firstPage)
        // Behind, the shares due by now are one sitting (tester, build 218): Isha's, pages 5 to 20.
        assertEquals(20, s.nextShare(Prayer.Isha)!!.sitting.lastPage)
        assertEquals(8, s.nextShare(Prayer.Dhuhr)!!.sitting.lastPage)
        assertEquals(12, s.nextShare(Prayer.Asr)!!.sitting.lastPage)
        // Read half of it: still the one Isha sitting, never "Isha" again after it.
        val half = portion.copy(read = 12).sittings()!!.nextShare(Prayer.Isha)!!
        assertEquals(13, half.sitting.firstPage)
        assertEquals(20, half.sitting.lastPage)
        assertEquals(0, half.sitting.read)
        val done = portion.copy(read = 20).sittings()!!
        assertNull(done.nextShare(Prayer.Isha))
    }

    @Test
    fun sunCrossesTheArcByDayAndTheMoonByNight() {
        assertEquals(0f, day.sunAt(day.sunrise), 0.001f)
        assertEquals(0.5f, day.sunAt((day.sunrise + day.maghrib) / 2), 0.01f)
        assertEquals(0f, day.sunAt(day.maghrib), 0.001f)
        // Halfway through the night (Maghrib 17:02 to Fajr 04:50) is 22:56.
        assertEquals(0.5f, day.sunAt(hm(22, 56)), 0.01f)
        assertTrue(day.sunAt(hm(2, 0)) in 0.7f..0.9f)
        assertEquals(0f, day.sunAt(hm(5, 30)), 0.001f) // after Fajr, before sunrise
    }

    @Test
    fun theWindowShowsTheSunByDayAndTheStarsByNight() {
        // Owner, 30 Dec 2026: stars in the window when there are stars outside.
        for (minute in 0 until 24 * 60) {
            val w = day.windowAt(minute)
            assertEquals("minute $minute", minute in day.sunrise until day.maghrib, w.sunUp)
            if (w.sunUp) assertEquals(0f, w.stars, 0f)
            assertTrue(w.stars in 0f..1f && w.light in 0f..1f && w.position in 0f..1f)
            if (minute >= day.isha || minute < day.fajr) assertEquals("minute $minute", 1f, w.stars, 0f)
        }
        // They come out from Maghrib to Isha, never going back in, and go from Fajr to sunrise.
        for (minute in day.maghrib + 1 until day.isha) assertTrue(day.windowAt(minute).stars >= day.windowAt(minute - 1).stars)
        for (minute in day.fajr + 1 until day.sunrise) assertTrue(day.windowAt(minute).stars <= day.windowAt(minute - 1).stars)
        assertEquals(0f, day.windowAt(day.maghrib).stars, 0f)
        // The moon does not jump back to the east at Fajr.
        assertTrue(day.windowAt(day.fajr - 1).position > 0.99f)
        assertEquals(1f, day.windowAt(day.fajr).position, 0f)
    }

    @Test
    fun theSunRisesOnTheRightTheEastAndSetsOnTheLeft() {
        // Owner, 14 Dec 2026: "the sun must always rise from east", in every language. Angle 0
        // is the arc's right end (cos > 0), PI its left; nothing takes the layout's direction.
        assertTrue(kotlin.math.cos(arcAngle(day.sunAt(day.sunrise))) > 0.99)
        assertTrue(kotlin.math.cos(arcAngle(day.sunAt(day.maghrib - 1))) < -0.99)
        assertEquals(Math.PI / 2, arcAngle(day.sunAt((day.sunrise + day.maghrib) / 2)), 0.05)
        // Morning on the right half, afternoon on the left; the moon too after Maghrib.
        assertTrue(kotlin.math.cos(arcAngle(day.sunAt(day.sunrise + 90))) > 0)
        assertTrue(kotlin.math.cos(arcAngle(day.sunAt(day.maghrib - 90))) < 0)
        assertTrue(kotlin.math.cos(arcAngle(day.sunAt(day.maghrib + 60))) > 0)
        assertEquals(0.0, arcAngle(-0.2f), 0.0)
        assertEquals(Math.PI, arcAngle(1.3f), 0.0)
    }

    @Test
    fun sittingsAtSetTimes() {
        val portion = DayPortion(firstPage = 1, lastPage = 21, goal = 21, read = 0, finishDay = 0, overdue = false, catchUp = false)
        // Given out of order, kept in the order of the day.
        val s = portion.sittingsAt(listOf(hm(21, 0), hm(7, 0), hm(14, 0)))!!
        assertEquals(listOf(Slot.At(hm(7, 0)), Slot.At(hm(14, 0)), Slot.At(hm(21, 0))), s.map { it.slot })
        assertEquals(listOf(7, 7, 7), s.map { it.pages })
        assertNull(s[0].prayer)
        assertNull(s.slotNow(Prayer.Fajr, hm(6, 0))) // before the first time
        assertEquals(Slot.At(hm(14, 0)), s.slotNow(Prayer.Asr, hm(15, 30)))
        // Ahead: named for itself; behind: named for this moment.
        assertEquals(Slot.At(hm(7, 0)), s.nextShare(Prayer.Fajr, hm(6, 0))!!.nameAfter)
        val late = s.nextShare(Prayer.Isha, hm(22, 0))!!
        assertEquals(Slot.At(hm(21, 0)), late.nameAfter)
        assertEquals(1, late.sitting.firstPage)
        assertTrue(late.behind)
        val read = portion.copy(read = 7).sittingsAt(listOf(hm(7, 0), hm(14, 0), hm(21, 0)))!!
        assertEquals(Slot.At(hm(14, 0)), read.nextShare(Prayer.Dhuhr, hm(9, 0))!!.nameAfter)
    }

    @Test
    fun readingModes() {
        val portion = DayPortion(firstPage = 1, lastPage = 20, goal = 20, read = 0, finishDay = 0, overdue = false, catchUp = false)
        // Older state: the sittings switch decides.
        assertEquals(ReadingMode.Prayers, Settings().mode)
        assertEquals(ReadingMode.Once, Settings(sittings = false).mode)
        assertNull(Settings(sittings = false).sittingsOf(portion))
        val times = Settings().withMode(ReadingMode.Times).copy(sittingTimes = listOf(hm(22, 0), hm(6, 30), 9999))
        assertTrue(times.sittings)
        assertEquals(listOf(hm(6, 30), hm(22, 0)), times.clockTimes)
        assertEquals(listOf(hm(6, 30), hm(22, 0)), times.reminderClock)
        assertEquals(2, times.sittingsOf(portion)!!.size)
        assertEquals(Settings.DEFAULT_TIMES, Settings().withMode(ReadingMode.Times).clockTimes)
        val once = Settings().withMode(ReadingMode.Once)
        assertEquals(false, once.sittings)
        assertNull(once.sittingsOf(portion))
        assertNull(once.reminderClock)
    }
}
