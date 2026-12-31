package dev.rattil.model

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pages in the Madinah Mushaf this app follows. */
const val TOTAL_PAGES = 604

@Serializable
enum class PlanMode {
    /** A fixed finish date: missed days are spread over the days that remain. */
    FinishBy,

    /** A fixed daily portion: missed days move the finish date instead. */
    DailyPortion,
}

/**
 * One Khatma in progress.
 *
 * Days are epoch days (`LocalDate.toEpochDay()`) and pages are Madinah page numbers 1..604,
 * so all of the planning below is plain arithmetic and covered by unit tests.
 */
@Serializable
data class Khatma(
    val mode: PlanMode,
    /** The day this plan (or its latest re-plan) started. */
    val planStart: Long,
    /** Pages already done when the plan started. */
    val planStartDone: Int,
    /** Last day of the plan ([PlanMode.FinishBy]). */
    val targetDay: Long,
    /** Pages a day ([PlanMode.DailyPortion]). */
    val pace: Int,
    /** Pages 1..pagesDone are read; reading continues at pagesDone + 1. */
    val pagesDone: Int,
    /** How far the reader was at the start of [DayMark.day], to count that day's pages. */
    val dayMark: DayMark? = null,
    /** Pages read per day (epoch day to pages). */
    val log: Map<Long, Int> = emptyMap(),
    /** The day this Khatma began; re-planning keeps it. */
    val startedOn: Long = planStart,
    /** Days whose whole portion was read, for streaks (see [streak]). */
    val daysDone: Set<Long> = emptySet(),
    /** One of several Khatmas planned together (Ramadan's), or null. */
    val series: Series? = null,
    /** The unit a daily pace was chosen in, so the plan screen shows it the same way. */
    val paceUnit: PaceUnit = PaceUnit.Page,
    /** The day the reader last answered what to do with missed days (see [Gaps]). */
    val gapAnswered: Long? = null,
    /** The latest break the reader asked for (see [pauseFor]); kept after it ends, for streaks. */
    val pause: Pause? = null,
    /**
     * The day read in quarters of a hizb (أرباع), each sitting ending where a quarter ends,
     * when the plan comes to half a juz' a day or more ([inQuarters]); else in pages. Older
     * Khatmas read in pages.
     */
    val quarters: Boolean = false,
    /**
     * The reader's intention for this Khatma, in their own words; optional, like the name (owner,
     * 7 Dec 2026). Written into its letter when it is sealed; never sent anywhere. "" if none.
     */
    val intention: String = "",
    /**
     * Today's portion as it stood when the reader, having read past it, changed the plan (Ahead):
     * the new plan counts from tomorrow, today keeps what it was read against. Null: none.
     */
    val kept: KeptDay? = null,
    /** How far the reader had read when they last answered what to do with pages read past the day (Ahead). */
    val aheadAnswered: DayMark? = null,
)

/**
 * Quarters a day this plan asks for, as it was made: a finish-by plan's quarters left over its
 * days, a daily pace's nearest count of quarters.
 */
val Khatma.baseQuarters: Int
    get() = when (mode) {
        PlanMode.DailyPortion -> PaceUnit.Quarter.countOf(pace)
        PlanMode.FinishBy -> ceilDiv(Quarters.COUNT - Quarters.doneBy(planStartDone), (targetDay - planStart + 1).toInt().coerceAtLeast(1))
    }

/**
 * The plan's first day as its pace is counted: the day a Khatma was begun, unless nothing was
 * read on it, when the plan counts from the next (tester 218 #76: begun at 11 pm, it was told
 * the next day that a day had been missed). Not for a series, whose days are its month's.
 */
fun Khatma.firstPlanDay(today: Long): Long =
    if (today > planStart && series == null && startedOn == planStart && targetDay > planStart && (log[planStart] ?: 0) <= 0) planStart + 1 else planStart

/** Pages a day, or quarters when read in them, the plan asks from [firstPlanDay]: what catching up is measured against. */
private fun Khatma.usualOn(day: Long, inQuarters: Boolean): Int {
    val first = firstPlanDay(day)
    if (first == planStart) return if (inQuarters) baseQuarters.coerceAtLeast(1) else basePace
    val days = (targetDay - first + 1).toInt().coerceAtLeast(1)
    return if (inQuarters) ceilDiv(Quarters.COUNT - Quarters.doneBy(planStartDone), days) else Plans.paceFor(first, targetDay, planStartDone)
}

/** Whether the plan comes to half a juz' a day or more, so it may be read in quarters. */
val Khatma.quartersPossible: Boolean get() = baseQuarters >= Quarters.MIN_A_DAY

/** Read in quarters: chosen, and the plan large enough for it. */
val Khatma.inQuarters: Boolean get() = quarters && quartersPossible

/**
 * Where reading goes on, when it is not simply the next page: read in quarters, a quarter that
 * begins partway down the last page read opens there, its first ayah lit (surah, ayah).
 */
fun Khatma.resumeAyah(): Pair<Int, Int>? {
    if (!inQuarters || isComplete || pagesDone <= 0) return null
    val q = Quarters.endingMidPage(pagesDone) ?: return null
    return Quarters.firstAyah(q + 1)
}

/**
 * The page reading goes on from, as the reader opens it: the next page, or, read in quarters, the
 * page where the next quarter begins partway down ([resumeAyah]). Home, the reminders and "Where
 * you stopped" name this page (tester, build 218: they said page 90 and page 89 opened).
 */
val Khatma.resumePage: Int get() = if (resumeAyah() != null) pagesDone else nextPage

/** The surah reading goes on in, read in quarters from partway down a page (its first ayah's); null: the page's own. */
val Khatma.resumeSurah: Int? get() = resumeAyah()?.first

/**
 * A break in the plan, days [from] to [until] inclusive: for travel, illness or any time away
 * the reader knows is coming. Nothing is asked and no reminder comes; what is read still
 * counts; the plan begins again the day after, its finish date moved on by the days paused.
 */
@Serializable
data class Pause(val from: Long, val until: Long)

/** The most days one break can last. */
const val MAX_PAUSE_DAYS = 30

/** Whether [day] falls in the reader's break. */
fun Khatma.pausedOn(day: Long): Boolean = pause != null && day in pause.from..pause.until

/**
 * A break of [days] from [today] on: the plan begins again the day after it. A finish-by plan
 * keeps its daily pace, its finish date moved on by the days paused (one already past its
 * date goes on at its usual pace). Not for a Ramadan series, whose last day is fixed.
 */
fun Khatma.pauseFor(days: Int, today: Long): Khatma {
    if (series != null || isComplete) return this
    val n = days.coerceIn(1, MAX_PAUSE_DAYS)
    val until = today + n - 1
    val target = when {
        mode != PlanMode.FinishBy -> targetDay
        targetDay >= today -> targetDay + n
        else -> until + ceilDiv(TOTAL_PAGES - pagesDone, basePace.coerceAtLeast(1))
    }
    return copy(
        planStart = until + 1,
        planStartDone = pagesDone,
        targetDay = max(target, until + 1),
        pause = Pause(today, until),
    )
}

/**
 * Whether Home's card offers the break on [today] (owner, 11 Dec 2026, a kinder monthly break):
 * to a reader who has fallen behind, with today's share not yet read, so a few days away (the
 * monthly ʿudhr, travel, illness) move the finish date on instead of the pages piling up. The
 * plan screen offers it to everyone; not for a Ramadan or other series, nor while on a break.
 */
fun Khatma.breakOffered(today: Long): Boolean {
    if (series != null || isComplete || pausedOn(today)) return false
    val p = portion(today)
    if (p.waiting || p.done) return false
    return p.catchUp || p.overdue || Gaps.missedDays(this, today) > 0
}

/** The break ended early, on [today]: the plan begins again today, the unused days given back. */
fun Khatma.resume(today: Long): Khatma {
    val p = pause ?: return this
    if (!pausedOn(today)) return this
    val unused = p.until - today + 1
    return copy(
        planStart = today,
        planStartDone = doneAtStartOf(today),
        targetDay = if (mode == PlanMode.FinishBy) max(targetDay - unused, today) else targetDay,
        pause = if (today > p.from) Pause(p.from, today - 1) else null,
    )
}

/**
 * Khatma [number] of [total] planned together, the last of them due by [endDay]: Ramadan's last
 * day, or ([span]) the date the reader chose for two or more Khatmas of their own, such as two
 * this month (owner, 11 Dec 2026). Either way each begins the day after the one before is sealed.
 */
@Serializable
data class Series(val total: Int, val number: Int, val endDay: Long, val span: Boolean = false)

/**
 * Units a daily pace can be chosen in. Quarters and hizbs vary a little in length; a pace in
 * them is the Mushaf's average, rounded to whole pages.
 */
@Serializable
enum class PaceUnit(val inMushaf: Int) {
    Page(TOTAL_PAGES),
    Quarter(240),
    Hizb(60),
    Juz(30),
    ;

    /** Pages a day for [count] of this unit. */
    fun pages(count: Int): Int = (count * TOTAL_PAGES.toDouble() / inMushaf).roundToInt().coerceIn(1, TOTAL_PAGES)

    /** The nearest count of this unit to [pages] a day. */
    fun countOf(pages: Int): Int = (pages * inMushaf.toDouble() / TOTAL_PAGES).roundToInt().coerceAtLeast(1)
}

@Serializable
data class DayMark(val day: Long, val doneAtStart: Int)

@Serializable
data class CompletedKhatma(
    val startedOn: Long,
    val finishedOn: Long,
    /** The reader's name when it was sealed, for its letter ("" if none was set). */
    val name: String = "",
    /** The wax its letter was sealed with; null (Khatmas before the letter) takes the icon's. */
    val seal: AppIcon? = null,
    /** Days with some reading in it, and the longest run of whole portions (0: not recorded). */
    val daysRead: Int = 0,
    val longestStreak: Int = 0,
    /** Days the plan gave it when it was sealed, start to finish (0: not recorded). */
    val plannedDays: Int = 0,
    /** Pages read on each day (epoch day to pages), for the reader's own view of their reading. */
    val log: Map<Long, Int> = emptyMap(),
    /** The intention the Khatma was begun with ([Khatma.intention]), for its letter; "" if none. */
    val intention: String = "",
)

/** What one day of a Khatma asks for. */
data class DayPortion(
    /** First page of the portion. */
    val firstPage: Int,
    /** Last page of the portion. */
    val lastPage: Int,
    /** Pages in the portion. */
    val goal: Int,
    /** Pages read so far that day. */
    val read: Int,
    /** The day the Khatma will be finished at this rate. */
    val finishDay: Long,
    /** The finish date of a [PlanMode.FinishBy] plan has passed. */
    val overdue: Boolean,
    /** The portion is bigger than the plan's daily pace because days were missed. */
    val catchUp: Boolean,
    /** The plan has not begun yet (a Ramadan Khatma set up before Ramadan): nothing is asked. */
    val waiting: Boolean = false,
    /** Read in quarters: how many the portion holds (0: read in pages), and the first of them. */
    val quarters: Int = 0,
    val firstQuarter: Int = 0,
) {
    val done: Boolean get() = !waiting && read >= goal
}

val Khatma.nextPage: Int get() = min(pagesDone + 1, TOTAL_PAGES)

val Khatma.isComplete: Boolean get() = pagesDone >= TOTAL_PAGES

val Khatma.fraction: Float get() = pagesDone / TOTAL_PAGES.toFloat()

/** Pages a day the plan asked for when it was made. */
val Khatma.basePace: Int
    get() = when (mode) {
        PlanMode.DailyPortion -> pace
        PlanMode.FinishBy -> Plans.paceFor(planStart, targetDay, planStartDone)
    }

/** Pages done when [day] began. */
fun Khatma.doneAtStartOf(day: Long): Int =
    dayMark?.takeIf { it.day == day }?.doneAtStart ?: pagesDone

/**
 * The portion for [day], worked out from where the reader stood when that day began. On the day
 * the plan was changed after reading past the portion (Ahead), the day keeps the portion it was
 * read against ([Khatma.kept]), and its finish date is the new plan's.
 */
fun Khatma.portion(day: Long): DayPortion {
    val p = planned(day)
    val k = kept
    if (k == null || k.day != day || p.waiting) return p
    val start = p.firstPage - 1
    if (start >= TOTAL_PAGES) return p
    val count: Int
    val last: Int
    if (k.quarters > 0) {
        val done = Quarters.doneBy(start)
        count = min(k.quarters, Quarters.COUNT - done)
        last = Quarters.endPage(done + count).coerceIn(start + 1, TOTAL_PAGES)
    } else {
        count = 0
        last = (start + k.goal.coerceAtLeast(1)).coerceAtMost(TOTAL_PAGES)
    }
    return p.copy(
        lastPage = last,
        goal = last - start,
        // Read past it (as it was when the plan changed): the new plan's finish, from tomorrow.
        finishDay = if (pagesDone >= last) planned(day + 1).finishDay else p.finishDay,
        catchUp = false,
        quarters = count,
        firstQuarter = if (count > 0) Quarters.doneBy(start) + 1 else p.firstQuarter,
    )
}

/** The portion for [day] as the plan alone has it, without a day kept from an earlier plan. */
private fun Khatma.planned(day: Long): DayPortion {
    val start = doneAtStartOf(day)
    if (day < planStart) {
        return DayPortion(start + 1, start, 0, 0, targetDay, overdue = false, catchUp = false, waiting = true)
    }
    val left = TOTAL_PAGES - start
    val read = pagesDone - start
    if (left <= 0) {
        return DayPortion(TOTAL_PAGES, TOTAL_PAGES, 0, read, day, overdue = false, catchUp = false)
    }
    if (inQuarters) return quarterPortion(day, start, read)
    val goal: Int
    val finishDay: Long
    var overdue = false
    when (mode) {
        PlanMode.FinishBy -> if (day > targetDay) {
            overdue = true
            goal = min(left, basePace)
            finishDay = day + ceilDiv(left, basePace) - 1
        } else {
            goal = ceilDiv(left, (targetDay - day + 1).toInt())
            finishDay = targetDay
        }
        PlanMode.DailyPortion -> {
            goal = min(left, pace)
            finishDay = day + ceilDiv(left, pace) - 1
        }
    }
    return DayPortion(
        firstPage = start + 1,
        lastPage = start + goal,
        goal = goal,
        read = read,
        finishDay = finishDay,
        overdue = overdue,
        catchUp = mode == PlanMode.FinishBy && !overdue && goal > usualOn(day, inQuarters = false),
    )
}

/**
 * The portion for [day] read in quarters: whole quarters from the first not wholly read, the
 * last page being where the last of them ends. Like pages, a finish-by plan shares what is
 * left over the days left (missed days included), a daily pace keeps its count.
 */
private fun Khatma.quarterPortion(day: Long, start: Int, read: Int): DayPortion {
    val done = Quarters.doneBy(start)
    val left = Quarters.COUNT - done
    val base = baseQuarters.coerceAtLeast(1)
    var overdue = false
    val count: Int
    val finishDay: Long
    when (mode) {
        PlanMode.FinishBy -> if (day > targetDay) {
            overdue = true
            count = min(left, base)
            finishDay = day + ceilDiv(left, base) - 1
        } else {
            count = ceilDiv(left, (targetDay - day + 1).toInt())
            finishDay = targetDay
        }
        PlanMode.DailyPortion -> {
            count = min(left, base)
            finishDay = day + ceilDiv(left, base) - 1
        }
    }
    val last = Quarters.endPage(done + count).coerceIn(start + 1, TOTAL_PAGES)
    return DayPortion(
        firstPage = start + 1,
        lastPage = last,
        goal = last - start,
        read = read,
        finishDay = finishDay,
        overdue = overdue,
        catchUp = mode == PlanMode.FinishBy && !overdue && count > usualOn(day, inQuarters = true),
        quarters = count,
        firstQuarter = done + 1,
    )
}

/** Days left until [DayPortion.finishDay], counting [day] itself. */
fun DayPortion.daysLeft(day: Long): Int = (finishDay - day + 1).toInt().coerceAtLeast(0)

/**
 * The reader turned forward past [page]. Only the next unread page counts, so looking
 * something up elsewhere in the Mushaf never moves the Khatma.
 */
fun Khatma.markRead(page: Int, day: Long): Khatma =
    if (page != pagesDone + 1 || page > TOTAL_PAGES || (day < planStart && !pausedOn(day))) this else record(page, day)

/**
 * Turned on past the last page to seal the Khatma: every page from [passed] (the first page of
 * the page or open spread the reader turned on from) to the end is counted, however quickly that
 * last turn was made (audit R206-06: page 603 flicked past left the seal out of reach). Nothing
 * is counted unless every page before [passed] is read.
 */
fun Khatma.readToEnd(passed: Int, day: Long): Khatma {
    if (pagesDone + 1 < passed) return this
    var khatma = this
    while (khatma.pagesDone < TOTAL_PAGES) {
        val next = khatma.markRead(khatma.pagesDone + 1, day)
        if (next.pagesDone == khatma.pagesDone) break
        khatma = next
    }
    return khatma
}

/**
 * Today's portion read from a paper Mushaf, in one tap: the place moves to the portion's end.
 * Never onto the last page itself: the Khatma is sealed in the reader, on its last turn.
 */
fun Khatma.readOnPaper(day: Long): Khatma {
    val portion = portion(day)
    if (portion.waiting || portion.done) return this
    return record(min(portion.lastPage, TOTAL_PAGES - 1).coerceAtLeast(pagesDone), day)
}

/**
 * Sets the page reading continues from ("Where are you now?"). The place moves and nothing is
 * counted as read (tester, build 218: a jump of 300 pages read as a day done and "228 quarters
 * ahead"): the pages read today stay today's, no more, and the plan goes on from the new place
 * as if made anew today (a plan waiting for its day, or on a break, keeps its own start).
 */
fun Khatma.moveTo(nextPage: Int, day: Long): Khatma {
    val done = (nextPage - 1).coerceIn(0, TOTAL_PAGES - 1)
    if (done == pagesDone) return this
    // Back: what was read today past the new place is no longer read. On: today keeps its own count.
    val readToday = (min(pagesDone, done) - doneAtStartOf(day)).coerceAtLeast(0)
    val moved = placeAt(done, day, readToday)
    if (day < planStart || pausedOn(day)) return moved
    return moved.copy(planStart = day, planStartDone = moved.doneAtStartOf(day), targetDay = max(targetDay, day), kept = null, aheadAnswered = null)
}

/**
 * The place at [done] pages, with [readToday] of them (at most [done]) counted as read on [day]:
 * the day's log and its whole-portion mark follow, nothing else changes.
 */
private fun Khatma.placeAt(done: Int, day: Long, readToday: Int): Khatma {
    val read = readToday.coerceIn(0, done)
    val next = copy(
        pagesDone = done,
        dayMark = DayMark(day, done - read),
        log = if (read > 0) log + (day to read) else log - day,
    )
    return if (read > 0 && next.portion(day).done) next.copy(daysDone = daysDone + day) else next.copy(daysDone = daysDone - day)
}

/**
 * Takes back a tap of "read on paper" made on [day]: [before] the Khatma as it stood, [after] just
 * after the tap. With nothing read since, all is as it was. Read on in the app since, only the
 * paper's pages are taken back (tester, build 218: Undo dropped the pages really read after it):
 * the place stays where the reader is, and the day counts only what was read in the app.
 */
fun Khatma.undoPaper(before: Khatma, after: Khatma, day: Long): Khatma {
    if (startedOn != before.startedOn || isComplete) return this
    if (pagesDone <= after.pagesDone) return before
    val paper = (after.pagesDone - before.pagesDone).coerceAtLeast(0)
    val readToday = (pagesDone - doneAtStartOf(day) - paper).coerceAtLeast(0)
    return placeAt(pagesDone, day, readToday)
}

/** A new plan from [day] on that keeps the pages already read. */
fun Khatma.replan(mode: PlanMode, targetDay: Long, pace: Int, day: Long): Khatma = copy(
    mode = mode,
    planStart = day,
    planStartDone = doneAtStartOf(day),
    targetDay = max(targetDay, day),
    pace = pace.coerceAtLeast(1),
    // A plan made anew counts from today as any other: no day is kept from the one before.
    kept = null,
)

private fun Khatma.record(done: Int, day: Long): Khatma {
    val start = min(doneAtStartOf(day), done)
    val read = done - start
    val next = copy(
        pagesDone = done,
        dayMark = DayMark(day, start),
        log = if (read > 0) log + (day to read) else log - day,
    )
    val portion = next.portion(day)
    return if (read > 0 && portion.done) next.copy(daysDone = daysDone + day) else next.copy(daysDone = daysDone - day)
}

/** The longest run of days in a row with the whole portion read, one missed day a week forgiven. */
fun Khatma.longestStreak(): Int {
    var best = 0
    var run = 0
    var previous: Long? = null
    var lastGrace = Long.MIN_VALUE / 2
    for (d in daysDone.sorted()) {
        when {
            // Days of a break are not missed days: the run goes on over them.
            previous != null && (d == previous + 1 || (previous + 1 until d).all { pausedOn(it) }) -> run++
            previous != null && d == previous + 2 && (d - 1) - lastGrace >= GRACE_EVERY -> {
                run++
                lastGrace = d - 1
            }
            else -> {
                run = 1
                lastGrace = Long.MIN_VALUE / 2
            }
        }
        best = maxOf(best, run)
        previous = d
    }
    return best
}

/** A streak forgives one missed day in any week (owner: one day away must not undo weeks). */
const val GRACE_EVERY = 7

/** Days with some reading. */
val Khatma.daysRead: Int get() = log.count { it.value > 0 }

/**
 * Days in a row, up to and including [day], whose whole portion was read. A day not yet done
 * does not break the streak until it is over: the count then ends with yesterday. One missed
 * day in any week is forgiven ([GRACE_EVERY]): it does not count, but the streak goes on over
 * it, so a single busy day never undoes weeks of reading.
 */
fun Khatma.streak(day: Long): Int {
    val pending = day !in daysDone
    var d = if (pending) day - 1 else day
    var n = 0
    var lastGrace = Long.MAX_VALUE / 2
    while (true) {
        if (d in daysDone) {
            n++
            d--
            continue
        }
        // A break is gone over, not counted and not forgiven.
        if (pausedOn(d) && (n > 0 || pending)) {
            d--
            continue
        }
        val bridgeable = (n > 0 || (pending && d == day - 1)) && d - 1 in daysDone && lastGrace - d >= GRACE_EVERY
        if (!bridgeable) break
        lastGrace = d
        d--
    }
    return n
}

object Plans {
    /** A Khatma from [fromPage] that ends on [targetDay]. */
    fun finishBy(day: Long, targetDay: Long, fromPage: Int = 1): Khatma {
        val done = doneBefore(fromPage)
        // Fewer pages left than days (page 600 with a month to go): a page a day, and the day it
        // really ends, never "a page a day until 5 January" (owner, 8 Dec 2026).
        val target = max(min(targetDay, day + (TOTAL_PAGES - done) - 1), day)
        return create(PlanMode.FinishBy, day, target, paceFor(day, target, done), done)
    }

    /** A Khatma from [fromPage] that reads [pace] pages a day. */
    fun dailyPortion(day: Long, pace: Int, fromPage: Int = 1): Khatma {
        val done = doneBefore(fromPage)
        val perDay = pace.coerceAtLeast(1)
        return create(PlanMode.DailyPortion, day, finishDayFor(day, perDay, done), perDay, done)
    }

    /** Pages a day needed to finish on [targetDay] when [done] pages are read by [day]. */
    fun paceFor(day: Long, targetDay: Long, done: Int): Int =
        ceilDiv(TOTAL_PAGES - done, (targetDay - day + 1).toInt().coerceAtLeast(1))

    /** The day a [pace]-pages-a-day plan finishes when [done] pages are read by [day]. */
    fun finishDayFor(day: Long, pace: Int, done: Int): Long =
        day + ceilDiv(TOTAL_PAGES - done, pace.coerceAtLeast(1)) - 1

    private fun doneBefore(fromPage: Int) = (fromPage - 1).coerceIn(0, TOTAL_PAGES - 1)

    private fun create(mode: PlanMode, day: Long, target: Long, pace: Int, done: Int) = Khatma(
        mode = mode,
        planStart = day,
        planStartDone = done,
        targetDay = target,
        pace = pace,
        pagesDone = done,
        dayMark = DayMark(day, done),
        startedOn = day,
    )
}

private fun ceilDiv(a: Int, b: Int): Int = if (a <= 0) 0 else (a + b - 1) / b

/** A quiet look back over completed Khatmas, for the record (HistoryScreen). */
data class ReadingRecord(
    val khatmas: Int,
    /** Pages read in them: the whole Mushaf each time. */
    val pages: Int,
    /** Days a Khatma took, on average. */
    val averageDays: Int,
    /** Days with reading, over the Khatmas that kept count (null if none did). */
    val daysRead: Int?,
    /** The longest run of whole portions (null if no Khatma kept count). */
    val longestStreak: Int?,
)

fun readingRecord(completed: List<CompletedKhatma>): ReadingRecord? {
    if (completed.isEmpty()) return null
    val days = completed.sumOf { it.finishedOn - it.startedOn + 1 }
    val counted = completed.filter { it.daysRead > 0 }
    return ReadingRecord(
        khatmas = completed.size,
        pages = completed.size * TOTAL_PAGES,
        averageDays = ((days + completed.size / 2) / completed.size).toInt(),
        daysRead = counted.takeIf { it.isNotEmpty() }?.sumOf { it.daysRead },
        longestStreak = counted.maxOfOrNull { it.longestStreak }?.takeIf { it > 0 },
    )
}
