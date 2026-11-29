package dev.rattil.model

/**
 * When to remind about the day's reading: a little after each prayer whose sitting is still
 * unread, or once after Asr when the day is not split into sittings. Pure, for tests.
 */
object Reminders {
    /** Minutes after the prayer's time: once it has been prayed, not as the athan is called. */
    const val AFTER_PRAYER = 20

    /** A reminder that comes this late (the phone asleep, the battery saver) is let go. */
    const val LATE_MINUTES = 90

    /** A reader who is behind hears at most this many a day: a nudge, never a nag. */
    const val MAX_WHEN_BEHIND = 2

    /** The moment of [minute] on [date] on [zone]'s clock (summer time included). */
    fun instantOf(date: java.time.LocalDate, minute: Int, zone: java.time.ZoneId): java.time.Instant =
        date.atStartOfDay().plusMinutes(minute.toLong()).atZone(zone).toInstant()

    /** Whether a reminder meant for [intended] has come too late to be of use at [now]. */
    fun tooLate(intended: java.time.Instant?, now: java.time.Instant): Boolean =
        intended != null && java.time.Duration.between(intended, now).toMinutes() > LATE_MINUTES

    /** Whether another reminder may go today, after [sentToday] of them. */
    fun mayRemind(sentToday: Int, behind: Boolean): Boolean = !behind || sentToday < MAX_WHEN_BEHIND

    fun timeOf(t: DayTimes, prayer: Prayer): Int = when (prayer) {
        Prayer.Fajr -> t.fajr
        Prayer.Dhuhr -> t.dhuhr
        Prayer.Asr -> t.asr
        Prayer.Maghrib -> t.maghrib
        Prayer.Isha -> t.isha
    }

    /**
     * The day's reminder times (minutes after midnight): after each prayer chosen for a sitting,
     * or, without sittings, at [at] (null: after Asr).
     */
    fun times(t: DayTimes, sittings: Boolean, chosen: List<Prayer> = Prayer.entries, at: Int? = null, clock: List<Int>? = null): List<Int> = when {
        // Sittings at set times: at those times, exactly.
        sittings && !clock.isNullOrEmpty() -> clock.distinct().sorted()
        sittings -> chosen.ifEmpty { Prayer.entries }.sorted().map { timeOf(t, it) + AFTER_PRAYER }
        at != null -> listOf(at.coerceIn(0, 24 * 60 - 1))
        else -> listOf(timeOf(t, Prayer.Asr) + AFTER_PRAYER)
    }

    /**
     * The next reminder after [minute] today, in minutes since midnight, or null if today has
     * none left (the next one is then tomorrow's first).
     */
    fun nextToday(t: DayTimes, minute: Int, sittings: Boolean, chosen: List<Prayer> = Prayer.entries, at: Int? = null, clock: List<Int>? = null): Int? =
        times(t, sittings, chosen, at, clock).firstOrNull { it > minute && it < 24 * 60 }

    /** Tomorrow's first reminder, from today's times (they move a minute or two a day). */
    fun firstTomorrow(t: DayTimes, sittings: Boolean, chosen: List<Prayer> = Prayer.entries, at: Int? = null, clock: List<Int>? = null): Int =
        times(t, sittings, chosen, at, clock).first()

    /**
     * Whether, at a reminder after [now]'s prayer, there is reading due: the day is not done
     * and, with sittings, a sitting up to this prayer is still unread.
     */
    fun due(portion: DayPortion, sittings: List<Sitting>?, now: Prayer, minute: Int = 0): Boolean = when {
        portion.done || portion.waiting -> false
        sittings == null -> true
        else -> sittings.any { s ->
            !s.done && when (val at = s.slot) {
                is Slot.After -> at.prayer.ordinal <= now.ordinal
                is Slot.At -> at.minute <= minute
            }
        }
    }
}
