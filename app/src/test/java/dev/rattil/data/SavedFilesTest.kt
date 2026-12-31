package dev.rattil.data

import dev.rattil.model.AppIcon
import dev.rattil.model.AppState
import dev.rattil.model.CompletedKhatma
import dev.rattil.model.DayMark
import dev.rattil.model.Invite
import dev.rattil.model.KeptDay
import dev.rattil.model.Khatma
import dev.rattil.model.Look
import dev.rattil.model.MushafView
import dev.rattil.model.PaceUnit
import dev.rattil.model.Pause
import dev.rattil.model.PlanMode
import dev.rattil.model.Prayer
import dev.rattil.model.RamadanAhead
import dev.rattil.model.ReadingMode
import dev.rattil.model.Series
import dev.rattil.model.Settings
import dev.rattil.model.Sideways
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Saved state and backup files as each version of Rattil wrote them (test resources `saved/`),
 * every field set away from its default. Every later version must read every one of them
 * whole, value for value: an update or an old backup never loses anything.
 *
 * When the saved format changes (a field added, renamed or given a new meaning), the last test
 * fails: write the new file as `saved/state-b<build>.json` (and a backup beside it), keep the old
 * ones, and add the expected state below. Never edit an old file to make a test pass.
 */
class SavedFilesTest {
    private fun text(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResource("saved/$name")) { "missing saved/$name" }.readText()

    /** Everything a reader can have, as build 133 writes it. */
    private val b133 = AppState(
        settings = Settings(
            look = Look.Sepia,
            volumeKeys = false,
            keepScreenOn = false,
            sittings = true,
            city = "alexandria",
            dim = 0.25f,
            pageSound = true,
            reminders = true,
            introSeen = true,
            icon = AppIcon.Sapphire,
            iconFramed = false,
            readerName = "عبد الله",
            sittingPrayers = listOf(Prayer.Fajr, Prayer.Maghrib, Prayer.Isha),
            reminderMinute = 1230,
            cityAsked = true,
            hijriShift = -1,
            readingMode = ReadingMode.Times,
            sittingTimes = listOf(420, 1260),
            sideways = Sideways.LargePage,
            autoBackupFolder = "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FRattil",
        ),
        khatma = Khatma(
            mode = PlanMode.FinishBy,
            planStart = 20400,
            planStartDone = 40,
            targetDay = 20429,
            pace = 19,
            pagesDone = 75,
            dayMark = DayMark(20405, 70),
            log = mapOf(20400L to 10, 20401L to 12, 20403L to 13),
            startedOn = 20390,
            daysDone = setOf(20400L, 20401L, 20403L),
            series = Series(total = 3, number = 2, endDay = 20429),
            paceUnit = PaceUnit.Juz,
            gapAnswered = 20402,
        ),
        completed = listOf(
            CompletedKhatma(
                startedOn = 20300,
                finishedOn = 20329,
                name = "عبد الله",
                seal = AppIcon.Gold,
                daysRead = 27,
                longestStreak = 12,
                plannedDays = 30,
                log = mapOf(20300L to 20, 20329L to 24),
            ),
        ),
        lastPage = 76,
        secondsPerPage = 72.5f,
        readingTimes = mapOf(20400L to listOf(330, 1260), 20401L to listOf(335)),
        hintAnswered = 20398,
        version = 1,
    )

    /** Build 141 (1 Dec 2026): a break in the plan (Khatma.pause). */
    private val b141 = b133.copy(khatma = b133.khatma!!.copy(pause = Pause(20395, 20399)))

    /** Build 154 (4 Dec 2026): the day read in quarters (Khatma.quarters). */
    private val b154 = b141.copy(khatma = b141.khatma!!.copy(quarters = true))

    /** Build 170 (7 Dec 2026): the Khatma's intention, Ramadan with the imam, the year's letter. */
    private val b170 = b154.copy(
        settings = b154.settings.copy(imam = true, imamShift = 1),
        khatma = b154.khatma!!.copy(intention = "أن أختمه في رمضان"),
        completed = b154.completed.mapIndexed { i, c -> if (i == 0) c.copy(intention = "للوالدين") else c },
        yearLetterSeen = 1447,
    )

    /** Build 182 (11 Dec 2026): two or more Khatmas by the reader's own date (Series.span). */
    private val b182 = b170.copy(khatma = b170.khatma!!.copy(series = b170.khatma!!.series!!.copy(span = true)))

    /** Build 187 (11 Dec 2026): Ramadan's plan set ahead from mid-Sha'ban (AppState.ramadanAhead). */
    private val b187 = b182.copy(ramadanAhead = RamadanAhead(1448, 2, quarters = false))

    /** Build 207: the invitation after a sealed Khatma, put off once (model/Invite.kt). */
    private val b207 = b187.copy(invite = Invite.PutOff)

    /** Build 210 (20 Dec 2026): reading past the day's portion, the day kept and the answer (model/Ahead.kt). */
    private val b210 = b207.copy(khatma = b207.khatma!!.copy(kept = KeptDay(20405, 5, 2), aheadAnswered = DayMark(20405, 75)))

    /** Build 221 (25 Dec 2026): the size of the Mushaf's words (Settings.textStep). */
    private val b221 = b210.copy(settings = b210.settings.copy(textStep = 2))

    /** Build 222 (27 Dec 2026): the printed page or the flowing words (Settings.mushafView). */
    private val b222 = b221.copy(settings = b221.settings.copy(mushafView = MushafView.Flowing))

    /** Build 100 (29 Nov 2026): before the large page and the weekly copy. */
    private val b100 = b133.copy(settings = b133.settings.copy(sideways = Sideways.TwoPages, autoBackupFolder = null))

    /** Build 77 (28 Nov 2026): before the reading modes. */
    private val b77 = b100.copy(settings = b100.settings.copy(readingMode = null, sittingTimes = emptyList()))

    private fun readsWhole(name: String, expected: AppState) {
        val read = StateCodec.decode(text(name))
        assertNotNull("$name does not read", read)
        assertFalse("$name read only in part", read!!.lost)
        assertEquals(name, expected, read.state)
    }

    /** Larger words chosen before build 222 stay on the screen after the update; all others open the printed page. */
    @Test
    fun largerWordsStayAfterTheUpdate() {
        fun shown(name: String) = StateCodec.decode(text(name))!!.state.settings.mushafViewNow
        assertEquals(MushafView.Flowing, shown("state-b221.json"))
        assertEquals(MushafView.Printed, shown("state-b210.json"))
        assertEquals(MushafView.Printed, Settings().mushafViewNow)
        assertEquals(MushafView.Printed, Settings(textStep = 2, mushafView = MushafView.Printed).mushafViewNow)
        assertEquals(MushafView.Flowing, Settings(textStep = 0, mushafView = MushafView.Flowing).mushafViewNow)
    }

    @Test fun build222() = readsWhole("state-b222.json", b222)

    @Test fun build221() = readsWhole("state-b221.json", b221)

    @Test fun build210() = readsWhole("state-b210.json", b210)

    @Test fun build207() = readsWhole("state-b207.json", b207)

    @Test fun build187() = readsWhole("state-b187.json", b187)

    @Test fun build182() = readsWhole("state-b182.json", b182)

    @Test fun build170() = readsWhole("state-b170.json", b170)

    @Test fun build154() = readsWhole("state-b154.json", b154)

    @Test fun build141() = readsWhole("state-b141.json", b141)

    @Test fun build133() = readsWhole("state-b133.json", b133)

    @Test fun build100() = readsWhole("state-b100.json", b100)

    @Test fun build77() = readsWhole("state-b77.json", b77)

    @Test
    fun theEarliestBuilds() {
        val read = StateCodec.decode(text("state-early.json"))!!
        assertFalse(read.lost)
        val s = read.state
        assertEquals(Look.Night, s.settings.look)
        assertEquals(AppIcon.EmeraldPlain, s.settings.icon)
        assertEquals(ReadingMode.Once, s.settings.mode)
        assertEquals(33, s.khatma!!.pagesDone)
        assertEquals(PlanMode.DailyPortion, s.khatma!!.mode)
        assertEquals(20000L, s.khatma!!.startedOn)
        assertEquals(listOf(CompletedKhatma(startedOn = 19800, finishedOn = 19860)), s.completed)
        assertEquals(34, s.lastPage)
    }

    @Test
    fun backupFromBuild222() = assertEquals(b222, KhatmaFile.read(text("backup-b222.json")))

    @Test
    fun backupFromBuild221() = assertEquals(b221, KhatmaFile.read(text("backup-b221.json")))

    @Test
    fun backupFromBuild210() = assertEquals(b210, KhatmaFile.read(text("backup-b210.json")))

    @Test
    fun backupFromBuild207() = assertEquals(b207, KhatmaFile.read(text("backup-b207.json")))

    @Test
    fun backupFromBuild187() = assertEquals(b187, KhatmaFile.read(text("backup-b187.json")))

    @Test
    fun backupFromBuild182() = assertEquals(b182, KhatmaFile.read(text("backup-b182.json")))

    @Test
    fun backupFromBuild170() = assertEquals(b170, KhatmaFile.read(text("backup-b170.json")))

    @Test
    fun backupFromBuild154() = assertEquals(b154, KhatmaFile.read(text("backup-b154.json")))

    @Test
    fun backupFromBuild141() = assertEquals(b141, KhatmaFile.read(text("backup-b141.json")))

    @Test
    fun backupFromBuild133() = assertEquals(b133, KhatmaFile.read(text("backup-b133.json")))

    @Test
    fun backupFromBuild77() = assertEquals(b77, KhatmaFile.read(text("backup-b77.json")))

    /** Written and read again by this build, nothing changes. */
    @Test
    fun thisBuildReadsWhatItWrites() {
        assertEquals(b222, StateCodec.decode(StateCodec.encode(b222))!!.state)
        assertEquals(b222, KhatmaFile.read(KhatmaFile.write(b222)))
    }

    /**
     * The guard: this build writes exactly the fields of the newest saved file. A change to the
     * saved format fails here until a file of the new format is added (see the class comment).
     */
    @Test
    fun theNewestSavedFileHasEveryFieldThisBuildWrites() {
        val written = paths(Json.parseToJsonElement(StateCodec.encode(b222)))
        val newest = paths(Json.parseToJsonElement(text("state-b222.json")))
        assertEquals(
            "The saved format changed: add saved/state-b<build>.json of the new format (keep the old ones) and its test",
            newest.sorted(),
            written.sorted(),
        )
    }

    /** Every key path in [e]: settings.look, khatma.series.total, completed[].seal … */
    private fun paths(e: JsonElement, at: String = ""): Set<String> = when (e) {
        is JsonObject -> e.flatMap { (k, v) ->
            // Map keys (days) are data, not fields.
            val key = if (k.toLongOrNull() != null) "#" else k
            paths(v, if (at.isEmpty()) key else "$at.$key") + (if (at.isEmpty()) key else "$at.$key")
        }.toSet()
        is JsonArray -> e.flatMap { paths(it, "$at[]") }.toSet()
        else -> emptySet()
    }
}
