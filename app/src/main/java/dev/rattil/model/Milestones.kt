package dev.rattil.model

/**
 * A step along the Khatma worth a quiet moment in the reader. Little goals keep a reader going;
 * the finished Khatma itself has its own ceremony (the sealed letter), not one of these.
 */
sealed interface Milestone {
    /** Today's whole portion is read. */
    data object DayDone : Milestone

    /** Juz' [juz] (1..29) is now read to its last page. */
    data class JuzDone(val juz: Int) : Milestone

    /**
     * Today makes [days] days in a row with the whole portion read; [juz]: a juz' finished with
     * it, said on the same card (tester, build 218: the streak card took the juz' card's place
     * and the juz' was never mentioned).
     */
    data class Streak(val days: Int, val juz: Int? = null) : Milestone
}

object Milestones {
    /** Streaks worth a moment: 3 days, a week, then every week. */
    fun isStreakMoment(days: Int): Boolean = days == 3 || (days >= 7 && days % 7 == 0)

    /**
     * Whether the streak card carries its hadith (al-Bukhari 6464): at the first streak and then
     * every four weeks; between them the day's own Quran line (tester, build 218: the same hadith
     * five times in one Khatma of thirty days).
     */
    fun streakHadith(days: Int): Boolean = days == 3 || (days >= 28 && days % 28 == 0)

    /**
     * The juz' finished by reading on from [before] to [after] pages done. The last juz' ends
     * the Khatma, which has its own ceremony, so it is never one of them.
     */
    fun juzFinished(juzStarts: List<Int>, before: Int, after: Int, total: Int = TOTAL_PAGES): List<Int> =
        juzStarts.indices.mapNotNull { i ->
            val last = juzLastPage(juzStarts, i, total)
            (i + 1).takeIf { last in (before + 1)..after && last < total }
        }

    /**
     * The moment to show now that reading moved from [before] to [after] on [day], the largest
     * one if several arrive together (a streak, then a juz', then the day): one card, not three.
     * Null when nothing was reached, when reading went backwards, or when the Khatma is done.
     */
    fun reached(before: Khatma, after: Khatma, day: Long, juzStarts: List<Int>): Milestone? {
        if (after.pagesDone <= before.pagesDone || after.isComplete) return null
        val dayDone = day in after.daysDone && day !in before.daysDone
        val streak = if (dayDone) after.streak(day) else 0
        val juz = juzFinished(juzStarts, before.pagesDone, after.pagesDone).lastOrNull()
        return when {
            dayDone && isStreakMoment(streak) -> Milestone.Streak(streak, juz)
            juz != null -> Milestone.JuzDone(juz)
            dayDone -> Milestone.DayDone
            else -> null
        }
    }
}
