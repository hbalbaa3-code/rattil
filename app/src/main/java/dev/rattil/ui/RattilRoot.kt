package dev.rattil.ui

import dev.rattil.model.Stats
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.rattil.MainViewModel
import dev.rattil.R
import androidx.compose.ui.res.stringResource
import dev.rattil.Screen
import dev.rattil.data.MushafData
import dev.rattil.model.prayerAt
import dev.rattil.ui.download.DownloadScreen
import dev.rattil.ui.home.HomeScreen
import dev.rattil.ui.index.IndexScreen
import dev.rattil.ui.intro.IntroScreen
import dev.rattil.ui.khatma.CompletionScreen
import dev.rattil.ui.khatma.HistoryScreen
import dev.rattil.ui.khatma.LetterScreen
import dev.rattil.ui.khatma.YearLetterScreen
import dev.rattil.data.MUSHAF_START_PAGES
import dev.rattil.ui.plan.PlanScreen
import dev.rattil.ui.reader.LocalOpening
import dev.rattil.ui.reader.Opening
import dev.rattil.ui.reader.ReaderScreen
import dev.rattil.ui.search.SearchScreen
import dev.rattil.ui.settings.LicencesScreen
import dev.rattil.ui.settings.SettingsScreen
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.RattilTheme

@Composable
fun RattilRoot(vm: MainViewModel) {
    val loaded by vm.state.collectAsStateWithLifecycle()
    val mushafStatus by vm.mushaf.status.collectAsStateWithLifecycle()
    val recovery by vm.recovery.collectAsStateWithLifecycle()
    val state = loaded ?: return
    val clock = rememberDayClock(state.settings)
    // The reading day: until Fajr, still the day before (model/ReadingDay.kt).
    val day = clock.day

    val opening = remember { Opening() }

    RattilTheme(state.settings.look.at(clock.times.prayerAt(clock.minute))) {
        Surface(Modifier.fillMaxSize(), color = LocalPalette.current.background) {
            CompositionLocalProvider(LocalOpening provides opening, LocalHijriShift provides state.settings.hijriShift, LocalDayClock provides clock) {
                BackHandler(enabled = vm.screens.size > 1) { vm.back() }

                val eink = LocalPalette.current.eink
                // The introduction stands in for the screens until it has been seen (null).
                val target: Screen? = if (state.settings.introSeen) vm.current else null
                // A keyboard opened on one screen (the name, the surah search) never follows
                // the reader to the next, least of all over the Mushaf.
                val keyboard = LocalSoftwareKeyboardController.current
                LaunchedEffect(target) { keyboard?.hide() }
                AnimatedContent(
                    targetState = target,
                    transitionSpec = {
                        // Home to the reader is carried by the words themselves (Opening).
                        if (eink || (initialState == Screen.Home && targetState is Screen.Reader)) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            fadeIn(tween(300, easing = EmphasizedDecelerate)) togetherWith fadeOut(tween(300, easing = FastOutSlowInEasing))
                        }
                    },
                    label = "screens",
                ) { screen ->
                    ReadingWidth(enabled = screen !is Screen.Reader && screen != Screen.Home) {
                    when (screen) {
                        // Language first, then the Mushaf's first page, then the questions.
                        null -> IntroScreen(
                            mushaf = vm.mushaf,
                            index = vm.index,
                            icon = state.settings.icon,
                            day = day,
                            hijriShift = state.settings.hijriShift,
                            onDownload = vm::downloadMushafOnWifi,
                            onFinish = vm::finishIntro,
                            onReadNow = vm::readFirst,
                        )

                        Screen.Home -> HomeScreen(
                            state = state,
                            index = vm.index,
                            mushaf = vm.mushaf,
                            day = day,
                            mushafStatus = mushafStatus,
                            onDownload = vm::downloadMushaf,
                            onRead = { vm.openReader(it) },
                            onIndex = { vm.open(Screen.Index) },
                            onSearch = { vm.open(Screen.Search) },
                            onPlan = { vm.open(Screen.Plan) },
                            onSettings = { vm.open(Screen.Settings) },
                            onHistory = { vm.open(Screen.History) },
                            arrival = vm.arrival,
                            onWelcomed = vm::welcomed,
                            onOnePage = { vm.openReader(it, onePage = true) },
                            onGap = vm::answerGap,
                            onAhead = vm::answerAhead,
                            onHint = vm::answerHint,
                            onCity = vm::setCity,
                            onKeepCity = vm::keepCity,
                            onPaper = vm::readOnPaper,
                            onResume = vm::resumePlan,
                            onPause = vm::pausePlan,
                            onYearLetter = vm::yearLetterSeen,
                            playInstall = vm.mushaf.bundled,
                            onInvite = { answered -> if (answered) vm.inviteAnswered() else vm.inviteLater() },
                            whatsNew = vm.whatsNew,
                            onWhatsNewSeen = vm::whatsNewShown,
                            remindersHeld = vm.remindersHeld,
                            onRemindersHeld = vm::answerHeld,
                            remindAsk = vm.remindAsk,
                            onRemindAnswer = vm::answerRemind,
                            largePrint = vm.largePrint,
                            onLargePrintSeen = vm::largePrintSeen,
                            onUndoPaper = vm.paperUndo?.takeIf { it.first == day }?.let { { vm.undoPaper() } },
                            recovery = recovery,
                            onRecovery = { restore ->
                                vm.recoveryShown()
                                if (restore) {
                                    // Straight to the backup page, over the first page, so back leads home through it.
                                    vm.open(Screen.Settings)
                                    vm.open(Screen.SettingsPage(dev.rattil.ui.settings.SettingsPart.Backup))
                                }
                            },
                        )

                        // Before the download, the first pages (shipped inside) can be read already.
                        is Screen.Reader -> if (mushafStatus == MushafData.Status.Ready || screen.page in MUSHAF_START_PAGES) {
                            ReaderScreen(
                                startPage = screen.page,
                                mark = screen.mark?.let { vm.ayat.of(it.surah, it.ayah) },
                                onePage = screen.onePage,
                                greet = screen.greet,
                                index = vm.index,
                                mushaf = vm.mushaf,
                                settings = state.settings,
                                khatma = state.khatma,
                                day = day,
                                turns = vm.turns,
                                onPageSettled = vm::onPageSettled,
                                onCompleteKhatma = vm::finishKhatma,
                                onLook = vm::setLook,
                                onDim = vm::setDim,
                                onIndex = { vm.openOverReader(Screen.Index) },
                                onSearch = { vm.openOverReader(Screen.Search) },
                                onBack = vm::back,
                                ayat = { vm.ayat },
                                readable = if (mushafStatus == MushafData.Status.Ready) dev.rattil.model.TOTAL_PAGES else MUSHAF_START_PAGES.last,
                                restNote = restNote(mushafStatus),
                                ribbon = vm.ribbon,
                                onRibbon = vm::toggleRibbon,
                            )
                        } else {
                            DownloadScreen(status = mushafStatus, onDownload = vm::downloadMushaf, onBack = vm::back)
                        }

                        Screen.Search -> SearchScreen(
                            index = vm.index,
                            mushaf = vm.mushaf,
                            ready = mushafStatus == MushafData.Status.Ready,
                            search = { vm.search },
                            ayat = { vm.ayat },
                            onOpen = vm::openAyah,
                            onBack = vm::back,
                        )

                        Screen.Index -> IndexScreen(
                            index = vm.index,
                            currentPage = state.lastPage,
                            onOpen = vm::openFromIndex,
                            onBack = vm::back,
                        )

                        Screen.Plan -> PlanScreen(
                            khatma = state.khatma,
                            index = vm.index,
                            day = day,
                            onSave = { mode, target, pace, startPage, quarters, intention, total ->
                                vm.savePlan(mode, target, pace, startPage, quarters, total)
                                vm.setIntention(intention)
                                vm.back()
                            },
                            onRamadan = { total, startPage, quarters, intention ->
                                vm.saveRamadan(total, startPage, quarters)
                                vm.setIntention(intention)
                                vm.back()
                            },
                            onMove = vm::moveKhatma,
                            hijriShift = state.settings.hijriShift,
                            onHijriShift = vm::setHijriShift,
                            onPause = { days ->
                                vm.pausePlan(days)
                                vm.back()
                            },
                            onResume = {
                                vm.resumePlan()
                                vm.back()
                            },
                            ramadanAhead = state.ramadanAhead,
                            onRamadanCancel = {
                                vm.cancelRamadanAhead()
                                vm.back()
                            },
                            onEnd = {
                                vm.endKhatma()
                                vm.back()
                            },
                            onBack = vm::back,
                        )

                        Screen.Settings, is Screen.SettingsPage -> SettingsScreen(
                            part = (screen as? Screen.SettingsPage)?.part,
                            onPart = { vm.open(Screen.SettingsPage(it)) },
                            settings = state.settings,
                            mushafStatus = mushafStatus,
                            mushafBundled = vm.mushaf.bundled,
                            onLook = vm::setLook,
                            onVolumeKeys = vm::setVolumeKeys,
                            onReadingMode = vm::setReadingMode,
                            onSittingTimes = vm::setSittingTimes,
                            onSittingPrayer = vm::toggleSittingPrayer,
                            onReminderMinute = vm::setReminderMinute,
                            onCity = vm::setCity,
                            onPageSound = vm::setPageSound,
                            onReminders = vm::setReminders,
                            onIcon = vm::setIcon,
                            onIconFramed = vm::setIconFramed,
                            onReaderName = vm::setReaderName,
                            onImam = vm::setImam,
                            onImamShift = vm::setImamShift,
                            imamSeason = dev.rattil.model.Ramadan.imamSeason(dev.rattil.model.Occasions.day(day), state.settings.hijriShift),
                            onExport = vm::exportTo,
                            onCheckRestore = vm::checkRestore,
                            onRestore = vm::restore,
                            onLicences = { vm.open(Screen.Licences) },
                            onBack = vm::back,
                            lastBackup = vm.lastBackup,
                        )

                        Screen.Completed -> CompletionScreen(
                            completed = state.completed,
                            icon = state.settings.icon,
                            mushaf = vm.mushaf,
                            ready = mushafStatus == MushafData.Status.Ready,
                            onNext = vm::planNext,
                            onHome = vm::home,
                            next = state.khatma?.takeIf { it.series != null && it.pagesDone == 0 },
                            day = day,
                        )

                        Screen.History -> HistoryScreen(
                            completed = state.completed,
                            stats = remember(state.khatma?.log, state.completed, state.readingTimes, state.secondsPerPage, day, clock.times) {
                                Stats.of(Stats.allDays(state.khatma, state.completed), day, state.readingTimes, { clock.times.prayerAt(it) }, state.secondsPerPage)
                            },
                            icon = state.settings.icon,
                            byClock = state.settings.mode == dev.rattil.model.ReadingMode.Times,
                            onOpen = { vm.open(Screen.Letter(it)) },
                            onBack = vm::back,
                            years = remember(state.completed, state.khatma?.log, day, state.settings.hijriShift) {
                                dev.rattil.model.YearLetters.ended(dev.rattil.model.Occasions.day(day), state.completed, state.khatma, state.settings.hijriShift)
                            },
                            onYear = { vm.open(Screen.YearLetter(it)) },
                        )

                        is Screen.YearLetter -> YearLetterScreen(
                            year = remember(screen.year, state.completed, state.khatma?.log, state.settings.hijriShift) {
                                dev.rattil.model.YearLetters.of(screen.year, state.completed, state.khatma, state.settings.hijriShift)
                            },
                            hijriYear = screen.year,
                            name = state.settings.readerName,
                            onBack = vm::back,
                        )

                        is Screen.Letter -> LetterScreen(
                            completed = state.completed,
                            number = screen.number,
                            icon = state.settings.icon,
                            mushaf = vm.mushaf,
                            ready = mushafStatus == MushafData.Status.Ready,
                            onBack = vm::back,
                        )

                        Screen.Licences -> LicencesScreen(onBack = vm::back)
                    }
                    }
                }
            }
        }
    }
}

/**
 * On a tablet or an open foldable, a screen of rows and text keeps a comfortable width in the
 * middle instead of stretching edge to edge. The reader and Home lay themselves out.
 */
@Composable
private fun ReadingWidth(enabled: Boolean, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) { content() }
    }
}

/** Rules §8: one easing in (emphasized decelerate), the standard one out. */
internal val EmphasizedDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** What the last page shipped inside says at its foot while the rest of the Mushaf comes. */
@Composable
private fun restNote(status: MushafData.Status): String? {
    if (status == MushafData.Status.Ready) return null
    val digits = rememberNumberFormat()
    val d = (status as? MushafData.Status.Downloading)?.takeIf { it.total > 0 && it.done > 0 }
    return if (d != null) {
        stringResource(R.string.reader_rest_coming, digits((d.done * 100 / d.total).toInt().coerceIn(0, 99)))
    } else {
        stringResource(R.string.reader_rest_later)
    }
}
