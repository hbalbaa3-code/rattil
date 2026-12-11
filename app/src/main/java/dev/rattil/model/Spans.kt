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
    /**
     * The choices offered, as in Ramadan: never more Khatmas than days, and in a span under way
     * ([number] its current Khatma) none fewer than those already begun.
     */
    fun choices(days: Int, number: Int = 1): List<Int> =
        listOf(1, 2, 3, 4, 5, 10).filter { it >= number && it - number + 1 <= max(1, days) }

    /** [total] held to what [days] allows: at least one, at most one a day and ten. */
    fun fit(total: Int, days: Int): Int = total.coerceIn(1, max(1, min(10, days)))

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
        val target = if (count == 1) end else Ramadan.targetFor(today, end, count)
        val plan = current?.replan(PlanMode.FinishBy, target, pace, today)
            ?: Plans.finishBy(today, target, fromPage)
        return plan.copy(series = if (count == 1) null else Series(count, 1, end, span = true))
    }

    /** The first of [total] Khatmas by [endDay], from [fromPage] today: what the plan screen shows. */
    fun first(today: Long, endDay: Long, total: Int, fromPage: Int = 1): Khatma = edit(null, endDay, total, today, fromPage)
}
