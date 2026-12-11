package dev.rattil.model

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import kotlin.math.max
import kotlinx.serialization.Serializable

/**
 * A Ramadan plan set ahead, from mid-Sha'ban, while a Khatma is under way (owner, 11 Dec 2026:
 * "It goes on, Ramadan's waits"): that Khatma goes on as it is, and on 1 Ramadan of Hijri
 * [year] its [total] Khatmas begin, the one under way then carrying on as the first. Read in
 * [quarters] when the plan comes to half a juz' a day or more. See [Ramadan.settle].
 */
@Serializable
data class RamadanAhead(val year: Int, val total: Int, val quarters: Boolean = true)

/**
 * Ramadan Khatmas: as many as the reader chooses, from one in the month to one every night,
 * the last due on Ramadan's last day (by Umm al-Qura, as java.time ships it). Each is a
 * finish-by plan; sealing one starts the next the following day ([next]). Pure, tested.
 */
object Ramadan {
    data class Month(val year: Int, val first: Long, val last: Long) {
        val days: Int get() = (last - first + 1).toInt()
    }

    /** How far the month may be moved from Umm al-Qura: a day either way. */
    const val MAX_SHIFT = 1

    /**
     * The Ramadan under way on [today], or the next one; null outside the calendar's range.
     * [shift] moves it from Umm al-Qura by a day either way, as where the reader lives sights
     * the moon (Egypt often begins a day apart): +1 begins and ends a day later.
     */
    fun of(today: Long, shift: Int = 0): Month? = runCatching {
        val s = shift.coerceIn(-MAX_SHIFT, MAX_SHIFT)
        val h = HijrahDate.from(LocalDate.ofEpochDay(today - s))
        val year = h.get(ChronoField.YEAR)
        val month = monthOf(year, s)
        if (today <= month.last) month else monthOf(year + 1, s)
    }.getOrNull()

    /**
     * Tonight's juz' with the imam (owner, 7 Dec 2026): the Taraweeh of the night that begins on
     * the evening of [today], night n reading juz' n, moved by [imamShift] nights when the reader's
     * masjid runs ahead (+1) or behind (−1). Null when tonight is not a night of Ramadan: from the
     * eve of its first day to the eve of its last.
     */
    fun imamJuz(today: Long, shift: Int = 0, imamShift: Int = 0): Int? {
        val tomorrow = today + 1
        val month = of(tomorrow, shift) ?: return null
        val night = (tomorrow - month.first + 1).toInt()
        if (night < 1 || night > month.days) return null
        return (night + imamShift.coerceIn(-1, 1)).coerceIn(1, 30)
    }

    /** Whether the imam's card can be offered: on a night of Ramadan, or during the month. */
    fun imamSeason(today: Long, shift: Int = 0): Boolean =
        imamJuz(today, shift) != null || of(today, shift).isNow(today)

    /** How many days before Ramadan's first day its plan is offered: from the middle of Sha'ban. */
    const val AHEAD_DAYS = 15

    /** Ramadan of Hijri [year], moved by [shift]; null outside the calendar's range. */
    fun ofYear(year: Int, shift: Int = 0): Month? = runCatching { monthOf(year, shift.coerceIn(-MAX_SHIFT, MAX_SHIFT)) }.getOrNull()

    /**
     * The Ramadan whose plan can be set ahead on [today]: from [AHEAD_DAYS] days before its
     * first day (the middle of Sha'ban) to its eve. Null otherwise, and during Ramadan itself,
     * when its plan is set as it always was.
     */
    fun ahead(today: Long, shift: Int = 0): Month? = of(today, shift)?.takeIf { today < it.first && today >= it.first - AHEAD_DAYS }

    /**
     * The plan set ahead, as it stands on [today]. A Khatma under way goes on until 1 Ramadan,
     * then carries on as the first of the month's (its days read, its streak and its intention
     * kept, from the page it reached). With no Khatma under way, or once it is sealed, the plan
     * begins at once, waiting for 1 Ramadan as any plan set before its day. A plan whose month
     * has gone by unopened is let go. [state] as it is when there is nothing to do.
     */
    fun settle(state: AppState, today: Long): AppState {
        val ahead = state.ramadanAhead ?: return state
        val month = ofYear(ahead.year, state.settings.hijriShift)
        if (month == null || today > month.last) return state.copy(ramadanAhead = null)
        val total = ahead.total.coerceIn(1, StateRepair.MAX_SERIES)
        val current = state.khatma?.takeIf { !it.isComplete }
        val next = when {
            current == null -> first(month, total, today)
            today < month.first -> return state
            else -> first(month, total, today, current.nextPage).copy(
                startedOn = current.startedOn,
                log = current.log,
                daysDone = current.daysDone,
                intention = current.intention,
            )
        }.copy(quarters = ahead.quarters)
        // Home's Mushaf row shows where the new plan begins, as when any plan begins elsewhere.
        val moved = next.nextPage != state.khatma?.nextPage
        return state.copy(khatma = next, ramadanAhead = null, lastPage = if (moved) next.nextPage else state.lastPage)
    }

    private fun monthOf(year: Int, shift: Int): Month {
        val first = HijrahDate.of(year, 9, 1)
        val last = first.plus(first.lengthOfMonth().toLong() - 1, java.time.temporal.ChronoUnit.DAYS)
        return Month(year, LocalDate.from(first).toEpochDay() + shift, LocalDate.from(last).toEpochDay() + shift)
    }

    /**
     * The choices offered for [month]. Not one a night (owner's decision, after al-Bukhari 5054):
     * whoever wants to may still set a Khatma of one night by days or by pages. A series of one
     * a night begun before (build 51 to 56) still reads and goes on.
     */
    fun choices(month: Month): List<Int> = listOf(1, 2, 3, 4, 5, 10).filter { it < month.days }

    /** The last day of a Khatma starting on [start], with [remaining] Khatmas (this one included) still to go by [endDay]. */
    fun targetFor(start: Long, endDay: Long, remaining: Int): Long =
        start + max(1L, (endDay - start + 1) / max(1, remaining)) - 1

    /** The first of [total] Khatmas in [month], from [fromPage]; begins today if Ramadan has. */
    fun first(month: Month, total: Int, today: Long, fromPage: Int = 1): Khatma {
        val start = max(today, month.first)
        val end = max(month.last, start)
        return Plans.finishBy(start, targetFor(start, end, total), fromPage).copy(series = Series(total, 1, end))
    }

    /**
     * The Ramadan plan saved from the plan screen. An existing series, its first Khatma
     * included, is resized: its reading days and streak stay. A new series keeps the days of
     * the plan it replaces. Either way the reader's place is [fromPage].
     */
    fun edit(current: Khatma?, month: Month, total: Int, today: Long, fromPage: Int): Khatma {
        // A span of the reader's own (Spans) is not resized as Ramadan's: Ramadan starts anew.
        val series = current?.series?.takeIf { !it.span }
        if (current != null && series != null) {
            // The month may have moved a day (the reader's start of Ramadan): its end with it.
            val moved = if (series.endDay != month.last && month.last >= today) {
                current.copy(series = series.copy(endDay = month.last))
            } else {
                current
            }
            val resized = resize(moved, total, today)
            return if (fromPage != resized.nextPage) resized.moveTo(fromPage, today) else resized
        }
        val first = first(month, total, today, fromPage)
        return if (current == null) first else first.copy(startedOn = current.startedOn, log = current.log, daysDone = current.daysDone)
    }

    /** The same series with [total] Khatmas: the current one's finish moves to fit. */
    fun resize(khatma: Khatma, total: Int, today: Long): Khatma {
        val series = khatma.series ?: return khatma
        val count = total.coerceAtLeast(series.number)
        val start = max(today, khatma.planStart)
        return khatma.copy(series = series.copy(total = count), targetDay = targetFor(start, series.endDay, count - series.number + 1))
    }

    /** The Khatma after [sealed] in its series, starting the day after [today]; null after the last. */
    fun next(sealed: Khatma, today: Long): Khatma? {
        val series = sealed.series ?: return null
        if (series.number >= series.total) return null
        val start = today + 1
        if (start > series.endDay) return null
        val target = targetFor(start, series.endDay, series.total - series.number)
        return Plans.finishBy(start, target).copy(series = series.copy(number = series.number + 1), quarters = sealed.quarters)
    }
}
