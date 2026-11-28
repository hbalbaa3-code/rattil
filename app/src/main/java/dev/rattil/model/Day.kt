package dev.rattil.model

import kotlinx.serialization.Serializable

/** The five prayers, in the order of the day. */
@Serializable
enum class Prayer { Fajr, Dhuhr, Asr, Maghrib, Isha }

/** The light outside, for the home screen's sky. */
enum class SkyPhase { Dawn, Day, Dusk, Night }

/** The moment of the day a Quran line is chosen for. */
enum class Moment { Fajr, Day, Dusk, Night }

/** One of the day's five sittings: a share of today's portion after one prayer. */
data class Sitting(val prayer: Prayer, val firstPage: Int, val lastPage: Int, val read: Int) {
    val pages: Int get() = lastPage - firstPage + 1
    val done: Boolean get() = read >= pages
}

private const val SUNRISE_GLOW = 60
private const val DUSK_LEAD = 40

/** The prayer whose time it is at [minute] (minutes after midnight). Before Fajr is still Isha. */
fun DayTimes.prayerAt(minute: Int): Prayer = when {
    minute < fajr -> Prayer.Isha
    minute < dhuhr -> Prayer.Fajr
    minute < asr -> Prayer.Dhuhr
    minute < maghrib -> Prayer.Asr
    minute < isha -> Prayer.Maghrib
    else -> Prayer.Isha
}

fun DayTimes.skyAt(minute: Int): SkyPhase = when {
    minute < fajr || minute >= isha -> SkyPhase.Night
    minute < sunrise + SUNRISE_GLOW -> SkyPhase.Dawn
    minute < maghrib - DUSK_LEAD -> SkyPhase.Day
    else -> SkyPhase.Dusk
}

fun DayTimes.momentAt(minute: Int): Moment = when (skyAt(minute)) {
    SkyPhase.Dawn -> Moment.Fajr
    SkyPhase.Day -> Moment.Day
    SkyPhase.Dusk -> Moment.Dusk
    SkyPhase.Night -> Moment.Night
}

/**
 * Where the sun (or by night the moon) is along its arc: 0 rising, 1 setting. By day from
 * sunrise to Maghrib; by night from Maghrib to the next Fajr.
 */
fun DayTimes.sunAt(minute: Int): Float {
    val day = maghrib - sunrise
    val night = 24 * 60 - day - (sunrise - fajr)
    return when {
        minute in sunrise until maghrib -> (minute - sunrise) / day.toFloat()
        minute >= maghrib -> (minute - maghrib) / night.toFloat()
        minute < fajr -> (minute + 24 * 60 - maghrib) / night.toFloat()
        else -> 0f // between Fajr and sunrise: still at the horizon
    }.coerceIn(0f, 1f)
}

/** Splits [pages] over [count] sittings as evenly as possible, the larger shares first. */
fun splitIntoSittings(pages: Int, count: Int = 5): IntArray {
    val base = pages / count
    val extra = pages % count
    return IntArray(count) { i -> base + if (i < extra) 1 else 0 }
}

/**
 * Today's portion as sittings, one after each of [prayers] (the five by default), each with
 * how much of it is read. Null when the portion is too small to share out (fewer pages than
 * sittings), or while the plan has not begun.
 */
fun DayPortion.sittings(prayers: List<Prayer> = Prayer.entries): List<Sitting>? {
    if (waiting || prayers.isEmpty() || goal < prayers.size) return null
    val shares = splitIntoSittings(goal, prayers.size)
    var first = firstPage
    var readLeft = read
    return prayers.mapIndexed { i, prayer ->
        val pages = shares[i]
        val sitting = Sitting(prayer, first, first + pages - 1, readLeft.coerceIn(0, pages))
        readLeft -= pages
        first += pages
        sitting
    }
}

/** The share to read next, and the prayer to name it after. */
data class NextShare(val sitting: Sitting, val nameAfter: Prayer)

/**
 * The first unread sitting. When reading has fallen behind the day it is named after the
 * prayer of this moment ("Isha sitting" at night, even if it is the Fajr share), and after
 * its own prayer when reading is ahead.
 */
fun List<Sitting>.nextShare(now: Prayer): NextShare? {
    val next = firstOrNull { !it.done } ?: return null
    return NextShare(next, if (next.prayer.ordinal < now.ordinal) now else next.prayer)
}
