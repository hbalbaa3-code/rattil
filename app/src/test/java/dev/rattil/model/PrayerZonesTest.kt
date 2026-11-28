package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** Prayer times on the chosen city's own clock, summer time, and the far north. */
class PrayerZonesTest {
    private fun hm(h: Int, m: Int) = h * 60 + m
    private fun city(id: String) = Cities.byId(id)!!
    private fun times(id: String, date: LocalDate) = city(id).let { PrayerTimes.forDay(date, it.latitude, it.longitude, ZoneId.of(it.zone)) }
    private fun assertWithin(range: IntRange, actual: Int, what: String) = assertTrue("$what: $actual not in $range", actual in range)

    @Test
    fun londonOnACairoPhoneIsToldOnLondonsClock() {
        val cairo = ZoneId.of("Africa/Cairo")
        assertEquals(ZoneId.of("Europe/London"), Cities.zoneOf("london", cairo))
        assertEquals(cairo, Cities.zoneOf(null, cairo))
        // Solar noon in London is about 12:02 UTC in June: 13:02 on British summer time.
        assertWithin(hm(12, 55)..hm(13, 10), times("london", LocalDate.of(2026, 6, 21)).dhuhr, "London dhuhr, June")
        assertWithin(hm(11, 55)..hm(12, 15), times("london", LocalDate.of(2026, 1, 15)).dhuhr, "London dhuhr, January")
    }

    @Test
    fun chicagoFollowsCentralTimeSummerAndWinter() {
        assertWithin(hm(11, 50)..hm(12, 10), times("chicago", LocalDate.of(2026, 1, 15)).dhuhr, "Chicago dhuhr, CST")
        assertWithin(hm(12, 50)..hm(13, 5), times("chicago", LocalDate.of(2026, 7, 15)).dhuhr, "Chicago dhuhr, CDT")
    }

    @Test
    fun egyptsSummerTimeMovesTheDayAnHour() {
        // Egypt's summer time begins on the last Friday of April (24 April 2026).
        val before = times("cairo", LocalDate.of(2026, 4, 23))
        val after = times("cairo", LocalDate.of(2026, 4, 24))
        assertTrue("dhuhr moves an hour: ${before.dhuhr} -> ${after.dhuhr}", abs(after.dhuhr - before.dhuhr - 60) <= 2)
        assertTrue("fajr moves an hour", abs(after.fajr - before.fajr - 60) <= 3)
    }

    @Test
    fun parisMovesSmoothlyThroughTheSummer() {
        var day = LocalDate.of(2026, 5, 1)
        var last = times("paris", day)
        while (day.isBefore(LocalDate.of(2026, 9, 1))) {
            day = day.plusDays(1)
            val t = times("paris", day)
            assertTrue("$day fajr jumps ${last.fajr} -> ${t.fajr}", abs(t.fajr - last.fajr) <= 4)
            assertTrue("$day isha jumps ${last.isha} -> ${t.isha}", abs(t.isha - last.isha) <= 4)
            assertTrue("$day fajr before sunrise", t.fajr < t.sunrise - 30)
            assertTrue("$day isha after maghrib", t.isha > t.maghrib + 30)
            last = t
        }
    }

    @Test
    fun cairoIsUntouchedByTheFarNorthRule() {
        // Cairo's summer fajr is earlier than a seventh of the night: the angle stands.
        val t = times("cairo", LocalDate.of(2026, 6, 21))
        val seventh = (24 * 60 - (t.maghrib - t.sunrise)) / 7
        assertTrue("fajr ${t.fajr} by the angle", t.fajr < t.sunrise - seventh - 5)
    }

    @Test
    fun anUnlistedZoneGetsTheNearestByTheClockAndAsks() {
        assertTrue(Cities.isGuess("Asia/Yekaterinburg"))
        assertEquals(5 * 3600, ZoneId.of(Cities.defaultFor("Asia/Yekaterinburg").zone).rules.getStandardOffset(java.time.Instant.parse("2026-01-15T00:00:00Z")).totalSeconds)
        assertEquals("auckland", Cities.defaultFor("Pacific/Fiji").id)
        assertEquals("makkah", Cities.defaultFor("Mars/Olympus").id)
        assertFalse(Cities.isGuess("Africa/Cairo"))
        assertFalse(Cities.isGuess("Asia/Calcutta"))
        assertEquals("delhi", Cities.defaultFor("Asia/Calcutta").id)
    }
}
