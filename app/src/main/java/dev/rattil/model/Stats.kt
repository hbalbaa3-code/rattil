package dev.rattil.model

import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The reader's own reading, told quietly in the record in three figures and one line: days
 * read this month, pages on a reading day, minutes a juz' takes, and the prayer most sittings
 * follow. No targets, grades or comparisons: only what they did. Pure, tested (StatsTest).
 */
object Stats {
    /** Days looked back over for an ordinary reading day: twelve weeks. */
    const val DAYS = 84

    /** Sessions needed before saying when this reader mostly reads. */
    const val MIN_SESSIONS = 5

    data class View(
        /** Days with reading in the calendar month of today, today included. */
        val daysThisMonth: Int,
        /** Pages on an ordinary reading day (the median over [DAYS] days), or null. */
        val usualPages: Int?,
        /** Minutes a juz' (twenty pages) takes at this reader's pace, or null if not learnt yet. */
        val juzMinutes: Int?,
        /** The prayer after which most sittings begin, or null when there are too few. */
        val mostlyAfter: Prayer?,
        /** Around when most sittings begin (minutes after midnight, to the half hour), or null. */
        val mostlyAround: Int? = null,
    ) {
        val empty: Boolean get() = daysThisMonth == 0 && usualPages == null
    }

    /** Every day's pages, from the running Khatma and the sealed ones. */
    fun allDays(khatma: Khatma?, completed: List<CompletedKhatma>): Map<Long, Int> {
        val all = HashMap<Long, Int>()
        (completed.map { it.log } + listOfNotNull(khatma?.log)).forEach { log ->
            log.forEach { (d, n) -> if (n > 0) all[d] = (all[d] ?: 0) + n }
        }
        return all
    }

    fun of(
        days: Map<Long, Int>,
        today: Long,
        readingTimes: Map<Long, List<Int>>,
        prayerAt: (minute: Int) -> Prayer,
        secondsPerPage: Float?,
    ): View {
        val monthStart = LocalDate.ofEpochDay(today).withDayOfMonth(1).toEpochDay()
        val thisMonth = (monthStart..today).count { (days[it] ?: 0) > 0 }
        val read = (today - DAYS + 1..today).mapNotNull { d -> days[d]?.takeIf { it > 0 } }.sorted()
        val usual = if (read.isEmpty()) null else read[read.size / 2]
        val after = readingTimes.values.flatten().map { prayerAt(it) }
            .groupingBy { it }.eachCount()
            .takeIf { it.values.sum() >= MIN_SESSIONS }
            ?.maxByOrNull { it.value }?.key
        val juz = secondsPerPage?.let { (20 * it / 60f).roundToInt().coerceAtLeast(1) }
        val starts = readingTimes.values.flatten().sorted()
        val around = starts.takeIf { it.size >= MIN_SESSIONS }?.let { ((it[it.size / 2] + 15) / 30 * 30) % (24 * 60) }
        return View(thisMonth, usual, juz, after, around)
    }
}
