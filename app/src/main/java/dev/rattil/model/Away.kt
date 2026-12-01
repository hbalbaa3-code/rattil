package dev.rattil.model

/**
 * The reminder for a reader who has stayed away (owner, 1 Dec 2026): after three days without
 * opening Rattil, one warm word with where reading stopped and «جدد العهد بصفحة واحدة», then once
 * more at seven days, then silence. At the time the reader usually reads, else after Asr. Never
 * while the plan rests (a break), without a Khatma, or with reminders off. Pure (AwayTest).
 */
object Away {
    /** Days away before each of the two reminders. */
    val STAGES = listOf(3, 7)

    /** The minute the reader usually begins (the middle of their first sessions), if known. */
    fun usualMinute(times: Map<Long, List<Int>>): Int? {
        val firsts = times.values.mapNotNull { it.firstOrNull() }.sorted()
        return if (firsts.size < 3) null else firsts[firsts.size / 2]
    }

    /** The stage after [stage] (3 then 7), or null when there is none. */
    fun next(stage: Int): Int? = STAGES.firstOrNull { it > stage }

    /** Whether the reminder for [stage] days away should be said on [today], [lastDay] the last day the app was open. */
    fun due(state: AppState, today: Long, lastDay: Long, stage: Int): Boolean {
        val k = state.khatma ?: return false
        return state.settings.reminders && !k.isComplete && !k.pausedOn(today) && today - lastDay >= stage
    }

    /** Its hadith: keep going, however little (6464); then what is being left (Muslim 804). */
    fun hadith(stage: Int): Hadith = if (stage >= 7) Hadith.Intercessor else Hadith.Consistency
}
