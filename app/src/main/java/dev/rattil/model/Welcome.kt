package dev.rattil.model

/**
 * Coming back to Rattil: after a while away (three hours, or a new day) Home greets the
 * reader by name, says one thing about where they stand, then settles into itself. Pure, so
 * the choice of words is tested (WelcomeTest); the words are in strings (ui/home/Welcome.kt).
 */
object Welcome {
    const val AWAY_MILLIS = 3 * 60 * 60 * 1000L

    /** Days away from which the greeting says "welcome back" and where reading goes on. */
    const val BACK_DAYS = 2

    /** Days away from which it also says the plan can be changed. */
    const val LONG_DAYS = 7

    /**
     * Greets when the app was last left [AWAY_MILLIS] ago or on another day. Never on the very
     * first opening ([lastSeen] null), which has its own introduction.
     */
    fun due(lastSeen: Long?, now: Long, lastDay: Long?, today: Long): Boolean =
        lastSeen != null && (now - lastSeen >= AWAY_MILLIS || (lastDay != null && lastDay != today))

    sealed interface Line {
        /** No Khatma running: the greeting alone. */
        data object None : Line

        /** The plan begins in [days] days (a Ramadan Khatma set up before Ramadan). */
        data class Waiting(val days: Int) : Line

        /** In a break the reader asked for, until [until] (an epoch day). */
        data class Paused(val until: Long) : Line

        data object DayDone : Line

        /**
         * Back after [days] days: reading goes on at [page]; [spread] when missed days are shared
         * out, false when the finish moves back, null while Home asks which it should be.
         */
        data class Back(val page: Int, val days: Int, val spread: Boolean?) : Line

        /** The [day]th day in a row about to be read (the streak so far plus today). */
        data class Streak(val day: Int) : Line

        /** What is left today: [sittings] still unread (null without sittings) and [pages]. */
        data class Left(val sittings: Int?, val pages: Int) : Line
    }

    /** The one thing worth saying, most important first: today done, a long absence, a streak, what is left. */
    fun line(khatma: Khatma?, portion: DayPortion?, sittings: List<Sitting>?, today: Long, lastDay: Long?): Line {
        // The missed days are asked about under the card: the greeting does not answer for the reader.
        val asking = Gaps.question(khatma, today) != null
        if (khatma == null || portion == null) return Line.None
        if (portion.waiting && khatma.pausedOn(today)) return Line.Paused(khatma.pause!!.until)
        if (portion.waiting) return Line.Waiting((khatma.planStart - today).toInt())
        if (portion.read >= portion.goal) return Line.DayDone
        val away = if (lastDay == null) 0 else (today - lastDay).toInt()
        if (away >= BACK_DAYS) return Line.Back(khatma.nextPage, away, if (asking) null else khatma.mode == PlanMode.FinishBy)
        val streak = khatma.streak(today)
        if (streak >= 2) return Line.Streak(streak + 1)
        return Line.Left(sittings?.count { !it.done }, portion.goal - portion.read)
    }
}
