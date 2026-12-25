package dev.rattil.model

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * How long a page takes this reader, learnt from their own turns, so Home can say a sitting
 * is "about 8 minutes": knowing it is short is often what gets a reader started.
 */
object Pace {
    /** Before anything is learnt: a calm page, about a minute and a half. */
    const val DEFAULT_SECONDS = 90f

    /** A turn sooner than this was a skip, later a pause: neither says how long a page takes. */
    const val MIN_SECONDS = 15f
    const val MAX_SECONDS = 8 * 60f

    private const val WEIGHT = 0.15f

    /** The average after one more page that took [seconds]; [old] null: nothing learnt yet. */
    fun learn(old: Float?, seconds: Float): Float? {
        if (seconds < MIN_SECONDS || seconds > MAX_SECONDS) return old
        return if (old == null) seconds else old + (seconds - old) * WEIGHT
    }

    /**
     * The least time a page must be on screen for a forward turn to count it as read (owner,
     * 7 Dec 2026, after the outside audits): flicking through pages moves the place, it is not
     * reading them. Below a glance at the shortest page, so no reader is short-changed.
     */
    const val MIN_TURN_MILLIS = 2_000L

    /**
     * Whether a forward turn counts the page left behind, shown for [shownMillis] (null: not
     * known, as when the reader was opened somewhere this could not be timed; counted).
     */
    fun turnCounts(shownMillis: Long?): Boolean = shownMillis == null || shownMillis >= MIN_TURN_MILLIS

    /** The least time on a page that counts it as read when the reader leaves without turning. */
    const val LAST_PAGE_SECONDS = 20f

    /**
     * Pages counted as read when the reader leaves after [seconds] on the page (or the open
     * spread of [leaves] pages): at least [LAST_PAGE_SECONDS], and at least half this reader's
     * usual time for a page, for each page.
     */
    fun pagesStayed(seconds: Float, secondsPerPage: Float?, leaves: Int = 1): Int {
        val need = maxOf(LAST_PAGE_SECONDS, (secondsPerPage ?: 0f) / 2f)
        return (seconds / need).toInt().coerceIn(0, leaves.coerceAtLeast(1))
    }

    /** Minutes, at least one, that [pages] take at [secondsPerPage] (null: the default). */
    fun minutes(pages: Int, secondsPerPage: Float?): Int =
        if (pages <= 0) 0 else ((pages * (secondsPerPage ?: DEFAULT_SECONDS)) / 60f).roundToInt().coerceAtLeast(1)
}

/**
 * Missed days, met without blame: when a finish-by plan has grown because days went unread,
 * Home asks once what to do: share the missed pages over the days left (as the plan already
 * does), or give the Khatma as many more days and go on at the usual portion. After a long
 * absence ([LONG_DAYS]) going on at the usual portion comes first.
 */
object Gaps {
    const val LONG_DAYS = 7

    /**
     * [days] missed in a row up to yesterday; [extendTo] the end if they are added on;
     * [spreadPace] pages a day if shared out, or [spreadQuarters] quarters when read in them;
     * [spreadMore] how many more (pages, or quarters when read in them) that is each day than
     * if the missed days were added on, which is the portion the reader had before missing
     * them: the spread answer says only this rise (owner, 14 Dec 2026), never the whole day.
     */
    data class Gap(
        val days: Int,
        val extendTo: Long,
        val spreadPace: Int,
        val long: Boolean,
        val spreadQuarters: Int = 0,
        val spreadMore: Int = 0,
    )

    /** Days in a row before [today] with nothing read, back to the plan's start. */
    fun missedDays(khatma: Khatma, today: Long): Int {
        var d = today - 1
        var n = 0
        while (d >= khatma.firstPlanDay(today) && (khatma.log[d] ?: 0) <= 0) {
            n++
            d--
        }
        return n
    }

    /** The question to ask on [today], or null: only for a finish-by plan of one Khatma that has to catch up. */
    fun question(khatma: Khatma?, today: Long): Gap? {
        if (khatma == null || khatma.mode != PlanMode.FinishBy || khatma.series != null || khatma.isComplete) return null
        val portion = khatma.portion(today)
        if (portion.waiting || portion.overdue || !portion.catchUp || portion.read > 0) return null
        val missed = missedDays(khatma, today)
        if (missed < 1) return null
        // Asked once for each run of missed days.
        val gapStart = today - missed
        if (khatma.gapAnswered != null && khatma.gapAnswered >= gapStart) return null
        // Against the day the plan asked for before the days were missed, the figure the reader
        // knows and the plan screen's own (tester, build 218: the card said one quarter more, the
        // plan showed two).
        val more = if (portion.quarters > 0) portion.quarters - khatma.baseQuarters else portion.goal - khatma.basePace
        return Gap(missed, khatma.targetDay + missed, portion.goal, missed >= LONG_DAYS, portion.quarters, more.coerceAtLeast(0))
    }

    private fun ceilDiv(a: Int, b: Int): Int = if (a <= 0) 0 else (a + b - 1) / b.coerceAtLeast(1)

    /** Share the missed pages out: the plan as it is, the question answered. */
    fun spread(khatma: Khatma, today: Long): Khatma = khatma.copy(gapAnswered = today)

    /** Add the missed days to the end and go on at the usual portion. */
    fun extend(khatma: Khatma, gap: Gap, today: Long): Khatma =
        khatma.replan(PlanMode.FinishBy, gap.extendTo, khatma.pace, today).copy(gapAnswered = today)
}

/**
 * When this reader actually reads, learnt from the minutes their reading sessions begin, to
 * offer, once in a while, a reminder at their own time or to drop a sitting they never keep.
 */
object Habits {
    /** Days of reading times kept. */
    const val KEEP_DAYS = 14

    /** Reading again within this many minutes is the same session. */
    const val SESSION_GAP = 30

    /** Days looked at, and how many of them must have reading, before anything is offered. */
    const val LOOK_BACK = 7
    const val ENOUGH_DAYS = 5

    /** Days after an answer before another offer. */
    const val QUIET_DAYS = 14

    /** [times] with a session starting at [minute] on [day] if it is a new one; old days let go. */
    fun record(times: Map<Long, List<Int>>, day: Long, minute: Int): Map<Long, List<Int>> {
        val today = times[day].orEmpty()
        val kept = times.filterKeys { it > day - KEEP_DAYS }
        if (today.isNotEmpty() && minute - today.last() < SESSION_GAP && minute >= today.last()) return kept
        return kept + (day to today + minute)
    }

    sealed interface Hint {
        /** The one reminder (without sittings) moved to [minute], when the reader usually reads. */
        data class MoveReminder(val minute: Int) : Hint

        /** No reading after [prayer] most days: its sitting dropped, its pages shared out. */
        data class DropSitting(val prayer: Prayer) : Hint
    }

    /** What to offer on [today] from the last [LOOK_BACK] days of [times], if anything. */
    fun hint(settings: Settings, dayTimes: DayTimes, times: Map<Long, List<Int>>, today: Long, answered: Long?): Hint? {
        if (answered != null && today - answered < QUIET_DAYS) return null
        val days = (today - LOOK_BACK until today).mapNotNull { d -> times[d]?.takeIf { it.isNotEmpty() } }
        if (days.size < ENOUGH_DAYS) return null
        return when (settings.mode) {
            ReadingMode.Prayers -> dropSitting(settings, dayTimes, days)
            ReadingMode.Once -> moveReminder(settings, dayTimes, days)
            ReadingMode.Times -> null // the reader set those times themselves
        }
    }

    private fun moveReminder(settings: Settings, t: DayTimes, days: List<List<Int>>): Hint? {
        if (!settings.reminders) return null
        val firsts = days.map { it.first() }.sorted()
        val usual = firsts[firsts.size / 2]
        if (firsts.count { abs(it - usual) <= 40 } < ENOUGH_DAYS - 1) return null
        val now = Reminders.times(t, sittings = false, at = settings.reminderMinute).first()
        // A reminder a little before the usual time, on a quarter hour.
        val target = ((usual - 10).coerceAtLeast(0) / 15) * 15
        return if (abs(target - now) >= 45) Hint.MoveReminder(target) else null
    }

    private fun dropSitting(settings: Settings, t: DayTimes, days: List<List<Int>>): Hint? {
        val chosen = settings.sittingsAfter
        if (chosen.size < 2) return null
        val never = chosen.firstOrNull { prayer -> days.count { day -> day.any { t.prayerAt(it) == prayer } } <= 1 }
        return never?.let { Hint.DropSitting(it) }
    }
}
