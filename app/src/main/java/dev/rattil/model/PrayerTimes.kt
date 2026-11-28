package dev.rattil.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan
import java.time.LocalDate
import java.time.ZoneId

/** One day's prayer times, in minutes after local midnight. */
data class DayTimes(
    val fajr: Int,
    val sunrise: Int,
    val dhuhr: Int,
    val asr: Int,
    val maghrib: Int,
    val isha: Int,
)

/**
 * Prayer times from the sun's position, after the Egyptian General Authority of Survey
 * (Fajr at 19.5° below the horizon, Isha at 17.5°, Asr when a shadow equals its object plus
 * its noon shadow). Rattil uses them to shape the day, the sittings and the sky, not to call
 * the athan, so a few minutes either way do not matter.
 *
 * Far from the equator (48° and beyond) the angles give a Fajr that creeps towards midnight in
 * summer, then vanishes. There Fajr is never earlier than a seventh of the night before
 * sunrise, and Isha never later than a seventh after sunset (the seventh-of-the-night rule),
 * so the times move smoothly through the year.
 */
object PrayerTimes {
    private const val FAJR_ANGLE = 19.5
    private const val ISHA_ANGLE = 17.5
    private const val HORIZON = 0.833
    private const val HIGH_LATITUDE = 48.0

    /** The day's times on the clock of [zone] (its offset that day, summer time included). */
    fun forDay(date: LocalDate, latitude: Double, longitude: Double, zone: ZoneId): DayTimes =
        forDay(date.toEpochDay(), latitude, longitude, zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0)

    fun forDay(epochDay: Long, latitude: Double, longitude: Double, utcOffsetHours: Double): DayTimes {
        val jd = epochDay + 2440587.5 + 0.5 - longitude / 360.0
        val (declination, equationOfTime) = sun(jd)
        val noon = 12.0 + utcOffsetHours - longitude / 15.0 - equationOfTime

        fun offset(altitude: Double): Double {
            val lat = rad(latitude)
            val dec = rad(declination)
            val x = (sin(rad(altitude)) - sin(lat) * sin(dec)) / (cos(lat) * cos(dec))
            return if (x < -1.0 || x > 1.0) Double.NaN else deg(acos(x)) / 15.0
        }

        val sunrise = noon - offset(-HORIZON)
        val maghrib = noon + offset(-HORIZON)
        val asrAltitude = deg(atan(1.0 / (1.0 + tan(rad(abs(latitude - declination))))))
        val byAngle = noon - offset(-FAJR_ANGLE) to noon + offset(-ISHA_ANGLE)
        // A seventh of the night (sunset to the next sunrise) before sunrise and after sunset.
        val seventh = if (sunrise.isNaN() || maghrib.isNaN()) 1.5 else (24.0 - (maghrib - sunrise)) / 7.0
        val high = abs(latitude) >= HIGH_LATITUDE
        val fajr = byAngle.first.let { if (it.isNaN()) sunrise - seventh else if (high) maxOf(it, sunrise - seventh) else it }
        val isha = byAngle.second.let { if (it.isNaN()) maghrib + seventh else if (high) minOf(it, maghrib + seventh) else it }
        return DayTimes(
            fajr = minutes(fajr),
            sunrise = minutes(sunrise),
            dhuhr = minutes(noon),
            asr = minutes(noon + offset(asrAltitude)),
            maghrib = minutes(maghrib),
            isha = minutes(isha),
        )
    }

    /** The sun's declination (degrees) and the equation of time (hours) at a Julian date. */
    private fun sun(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0)
        val declination = deg(asin(sin(rad(e)) * sin(rad(l))))
        var eqt = q / 15.0 - ra
        if (eqt > 12) eqt -= 24
        if (eqt < -12) eqt += 24
        return declination to eqt
    }

    // Clamped to the day, never wrapped: a summer Isha past midnight stays at 23:59.
    private fun minutes(hours: Double): Int = (hours * 60).roundToInt().coerceIn(0, 24 * 60 - 1)
    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(h: Double) = h - 24.0 * floor(h / 24.0)
}
