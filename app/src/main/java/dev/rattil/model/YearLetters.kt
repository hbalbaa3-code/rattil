package dev.rattil.model

/**
 * The year's letter (owner, 7 Dec 2026): when a Hijri year ends, a sealed letter of what it held,
 * numbers only, as the record tells them (no charts, no grades). Nothing is stored: every figure
 * comes again from the Khatmas' day-by-day logs, so the letters of past years stay on the record.
 */
object YearLetters {
    data class Year(
        val hijriYear: Int,
        /** Khatmas sealed in the year. */
        val khatmas: Int,
        /** Days with some reading. */
        val daysRead: Int,
        /** The longest run of days in a row with some reading. */
        val longestRun: Int,
        val pages: Int,
        /** The Hijri month (1–12) with the most reading days, when the year had more than one. */
        val dearestMonth: Int?,
    )

    /** Pages read on each day, across every Khatma (sealed and current; a day shared by two adds up). */
    fun days(completed: List<CompletedKhatma>, current: Khatma?): Map<Long, Int> {
        val all = HashMap<Long, Int>()
        (completed.map { it.log } + listOfNotNull(current?.log)).forEach { log ->
            log.forEach { (day, pages) -> if (pages > 0) all[day] = (all[day] ?: 0) + pages }
        }
        return all
    }

    /** The year [hijriYear] as the logs tell it; null when nothing was read in it. */
    fun of(hijriYear: Int, completed: List<CompletedKhatma>, current: Khatma?, shift: Int = 0): Year? {
        val inYear = days(completed, current).filterKeys { Hijri.of(it, shift)?.year == hijriYear }
        if (inYear.isEmpty()) return null
        val sorted = inYear.keys.sorted()
        var longest = 1
        var run = 1
        for (i in 1 until sorted.size) {
            run = if (sorted[i] == sorted[i - 1] + 1) run + 1 else 1
            longest = maxOf(longest, run)
        }
        val byMonth = sorted.groupBy { Hijri.of(it, shift)?.month ?: 0 }.filterKeys { it in 1..12 }
        val dearest = if (byMonth.size > 1) {
            byMonth.entries.maxWith(compareBy({ it.value.size }, { e -> e.value.sumOf { inYear[it] ?: 0 } })).key
        } else {
            null
        }
        return Year(
            hijriYear = hijriYear,
            khatmas = completed.count { Hijri.of(it.finishedOn, shift)?.year == hijriYear },
            daysRead = sorted.size,
            longestRun = longest,
            pages = inYear.values.sum(),
            dearestMonth = dearest,
        )
    }

    /** Years that have ended and held some reading, newest first: the letters the record keeps. */
    fun ended(today: Long, completed: List<CompletedKhatma>, current: Khatma?, shift: Int = 0): List<Int> {
        val now = Hijri.of(today, shift)?.year ?: return emptyList()
        return days(completed, current).keys
            .mapNotNull { Hijri.of(it, shift)?.year }
            .filter { it < now }
            .distinct()
            .sortedDescending()
    }

    /**
     * The letter to offer on Home: in Muharram, the year just ended, if it held reading and its
     * letter was not yet opened or put off ([seen] is the last year seen). Null otherwise.
     */
    fun due(today: Long, seen: Int, completed: List<CompletedKhatma>, current: Khatma?, shift: Int = 0): Int? {
        val now = Hijri.of(today, shift) ?: return null
        if (now.month != 1) return null
        val last = now.year - 1
        if (seen >= last) return null
        return last.takeIf { of(it, completed, current, shift) != null }
    }
}

/**
 * The day the year's occasions are read on (the year's letter in Muharram, the imam's juz' in
 * Ramadan). The real day, always, except in the test bot, which sets [testDay] to show them in
 * any month. Nothing in the app sets it.
 */
object Occasions {
    @Volatile
    var testDay: Long? = null

    fun day(real: Long): Long = testDay ?: real
}
