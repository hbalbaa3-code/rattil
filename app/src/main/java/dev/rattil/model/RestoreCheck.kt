package dev.rattil.model

/**
 * What restoring a backup would take off this phone (tester, build 218: a restore erased a sealed
 * Khatma, its letter and the record, though the message said only "It replaces your current
 * Khatma and settings"). Restoring replaces everything, so the reader is told plainly what is here
 * now and not in the copy, and offered to save this phone's own copy first. Pure (RestoreCheckTest).
 */
object RestoreCheck {
    /**
     * [lostKhatmas] sealed Khatmas on the phone that the copy does not hold (each with its letter);
     * [herePage] and [copyPage] the page the Khatma under way goes on from here and in the copy
     * (null: none), told only when they differ; [lostDays] reading days in the record here past
     * what the copy holds.
     */
    data class Loss(val lostKhatmas: Int, val herePage: Int?, val copyPage: Int?, val lostDays: Int) {
        val placeDiffers: Boolean get() = herePage != copyPage
        val none: Boolean get() = lostKhatmas == 0 && !placeDiffers && lostDays == 0
    }

    fun of(here: AppState, copy: AppState): Loss {
        fun key(c: CompletedKhatma) = c.startedOn to c.finishedOn
        val kept = copy.completed.map(::key).toSet()
        val lost = here.completed.count { key(it) !in kept }
        val herePage = here.khatma?.takeIf { !it.isComplete }?.nextPage
        val copyPage = copy.khatma?.takeIf { !it.isComplete }?.nextPage
        // Reading days of the Khatma under way that the copy does not have (same Khatma: days
        // logged here after the copy; another Khatma: all of them).
        val hereLog = here.khatma?.log.orEmpty().filterValues { it > 0 }.keys
        val copyLog = copy.khatma?.takeIf { it.startedOn == here.khatma?.startedOn }?.log.orEmpty().filterValues { it > 0 }.keys
        return Loss(lost, herePage, copyPage, (hereLog - copyLog).size)
    }
}
