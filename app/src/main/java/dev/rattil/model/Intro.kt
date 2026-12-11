package dev.rattil.model

/**
 * What the first-launch introduction gathers (ui/intro): the reader's name, where they are in
 * their Khatma, how they want to finish it, and the prayers they read after. Finishing it makes
 * the Khatma, so the reader ends on their first page, not on a form. Pure, tested (IntroTest).
 */
data class IntroChoice(
    val name: String,
    val startPage: Int,
    val plan: IntroPlan,
    val prayers: List<Prayer>,
    /** How the day is read: after [prayers], once a day, or at [times]. */
    val mode: ReadingMode = ReadingMode.Prayers,
    val times: List<Int> = Settings.DEFAULT_TIMES,
    /** Read in quarters when the plan comes to half a juz' a day or more. */
    val quarters: Boolean = true,
    /** «أنذكّرك؟» answered yes (and notifications allowed): the reminders on. */
    val reminders: Boolean = false,
)

/** How the reader wants to finish, as the intro asks it. */
sealed interface IntroPlan {
    /** In thirty days from today. */
    data object Month : IntroPlan

    /** By a day the reader picks. */
    data class ByDate(val day: Long) : IntroPlan

    /** A number of pages each day. */
    data class Pages(val pace: Int) : IntroPlan

    /** One Khatma in this Ramadan (offered only during the month). */
    data object Ramadan : IntroPlan

    companion object {
        /** Days the "in a month" plan gives. */
        const val MONTH_DAYS = 30

        /** The pages-a-day answer starts at one juz'. */
        const val DEFAULT_PACE = 20
    }
}

/** The Khatma this answer makes on [day], from [startPage]; [month] is the Ramadan under way. */
fun IntroPlan.khatma(day: Long, startPage: Int, month: Ramadan.Month?): Khatma = when (this) {
    IntroPlan.Month -> Plans.finishBy(day, day + IntroPlan.MONTH_DAYS - 1, startPage)
    is IntroPlan.ByDate -> Plans.finishBy(day, this.day, startPage)
    is IntroPlan.Pages -> Plans.dailyPortion(day, pace, startPage)
    IntroPlan.Ramadan -> month?.takeIf { day in it.first..it.last }?.let { Ramadan.first(it, 1, day, startPage) }
        ?: Plans.finishBy(day, day + IntroPlan.MONTH_DAYS - 1, startPage)
}

/** Whether [day] falls inside [month]: the only time the intro offers Ramadan (the plan also from mid-Sha'ban, [Ramadan.ahead]). */
fun Ramadan.Month?.isNow(day: Long): Boolean = this != null && day in first..last
