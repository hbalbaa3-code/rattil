package dev.rattil.model

import kotlinx.serialization.Serializable
import kotlin.math.max

/**
 * Today's portion as it stood when the reader, having read past it, changed the plan (see
 * [Ahead]): the new plan counts from tomorrow, and today keeps the portion it was read against,
 * in pages ([goal]) or, read in quarters, in quarters ([quarters]).
 */
@Serializable
data class KeptDay(val day: Long, val goal: Int, val quarters: Int = 0)

/**
 * Reading past the day's portion (owner, 20 Dec 2026, an exception to the feature freeze he made
 * himself). In the reader, once the day's portion is done, a card comes at the end of each further
 * stretch the size of the reader's own sittings: stop here, one more sitting (asked again at its
 * end), or keep reading with no more stops. Back on Home, when what was read past the day saves at
 * least one whole day, one question: keep the finish date and lighten the days ahead, or keep the
 * daily portion and finish sooner. Each plan already does one of them without asking (a finish
 * date shares what is left over the days left; a daily pace simply ends sooner), so one answer
 * leaves the plan as it is and the other changes it from tomorrow, today keeping its own portion
 * ([KeptDay]). Unanswered by the end of the reading day, the plan goes on as it is. Not asked for a
 * Ramadan or other series (their last day is the point), a plan past its date, a break, a plan
 * not yet begun, or a sealed Khatma. Pure (AheadTest).
 */
object Ahead {
    /**
     * What Home offers. Amounts are pages, or quarters when the day is read in them ([quarters]).
     * [extra] read past the day (since the last answer that day); keeping the date [keepDate],
     * [lighter] a day from tomorrow; keeping the daily portion [usual], the Khatma ends on
     * [sooner], [days] earlier. [dateFirst]: the plan's own way is the date (a finish-by plan),
     * so that answer comes first; a daily pace's own way is finishing sooner.
     */
    data class Offer(
        val extra: Int,
        val quarters: Boolean,
        val keepDate: Long,
        val lighter: Int,
        val usual: Int,
        val sooner: Long,
        val days: Int,
        val dateFirst: Boolean,
    )

    private fun ceilDiv(a: Int, b: Int): Int = if (a <= 0) 0 else (a + b - 1) / b.coerceAtLeast(1)

    /** The question for [today], or null. */
    fun question(khatma: Khatma?, today: Long): Offer? {
        val k = khatma ?: return null
        if (k.series != null || k.isComplete || k.pausedOn(today)) return null
        val p = k.portion(today)
        if (p.waiting || p.overdue || !p.done) return null
        val answered = k.aheadAnswered?.takeIf { it.day == today }?.doneAtStart ?: 0
        val base = max(p.lastPage, answered)
        if (k.pagesDone <= base) return null
        val q = p.quarters > 0
        val total = if (q) Quarters.COUNT else TOTAL_PAGES
        fun units(pages: Int) = if (q) Quarters.doneBy(pages) else pages
        val from = units(base)
        val now = units(k.pagesDone)
        val extra = now - from
        val leftNow = total - now
        if (extra <= 0 || leftNow <= 0) return null
        val leftThen = total - from
        return when (k.mode) {
            PlanMode.FinishBy -> {
                // Days from tomorrow to the finish date.
                val rest = (k.targetDay - today).toInt()
                if (rest < 1) return null
                val usual = ceilDiv(leftThen, rest)
                val lighter = ceilDiv(leftNow, rest)
                val soonerDays = ceilDiv(leftNow, usual)
                val sooner = today + soonerDays
                val days = (k.targetDay - sooner).toInt()
                if (days < 1) return null
                // Read in quarters, the plan made anew must still come to half a juz' a day.
                if (q && ceilDiv(Quarters.COUNT - Quarters.doneBy(p.firstPage - 1), soonerDays + 1) < Quarters.MIN_A_DAY) return null
                // Lighter days that round to the same day are no choice (tester, build 218: "lighter"
                // offered the very four quarters a day the plan asked already).
                if (lighter >= usual) return null
                Offer(extra, q, k.targetDay, lighter, usual, sooner, days, dateFirst = true)
            }
            PlanMode.DailyPortion -> {
                val usual = if (q) k.baseQuarters else k.pace
                val keep = today + ceilDiv(leftThen, usual)
                val sooner = today + ceilDiv(leftNow, usual)
                val days = (keep - sooner).toInt()
                if (days < 1) return null
                val lighter = ceilDiv(leftNow, (keep - today).toInt())
                if (q && lighter < Quarters.MIN_A_DAY) return null
                if (lighter >= usual) return null
                Offer(extra, q, keep, lighter, usual, sooner, days, dateFirst = false)
            }
        }
    }

    /** Keep the finish date: the days ahead lighter (a finish-by plan is so already). */
    fun keepDate(k: Khatma, offer: Offer, today: Long): Khatma = when (k.mode) {
        PlanMode.FinishBy -> k
        PlanMode.DailyPortion -> {
            val pace = if (offer.quarters) PaceUnit.Quarter.pages(offer.lighter) else offer.lighter
            k.replan(PlanMode.DailyPortion, offer.keepDate, pace, today).copy(kept = k.keptFor(today))
        }
    }.answered(today)

    /** Keep the daily portion: the Khatma ends sooner (a daily pace does so already). */
    fun finishSooner(k: Khatma, offer: Offer, today: Long): Khatma = when (k.mode) {
        PlanMode.FinishBy -> k.replan(PlanMode.FinishBy, offer.sooner, k.pace, today).copy(kept = k.keptFor(today))
        PlanMode.DailyPortion -> k
    }.answered(today)

    private fun Khatma.answered(today: Long): Khatma = copy(aheadAnswered = DayMark(today, pagesDone))

    /** Today's portion as it stands now, to keep for today once the plan changes. */
    private fun Khatma.keptFor(today: Long): KeptDay {
        kept?.takeIf { it.day == today }?.let { return it }
        val p = portion(today)
        return KeptDay(today, p.goal, p.quarters)
    }

    /**
     * A stretch the size of one of the reader's sittings, to read past the day in: the first
     * sitting's share today ([sittings], as the reader's settings share the day out), or the whole
     * portion when the day is read at once. Pages, or quarters when the day is read in them.
     */
    fun stretch(portion: DayPortion, sittings: List<Sitting>?): Int {
        val first = sittings?.firstOrNull()
        val n = if (portion.quarters > 0) first?.quarters ?: portion.quarters else first?.pages ?: portion.goal
        return n.coerceAtLeast(1)
    }

    /** What is read past [day]'s portion: pages, or whole quarters when the day is read in them; 0 before it is done. */
    fun extra(khatma: Khatma, day: Long): Int {
        // A sealed Khatma has its own ceremony, and nothing past it.
        if (khatma.isComplete) return 0
        val p = khatma.portion(day)
        if (p.waiting || !p.done || khatma.pagesDone <= p.lastPage) return 0
        return if (p.quarters > 0) Quarters.doneBy(khatma.pagesDone) - Quarters.doneBy(p.lastPage) else khatma.pagesDone - p.lastPage
    }

    /** The page the [n]th stretch of [size] past [day]'s portion ends on. */
    fun stretchEnd(khatma: Khatma, day: Long, n: Int, size: Int): Int {
        val p = khatma.portion(day)
        val past = n * size
        return if (p.quarters > 0) {
            Quarters.endPage((Quarters.doneBy(p.lastPage) + past).coerceAtMost(Quarters.COUNT))
        } else {
            (p.lastPage + past).coerceAtMost(TOTAL_PAGES)
        }
    }
}
