package dev.rattil.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A day the clocks change (audit of build 205): [PrayerTimes.forDay] tells the whole day on the
 * offset the zone has at noon. That is right as long as no prayer falls on the other side of the
 * change. Every city's zone changes its clocks in the night, before Fajr (Europe and North
 * America about 2 o'clock, Egypt at midnight), so every prayer of that day is on the
 * noon offset. Checked here for every city and every change from 2026 to 2030: if a zone ever
 * moves its change into the day, this fails and the day must be told prayer by prayer.
 */
class PrayerClockChangeTest {
    @Test fun everyPrayerOnAClockChangeDayIsOnThatDaysClock() {
        val from = Instant.parse("2026-01-01T00:00:00Z")
        val until = Instant.parse("2031-01-01T00:00:00Z")
        var days = 0
        val wrong = mutableListOf<String>()
        Cities.all.forEach { city ->
            val zone = ZoneId.of(city.zone)
            var t = zone.rules.nextTransition(from)
            while (t != null && t.instant.isBefore(until)) {
                // The day the change happens on, by the clock after it, and by the clock before it.
                setOf(t.dateTimeAfter.toLocalDate(), t.dateTimeBefore.toLocalDate()).forEach { date ->
                    days++
                    val noon = zone.rules.getOffset(date.atTime(12, 0))
                    val times = PrayerTimes.forDay(date, city.latitude, city.longitude, zone)
                    listOf(
                        "Fajr" to times.fajr, "sunrise" to times.sunrise, "Dhuhr" to times.dhuhr,
                        "Asr" to times.asr, "Maghrib" to times.maghrib, "Isha" to times.isha,
                    ).forEach { (name, minute) ->
                        val clock = LocalDateTime.of(date, LocalTime.of(minute / 60, minute % 60))
                        if (noon !in zone.rules.getValidOffsets(clock)) wrong += "${city.id} $date $name $clock"
                    }
                }
                t = zone.rules.nextTransition(t.instant)
            }
        }
        assertTrue("no clock change was checked", days > 100)
        assertTrue("prayers on the other side of a clock change: ${wrong.take(10)}", wrong.isEmpty())
    }
}
