package dev.rattil.model

/**
 * The reading day ends at Fajr, not at midnight (audit R206-02): pages read after midnight and
 * before Fajr are the night's, counted to the day before, as a wird read in the night is. The
 * calendar date shown in the app stays the calendar's; only the reading counts this way.
 *
 * A reader who set a sitting, or the one reminder, earlier than Fajr (a reading before dawn)
 * has their day begin at that time instead, so that sitting is the new day's first. Pure
 * (ReadingDayTest).
 */
object ReadingDay {
    private const val DAY = 24 * 60

    /** The minute of the calendar day the reading day begins: Fajr, or an earlier set time. */
    fun start(times: DayTimes, settings: Settings?): Int {
        val earliest = when (settings?.mode) {
            ReadingMode.Times -> settings.clockTimes.firstOrNull()
            ReadingMode.Once -> settings.reminderMinute
            else -> null
        }
        return if (earliest != null && earliest in 0 until times.fajr) earliest else times.fajr
    }

    /** The reading day at [minute] of calendar day [date] (epoch days): before [start], the day before. */
    fun day(date: Long, minute: Int, start: Int): Long = if (minute < start) date - 1 else date

    /**
     * [minute] counted on the reading day: before [start] it runs on past the day's end (00:30
     * is 24:30 of the day before), so the night's sitting is still the latest one reached.
     */
    fun minute(minute: Int, start: Int): Int = if (minute < start) minute + DAY else minute
}
