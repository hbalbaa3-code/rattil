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

    /**
     * A reminder that comes this many minutes after its time or more was held back by the phone
     * (Samsung's sleeping apps, a battery saver). The fallback that stands in for a lost alarm
     * comes exactly this late, so a reminder it brings is always counted.
     */
    const val HELD_MINUTES = 20

    /** Days looked back, and how many of them held back, before Home says how to let reminders through. */
    const val HELD_LOOK_BACK = 7
    const val HELD_ENOUGH = 2

    /** Within this many minutes of its time an alarm rings at the time itself; further off, it comes closer first. */
    const val APPROACH_MINUTES = 10

    /** Whether a reminder meant for [intended] that came at [came] was held back by the phone. */
    fun heldBack(intended: java.time.Instant, came: java.time.Instant): Boolean =
        java.time.Duration.between(intended, came).toMinutes() >= HELD_MINUTES

    /** The days kept of reminders held back, after one more on [today]: the last [HELD_LOOK_BACK] days only. */
    fun addHeld(days: Collection<Long>, today: Long): List<Long> =
        (days + today).filter { it in (today - HELD_LOOK_BACK + 1)..today }.distinct().sorted()

    /** Whether the phone has held enough reminders back, in the days before and on [today], to say so. */
    fun heldOften(days: Collection<Long>, today: Long): Boolean =
        days.distinct().count { it in (today - HELD_LOOK_BACK + 1)..today } >= HELD_ENOUGH

    /**
     * When an alarm for the moment [at] should next ring, from [now] (both in milliseconds).
     * Android may deliver an inexact alarm up to three quarters of the time ahead late (an hour
     * at most from Android 12), so an alarm far off first rings halfway there: each ring still
     * lands before [at], and the last is set within [APPROACH_MINUTES], a few minutes' slack.
     */
    fun nextRing(at: Long, now: Long): Long {
        val ahead = at - now
        return if (ahead <= APPROACH_MINUTES * 60_000L) at else now + ahead / 2
    }

    /**
     * Whether a ring at [now] is the reminder itself rather than a step towards [at]. Never
     * early, not even by a minute: a sitting at a set time is not yet due the minute before.
     */
    fun ringIsDue(at: Long, now: Long): Boolean = now >= at

    /**
     * Whether another reminder may go today. A reader who is behind hears at most
     * [MAX_WHEN_BEHIND] a day, counting only those sent while behind ([sentBehind]): reminders
     * that went on time earlier in the day never use them up (audit R206-01: two on time, then
     * a reader who fell behind heard nothing more that day).
     */
    fun mayRemind(sentBehind: Int, behind: Boolean): Boolean = !behind || sentBehind < MAX_WHEN_BEHIND

    /** Reminders sent today while behind, once one more has gone. */
    fun sentBehindAfter(sentBehind: Int, behind: Boolean): Int = if (behind) sentBehind + 1 else sentBehind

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
