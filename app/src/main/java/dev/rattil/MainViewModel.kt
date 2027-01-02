package dev.rattil

import dev.rattil.model.ReadingMode
import dev.rattil.model.khatma
import dev.rattil.model.IntroPlan
import dev.rattil.model.IntroChoice
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.rattil.model.Ahead
import dev.rattil.model.Gaps
import dev.rattil.model.Habits
import dev.rattil.model.LargePrint
import dev.rattil.model.Pace
import dev.rattil.model.Welcome
import dev.rattil.model.PaceUnit
import dev.rattil.model.Ramadan
import dev.rattil.model.Spans
import dev.rattil.model.StateRepair
import dev.rattil.model.Prayer
import dev.rattil.model.daysRead
import dev.rattil.model.longestStreak
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.rattil.data.KhatmaFile
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.data.RibbonNote
import dev.rattil.model.AppIcon
import dev.rattil.model.AppState
import dev.rattil.model.CompletedKhatma
import dev.rattil.model.Look
import dev.rattil.model.PlanMode
import dev.rattil.model.Plans
import dev.rattil.model.Settings
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.model.Khatma
import dev.rattil.model.markRead
import dev.rattil.model.readToEnd
import dev.rattil.model.Invite
import dev.rattil.model.readOnPaper
import dev.rattil.model.undoPaper
import dev.rattil.model.resume
import dev.rattil.model.pauseFor
import dev.rattil.model.moveTo
import dev.rattil.model.nextPage
import dev.rattil.model.resumeAyah
import dev.rattil.model.resumePage
import dev.rattil.model.Ribbon
import dev.rattil.model.portion
import dev.rattil.model.replan
import dev.rattil.model.isComplete
import dev.rattil.notify.SittingReminders
import dev.rattil.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AyahRef(val surah: Int, val ayah: Int)

sealed interface Screen {
    data object Home : Screen
    /**
     * The Mushaf at [page]; [mark]: an ayah found by search, lit softly when the page opens;
     * [onePage]: opened for "one page now", a quiet card once that page is read.
     */
    data class Reader(
        val page: Int,
        val mark: AyahRef? = null,
        val onePage: Boolean = false,
        /** Opened from a reminder: a word of welcome at the first page's foot. */
        val greet: dev.rattil.ui.reader.Greeting? = null,
        /** Opened on the ribbon's ayah: a page that scrolls comes to it. */
        val toRibbon: Boolean = false,
    ) : Screen
    data object Index : Screen
    data object Search : Screen
    data object Plan : Screen
    data object Settings : Screen
    /** One of the pages behind Settings' first page (owner, 19 Dec 2026). */
    data class SettingsPage(val part: dev.rattil.ui.settings.SettingsPart) : Screen
    data object Completed : Screen
    data object History : Screen

    /** The letter that sealed completed Khatma number [number] (1-based), read again. */
    data class Letter(val number: Int) : Screen

    /** The letter of Hijri year [year]: what it held, from the logs (model/YearLetters.kt). */
    data class YearLetter(val year: Int) : Screen
    data object Licences : Screen
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as RattilApp).container
    val mushaf: MushafData get() = container.mushaf
    val index: QuranIndex get() = container.index

    /** Null until the stored state has been read once. */
    val state: StateFlow<AppState?> = container.store.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // ---- Navigation: a plain back stack; Home is always at the bottom.

    val screens = mutableStateListOf<Screen>(Screen.Home)
    val current: Screen get() = screens.last()

    fun open(screen: Screen) {
        if (screen is Screen.Reader) {
            settledAt = System.currentTimeMillis()
            shownPage = null
        }
        screens.add(screen)
    }

    /** Back a screen; from the reader to Home, the session's line (see [endReading]). */
    fun back() {
        if (screens.size <= 1) return
        // The page counted on the way out is saved a moment later (update), so the session's
        // line takes its count from here, not from the stored state (audit of build 205).
        val counted = if (current is Screen.Reader) countLastPage().also(::leftOn)?.pagesDone else null
        val leaving = screens.removeAt(screens.lastIndex)
        // A search result opened only to look at: "Where you stopped" stays where it was (tester, build 218).
        if (leaving is Screen.Reader) lookBack?.let { page -> update { it.copy(lastPage = page) } }
        if (leaving is Screen.Reader) lookBack = null
        if (leaving is Screen.Reader && widgetsBehind) refreshWidgets()
        if (leaving is Screen.Reader && current == Screen.Home) endReading(doneAtLeast = counted)
    }

    /**
     * From the reader to the index or search: the reader under it keeps the page on screen, so
     * Back comes to it, not to the page the sitting opened on (tester, build 218: page 9 came back as 5).
     */
    fun openOverReader(screen: Screen) {
        val top = current
        val page = shownPage
        if (top is Screen.Reader && page != null && page != top.page) {
            screens[screens.lastIndex] = top.copy(page = page, mark = null, greet = null, toRibbon = false)
        }
        open(screen)
    }

    /** The page the reader last settled on, while it is open. */
    private var shownPage: Int? = null

    /** The place before a search result was opened, while the reader has only looked at it (see [back]). */
    private var lookBack: Int? = null

    /** The top screen taken away on the way to another (no line for it). */
    private fun dropTop() {
        if (screens.size > 1) screens.removeAt(screens.lastIndex)
    }

    /**
     * [goingOn]: opened to go on reading (Home's card and place row, a widget, a reminder, the
     * launcher), so on the ribbon when there is one, the page all of them name (model/Ribbon.kt).
     * Without it, [page] as asked: the index, a search, "one page now", the imam's juz'.
     */
    fun openReader(page: Int, onePage: Boolean = false, greet: dev.rattil.ui.reader.Greeting? = null, goingOn: Boolean = false) {
        arrival = null // a widget or a reminder went straight to the page: Home's greeting is not behind it
        lookBack = null
        val khatma = state.value?.khatma
        val stop = if (goingOn && !onePage) Ribbon.leading(ribbon, khatma) else null
        // Read in quarters, going on where a quarter begins partway down the page last read
        // opens that page, the quarter's first ayah lit (Khatma.resumeAyah).
        val quarter = khatma?.takeIf { if (stop == null) page == it.nextPage else !stop.byHand && stop.page == it.resumePage }
        val resume = quarter?.resumeAyah()
        val at = stop?.page ?: if (quarter != null && resume != null) quarter.pagesDone else page
        update { it.copy(lastPage = at) }
        startReading()
        open(
            Screen.Reader(
                at,
                resume?.let { AyahRef(it.first, it.second) },
                onePage = onePage,
                // A page marked by itself says so at its foot; an ayah's ribbon is seen under its words.
                greet = greet ?: dev.rattil.ui.reader.Greeting.Stopped.takeIf { stop?.byHand == false },
                toRibbon = stop?.byHand == true,
            ),
        )
    }

    // ---- A reading session: how long a page takes, when the reader reads, and one line on
    // the way back to Home (model/Habits.kt).

    private var readingFrom: Pair<Int, Long>? = null
    private var lastReadAt: Long? = null

    /** When the page on screen settled, and how many pages the reader shows at once. */
    private var settledAt: Long? = null
    private var leaves = 1

    /** When the app went to the back: time away is not reading time. */
    private var pausedAt: Long? = null

    /**
     * Leaving the reader without turning: the page on screen counts as read if the reader
     * stayed on it long enough (Pace.lastPageRead), as one does who stops at the star and goes
     * Home. The Khatma's last page is never counted so: it is sealed on its turn.
     * Returns the Khatma with them counted, or null when none were.
     */
    private fun countLastPage(now: Long = System.currentTimeMillis()): Khatma? {
        val since = settledAt ?: return null
        settledAt = null
        val s = state.value ?: return null
        val khatma = s.khatma ?: return null
        val page = s.lastPage
        if (page != khatma.nextPage || page >= TOTAL_PAGES) return null
        val count = Pace.pagesStayed((now - since) / 1000f, s.secondsPerPage, leaves).coerceAtMost(TOTAL_PAGES - page)
        if (count <= 0) return null
        var counted = khatma
        for (p in page until page + count) counted = counted.markRead(p, today())
        update { st ->
            var k = st.khatma ?: return@update st
            for (p in page until page + count) k = k.markRead(p, today())
            st.copy(khatma = k)
        }
        return counted
    }

    // ---- The ribbon of where the reader stopped (owner, 31 Dec 2026; model/Ribbon.kt).

    private fun putRibbon(next: Ribbon?) {
        if (next == ribbon) return
        ribbon = next
        RibbonNote.write(session, next)
        // The widgets and the reminders name its page.
        refreshWidgets()
    }

    /** «توقفتُ هنا» on ayah [surah]:[ayah], on [page]: the ribbon goes there, or comes off it. Reads nothing. */
    fun toggleRibbon(page: Int, surah: Int, ayah: Int) = putRibbon(Ribbon.toggle(ribbon, page, surah, ayah))

    /** No ribbon at all: its Khatma has moved, ended, or been replaced by a backup's. */
    internal fun dropRibbon() = putRibbon(null)

    /**
     * The reader is being left: partway through a sitting, the page on screen is marked.
     * [counted]: the Khatma once that page is counted, if it was; the saved state may not show it yet.
     */
    private fun leftOn(counted: Khatma?) {
        val open = current as? Screen.Reader ?: return
        val s = state.value ?: return
        val portion = (counted ?: s.khatma)?.portion(today())
        putRibbon(Ribbon.onLeave(ribbon, portion, s.settings.sittingsOf(portion), shownPage ?: open.page, looking = lookBack != null))
    }

    private fun startReading() {
        if (readingFrom == null) readingFrom = (state.value?.khatma?.pagesDone ?: 0) to System.currentTimeMillis()
        lastReadAt = null
    }

    /**
     * Back on Home from the reader: a line for what was read, if anything was. [doneAtLeast]:
     * the pages done once the page counted on the way out is saved, which the stored state
     * may not show yet.
     */
    private fun endReading(now: Long = System.currentTimeMillis(), doneAtLeast: Int? = null) {
        val (from, since) = readingFrom ?: return
        readingFrom = null
        lastReadAt = null
        val pages = maxOf(state.value?.khatma?.pagesDone ?: from, doneAtLeast ?: 0) - from
        if (pages > 0) {
            val minutes = ((now - since) / 60_000L).toInt()
            arrival = dev.rattil.ui.home.Arrival(now, null, dev.rattil.ui.home.ReadingNote(pages, minutes))
        }
    }

    /** "Continue reading" from the launcher: where the Khatma goes on, or the last page. */
    fun continueReading() {
        viewModelScope.launch {
            val s = state.first { it != null }!!
            home()
            if (mushaf.status.value == MushafData.Status.Ready) openReader(s.khatma?.nextPage ?: s.lastPage, goingOn = true)
        }
    }

    /** Missed days: shared over the days left ([extend] false) or added to the end. */
    fun answerGap(extend: Boolean) = update { s ->
        val day = today()
        val k = s.khatma ?: return@update s
        val gap = Gaps.question(k, day) ?: return@update s
        s.copy(khatma = if (extend) Gaps.extend(k, gap, day) else Gaps.spread(k, day))
    }

    /** Read past the day's portion: finish sooner ([sooner]) or keep the finish date, lighter days (Ahead). */
    fun answerAhead(sooner: Boolean) = update { s ->
        val day = today()
        val k = s.khatma ?: return@update s
        val offer = Ahead.question(k, day) ?: return@update s
        s.copy(khatma = if (sooner) Ahead.finishSooner(k, offer, day) else Ahead.keepDate(k, offer, day))
    }

    /** A suggestion from when the reader reads: taken or not, then quiet for a while. */
    fun answerHint(hint: Habits.Hint, take: Boolean) = update { s ->
        val settings = when {
            !take -> s.settings
            hint is Habits.Hint.MoveReminder -> s.settings.copy(reminderMinute = hint.minute)
            hint is Habits.Hint.DropSitting -> s.settings.copy(sittingPrayers = (s.settings.sittingsAfter - hint.prayer).ifEmpty { s.settings.sittingsAfter })
            else -> s.settings
        }
        s.copy(settings = settings, hintAnswered = today())
    }

    // ---- Coming back: Home greets after a while away (model/Welcome.kt).

    private val session = app.getSharedPreferences("session", android.content.Context.MODE_PRIVATE)

    /** Where the reader stopped, one ribbon only: an ayah marked by hand, or a page left partway through a sitting. */
    var ribbon by mutableStateOf(RibbonNote.read(session))
        private set

    /** The greeting Home is to play, if the reader has just come back to it. */
    var arrival by mutableStateOf<dev.rattil.ui.home.Arrival?>(null)
        private set

    /**
     * What is new in this release, said once on Home after an update (never after a fresh
     * install: [LAST_SEEN] is only there once the app has been used).
     */
    var whatsNew by mutableStateOf(
        run {
            // A fresh install has nothing new to hear: this release's news counts as told, so it
            // does not come once the app has been used (tester, build 218: it came after a fresh install).
            if (!session.contains(LAST_SEEN) && !session.contains(WHATS_NEW)) session.edit().putString(WHATS_NEW, WHATS_NEW_ID).apply()
            session.contains(LAST_SEEN) && session.getString(WHATS_NEW, null) != WHATS_NEW_ID
        },
    )
        internal set

    fun whatsNewShown() {
        session.edit().putString(WHATS_NEW, WHATS_NEW_ID).apply()
        whatsNew = false
    }

    /**
     * The phone has held reminders back on two days or more this week (Samsung's sleeping apps,
     * a battery saver): Home says once how to let them through, and again a month on if it goes
     * on (Settings says it whenever Rattil is held back). Checked on coming to the front.
     */
    var remindersHeld by mutableStateOf(false)
        internal set

    private fun checkReminders() {
        viewModelScope.launch {
            val s = container.store.state.first()
            val today = today()
            remindersHeld = withContext(Dispatchers.IO) {
                SittingReminders.heldOften(getApplication(), s) &&
                    session.getLong(HELD_ANSWERED, Long.MIN_VALUE).let { it == Long.MIN_VALUE || today - it >= HELD_QUIET_DAYS }
            }
        }
    }

    /** The reader answered Home's word about held-back reminders ([open]: show Rattil's settings). */
    fun answerHeld(open: Boolean) {
        session.edit().putLong(HELD_ANSWERED, today()).apply()
        remindersHeld = false
        if (open) runCatching { getApplication<Application>().startActivity(SittingReminders.appSettings(getApplication())) }
    }

    /**
     * Larger words (model/LargePrint.kt): Home says once where the size of the words is chosen, to
     * a reader who keeps enlarging pages or reads at large text and has not found it yet. Checked
     * on coming to the front.
     */
    var largePrint by mutableStateOf(false)
        internal set

    private fun checkLargePrint() {
        largePrint = LargePrint.offer(
            zooms = session.getInt(dev.rattil.ui.reader.ZOOMS, 0),
            fontScale = getApplication<Application>().resources.configuration.fontScale,
            known = session.getBoolean(dev.rattil.ui.reader.SIDEWAYS, false) || (state.value?.settings?.textStep ?: 0) > 0,
            answered = session.getBoolean(LARGE_PRINT_ANSWERED, false),
        )
    }

    fun largePrintSeen() {
        session.edit().putBoolean(LARGE_PRINT_ANSWERED, true).apply()
        largePrint = false
    }

    /** When a backup file was last saved from this phone (millis), or null. */
    var lastBackup by mutableStateOf(session.getLong(LAST_BACKUP, 0L).takeIf { it > 0 })
        private set


    fun setHijriShift(shift: Int) = updateSettings { it.copy(hijriShift = shift.coerceIn(-Ramadan.MAX_SHIFT, Ramadan.MAX_SHIFT)) }

    /** The app comes to the front: greet if it was left long enough ago and Home is what shows. */
    fun arrive(now: Long = System.currentTimeMillis()) {
        runCatching { dev.rattil.notify.AwayReminder.cancel(getApplication()) }
        // A language chosen in the phone's settings comes in this way too: the notifications
        // follow it (Notices), off the main thread, as it asks the system.
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) { runCatching { dev.rattil.notify.Notices.relabel(getApplication()) } }
        checkReminders()
        checkLargePrint()
        // Back in Rattil: the widgets follow at once (tester, build 218: on a new day, or after the
        // language was changed in the phone's settings, they kept the old day or language).
        refreshWidgets()
        // A Ramadan plan set ahead whose day has come is written as it now stands (AppStore).
        if (state.value?.ramadanAhead != null) update { it }
        val last = session.getLong(LAST_SEEN, 0L).takeIf { it > 0 }
        val zone = dev.rattil.model.Cities.zoneOf(state.value?.settings?.city, java.time.ZoneId.systemDefault())
        val lastDay = last?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() }
        val today = java.time.LocalDate.now(zone).toEpochDay()
        if (current == Screen.Home && Welcome.due(last, now, lastDay, today)) arrival = dev.rattil.ui.home.Arrival(now, lastDay)
        // Back from elsewhere: the time away was not spent reading.
        pausedAt?.let { since ->
            val away = (now - since).coerceAtLeast(0)
            readingFrom = readingFrom?.let { (pages, start) -> pages to start + away }
            lastReadAt = lastReadAt?.plus(away)
            settledAt = settledAt?.plus(away)
        }
        pausedAt = null
    }

    /** The app goes to the back (or turns round): remember when, and end any greeting. */
    fun leave(now: Long = System.currentTimeMillis()) {
        session.edit().putLong(LAST_SEEN, now).apply()
        // Days away from now on bring a warm word (after three, then seven).
        viewModelScope.launch { runCatching { dev.rattil.notify.AwayReminder.schedule(getApplication(), now) } }
        arrival = null
        pausedAt = now
        // Left from the reader, partway through a sitting: its page is marked, nothing is counted.
        leftOn(null)
        // Leaving the app from the reader: the widgets show where reading stopped.
        if (widgetsBehind) {
            widgetsBehind = false
            widgetRefresh?.cancel()
            widgetRefresh = viewModelScope.launch {
                runCatching { Widgets.refresh(getApplication()) }
                runCatching { SittingReminders.schedule(getApplication()) }
                runCatching { SittingReminders.clearRead(getApplication()) }
            }
        }
    }

    fun welcomed() {
        arrival = null
    }

    /** From the index: the reader at [page], in place of the reader it was opened from, if any. */
    fun openFromIndex(page: Int) {
        dropTop()
        if (current is Screen.Reader) dropTop()
        openReader(page)
    }

    /** What had to be done to open the saved state, until Home has said so (AppStore). */
    val recovery get() = container.store.recovery

    fun recoveryShown() = container.store.recoveryShown()

    val search get() = container.search
    val ayat get() = mushaf.ayat

    /** From search: the reader at the ayah's page, the ayah lit, in place of the search (and the reader under it). */
    fun openAyah(surah: Int, ayah: Int) {
        val page = ayat.page(surah, ayah) ?: return
        dropTop()
        if (current is Screen.Reader) dropTop()
        arrival = null
        val before = shownPage ?: state.value?.lastPage
        update { it.copy(lastPage = page) }
        lookBack = before?.takeIf { it != page }
        startReading()
        open(Screen.Reader(page, AyahRef(surah, ayah)))
    }

    /** From a widget or a reminder: straight to the reader, with Home underneath. Home if the Mushaf is closed. */
    fun openFromWidget(page: Int, onePage: Boolean = false, greet: dev.rattil.ui.reader.Greeting? = null) {
        home()
        if (mushaf.status.value == MushafData.Status.Ready) openReader(page, onePage, greet, goingOn = true)
    }

    // ---- Page turns from the volume keys (see MainActivity).

    private val pageTurns = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    val turns: SharedFlow<Int> = pageTurns.asSharedFlow()

    fun handlesVolumeKeys(): Boolean =
        current is Screen.Reader && mushaf.status.value == MushafData.Status.Ready &&
            state.value?.settings?.volumeKeys == true

    fun turnPage(direction: Int) {
        pageTurns.tryEmit(direction)
    }

    // ---- Reading and the Khatma.

    /**
     * The reader settled on [to] after [from]; a forward turn marks [from] as read. A page of the
     * Khatma read also teaches how long a page takes and when this reader reads.
     */
    fun onPageSettled(from: Int, to: Int, leaves: Int = 1) {
        val now = System.currentTimeMillis()
        shownPage = to
        // Turned on from a search result: reading there now, so the place follows.
        if (to != from) lookBack = null
        val previous = lastReadAt
        val shownSince = settledAt
        settledAt = now
        this.leaves = leaves
        // A turn past an open spread reads both its pages, right then left. Only a page that was
        // on screen long enough is read: a quick flick moves the place and counts nothing
        // (Pace.turnCounts, owner 7 Dec 2026).
        val forward = to == from + leaves
        val reads = forward && Pace.turnCounts(shownSince?.let { now - it })
        // Read past the ribbon, it has done its work.
        putRibbon(Ribbon.afterTurn(ribbon, from, to, leaves, reads))
        update { s ->
            var khatma = s.khatma
            if (reads) for (p in from until to) khatma = khatma?.markRead(p, today())
            val read = khatma != null && s.khatma != null && khatma.pagesDone > s.khatma.pagesDone
            if (!read) return@update s.copy(lastPage = to, khatma = khatma)
            val pages = khatma!!.pagesDone - s.khatma!!.pagesDone
            val seconds = if (previous == null) null else (now - previous) / 1000f / pages
            val local = java.time.LocalTime.now(dev.rattil.model.Cities.zoneOf(s.settings.city, java.time.ZoneId.systemDefault()))
            s.copy(
                lastPage = to,
                khatma = khatma,
                secondsPerPage = if (seconds == null) s.secondsPerPage else Pace.learn(s.secondsPerPage, seconds),
                readingTimes = Habits.record(s.readingTimes, today(), local.hour * 60 + local.minute),
            )
        }
        if (reads) lastReadAt = now
    }

    /**
     * Today's portion read from a paper Mushaf, in one tap. [paperUndo] keeps where the
     * Khatma stood, so the tap can be taken back the same day.
     */
    var paperUndo by mutableStateOf<Pair<Long, Khatma>?>(null)
        private set

    /** The Khatma just after the paper tap, so Undo takes back only the paper's pages (Khatma.undoPaper). */
    private var paperAfter: Khatma? = null

    /** A break of [days] from today: reminders rest, the finish date moves on (see [pauseFor]). */
    fun pausePlan(days: Int) {
        val day = today()
        update { s -> s.copy(khatma = s.khatma?.pauseFor(days, day)) }
    }

    /** Back to the plan before the break is over. */
    fun resumePlan() {
        val day = today()
        update { s -> s.copy(khatma = s.khatma?.resume(day)) }
    }

    fun readOnPaper() {
        val k = state.value?.khatma ?: return
        val day = today()
        val read = k.readOnPaper(day)
        if (read == k) return
        paperUndo = day to k
        paperAfter = read
        // Read on paper, the place moves on: Home's «Where you stopped» row follows it (tester 218 #74).
        update { s -> s.begin(s.khatma, s.khatma?.readOnPaper(day)) }
    }

    fun undoPaper() {
        val (day, before) = paperUndo ?: return
        val after = paperAfter
        paperUndo = null
        paperAfter = null
        if (day != today() || after == null) return
        update { s ->
            val k = s.khatma
            if (k?.startedOn == before.startedOn) s.begin(k, k.undoPaper(before, after, day)) else s
        }
    }

    /** By a date, [total] Khatmas may share the days (model/Spans.kt); a daily pace is one. */
    fun savePlan(mode: PlanMode, targetDay: Long, pace: Int, startPage: Int, quarters: Boolean = true, total: Int = 1) = update { s ->
        val day = today()
        val khatma = when (mode) {
            PlanMode.FinishBy -> Spans.edit(s.khatma, targetDay, total, day, startPage, pace)
            PlanMode.DailyPortion -> s.khatma?.replan(mode, targetDay, pace, day)?.copy(series = null) ?: Plans.dailyPortion(day, pace, startPage)
        }
        s.begin(s.khatma, khatma.copy(paceUnit = PaceUnit.Page, quarters = quarters))
    }

    /**
     * [total] Khatmas in Ramadan (model/Ramadan.kt). A new plan, or the first of its Khatmas,
     * begins from [startPage]; a later one of a running series only changes how many remain.
     */
    fun saveRamadan(total: Int, startPage: Int, quarters: Boolean = true) = update { s ->
        val day = today()
        val month = Ramadan.of(day, s.settings.hijriShift) ?: return@update s
        // From mid-Sha'ban, with a Khatma under way: it goes on, and Ramadan's plan waits for
        // its day (Ramadan.settle), carrying on whatever is not sealed by then.
        val current = s.khatma?.takeIf { !it.isComplete && (it.series == null || it.series.span) }
        if (current != null && Ramadan.ahead(day, s.settings.hijriShift) != null) {
            return@update s.copy(ramadanAhead = dev.rattil.model.RamadanAhead(month.year, total, quarters))
        }
        s.begin(s.khatma, Ramadan.edit(s.khatma, month, total, day, startPage).copy(quarters = quarters)).copy(ramadanAhead = null)
    }

    /** The Ramadan plan set ahead is taken back: the Khatma under way simply goes on. */
    fun cancelRamadanAhead() = update { it.copy(ramadanAhead = null) }

    /** The Khatma's intention, as the reader wrote it (trimmed, at most StateRepair.MAX_INTENTION letters). */
    fun setIntention(text: String) = update { s ->
        s.copy(khatma = s.khatma?.copy(intention = text.trim().take(StateRepair.MAX_INTENTION)))
    }

    fun moveKhatma(nextPage: Int) = update { s -> s.begin(null, s.khatma?.moveTo(nextPage, today())) }

    /**
     * [next] in place of [before]: when it starts somewhere new (a new Khatma, the next of a
     * series, or a new place), Home's Mushaf row shows that page until the reader is opened,
     * not the page the last one ended on (owner, 7 Dec 2026: «الإخلاص» under a card at
     * «الفاتحة» after a seal).
     */
    private fun AppState.begin(before: Khatma?, next: Khatma?): AppState {
        val moved = next != null && next.nextPage != before?.nextPage
        // The place has moved, so the ribbon goes (on the main thread: this runs as the state is saved).
        if (moved) viewModelScope.launch { dropRibbon() }
        return copy(khatma = next, lastPage = if (moved) next!!.resumePage else lastPage)
    }

    fun endKhatma() {
        dropRibbon()
        update { it.copy(khatma = null) }
    }

    fun completeKhatma() {
        dropRibbon()
        update { sealKhatma(it, TOTAL_PAGES) }
    }

    /** Seals the Khatma, the pages from [passed] on counted with its last turn (Khatma.readToEnd). */
    private fun sealKhatma(s: AppState, passed: Int): AppState {
        val khatma = s.khatma?.readToEnd(passed, today())
        return if (khatma == null || khatma.pagesDone < TOTAL_PAGES) {
            s
        } else {
            val sealed = CompletedKhatma(
                startedOn = khatma.startedOn,
                finishedOn = today(),
                name = s.settings.readerName.trim(),
                seal = s.settings.icon.current,
                daysRead = khatma.daysRead,
                longestStreak = khatma.longestStreak(),
                plannedDays = (khatma.targetDay - khatma.startedOn + 1).toInt().coerceAtLeast(1),
                log = khatma.log,
                intention = khatma.intention,
            )
            // In a series (Ramadan's or the reader's own span) the next Khatma begins tomorrow, with the same intention.
            // Home invites the reader, quietly, to send Rattil to someone they love (model/Invite.kt).
            s.begin(khatma, Ramadan.next(khatma, today())?.copy(intention = khatma.intention))
                .copy(completed = s.completed + sealed, invite = Invite.sealed(s.invite))
        }
    }

    // ---- Settings.

    fun setLook(look: Look) = updateSettings { it.copy(look = look) }

    fun setVolumeKeys(on: Boolean) = updateSettings { it.copy(volumeKeys = on) }


    /** After the prayers, once a day, or at set times. */
    fun setReadingMode(mode: ReadingMode) = updateSettings { it.withMode(mode) }

    /** The set times (minutes after midnight), one to five. */
    fun setSittingTimes(times: List<Int>) = updateSettings { s ->
        val next = times.filter { it in 0 until 24 * 60 }.distinct().sorted().take(Settings.MAX_TIMES)
        if (next.isEmpty()) s else s.copy(sittingTimes = next)
    }

    /** Turns a sitting after [prayer] on or off; at least one always stays. */
    fun toggleSittingPrayer(prayer: Prayer) = updateSettings { s ->
        val now = s.sittingsAfter
        val next = if (prayer in now) now - prayer else now + prayer
        if (next.isEmpty()) s else s.copy(sittingPrayers = next.sorted())
    }

    /** When the one daily reminder comes without sittings (minutes after midnight; null: after Asr). */
    fun setReminderMinute(minute: Int?) = updateSettings { it.copy(reminderMinute = minute) }

    fun setCity(id: String?) = updateSettings { it.copy(city = id, cityAsked = true) }

    fun keepCity() = updateSettings { it.copy(cityAsked = true) }

    fun setDim(level: Float) = updateSettings { it.copy(dim = level.coerceIn(0f, 1f)) }

    fun setPageSound(on: Boolean) = updateSettings { it.copy(pageSound = on) }

    /** How large the Mushaf's words are (TextSteps). */
    fun setTextStep(step: Int) = updateSettings {
        // The way of showing the Mushaf stays as it is, whichever size is chosen (Settings.mushafViewNow).
        it.copy(textStep = step.coerceIn(0, dev.rattil.model.TextSteps.COUNT - 1), mushafView = it.mushafViewNow)
    }

    /** The printed page or the flowing words. */
    fun setMushafView(view: dev.rattil.model.MushafView) = updateSettings { it.copy(mushafView = view) }


    fun setIcon(icon: AppIcon) {
        viewModelScope.launch {
            container.store.update { it.copy(settings = it.settings.copy(icon = icon, iconFramed = it.settings.iconFramedNow)) }
            refreshWidgets()
            // A reminder still showing takes the new wax's colour at once (Notices), off the main
            // thread, as it asks the system.
            withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { dev.rattil.notify.Notices.relabel(getApplication()) } }
        }
    }

    fun setIconFramed(framed: Boolean) = updateSettings { it.copy(icon = it.icon.current, iconFramed = framed) }

    fun setReminders(on: Boolean) = updateSettings { it.copy(reminders = on) }

    /** Ramadan with the imam: Home's second card, and how far the reader's masjid runs ahead. */
    fun setImam(on: Boolean) = updateSettings { it.copy(imam = on) }

    fun setImamShift(nights: Int) = updateSettings { it.copy(imamShift = nights.coerceIn(-1, 1)) }

    /** Home's invitation after a sealed Khatma put off with "Not now" (model/Invite.kt). */
    fun inviteLater() = update { s -> s.copy(invite = Invite.putOff(s.invite)) }

    /** Home's invitation answered with either of its buttons: never shown again. */
    fun inviteAnswered() = update { s -> s.copy(invite = Invite.answered(s.invite)) }

    /** The year's letter offered on Home was opened ([open]) or put off: it is not offered again. */
    fun yearLetterSeen(year: Int, open: Boolean) {
        update { s -> s.copy(yearLetterSeen = maxOf(s.yearLetterSeen, year)) }
        if (open) open(Screen.YearLetter(year))
    }

    fun setReaderName(name: String) = updateSettings { it.copy(readerName = name.take(40)) }

    /** "Read now, plan later" passed the introduction's question about reminders: Home asks it once (tester, build 218). */
    var remindAsk by mutableStateOf(session.getBoolean(REMIND_UNASKED, false))
        private set

    fun answerRemind(yes: Boolean) {
        session.edit().putBoolean(REMIND_UNASKED, false).apply()
        remindAsk = false
        if (yes) setReminders(true)
    }

    /** "Read now, plan later": the first launch is over without a Khatma; the reader opens on page 1. */
    fun readFirst() {
        session.edit().putBoolean(REMIND_UNASKED, true).apply()
        remindAsk = true
        viewModelScope.launch {
            container.store.update { s -> s.copy(settings = s.settings.copy(introSeen = true)) }
            replace(Screen.Home)
            openReader(1)
        }
    }

    /**
     * The introduction is shown once, on the very first launch. Its answers make the Khatma, the
     * name and the sittings; skipped ([choice] null), a month from the first page.
     */
    fun finishIntro(choice: IntroChoice?) {
        viewModelScope.launch {
            container.store.update { s ->
                val day = today()
                val c = choice ?: IntroChoice("", 1, IntroPlan.Month, s.settings.sittingsAfter)
                val month = Ramadan.of(day, s.settings.hijriShift)
                val khatma = s.khatma ?: c.plan.khatma(day, c.startPage, month).copy(quarters = c.quarters)
                s.copy(
                    khatma = khatma,
                    // Home's Mushaf row starts where the new Khatma does (see begin()).
                    lastPage = if (s.khatma == null) khatma.nextPage else s.lastPage,
                    settings = s.settings.withMode(c.mode).copy(
                        introSeen = true,
                        reminders = c.reminders || s.settings.reminders,
                        readerName = c.name.trim().take(40).ifEmpty { s.settings.readerName },
                        sittingPrayers = c.prayers.distinct().sorted().ifEmpty { s.settings.sittingPrayers },
                        sittingTimes = if (c.mode == ReadingMode.Times) c.times.distinct().sorted().take(Settings.MAX_TIMES) else s.settings.sittingTimes,
                    ),
                )
            }
            refreshWidgets()
            replace(Screen.Home)
        }
    }

    /** The Khatma's last page is read: its ceremony, in place of the reader. */
    /**
     * Seals the Khatma, and only once it is saved shows its letter (never an empty one). [passed]:
     * the first page of the page or spread the last turn was made from (Khatma.readToEnd).
     */
    fun finishKhatma(passed: Int = TOTAL_PAGES) {
        viewModelScope.launch {
            container.store.update { sealKhatma(it, passed) }
            refreshWidgets()
            replace(Screen.Completed)
            dropRibbon()
        }
    }

    /** From the ceremony to planning the next Khatma. */
    fun planNext() = replace(Screen.Plan)

    fun home() {
        if (current is Screen.Reader) countLastPage().also(::leftOn)
        while (screens.size > 1) screens.removeAt(screens.lastIndex)
        readingFrom = null
        if (widgetsBehind) refreshWidgets()
    }

    /** Swaps the screen on top of the stack (Home stays at the bottom). */
    private fun replace(screen: Screen) {
        home()
        if (screen != Screen.Home) screens.add(screen)
    }

    /** Today on the chosen city's clock, the same day the screens and reminders count (audit B-01). */
    private fun today(): Long = dev.rattil.ui.today(state.value?.settings)

    private fun updateSettings(change: (Settings) -> Settings) = update { it.copy(settings = change(it.settings)) }

    private fun update(change: (AppState) -> AppState) {
        viewModelScope.launch {
            container.store.update(change)
            refreshWidgets()
        }
    }

    // ---- Widgets follow every change, a moment after the last one (page turns come quickly).

    private var widgetRefresh: Job? = null

    /** Pages turned while reading: the widgets catch up once the reader is left. */
    private var widgetsBehind = false

    private fun refreshWidgets() {
        if (current is Screen.Reader) {
            widgetsBehind = true
            return
        }
        widgetsBehind = false
        widgetRefresh?.cancel()
        widgetRefresh = viewModelScope.launch {
            delay(1_500)
            runCatching { Widgets.refresh(getApplication()) }
            runCatching { dev.rattil.widget.WidgetTicks.arm(getApplication()) }
            runCatching { SittingReminders.schedule(getApplication()) }
            runCatching { SittingReminders.clearRead(getApplication()) }
        }
    }

    init {
        // The weekly folder copy is gone (owner: Android's own backup carries the Khatma to the
        // cloud and to a new phone): its work stops and the folder's grant is given back.
        viewModelScope.launch { runCatching { dev.rattil.data.AutoBackup.retire(getApplication(), container.store) } }
        viewModelScope.launch {
            mushaf.open()
            refreshWidgets()
        }
        // The next reminder follows today's times and reading, whenever the app is opened.
        viewModelScope.launch { runCatching { SittingReminders.schedule(getApplication()) } }
    }

    // ---- Backup to a file the user keeps, and back.

    /** Writes the Khatma, the completed ones and the settings to [uri]. */
    fun exportTo(uri: Uri, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching {
                val text = KhatmaFile.write(container.store.state.first())
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.encodeToByteArray()) }
                }
            }.isSuccess
            if (ok) {
                session.edit().putLong(LAST_BACKUP, System.currentTimeMillis()).apply()
                lastBackup = System.currentTimeMillis()
            }
            done(ok)
        }
    }

    /**
     * Reads the backup in [uri] and checks it against this phone before anything is replaced
     * (tester, build 218: a restore erased a sealed Khatma and its letter without a word). [done]
     * gets what restoring would take off the phone, or the message to show instead: not a Rattil
     * backup, or one made by a newer Rattil (update first).
     */
    fun checkRestore(uri: Uri, done: (RestorePreview?, Int?) -> Unit) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val text = runCatching {
                withContext(Dispatchers.IO) { app.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
            }.getOrNull()
            val copy = text?.let { KhatmaFile.read(it) }
            if (copy == null) {
                done(null, if (text != null && KhatmaFile.isNewer(text)) R.string.backup_newer else R.string.backup_bad)
                return@launch
            }
            val savedOn = withContext(Dispatchers.IO) { runCatching { copyDay(app, uri) }.getOrNull() }
            val here = container.store.state.first()
            done(RestorePreview(copy, savedOn, dev.rattil.model.RestoreCheck.of(here, copy)), null)
        }
    }

    /** Replaces everything with the copy the reader looked at and chose. [done] gets the message to show. */
    fun restore(preview: RestorePreview, done: (Int) -> Unit) {
        viewModelScope.launch {
            val restored = preview.state
            // The weekly copy's folder belongs to this phone (its grant does not travel).
            container.store.update { restored.copy(settings = restored.settings.copy(introSeen = true, autoBackupFolder = null)) }
            paperUndo = null
            paperAfter = null
            dropRibbon()
            refreshWidgets()
            done(R.string.backup_restored)
        }
    }

    /** The day the file at [uri] was saved: its last change, else the date in its name (rattil-2026-12-24.json). */
    private fun copyDay(app: Application, uri: Uri): Long? {
        var modified: Long? = null
        var name: String? = null
        app.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val m = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (m >= 0 && !c.isNull(m)) modified = c.getLong(m).takeIf { it > 0 }
                val n = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (n >= 0 && !c.isNull(n)) name = c.getString(n)
            }
        }
        modified?.let { return java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay() }
        val iso = name?.let { Regex("""(\d{4}-\d{2}-\d{2})""").find(it)?.value } ?: return null
        return runCatching { java.time.LocalDate.parse(iso).toEpochDay() }.getOrNull()
    }
}

/** A backup read and checked, waiting for the reader's choice: its state, the day it was saved (null: unknown), and what it would replace. */
class RestorePreview(val state: AppState, val savedOn: Long?, val loss: dev.rattil.model.RestoreCheck.Loss)

private const val LAST_SEEN = "lastSeen"
private const val LAST_BACKUP = "lastBackup"
private const val REMIND_UNASKED = "remindUnasked"
private const val WHATS_NEW = "whatsNew"
private const val HELD_ANSWERED = "heldAnswered"
private const val HELD_QUIET_DAYS = 30
private const val LARGE_PRINT_ANSWERED = "largePrintAnswered"

/** Change with each release whose news should be told (and the whats_new strings with it). */
private const val WHATS_NEW_ID = "r15"

