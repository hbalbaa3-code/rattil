package dev.rattil.model

import kotlinx.serialization.Serializable

/** Reading looks. Every screen, the Mushaf page included, follows the chosen one. */
@Serializable
enum class Look {
    Paper, Sepia, Night,

    /** Merged into Night in build 158 (owner: two dark looks that look alike); kept so older state reads. */
    Amoled,
    EInk,

    /** Paper through the day, Night from Isha until Fajr. */
    Auto;

    /** The look to draw with while it is [now]'s prayer time. */
    fun at(now: Prayer): Look = when {
        this == Amoled -> Night
        this != Auto -> this
        now == Prayer.Isha -> Night
        else -> Paper
    }

    companion object {
        /** The looks a reader can choose, in order. */
        val choices: List<Look> = Look.entries - Look.Amoled
    }
}

/**
 * The home-screen icon: a wax seal with «وَرَتِّلِ» engraved, in one of five waxes, on a
 * background in its own colour or without. Framed is an adaptive icon on a velvet of the wax's
 * own tone: the same on every launcher. Frameless is a plain picture: some launchers draw it straight on the
 * wallpaper (One UI on the owner's A56, Console), others put it on a white plate (One UI on an
 * S26 Ultra). Each colour and frame is an activity-alias in the manifest; one is enabled.
 */
@Serializable
enum class AppIcon {
    Emerald, Oxblood, Sapphire, Gold, Pearl,

    /**
     * Retired: the "No frame" test of builds 29 and 30, stored by a phone that chose it. It reads
     * as frameless emerald (see Settings.iconFramedNow).
     */
    EmeraldPlain;

    /** No longer offered in Settings. */
    val retired: Boolean get() = this == EmeraldPlain

    /** The colour this choice stands for now. */
    val current: AppIcon get() = if (retired) Emerald else this

    /** The alias's class name, relative to the app's namespace (as in the manifest). */
    fun alias(framed: Boolean): String = ".Icon${current.name}" + if (framed) "" else "Plain"

    companion object {
        val Default = Emerald

        /** The colours Settings offers. */
        val choices: List<AppIcon> get() = entries.filterNot { it.retired }

        /** Every launcher alias in the manifest. */
        val aliases: List<String> get() = choices.flatMap { listOf(it.alias(framed = true), it.alias(framed = false)) }

        /**
         * Which aliases to switch, in order: the chosen one is enabled before any other is
         * disabled, so the app never has no launcher entry, even for a moment.
         */
        fun switchTo(alias: String): List<Pair<String, Boolean>> =
            listOf(alias to true) + aliases.filter { it != alias }.map { it to false }
    }
}

/** How the day's portion is read. */
@Serializable
enum class ReadingMode { Prayers, Once, Times }

/** The phone on its side: the open Mushaf (two pages), or one large page to scroll down. */
@Serializable
enum class Sideways { TwoPages, LargePage }

/**
 * How the Mushaf is shown (owner, 27 Dec 2026: both, the reader's choice): each page line for line
 * as the Complex's print sets it, in its page fonts, or its words flowing across the screen at the
 * size the reader picks, in the Complex's Hafs 3.0 font.
 */
@Serializable
enum class MushafView { Printed, Flowing }

@Serializable
data class Settings(
    val look: Look = Look.Paper,
    /** Volume down turns to the next page, volume up to the previous one. */
    val volumeKeys: Boolean = true,
    val keepScreenOn: Boolean = true,
    /** Share today's portion out after the five prayers. */
    val sittings: Boolean = true,
    /** City for prayer times (see Cities); null follows the phone's time zone. */
    val city: String? = null,
    /** How much the reader dims the page below the screen's own brightness, 0 to 1. */
    val dim: Float = 0f,
    /** A soft paper sound on each page turn. */
    val pageSound: Boolean = false,
    /** A quiet reminder after each prayer whose sitting is still unread. */
    val reminders: Boolean = false,
    /** The first-launch introduction has been shown. */
    val introSeen: Boolean = false,
    /** The home-screen icon's colour; it changes when the reader leaves the app (see AppIcons). */
    val icon: AppIcon = AppIcon.Default,
    /** The background in the seal's own colour (the same on every launcher); off for the seal alone. */
    val iconFramed: Boolean = true,
    /** The reader's name, for the letter that seals each Khatma; kept only on the phone. */
    val readerName: String = "",
    /** The prayers after which a sitting is read (one to five), in the order of the day. */
    val sittingPrayers: List<Prayer> = Prayer.entries,
    /** Without sittings, when the one reminder comes (minutes after midnight); null: after Asr. */
    val reminderMinute: Int? = null,
    /** Home has asked once which city is right, the phone's zone having none of its own. */
    val cityAsked: Boolean = false,
    /** The Hijri month here begins this many days after Umm al-Qura's (-1, 0 or 1; Ramadan.of). */
    val hijriShift: Int = 0,
    /** With [sittings] on, whether they follow prayers or set times; null (older state): prayers. */
    val readingMode: ReadingMode? = null,
    /** At set times: when each sitting is (minutes after midnight, one to five). */
    val sittingTimes: List<Int> = emptyList(),
    /** How a screen on its side shows the Mushaf. */
    val sideways: Sideways = Sideways.TwoPages,
    /** A weekly copy of the backup file in a folder the reader chose (a content tree URI). */
    val autoBackupFolder: String? = null,
    /** Ramadan with the imam: a second card on Home for the juz' tonight's Taraweeh reads. */
    val imam: Boolean = false,
    /** The reader's masjid runs this many nights ahead of night n reading juz' n (-1, 0 or 1). */
    val imamShift: Int = 0,
    /** How large the Mushaf's words are: 0, the usual size, each page whole; more, larger (TextSteps). */
    val textStep: Int = 0,
    /** The printed page or the flowing words, as chosen; null: not chosen yet ([mushafViewNow]). */
    val mushafView: MushafView? = null,
) {
    /**
     * How the Mushaf is shown now. A reader who never chose keeps larger words picked before build 222,
     * which only the flowing words can show (owner, 28 Dec 2026); anyone else has the printed page.
     */
    val mushafViewNow: MushafView
        get() = mushafView ?: if (textStep > 0) MushafView.Flowing else MushafView.Printed

    /** How the day's portion is read: after prayers, once a day, or at set times. */
    val mode: ReadingMode
        get() = when {
            !sittings -> ReadingMode.Once
            readingMode == ReadingMode.Times -> ReadingMode.Times
            else -> ReadingMode.Prayers
        }

    /** The set times, sorted and within the day, never none. */
    val clockTimes: List<Int>
        get() = sittingTimes.filter { it in 0 until 24 * 60 }.distinct().sorted().take(MAX_TIMES).ifEmpty { DEFAULT_TIMES }

    /** The set times when the day is read by the clock, else null (for Reminders). */
    val reminderClock: List<Int>? get() = if (mode == ReadingMode.Times) clockTimes else null

    /** These settings read in [next] way; [sittings] kept in step for older code and backups. */
    fun withMode(next: ReadingMode): Settings = copy(readingMode = next, sittings = next != ReadingMode.Once)

    /** The prayers chosen for sittings, never none, in the order of the day. */
    val sittingsAfter: List<Prayer> get() = sittingPrayers.distinct().sorted().ifEmpty { Prayer.entries }

    /** Today's [portion] as these settings share it out, or null without sittings. */
    fun sittingsOf(portion: DayPortion?): List<Sitting>? = when {
        portion == null -> null
        mode == ReadingMode.Prayers -> portion.sittings(sittingsAfter)
        mode == ReadingMode.Times -> portion.sittingsAt(clockTimes)
        else -> null
    }

    companion object {
        const val MAX_TIMES = 5
        val DEFAULT_TIMES = listOf(7 * 60, 14 * 60, 21 * 60)
    }

    /** Whether the icon has its frame, the retired "No frame" test counting as frameless. */
    val iconFramedNow: Boolean get() = iconFramed && !icon.retired

    /** The launcher alias these settings ask for. */
    val iconAlias: String get() = icon.alias(iconFramedNow)
}

/** Everything Rattil remembers, stored as one JSON document (see AppStore). */
@Serializable
data class AppState(
    val settings: Settings = Settings(),
    val khatma: Khatma? = null,
    val completed: List<CompletedKhatma> = emptyList(),
    /** The last Mushaf page shown, for "open the Mushaf where I stopped". */
    val lastPage: Int = 1,
    /** Seconds a page takes this reader, learnt from their turns (model/Habits.kt Pace); null: not yet. */
    val secondsPerPage: Float? = null,
    /** Minutes of the day reading sessions began, by epoch day, the last two weeks (Habits). */
    val readingTimes: Map<Long, List<Int>> = emptyMap(),
    /** The day a reminder or sitting suggestion was last answered (Habits.hint). */
    val hintAnswered: Long? = null,
    /** The last Hijri year whose letter was opened or put off on Home (YearLetters.due); 0: none. */
    val yearLetterSeen: Int = 0,
    /** A Ramadan plan set ahead while a Khatma is under way (Ramadan.settle); null: none. */
    val ramadanAhead: RamadanAhead? = null,
    /** The invitation to send Rattil to someone and write about it (model/Invite.kt); null: no Khatma sealed since it came. */
    val invite: Invite? = null,
    /** The shape this state was written in (StateRepair.VERSION); files from before versions are 1. */
    val version: Int = 1,
)
