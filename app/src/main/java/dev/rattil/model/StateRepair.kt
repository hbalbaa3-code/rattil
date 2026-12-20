package dev.rattil.model

/**
 * Keeping the reader's progress safe whatever is on disk: the saved state's version (with a
 * place for migrations), values kept in their ranges, and a check for backup files. Pure, so
 * it is tested (StateRepairTest).
 */
object StateRepair {
    /**
     * The shape of [AppState] as this build writes it. Bump it, and add a step to [migrate],
     * whenever a field changes meaning; a new field with a default needs no bump. A file from
     * before versions existed reads as version 1.
     */
    const val VERSION = 1

    /** [state] brought up to [VERSION]. A state from a newer build is kept as it is. */
    fun migrate(state: AppState): AppState {
        val s = state
        // when (s.version) { 1 -> ...; } : the place for each step, oldest first.
        return if (s.version < VERSION) s.copy(version = VERSION) else s
    }

    /** What is impossible in [state]; empty when it is sound. A backup with any of these is refused. */
    fun problems(state: AppState): List<String> = buildList {
        if (state.lastPage !in 1..TOTAL_PAGES) add("lastPage ${state.lastPage}")
        state.khatma?.let { k ->
            if (k.pace !in 1..TOTAL_PAGES) add("pace ${k.pace}")
            if (k.pagesDone !in 0..TOTAL_PAGES) add("pagesDone ${k.pagesDone}")
            if (k.planStartDone !in 0..TOTAL_PAGES) add("planStartDone ${k.planStartDone}")
            if (k.targetDay < k.planStart) add("targetDay before planStart")
            k.dayMark?.let { if (it.doneAtStart !in 0..TOTAL_PAGES) add("dayMark ${it.doneAtStart}") }
            k.kept?.let { if (it.goal !in 0..TOTAL_PAGES || it.quarters !in 0..Quarters.COUNT) add("kept ${it.goal}/${it.quarters}") }
            k.aheadAnswered?.let { if (it.doneAtStart !in 0..TOTAL_PAGES) add("aheadAnswered ${it.doneAtStart}") }
            if (k.log.values.any { it !in 0..TOTAL_PAGES }) add("log")
            k.series?.let { if (it.total !in 1..MAX_SERIES || it.number !in 1..it.total) add("series ${it.number}/${it.total}") }
        }
        if (state.completed.any { it.finishedOn < it.startedOn || it.daysRead < 0 || it.longestStreak < 0 }) add("completed")
        state.settings.reminderMinute?.let { if (it !in 0 until 24 * 60) add("reminderMinute $it") }
        if (state.settings.hijriShift !in -Ramadan.MAX_SHIFT..Ramadan.MAX_SHIFT) add("hijriShift ${state.settings.hijriShift}")
        state.ramadanAhead?.let { if (it.total !in 1..MAX_SERIES) add("ramadanAhead ${it.total}") }
    }

    /**
     * [state] with every value back in its range: the app's own file is repaired rather than
     * refused, so one bad number never stops the app from opening or loses the Khatma.
     */
    fun sanitized(state: AppState): AppState = state.copy(
        lastPage = state.lastPage.coerceIn(1, TOTAL_PAGES),
        khatma = state.khatma?.let(::sanitized),
        completed = state.completed.map {
            it.copy(
                finishedOn = maxOf(it.finishedOn, it.startedOn),
                daysRead = it.daysRead.coerceAtLeast(0),
                longestStreak = it.longestStreak.coerceAtLeast(0),
                name = it.name.take(MAX_NAME),
                intention = it.intention.take(MAX_INTENTION),
                plannedDays = it.plannedDays.coerceAtLeast(0),
                log = it.log.filterValues { n -> n > 0 }.mapValues { (_, v) -> v.coerceAtMost(TOTAL_PAGES) },
            )
        },
        secondsPerPage = state.secondsPerPage?.takeIf { it.isFinite() && it in Pace.MIN_SECONDS..Pace.MAX_SECONDS },
        readingTimes = state.readingTimes.mapValues { (_, minutes) -> minutes.filter { it in 0 until 24 * 60 } },
        ramadanAhead = state.ramadanAhead?.let { it.copy(total = it.total.coerceIn(1, MAX_SERIES)) },
        settings = state.settings.copy(
            look = if (state.settings.look == Look.Amoled) Look.Night else state.settings.look,
            readerName = state.settings.readerName.take(MAX_NAME),
            reminderMinute = state.settings.reminderMinute?.takeIf { it in 0 until 24 * 60 },
            hijriShift = state.settings.hijriShift.coerceIn(-Ramadan.MAX_SHIFT, Ramadan.MAX_SHIFT),
            imamShift = state.settings.imamShift.coerceIn(-1, 1),
            dim = state.settings.dim.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f,
            sittingPrayers = state.settings.sittingPrayers.distinct(),
            sittingTimes = state.settings.sittingTimes.filter { it in 0 until 24 * 60 }.distinct().sorted().take(Settings.MAX_TIMES),
        ),
    )

    private fun sanitized(k: Khatma): Khatma {
        val done = k.pagesDone.coerceIn(0, TOTAL_PAGES)
        return k.copy(
            pace = k.pace.coerceIn(1, TOTAL_PAGES),
            pagesDone = done,
            planStartDone = k.planStartDone.coerceIn(0, done),
            targetDay = maxOf(k.targetDay, k.planStart),
            dayMark = k.dayMark?.let { it.copy(doneAtStart = it.doneAtStart.coerceIn(0, TOTAL_PAGES)) },
            kept = k.kept?.let { it.copy(goal = it.goal.coerceIn(0, TOTAL_PAGES), quarters = it.quarters.coerceIn(0, Quarters.COUNT)) },
            aheadAnswered = k.aheadAnswered?.let { it.copy(doneAtStart = it.doneAtStart.coerceIn(0, TOTAL_PAGES)) },
            intention = k.intention.take(MAX_INTENTION),
            log = k.log.filterValues { it > 0 }.mapValues { (_, v) -> v.coerceAtMost(TOTAL_PAGES) },
            series = k.series?.let { s ->
                val total = s.total.coerceIn(1, MAX_SERIES)
                s.copy(total = total, number = s.number.coerceIn(1, total))
            },
        )
    }

    /** The most Khatmas a Ramadan series can hold (one a day, at most). */
    const val MAX_SERIES = 30

    const val MAX_NAME = 40

    /** The most a Khatma's intention (niyyah) holds, in characters. */
    const val MAX_INTENTION = 120
}
