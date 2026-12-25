package dev.rattil.model

import kotlin.math.max
import kotlin.math.min

/**
 * Two or more Khatmas by a date the reader chooses, such as two this month (owner, 11 Dec 2026):
 * the days are shared evenly, each Khatma its own sittings and its own sealed letter, the next
 * beginning the day after the one before is sealed ([Ramadan.next]), the last due on the reader's
 * date. Missed pages are spread over the days left, as in any finish-by plan. Built on Ramadan's
 * series ([Series.span]); one Khatma is an ordinary finish-by plan. Pure, tested.
 */
object Spans {
    /** The most Khatmas a span may hold. */
    const val MAX = 10

    /** The counts offered as chips (owner, 11 Dec 2026: one, two, three, then a number of your own). */
    val PRESETS = listOf(1, 2, 3)

    /**
     * Every count the plan allows: never more Khatmas than days (the days left sharing those not
     * yet begun) nor [MAX], and in a span under way ([number] its current Khatma) none fewer than
     * those already begun.
     */
    fun range(days: Int, number: Int = 1): IntRange {
        val first = max(1, number)
        return first..max(first, min(MAX, number - 1 + max(1, days)))
    }

    /** The presets the plan allows. */
    fun choices(days: Int, number: Int = 1): List<Int> = PRESETS.filter { it in range(days, number) }

    /** The counts above the presets, set with − and +; empty when the plan allows none. */
    fun others(days: Int, number: Int = 1): IntRange {
        val all = range(days, number)
        return max(all.first, PRESETS.last() + 1)..all.last
    }

    /** [total] held to what [days] allows: at least one, at most one a day and [MAX]. */
    fun fit(total: Int, days: Int): Int = total.coerceIn(1, max(1, min(MAX, days)))

    /** The span a running series of the reader's own was set for, or null. */
    fun of(khatma: Khatma?): Series? = khatma?.series?.takeIf { it.span }

    /**
     * The plan saved by a date: [total] Khatmas, the last due on [endDay], beginning from
     * [fromPage] today. A Khatma under way keeps its days, log and streak ([replan]); one of a
     * span already past its first only changes how many remain and when the last is due.
     */
    fun edit(current: Khatma?, endDay: Long, total: Int, today: Long, fromPage: Int, pace: Int = current?.pace ?: 1): Khatma {
        val end = max(endDay, today)
        val days = (end - today + 1).toInt()
        val running = of(current)?.takeIf { it.number > 1 }
        if (current != null && running != null) {
            // [total] counts the Khatmas already sealed in it: those left must fit the days left.
            val count = running.number - 1 + fit(total - running.number + 1, days)
            val start = max(today, current.planStart)
            val moved = current.copy(
                series = running.copy(total = count, endDay = end),
                targetDay = Ramadan.targetFor(start, end, count - running.number + 1),
            )
            return if (fromPage != moved.nextPage) moved.moveTo(fromPage, today) else moved
        }
        val count = fit(total, days)
        // One Khatma: never more days than pages left, as a new plan (Plans.finishBy).
        val left = TOTAL_PAGES - (current?.doneAtStartOf(today) ?: (fromPage - 1).coerceIn(0, TOTAL_PAGES - 1))
        val target = if (count == 1) max(min(end, today + left - 1), today) else Ramadan.targetFor(today, end, count)
        val plan = current?.replan(PlanMode.FinishBy, target, pace, today)
            ?: Plans.finishBy(today, target, fromPage)
        return plan.copy(series = if (count == 1) null else Series(count, 1, end, span = true))
    }

    /** The first of [total] Khatmas by [endDay], from [fromPage] today: what the plan screen shows. */
    fun first(today: Long, endDay: Long, total: Int, fromPage: Int = 1): Khatma = edit(null, endDay, total, today, fromPage)
}
