package dev.rattil.ui.home

import dev.rattil.ui.aboutTime
import dev.rattil.ui.wordsDirection
import dev.rattil.ui.FitText
import dev.rattil.ui.SharedFit
import androidx.compose.runtime.CompositionLocalProvider
import dev.rattil.ui.SecondaryButton
import dev.rattil.model.slotNow
import dev.rattil.ui.slotName
import dev.rattil.ui.shareSize
import dev.rattil.ui.LocalDayClock
import androidx.compose.runtime.derivedStateOf
import dev.rattil.ui.settings.CityPicker
import dev.rattil.model.City
import dev.rattil.model.Cities
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import dev.rattil.model.sunAt
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.List
import dev.rattil.model.count
import dev.rattil.ui.readOfCount
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.platform.LocalContext
import dev.rattil.ui.InviteActions
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.data.AppStore
import dev.rattil.ui.rememberMinuteFormat
import androidx.compose.foundation.layout.FlowRow
import dev.rattil.model.Pace
import dev.rattil.ui.isArabicUi
import dev.rattil.model.Ordinals
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.Layout
import dev.rattil.model.Habits
import dev.rattil.model.Ahead
import dev.rattil.model.Gaps
import dev.rattil.model.Hadith
import dev.rattil.ui.HadithView
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.model.AppState
import dev.rattil.model.DayPortion
import dev.rattil.model.Khatma
import dev.rattil.model.Prayer
import dev.rattil.model.Sitting
import dev.rattil.model.basePace
import dev.rattil.model.Series
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.model.daysLeft
import dev.rattil.model.juzFractions
import dev.rattil.model.juzOf
import dev.rattil.model.momentAt
import dev.rattil.model.nextPage
import dev.rattil.model.resumeSurah
import dev.rattil.model.Ribbon
import dev.rattil.model.nextShare
import dev.rattil.model.portion
import dev.rattil.model.pausedOn
import dev.rattil.model.breakOffered
import dev.rattil.ui.ChipGrid
import dev.rattil.ui.OptionChip
import dev.rattil.model.prayerAt
import dev.rattil.model.sittings
import dev.rattil.model.skyBlendAt
import dev.rattil.ui.GlyphFit
import dev.rattil.ui.HizbStar
import dev.rattil.ui.MushafGlyphs
import dev.rattil.ui.QuranLine
import dev.rattil.ui.QuranLineView
import dev.rattil.ui.QuranLines
import dev.rattil.ui.SurahText
import dev.rattil.ui.MushafClosedPanel
import dev.rattil.ui.paperGrain
import dev.rattil.ui.currentDayClock
import dev.rattil.ui.DateText
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.Hero
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.mutableFloatStateOf
import dev.rattil.ui.reader.LocalOpening
import dev.rattil.ui.nameRes
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import dev.rattil.model.juzLastPage
import dev.rattil.model.Ramadan
import dev.rattil.model.Occasions
import dev.rattil.model.YearLetters
import androidx.compose.ui.semantics.semantics

private val SkyOverlap = 110.dp
private val HeroShape = RoundedCornerShape(24.dp)

/**
 * Home: a sky that follows the day, Rattil's name taken from the Mushaf with a line of the
 * Quran for the moment, one strong card for today, then the Khatma and two quiet rows.
 */
@Composable
fun HomeScreen(
    state: AppState,
    index: QuranIndex,
    mushaf: MushafData,
    day: Long,
    mushafStatus: MushafData.Status,
    /** Opens exactly this page (the imam's juz'). */
    onRead: (page: Int) -> Unit,
    onIndex: () -> Unit,
    onPlan: () -> Unit,
    onSettings: () -> Unit,
    onHistory: () -> Unit,
    onSearch: () -> Unit = {},
    arrival: Arrival? = null,
    onWelcomed: () -> Unit = {},
    onOnePage: (page: Int) -> Unit = {},
    onGap: (extend: Boolean) -> Unit = {},
    /** Read past the day's portion: finish sooner (true) or keep the finish date (Ahead). */
    onAhead: (sooner: Boolean) -> Unit = {},
    onHint: (Habits.Hint, take: Boolean) -> Unit = { _, _ -> },
    recovery: AppStore.Recovery? = null,
    onRecovery: (restore: Boolean) -> Unit = {},
    onCity: (String?) -> Unit = {},
    onKeepCity: () -> Unit = {},
    onPaper: () -> Unit = {},
    onUndoPaper: (() -> Unit)? = null,
    whatsNew: Boolean = false,
    onWhatsNewSeen: () -> Unit = {},
    /** The phone has been holding reminders back: say once how to let them through. */
    remindersHeld: Boolean = false,
    onRemindersHeld: (open: Boolean) -> Unit = {},
    /** "Read now, plan later" skipped the introduction's question about reminders: asked here once. */
    remindAsk: Boolean = false,
    onRemindAnswer: (Boolean) -> Unit = {},
    /** Larger words: say once where their size is chosen (model/LargePrint.kt). */
    largePrint: Boolean = false,
    onLargePrintSeen: () -> Unit = {},
    onResume: () -> Unit = {},
    /** A break of so many days, taken from Home's card by a reader who is behind (Khatma.breakOffered). */
    onPause: (days: Int) -> Unit = {},
    /** The year's letter offered in Muharram: opened (true) or put off till the record (false). */
    onYearLetter: (year: Int, open: Boolean) -> Unit = { _, _ -> },
    /** Installed from Google Play: the invitation also offers writing on Google Play. */
    playInstall: Boolean = false,
    /** The invitation after a sealed Khatma: answered with a button (true) or put off with "Not now". */
    onInvite: (answered: Boolean) -> Unit = {},
    /** Where the reader stopped, if marked (model/Ribbon.kt). */
    ribbon: Ribbon? = null,
    /** Goes on reading: on the ribbon when there is one, else at this page. */
    onGoOn: (page: Int) -> Unit = onRead,
) {
    val p = LocalPalette.current
    val clock = currentDayClock(state.settings)

    // Coming back after a while: the greeting is written into the sky, the card rises under
    // it, then the greeting gives way to the tagline and the verse. A tap ends it at once;
    // on E-Ink the greeting stands still for a moment instead.
    val welcome = remember(arrival?.id) { Animatable(if (arrival == null || p.eink) 1f else 0f) }
    val note = arrival?.reading
    val words = when {
        arrival == null -> null
        note != null -> readingWords(state, day, note, clock.times.prayerAt(clock.minute))
        else -> welcomeWords(state, day, arrival.lastDay)
    }
    LaunchedEffect(arrival?.id) {
        if (arrival == null) return@LaunchedEffect
        if (p.eink) delay(WelcomeEinkMillis) else welcome.animateTo(1f, tween(WelcomeMillis, easing = LinearEasing))
        onWelcomed()
    }
    // Read only where they are drawn (graphicsLayer), so Home is not recomposed on every
    // frame of the welcome: only the layers move.
    val stillGreeting = arrival != null && p.eink
    val greeting = { val t = welcome.value; if (stillGreeting) 1f else if (arrival == null) 0f else phase(t, 0.04f, 0.18f) * (1f - phase(t, 0.80f, 0.97f)) }
    val greetingLine = { val t = welcome.value; if (stillGreeting) 1f else if (arrival == null) 0f else phase(t, 0.14f, 0.30f) * (1f - phase(t, 0.80f, 0.97f)) }
    val resting = { val t = welcome.value; if (stillGreeting) 0f else if (arrival == null) 1f else phase(t, 0.82f, 1f) }
    // The room a taller greeting took is given back while it fades, not after: from the fade's
    // start the greeting stops taking room and the sky eases to the verse's height over the
    // fade (E-Ink: at the swap). A plain yes or no, so Home recomposes once, not every frame.
    val greetingLeaving by remember(arrival?.id) { derivedStateOf { arrival == null || (!stillGreeting && welcome.value >= 0.80f) } }
    // Back from the reader the card is already there: only the words come and go.
    val rise = { if (arrival == null || p.eink || note != null) 1f else FastOutSlowInEasing.transform(phase(welcome.value, 0.36f, 0.58f)) }
    val welcoming by remember(arrival?.id) { derivedStateOf { welcome.value < 1f } }
    val scope = rememberCoroutineScope()
    val sky = remember(clock.times, clock.minute) { clock.times.skyBlendAt(clock.minute) }
    val ready = mushafStatus == MushafData.Status.Ready
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val grain = if (p.grain) rememberGrain() else null
    val density = LocalDensity.current
    var headerHeight by remember { mutableIntStateOf(0) }
    // Where the name is drawn (in the window): the moon, or the E-Ink arc, is placed beside it, so
    // nothing above it (the status bar's height after the reader, the welcome) can move it onto
    // the button (bot, build 174: back from the reader the moon sat on search).
    var nameBox by remember { mutableStateOf(Rect.Zero) }
    // The E-Ink window stands level with the words across from it (owner, 30 Dec 2026): from the top
    // of the name's own letters to the line the tagline is written on.
    var nameInk by remember { mutableStateOf(Rect.Zero) }
    var nameAt by remember { mutableStateOf(Offset.Zero) }
    var taglineFoot by remember { mutableFloatStateOf(0f) }
    var taglineLeft by remember { mutableFloatStateOf(0f) }
    var greetingLeft by remember { mutableFloatStateOf(0f) }
    val opening = LocalOpening.current
    DisposableEffect(opening) { onDispose { opening.clear() } }

    val scroll = rememberScrollState()
    // A greeting after time away is written into the sky from its top: the name whole above it,
    // never half under the status bar from where Home was last scrolled (bot, welcome frames).
    LaunchedEffect(arrival?.id) { if (arrival != null && arrival.reading == null) scroll.scrollTo(0) }
    // Over a dark sky the clock and battery are drawn light, until the sky scrolls away from
    // under them (owner's A56, 1 Dec 2026: dark icons on the night sky). They turn where the
    // strip under them turns from sky to page (`pageUnderBar`), so they always stand out from
    // what is behind them (owner, 21 Dec 2026: the strip came in after 24 dp while the icons
    // stayed light until the whole header had gone, so light icons sat on a cream band over the
    // night sky).
    val statusIcons = dev.rattil.ui.theme.LocalLightStatusIcons.current
    val leadPx = with(density) { BarLead.toPx() }
    val skyUnderBar by remember { derivedStateOf { !pageUnderBar(scroll.value, headerHeight, leadPx) } }
    val sunPosition = remember(clock.times, clock.minute) { clock.times.sunAt(clock.minute) }
    val lightIcons = p.dark || (skyIsDark(sky, p) && skyUnderBar)
    DisposableEffect(lightIcons) {
        statusIcons.value = lightIcons
        onDispose { statusIcons.value = null }
    }
    Box(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .fillMaxSize()
            .background(p.background)
            .paperGrain(grain)
            .verticalScroll(scroll),
    ) {
        // As tall as the status bar and the header, plus a little under the card's top edge.
        val skyHeight = with(density) { (headerHeight + WindowInsets.statusBars.getTop(this)).toDp() } + SkyOverlap
        // The name is on the right in both languages (owner, 7 Dec 2026); the sun rises on the
        // right, the east, in both too (owner, 14 Dec 2026).
        Sky(clock, p, modifier = Modifier.fillMaxWidth().height(skyHeight), name = { nameBox }) {
            if (nameInk == Rect.Zero || taglineFoot <= 0f) {
                InkWords(Rect.Zero, 0f, 0f)
            } else {
                val letters = nameInk.translate(nameAt)
                InkWords(letters, taglineFoot, if (words != null && !greetingLeaving) greetingLeft else taglineLeft)
            }
        }
        // On a tablet or an open foldable the sky spans the screen; the content keeps a
        // comfortable reading width in the middle.
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 24.dp),
        ) {
            Header(
                // Scrolled away, the name fades before it reaches the clock and the icons.
                modifier = Modifier
                    .onSizeChanged { headerHeight = it.height }
                    .graphicsLayer { if (!p.eink && headerHeight > 0) alpha = 1f - (scroll.value / (headerHeight * 0.6f)).coerceIn(0f, 1f) },
                mushaf = mushaf,
                ready = ready,
                onSky = skyIsDark(sky, p),
                line = if (ready) QuranLines.forMoment(clock.times.momentAt(clock.minute)) else null,
                onSettings = onSettings,
                onSearch = onSearch,
                onIndex = onIndex,
                greeting = words,
                greetingAlpha = greeting,
                greetingLineAlpha = greetingLine,
                restingAlpha = resting,
                greetingLeaving = greetingLeaving,
                settleMillis = if (p.eink) 0 else (WelcomeMillis * 0.17f).toInt(),
                onName = { nameBox = it },
                onNameAt = { nameAt = it },
                onNameInk = { nameInk = it },
                onTaglineFoot = { taglineFoot = it },
                onTaglineLeft = { taglineLeft = it },
                onGreetingLeft = { greetingLeft = it },
            )
            Column(
                Modifier
                    .padding(horizontal = 16.dp)
                    .graphicsLayer {
                        val r = rise()
                        alpha = r
                        translationY = (1f - r) * 48.dp.toPx()
                    },
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (!ready) MushafClosedPanel(mushafStatus)
                // Above everything, once: the saved state had to be repaired.
                if (recovery != null) RecoveryNotice(recovery, onRecovery)
                // A phone zone with no city of its own: the nearest by the clock, asked about once.
                val phoneZone = remember { java.time.ZoneId.systemDefault().id }
                val askCity = recovery == null && state.settings.city == null && !state.settings.cityAsked &&
                    state.settings.introSeen && Cities.isGuess(phoneZone)
                if (askCity) CityNotice(clock.city, onCity, onKeepCity)
                // After an update, once: what is new, in a few lines.
                if (whatsNew && recovery == null && !askCity) {
                    Notice(
                        stringResource(R.string.whats_new_title),
                        stringResource(R.string.whats_new_body),
                        listOf(stringResource(R.string.recovery_ok) to onWhatsNewSeen),
                        Modifier.testTag("whats-new"),
                    )
                }

                // In Muharram, once: the letter of the year just ended (model/YearLetters.kt).
                val occasion = Occasions.day(day)
                val shift = state.settings.hijriShift
                val yearDue = if (recovery == null && !askCity && !whatsNew) {
                    remember(occasion, shift, state.yearLetterSeen, state.completed, state.khatma?.log) {
                        YearLetters.due(occasion, state.yearLetterSeen, state.completed, state.khatma, shift)
                    }
                } else {
                    null
                }
                if (yearDue != null) {
                    val digits = rememberNumberFormat()
                    Notice(
                        stringResource(R.string.year_letter_notice_title),
                        stringResource(R.string.year_letter_notice_body, digits(yearDue)),
                        listOf<Pair<String, () -> Unit>>(
                            stringResource(R.string.year_letter_open) to { onYearLetter(yearDue, true) },
                            stringResource(R.string.year_letter_later) to { onYearLetter(yearDue, false) },
                        ),
                        Modifier.testTag("year-letter-notice"),
                    )
                }

                // The phone has held reminders back this week (Samsung's sleeping apps): once.
                if (remindersHeld && recovery == null && !askCity && !whatsNew && yearDue == null) {
                    Notice(
                        stringResource(R.string.reminders_held_title),
                        stringResource(R.string.reminders_held_body),
                        listOf<Pair<String, () -> Unit>>(
                            stringResource(R.string.settings_reminders_battery_open) to { onRemindersHeld(true) },
                            stringResource(R.string.intro_remind_no) to { onRemindersHeld(false) },
                        ),
                        Modifier.testTag("reminders-held"),
                    )
                }


                // Reading began with "Read now, plan later", which never came to the introduction's
                // question about reminders (tester, build 218): asked here once, when a Khatma is made.
                if (remindAsk && state.khatma != null && !state.settings.reminders && recovery == null && !askCity && !whatsNew && yearDue == null && !remindersHeld) {
                    RemindNotice(onRemindAnswer)
                }

                // Larger words, once, for a reader who keeps enlarging pages or reads at large text.
                if (largePrint && !remindersHeld && recovery == null && !askCity && !whatsNew && yearDue == null) {
                    Notice(
                        stringResource(R.string.large_print_title),
                        stringResource(R.string.large_print_body),
                        listOf(stringResource(R.string.recovery_ok) to onLargePrintSeen),
                        Modifier.testTag("large-print"),
                    )
                }

                // After a sealed Khatma, at most twice in all (model/Invite.kt): the reader may send
                // Rattil to someone they love, under Muslim 1893, and on a Play install write a few
                // words there. One card at a time: any other notice first.
                val inviting = state.invite?.showing == true && recovery == null && !askCity && !whatsNew &&
                    yearDue == null && !remindersHeld && !largePrint
                val khatma = state.khatma
                var askBreak by remember { mutableStateOf(false) }
                // A Ramadan plan set ahead while this Khatma goes on: the day it begins, under it.
                val ramadanFrom = state.ramadanAhead?.let { Ramadan.ofYear(it.year, state.settings.hijriShift)?.first }
                if (khatma == null) {
                    StartCard(
                        finishedToday = state.completed.lastOrNull()?.finishedOn == day,
                        mushaf = mushaf,
                        ready = ready,
                        onPlan = onPlan,
                    )
                } else if (khatma.pausedOn(day)) {
                    PausedCard(khatma, mushaf, ready, { onGoOn(khatma.nextPage) }, onResume)
                    KhatmaSection(khatma, index, day, onPlan, ramadanFrom)
                } else if (khatma.portion(day).waiting) {
                    WaitingCard(khatma, day, mushaf, ready)
                    KhatmaSection(khatma, index, day, onPlan, ramadanFrom)
                } else {
                    val portion = khatma.portion(day)
                    val now = clock.times.prayerAt(clock.minute)
                    // "One page now": on a day that has fallen behind, or late, with nothing read yet.
                    val onePage = portion.read == 0 && !portion.done && portion.goal > 1 &&
                        (portion.catchUp || portion.overdue || now == Prayer.Isha || Gaps.missedDays(khatma, day) > 0)
                    val gap = Gaps.question(khatma, day)
                    TodayCard(
                        khatma = khatma,
                        portion = portion,
                        sittings = state.settings.sittingsOf(portion),
                        now = now,
                        index = index,
                        mushaf = mushaf,
                        ready = ready,
                        secondsPerPage = state.secondsPerPage,
                        onGoOn = { onGoOn(khatma.nextPage) },
                        ribbon = Ribbon.leading(ribbon, khatma),
                        onOnePage = if (onePage) onOnePage else null,
                        onPaper = onPaper,
                        onUndoPaper = onUndoPaper,
                        asking = gap != null,
                        onBreak = if (khatma.breakOffered(day)) { { askBreak = true } } else null,
                        onPlan = onPlan,
                        ramadanFrom = ramadanFrom,
                    )
                    // One question at most, quietly, under the card: missed days first, then what to
                    // do with pages read past the day (Ahead), then a suggestion from when they read.
                    val ahead = if (gap == null) Ahead.question(khatma, day) else null
                    val hint = if (gap == null && ahead == null) Habits.hint(state.settings, clock.times, state.readingTimes, day, state.hintAnswered) else null
                    when {
                        recovery != null || askCity -> {}
                        gap != null -> GapNotice(gap, onGap)
                        ahead != null -> AheadNotice(ahead, onAhead)
                        hint != null -> HintNotice(hint, onHint)
                    }
                    KhatmaSection(khatma, index, day, onPlan, ramadanFrom)
                    if (askBreak) BreakDialog(onPause = { n -> askBreak = false; onPause(n) }, onDismiss = { askBreak = false })
                }

                // Under today's card and the Khatma, so reading stays first on the screen (tester,
                // build 218: the invitation pushed the reading below the first screen).
                if (inviting) {
                    val context = LocalContext.current
                    val message = stringResource(R.string.invite_message)
                    val shareTitle = stringResource(R.string.invite_share)
                    val answers = buildList<Pair<String, () -> Unit>> {
                        add(shareTitle to { InviteActions.share(context, message, shareTitle); onInvite(true) })
                        if (playInstall) add(stringResource(R.string.invite_rate) to { InviteActions.rate(context); onInvite(true) })
                    }
                    Notice(
                        stringResource(R.string.invite_title),
                        stringResource(if (playInstall) R.string.invite_body else R.string.invite_body_github),
                        answers,
                        Modifier.testTag("invite-notice"),
                        hadith = Hadith.Guide,
                        later = stringResource(R.string.invite_later) to { onInvite(false) },
                    )
                }

                // Ramadan with the imam (Settings): tonight's juz' in Taraweeh, its own quiet card.
                if (state.settings.imam) {
                    Ramadan.imamJuz(Occasions.day(day), state.settings.hijriShift, state.settings.imamShift)?.let { juz ->
                        ImamCard(juz, index, state.lastPage, ready, onRead)
                    }
                }

                // Where the Mushaf was left: the surah in the app's voice, its page and juz'. The
                // index lives in the reader (design pass: two list rows read like Settings).
                Column {
                    HorizontalDivider(color = p.line)
                    val stop = Ribbon.leading(ribbon, khatma)
                    PlaceRow(index, stop?.page ?: state.lastPage, stop?.surahIn(khatma)) { onGoOn(state.lastPage) }
                }

                if (state.completed.isNotEmpty()) {
                    Column {
                        // The title says what is behind it (rules §6: no line explaining the obvious).
                        QuietRow(
                            pluralStringResource(R.plurals.completed_khatmas, state.completed.size, state.completed.size),
                            null,
                            onHistory,
                        )
                    }
                } else if (state.khatma?.log?.isNotEmpty() == true) {
                    // Before the first seal, the record holds the reader's own reading.
                    Column {
                        QuietRow(stringResource(R.string.reading_title), null, onHistory)
                    }
                }
            }
        }
        if (arrival != null && !p.eink && welcoming) {
            Box(
                Modifier
                    .matchParentSize()
                    .testTag("welcome")
                    // A tap only hurries the welcome; to TalkBack it would be a nameless full-screen button.
                    .clearAndSetSemantics {}
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        scope.launch { welcome.snapTo(1f) }
                    },
            )
        }
    }
    // Under the clock and the icons, so nothing runs into them: while the sky is behind them,
    // the sky itself (its colours and light as they stand there, no moon; it comes in over the
    // first 24 dp, sky over sky), its foot softened over a few dp below the bar so it cuts no
    // line through the moon's glow; then, as the first card comes near, the page's own colour,
    // in one step, never a grey band (owner, 21 Dec 2026). E-Ink: the paper, all or nothing.
    val barTop = WindowInsets.statusBars.getTop(density)
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(with(density) { barTop.toDp() } + BarEdge)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                val s = scroll.value
                val bar = size.height - BarEdge.toPx()
                if (pageUnderBar(s, headerHeight, BarLead.toPx()) || (p.eink && s > 0)) {
                    drawRect(p.background, size = Size(size.width, bar))
                    return@drawBehind
                }
                if (p.eink) return@drawBehind
                val comeIn = (s / BarFade.toPx()).coerceIn(0f, 1f)
                if (comeIn <= 0f) return@drawBehind
                val skyPx = headerHeight + barTop + SkyOverlap.toPx()
                drawSkyBehindBar(sky, sunPosition, p, skyPx, s.toFloat())
                val solid = Color.Black.copy(alpha = comeIn)
                drawRect(
                    Brush.verticalGradient(0f to solid, bar / size.height to solid, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
    )
    }
}

private const val WelcomeMillis = 3600

/** How far the sky under the status bar comes in at the top of Home. */
private val BarFade = 24.dp

/** How far below the status bar the sky under it melts away. */
private val BarEdge = 6.dp

/** How near the first card's top comes to the status bar before the page's colour is under it. */
private val BarLead = 12.dp

/**
 * Whether the page's colour (and dark icons on a light look) is under the status bar, at
 * [scroll] px with a header [header] px tall. The cards start right under the header, so the
 * first one's top reaches the bar's bottom at scroll = header: until it is within [lead] px of
 * it, only the sky is behind the bar. [lead] is more than the sky strip's soft foot ([BarEdge]),
 * so the card never shows through it.
 */
internal fun pageUnderBar(scroll: Int, header: Int, lead: Float): Boolean =
    header > 0 && scroll > 0 && scroll >= header - lead
private const val WelcomeEinkMillis = 3000L

/** How far [t] is through the stretch from [from] to [to], 0 to 1. */
private fun phase(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** The greeting's size on E-Ink, of its size on the other looks. */
private const val INK_GREETING = 0.84f

/** Moves words up or down so that their first line is written [baseline] px below their place. */
private fun Modifier.onLine(baseline: () -> Float) = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    val own = placed[FirstBaseline]
    val move = if (own == AlignmentLine.Unspecified || baseline() <= 0f) 0 else kotlin.math.round(baseline()).toInt() - own
    layout(placed.width, (placed.height + move).coerceAtLeast(0)) { placed.place(0, move) }
}

/** The name from the Mushaf, the tagline, and the line of the Quran for this moment. */
@Composable
private fun Header(
    mushaf: MushafData,
    ready: Boolean,
    onSky: Boolean,
    line: QuranLine?,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onIndex: () -> Unit,
    modifier: Modifier = Modifier,
    greeting: Pair<String, String?>? = null,
    greetingAlpha: () -> Float = { 0f },
    greetingLineAlpha: () -> Float = { 0f },
    restingAlpha: () -> Float = { 1f },
    /** The greeting is fading: it no longer takes room, and the sky eases to the verse's height. */
    greetingLeaving: Boolean = true,
    /** How long that easing takes; 0 on E-Ink, where it is one redraw. */
    settleMillis: Int = 0,
    onName: (Rect) -> Unit = {},
    /** The name's place in the window, not cut where Home is scrolled, and its letters within it. */
    onNameAt: (Offset) -> Unit = {},
    onNameInk: (Rect) -> Unit = {},
    /** The line the tagline's first line is written on, in the window. */
    onTaglineFoot: (Float) -> Unit = {},
    /** How far left the first line under the name reaches, in the window: the tagline's, and the greeting's. */
    onTaglineLeft: (Float) -> Unit = {},
    onGreetingLeft: (Float) -> Unit = {},
) {
    val lineLeft = remember { FloatArray(2) }
    var taglineBase by remember { mutableFloatStateOf(0f) }
    val p = LocalPalette.current
    val ink = if (onSky) Color(0xFFF2EDE1) else p.ink
    val soft = ink.copy(alpha = 0.72f)
    val appName = stringResource(R.string.app_name)
    // The words keep the app's own direction inside the block below, though they sit on the
    // right: English is read left to right ("7 pages · …", not "pages · … 7"; owner, build 216).
    // Read before the block forces right to left (ui/Direction.kt).
    val words = wordsDirection(LocalLayoutDirection.current)
    // «وَرَتِّلِ» is a word of an ayah, written right to left: it stays on the right in English
    // too, the tagline and greeting under it (owner, 7 Dec 2026). The verse below is centred.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    Column(modifier.padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 16.dp)) {
        // Search, the index and Settings: three small marks on the left in both languages, so the
        // sky is the name, the moon and the verse, not a search bar (design pass, 11 Dec 2026; it
        // was one wide field under the verse, direction B, 8 Dec 2026).
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onSearch, modifier = Modifier.testTag("home-search")) {
                Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search_field), tint = soft)
            }
            IconButton(onClick = onIndex, modifier = Modifier.testTag("home-index")) {
                Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.index), tint = soft)
            }
            IconButton(onClick = onSettings, modifier = Modifier.testTag("home-settings")) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = soft)
            }
        }
        // On the right, as an ayah's word is written; the sky to its left is the sun's and the moon's.
        QuranLineView(
            mushaf = mushaf,
            line = QuranLines.wordmark,
            color = ink,
            textSize = 70.dp,
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .height(100.dp)
                .onGloballyPositioned {
                    onName(it.boundsInRoot())
                    onNameAt(it.positionInRoot())
                }
                .semantics { contentDescription = appName },
            alignStart = true,
            onInk = { onNameInk(Rect(it.left, it.top, it.right, it.bottom)) },
        )
        // The greeting lies over the tagline and the verse. When a taller greeting gives way, the
        // sky eases back to the verse's height during the same fade, one movement and not a slide
        // after it; on E-Ink in the same redraw as the swap (owner, 11 Dec 2026: the step after
        // «تقبّل الله» felt rough). The easing reads only its own animation, and only while it
        // runs; nothing is clipped, so the fading words are never cut.
        Box(Modifier.easeHeight(settleMillis)) {
            // Faded out under the greeting, the tagline and the verse are not read either
            // (accessibility review, 11 Dec 2026: TalkBack read both, one over the other).
            Column(
                Modifier
                    .graphicsLayer { alpha = restingAlpha() }
                    .then(if (greeting != null && !greetingLeaving) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyLarge.copy(textDirection = words), color = soft, textAlign = TextAlign.Right, onTextLayout = {
                    lineLeft[0] = it.getLineLeft(0)
                    taglineBase = it.firstBaseline
                }, modifier = Modifier.fillMaxWidth().onGloballyPositioned {
                    onTaglineFoot(it.positionInRoot().y + it[FirstBaseline])
                    onTaglineLeft(it.positionInRoot().x + lineLeft[0])
                })
                RestingVerse(mushaf, line, ink, words)
            }
            if (greeting != null) {
                // Laid over the tagline and verse on purpose (one fades as the other comes).
                Column(Modifier.fillMaxWidth().noRoomIf(greetingLeaving).padding(end = 12.dp).testTag("greeting")) {
                    Text(
                        greeting.first,
                        // On E-Ink it is written on the tagline's own line, where the window across from it
                        // ends, a little smaller to stay clear of the name (owner, 30 Dec 2026).
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Naskh, textDirection = words).let {
                            if (p.eink) it.copy(fontSize = it.fontSize * INK_GREETING, lineHeight = it.lineHeight * INK_GREETING) else it
                        },
                        color = ink,
                        textAlign = TextAlign.Right,
                        onTextLayout = { lineLeft[1] = it.getLineLeft(0) },
                        modifier = Modifier.fillMaxWidth().then(if (p.eink) Modifier.onLine { taglineBase } else Modifier).onGloballyPositioned { onGreetingLeft(it.positionInRoot().x + lineLeft[1]) }.graphicsLayer { alpha = greetingAlpha() },
                    )
                    if (greeting.second != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            greeting.second!!,
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = words),
                            color = soft,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = greetingLineAlpha() },
                        )
                    }
                }
            }
        }
    }
    }
}

/** The line of the Quran for this moment, and its reference read in the app's [words] direction. */
@Composable
private fun RestingVerse(mushaf: MushafData, line: QuranLine?, ink: Color, words: TextDirection) {
    if (line != null) {
        run {
            Spacer(Modifier.height(16.dp))
            QuranLineView(
                mushaf = mushaf,
                line = line,
                color = ink.copy(alpha = 0.82f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 12.dp)
                    .height(46.dp),
            )
            SurahText(
                stringResource(R.string.quran_ref, quranSurah(line), line.ayah),
                line.surah,
                line.surahAr,
                // A reference is read: 14 sp, and strong enough on the light sky (about 5.9:1).
                // English «Al-Muzzammil 4», not «4 Al-Muzzammil».
                style = MaterialTheme.typography.bodySmall.copy(textDirection = words),
                color = ink.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 12.dp),
            )
        }
    }
}

/** The one strong card when no Khatma is running. */
@Composable
private fun StartCard(finishedToday: Boolean, mushaf: MushafData, ready: Boolean, onPlan: () -> Unit, quiet: Boolean = false) {
    val h = LocalPalette.current.hero
    HeroCard {
        if (finishedToday) {
            Seal(h, mushaf, ready, stringResource(R.string.khatma_done_title), stringResource(R.string.khatma_done_body))
        } else {
            Text(stringResource(R.string.start_title), style = MaterialTheme.typography.headlineSmall, color = h.ink)
            Text(stringResource(R.string.start_body), style = MaterialTheme.typography.bodyMedium, color = h.muted)
        }
        Spacer(Modifier.height(4.dp))
        if (quiet) {
            OutlinedButton(
                onClick = onPlan,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = h.gold),
                border = BorderStroke(1.dp, h.gold),
            ) {
                Text(stringResource(R.string.start_button), style = MaterialTheme.typography.titleMedium)
            }
        } else {
            GoldButton(stringResource(R.string.start_button), onPlan)
        }
    }
}

/** «خمس جلسات · ١٠ صفحات»: the day's sittings in words, then its pages. */
@Composable
fun sittingsDone(count: Int, pages: String): String {
    val words = stringArrayResource(R.array.sittings_count)
    return stringResource(R.string.seal_sittings, words[(count - 1).coerceIn(0, words.lastIndex)], pages)
}

/**
 * A plan that has not begun (a Ramadan Khatma set up before Ramadan, or the next of its
 * Khatmas, which starts the day after one is sealed): when it begins, and how much a day.
 */
@Composable
private fun WaitingCard(khatma: Khatma, day: Long, mushaf: MushafData, ready: Boolean) {
    val h = LocalPalette.current.hero
    val formatDay = rememberDayFormat()
    val until = (khatma.planStart - day).toInt()
    val pace = khatma.basePace
    HeroCard {
        Seal(
            h, mushaf, ready,
            seriesTitle(khatma.series),
            if (until == 1) {
                stringResource(R.string.waiting_tomorrow, formatDay(khatma.planStart))
            } else {
                stringResource(R.string.waiting_on, formatDay(khatma.planStart), pluralStringResource(R.plurals.days, until, until))
            },
        )
        Text(
            pluralStringResource(R.plurals.pages_a_day, pace, pace) + stringResource(R.string.list_separator) + stringResource(R.string.finish_on, formatDay(khatma.targetDay)),
            style = MaterialTheme.typography.bodyMedium,
            color = h.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * A break the reader asked for: until when, that reading still counts, and the way back to
 * the plan before the break is over.
 */
@Composable
private fun PausedCard(khatma: Khatma, mushaf: MushafData, ready: Boolean, onGoOn: () -> Unit, onResume: () -> Unit) {
    val h = LocalPalette.current.hero
    val formatDay = rememberDayFormat()
    HeroCard(Modifier.testTag("paused-card")) {
        Seal(
            h, mushaf, ready,
            // The date whole on its line where it fits (Seal sets it with DateText).
            stringResource(R.string.paused_until, formatDay(khatma.pause!!.until).replace(' ', '\u00A0')),
            stringResource(R.string.paused_body),
        )
        // A break for illness or travel: what the reader used to do is written for them
        // (al-Bukhari 2996).
        HadithView(Hadith.Excused, h.ink, h.muted, Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("paused-hadith"))
        if (ready) OutlinedButton(
            onClick = onGoOn,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = h.gold),
            border = BorderStroke(1.dp, h.gold),
        ) {
            Text(stringResource(R.string.continue_reading), style = MaterialTheme.typography.titleSmall)
        }
        TextButton(onClick = onResume, modifier = Modifier.fillMaxWidth().testTag("pause-resume")) {
            Text(stringResource(R.string.pause_resume), color = h.gold, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** «ختمة رمضان», or «ختمات رمضان: ٢ من ٣» when there are several; a span of the reader's own: «الختمة ١ من ٢». */
@Composable
fun seriesTitle(series: Series?): String {
    val digits = rememberNumberFormat()
    return when {
        series == null -> stringResource(R.string.khatma_title)
        series.span -> stringResource(R.string.span_of, digits(series.number), digits(series.total))
        series.total == 1 -> stringResource(R.string.ramadan_one)
        else -> stringResource(R.string.ramadan_of, digits(series.number), digits(series.total))
    }
}

/** Today: the sittings, where the next one begins in the Mushaf's own words, and the way in. */
@Composable
private fun TodayCard(
    khatma: Khatma,
    portion: DayPortion,
    sittings: List<Sitting>?,
    now: Prayer,
    index: QuranIndex,
    mushaf: MushafData,
    ready: Boolean,
    secondsPerPage: Float?,
    onGoOn: () -> Unit,
    ribbon: Ribbon?,
    onOnePage: ((Int) -> Unit)?,
    onPaper: () -> Unit = {},
    onUndoPaper: (() -> Unit)? = null,
    asking: Boolean = false,
    onBreak: (() -> Unit)? = null,
    onPlan: () -> Unit = {},
    ramadanFrom: Long? = null,
) {
    val h = LocalPalette.current.hero
    val opening = LocalOpening.current
    HeroCard(Modifier.onGloballyPositioned { opening.card(it.boundsInRoot(), h.card) }) {
        if (sittings != null) {
            SittingsThread(sittings, now, h)
            HorizontalDivider(color = h.track, modifier = Modifier.padding(top = 4.dp))
        }
        if (portion.done) {
            val pages = pluralStringResource(R.plurals.pages_in_portion, portion.goal, portion.goal)
            Seal(
                h, mushaf, ready,
                stringResource(R.string.today_done),
                if (sittings != null) sittingsDone(sittings.size, pages) else stringResource(R.string.khatma_done_body),
            )
            OutlinedButton(
                onClick = onGoOn,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = h.gold),
                border = BorderStroke(1.dp, h.gold),
            ) {
                Text(stringResource(R.string.keep_reading), style = MaterialTheme.typography.titleSmall)
            }
            // Marked as read on paper a moment ago: it can be taken back the same day.
            if (onUndoPaper != null) {
                TextButton(onClick = onUndoPaper, modifier = Modifier.fillMaxWidth().testTag("paper-undo")) {
                    Text(stringResource(R.string.paper_undo), color = h.muted, style = MaterialTheme.typography.titleSmall)
                }
            }
        } else {
            ReadingContent(khatma, portion, sittings, now, index, mushaf, ready, h, secondsPerPage, onGoOn, ribbon, onOnePage, onPaper, asking, onBreak, onPlan, ramadanFrom)
        }
    }
}

@Composable
private fun ReadingContent(
    khatma: Khatma,
    portion: DayPortion,
    sittings: List<Sitting>?,
    now: Prayer,
    index: QuranIndex,
    mushaf: MushafData,
    ready: Boolean,
    h: Hero,
    secondsPerPage: Float?,
    onGoOn: () -> Unit,
    ribbon: Ribbon?,
    onOnePage: ((Int) -> Unit)?,
    onPaper: () -> Unit,
    asking: Boolean,
    onBreak: (() -> Unit)?,
    onPlan: () -> Unit = {},
    ramadanFrom: Long? = null,
) {
    val p = LocalPalette.current
    // The page the button opens, whose words and surah the card shows: the ribbon's, if there is one.
    val opens = ribbon?.page ?: khatma.nextPage
    val share = sittings?.nextShare(now, LocalDayClock.current?.dayMinute ?: 0)
    val next = share?.sitting
    val read = next?.read ?: portion.read
    val goal = next?.pages ?: portion.goal
    // One unit for the share, above and below the bar: quarters when read in them (owner,
    // 7 Dec 2026: never quarters above and pages below). Minutes and the bar still go by pages.
    val count = next?.count ?: portion.count
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (share != null) {
                // Its size is in the line under the bar (owner, 8 Dec 2026: said twice on one card).
                stringResource(R.string.sitting_name, slotName(share.nameAfter))
            } else {
                stringResource(R.string.today_title)
            },
            style = MaterialTheme.typography.titleSmall,
            color = h.gold,
            modifier = Modifier.weight(1f),
        )
        // The surah where reading goes on, over the words of its page (tester, build 218: «الفاتحة»
        // above an ayah of al-Baqarah, the share's first page already read).
        val resumes = (if (ribbon != null) ribbon.surahIn(khatma) else khatma.resumeSurah)?.let(index::surah) ?: index.surahOfPage(opens)
        SurahText(
            if (LocalConfiguration.current.locales[0]?.language == "ar") resumes.ar else resumes.en,
            resumes,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh, fontSize = 18.sp),
            color = h.muted,
        )
    }

    if (ready) {
        val words by produceState(emptyList<String>(), opens) {
            value = try {
                mushaf.firstLine(opens)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
        val opening = LocalOpening.current
        val wordSize = with(LocalDensity.current) { 30.dp.toPx() }
        MushafGlyphs(
            mushaf = mushaf,
            glyphs = words,
            color = h.ink,
            textSize = 30.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                // Opening the reader carries these words to their line on the page.
                .onGloballyPositioned { opening.words(opens, it.boundsInRoot(), wordSize, h.ink) },
            fit = GlyphFit.Truncate,
        )
    }
    // One quiet line under the bar: the pages, how far, and how long is left in this reader's
    // own minutes (Pace). The day's total is in the beads and the plan, not repeated here.
    Bar(read / goal.toFloat(), h)
    val minutes = Pace.minutes(goal - read, secondsPerPage)
    val sep = stringResource(R.string.list_separator)
    // The sitting and its size are in the line above; here only how far and how long is left
    // (design audit P3: the page range made it three things at 12 sp).
    Text(
        readOfCount(count) +
            if (minutes > 0) sep + LocalContext.current.resources.aboutTime(minutes) else "",
        style = MaterialTheme.typography.bodyMedium,
        color = h.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().testTag("today-minutes"),
    )
    when {
        // A Ramadan plan saved ahead: the day it begins, not the passed date (tester, build 218).
        portion.overdue && ramadanFrom != null -> Text(
            stringResource(R.string.ramadan_ahead_home, rememberDayFormat()(ramadanFrom)),
            style = MaterialTheme.typography.bodyMedium,
            color = h.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().testTag("today-ramadan-ahead"),
        )
        // The passed date opens the plan where a new one is set (tester, build 218: it looked like
        // a link and did nothing), centred in the card like the line above it.
        portion.overdue -> CardLink(stringResource(R.string.overdue), h.muted, MaterialTheme.typography.bodyMedium, Modifier.fillMaxWidth().testTag("today-overdue"), onPlan)
        // While Home asks about the missed days, the card does not answer for the reader.
        portion.catchUp && !asking -> Text(stringResource(R.string.catch_up), style = MaterialTheme.typography.bodyMedium, color = h.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    // Nothing read of this Khatma yet: reading starts, it does not go on (tester, build 218).
    val begun = khatma.log.isNotEmpty() || khatma.pagesDone > khatma.planStartDone
    if (ready) GoldButton(stringResource(if (begun) R.string.continue_reading else R.string.start_reading), onClick = onGoOn)
    // The two quiet ways under the button, side by side in one voice, split by a hairline (owner,
    // 8 Dec 2026: two styles stacked read as clutter). One page only on a day behind or late, and
    // not while Home asks about the missed days; alone, the paper takes the whole row.
    val one = onOnePage != null && ready && !asking
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (one) {
            CardLink(stringResource(R.string.one_page_now), h.ink, MaterialTheme.typography.bodyMedium, Modifier.weight(1f).testTag("one-page")) { onOnePage?.invoke(khatma.nextPage) }
            Box(Modifier.width(1.dp).height(24.dp).background(h.track))
        }
        // Read today from a paper Mushaf (at the masjid, say): one tap, and the day is counted. Only
        // the last page left, it is turned in Rattil to seal the Khatma, and the card says so
        // (tester, build 218: the button then did nothing, without a word).
        if (khatma.pagesDone >= TOTAL_PAGES - 1) {
            Text(
                stringResource(R.string.paper_last_page),
                style = MaterialTheme.typography.bodyMedium,
                color = h.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp).testTag("paper-last-page"),
            )
        } else {
            CardLink(stringResource(R.string.paper_read), h.ink, MaterialTheme.typography.bodyMedium, Modifier.weight(1f).testTag("paper"), onPaper)
        }
    }
    // A reader who is behind can take a break from here, not only from the plan (owner, 11 Dec
    // 2026, a kinder monthly break): the same quiet voice, under a hairline, its own whole row.
    // Not while Home asks about the missed days: one question at a time.
    if (onBreak != null && !asking) {
        HorizontalDivider(color = h.track)
        CardLink(stringResource(R.string.home_break), h.ink, MaterialTheme.typography.bodyMedium, Modifier.fillMaxWidth().testTag("home-break"), onBreak)
    }
}

/**
 * The break's length, asked on Home: the plan screen's own words and choices (3, 7 or 14 days),
 * so the two never differ. A choice starts the break at once; Home then shows it paused.
 */
@Composable
private fun BreakDialog(onPause: (Int) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pause_title)) },
        text = {
            Column(Modifier.testTag("break-dialog")) {
                Text(stringResource(R.string.pause_hint), style = MaterialTheme.typography.bodyMedium, color = p.muted)
                Spacer(Modifier.height(12.dp))
                ChipGrid(listOf(3, 7, 14), label = { n -> pluralStringResource(R.plurals.pause_days, n, n) }) { n, label ->
                    OptionChip(label, false, { onPause(n) }, modifier = Modifier.testTag("break-$n"))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = p.muted) }
        },
    )
}

/**
 * A quiet way under the card's button: the whole width is the target (48 dp tall), the words
 * centred and free to wrap. Not a Material TextButton, whose row cut the words at both edges at
 * 200 % text (bot, 7 Dec 2026). E-Ink underlines it: colour alone does not say "tap me".
 */
@Composable
private fun CardLink(text: String, color: Color, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, style = style, textAlign = TextAlign.Center, textDecoration = if (p.eink) TextDecoration.Underline else null, modifier = Modifier.fillMaxWidth())
    }
}

/** The saved state could not be read whole: what was kept, said once (AppStore.Recovery). */
@Composable
private fun RecoveryNotice(recovery: AppStore.Recovery, onRecovery: (restore: Boolean) -> Unit) {
    val body = stringResource(
        when (recovery) {
            AppStore.Recovery.Partial -> R.string.recovery_partial
            AppStore.Recovery.Yesterday -> R.string.recovery_yesterday
            AppStore.Recovery.Lost -> R.string.recovery_lost
            AppStore.Recovery.Unsaved -> R.string.recovery_unsaved
        },
    )
    val ok = stringResource(R.string.recovery_ok) to { onRecovery(false) }
    val answers = if (recovery == AppStore.Recovery.Partial || recovery == AppStore.Recovery.Unsaved) {
        listOf(ok)
    } else {
        listOf(stringResource(R.string.recovery_restore) to { onRecovery(true) }, ok)
    }
    Notice(null, body, answers, Modifier.testTag("recovery-notice"))
}

/** Prayer times follow a city guessed by the clock: is there a nearer one? */
@Composable
private fun CityNotice(city: City, onCity: (String?) -> Unit, onKeep: () -> Unit) {
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    var picking by remember { mutableStateOf(false) }
    Notice(
        null,
        stringResource(R.string.city_guess, if (arabic) city.ar else city.en),
        listOf(
            stringResource(R.string.city_choose) to { picking = true },
            stringResource(R.string.city_keep) to onKeep,
        ),
        Modifier.testTag("city-notice"),
    )
    if (picking) CityPicker(chosen = null, onCity = onCity, onDismiss = { picking = false })
}

/** Missed days: share them over the days left, or add them to the end (after a long absence, first). */
@Composable
private fun GapNotice(gap: Gaps.Gap, onGap: (extend: Boolean) -> Unit) {
    val formatDay = rememberDayFormat()
    val title = if (gap.long) {
        stringResource(R.string.gap_long_title)
    } else {
        pluralStringResource(R.plurals.gap_title, gap.days, gap.days)
    }
    val asked = if (gap.long) pluralStringResource(R.plurals.gap_long_body, gap.days, gap.days) else stringResource(R.string.gap_body)
    // Spread over the days left, a day faster than a Khatma in seven gets the plan's gentle word
    // (tester, build 218: about seventy quarters a day were offered with no remark).
    val body = if (gap.spreadPace > (TOTAL_PAGES + 6) / 7) asked + "\n\n" + stringResource(R.string.gap_faster_than_seven) else asked
    val extend = stringResource(R.string.gap_extend, formatDay(gap.extendTo)) to { onGap(true) }
    // The rise in the day's reading, not the whole day (owner, 14 Dec 2026): «نوزّعها؟ يزيد مقدار
    // القراءة ربعين يوميًا». When rounding leaves the day as it was, the day's share instead.
    val spreadLabel = when {
        gap.spreadMore > 0 && gap.spreadQuarters > 0 ->
            stringResource(R.string.gap_spread_more, pluralStringResource(R.plurals.gap_more_quarters, gap.spreadMore, gap.spreadMore))
        gap.spreadMore > 0 ->
            stringResource(R.string.gap_spread_more, pluralStringResource(R.plurals.gap_more_pages, gap.spreadMore, gap.spreadMore))
        gap.spreadQuarters > 0 ->
            stringResource(R.string.gap_spread, pluralStringResource(R.plurals.quarters_a_day, gap.spreadQuarters, gap.spreadQuarters))
        else -> stringResource(R.string.gap_spread, pluralStringResource(R.plurals.pages_a_day, gap.spreadPace, gap.spreadPace))
    }
    val spread = spreadLabel to { onGap(false) }
    // After a long absence, «أنا عند ظن عبدي بي» (al-Bukhari 7405); after a few days, the
    // religion is ease (al-Bukhari 39). Between the greeting and the question.
    Notice(
        title,
        body,
        if (gap.long) listOf(extend, spread) else listOf(spread, extend),
        Modifier.testTag("gap-notice"),
        hadith = if (gap.long) Hadith.Near else Hadith.Ease,
    )
}

/**
 * Read past the day's portion (owner, 20 Dec 2026): keep the finish date and lighten the days
 * ahead, or keep the daily portion and finish sooner. The plan's own way first: a finish date
 * kept for a finish-by plan, finishing sooner for a daily pace. No hadith: one to a moment.
 */
@Composable
private fun AheadNotice(offer: Ahead.Offer, onAhead: (sooner: Boolean) -> Unit) {
    val formatDay = rememberDayFormat()
    val title = pluralStringResource(if (offer.quarters) R.plurals.ahead_title_quarters else R.plurals.ahead_title_pages, offer.extra, offer.extra)
    val aDay = pluralStringResource(if (offer.quarters) R.plurals.quarters_a_day else R.plurals.pages_a_day, offer.lighter, offer.lighter)
    val lighter = stringResource(R.string.ahead_lighter, aDay) to { onAhead(false) }
    val sooner = stringResource(
        R.string.ahead_sooner,
        formatDay(offer.sooner),
        pluralStringResource(R.plurals.ahead_days_sooner, offer.days, offer.days),
    ) to { onAhead(true) }
    Notice(
        title,
        stringResource(R.string.ahead_body),
        if (offer.dateFirst) listOf(lighter, sooner) else listOf(sooner, lighter),
        Modifier.testTag("ahead-notice"),
    )
}

/** From when the reader actually reads: a reminder at their time, or a sitting they never keep. */
@Composable
private fun HintNotice(hint: Habits.Hint, onHint: (Habits.Hint, Boolean) -> Unit) {
    val body = when (hint) {
        is Habits.Hint.MoveReminder -> stringResource(R.string.hint_move, rememberMinuteFormat()(hint.minute))
        is Habits.Hint.DropSitting -> stringResource(R.string.hint_drop, prayerName(hint.prayer))
    }
    Notice(
        null,
        body,
        listOf(
            stringResource(R.string.hint_yes) to { onHint(hint, true) },
            stringResource(R.string.hint_no) to { onHint(hint, false) },
        ),
        Modifier.testTag("hint-notice"),
    )
}

/** A quiet question under the card: a few words and two answers, the first the suggested one. */
@Composable
private fun Notice(
    title: String?,
    body: String,
    answers: List<Pair<String, () -> Unit>>,
    modifier: Modifier = Modifier,
    hadith: Hadith? = null,
    /** A quiet way to put it off ("Not now"), under the buttons: a text button, muted. */
    later: Pair<String, () -> Unit>? = null,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(if (p.eink) 4.dp else 20.dp)
    Column(
        modifier
            .fillMaxWidth()
            // Its own page under it: where the sky reaches down (at night, dark) the words stay clear.
            .clip(shape)
            .background(p.background)
            .border(1.dp, p.line, shape)
            .padding(16.dp),
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = p.ink)
            Spacer(Modifier.height(4.dp))
        }
        if (hadith != null) {
            HadithView(hadith, p.ink, p.muted, Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("notice-hadith"))
            Spacer(Modifier.height(4.dp))
        }
        Text(body, style = MaterialTheme.typography.bodyMedium, color = p.muted)
        Spacer(Modifier.height(12.dp))
        // Real buttons, the suggested one first (design audit P3: two gold sentences read as text).
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            answers.forEachIndexed { i, (label, onClick) ->
                SecondaryButton(label, onClick, Modifier.fillMaxWidth(), color = if (i == 0) p.accent else p.muted)
            }
            if (later != null) {
                TextButton(
                    onClick = later.second,
                    modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp).testTag("notice-later"),
                ) {
                    Text(later.first, style = MaterialTheme.typography.bodyMedium, color = p.muted, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * Tonight's juz' with the imam (owner, 7 Dec 2026): read before Taraweeh, apart from the Khatma
 * (reading it never moves the Khatma: Khatma.markRead). Its bar is where the reader is in it, from
 * the page last open; the way in goes on from there. A quiet card: the Khatma's is the main one.
 */
@Composable
private fun ImamCard(juz: Int, index: QuranIndex, lastPage: Int, ready: Boolean, onRead: (Int) -> Unit) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val first = index.juz[juz - 1]
    val last = juzLastPage(index.juz, juz - 1)
    val inside = lastPage in first..last
    val shape = RoundedCornerShape(if (p.eink) 4.dp else 16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.background)
            .border(1.dp, p.line, shape)
            .padding(16.dp)
            .testTag("imam-card"),
    ) {
        Text(stringResource(R.string.imam_title), style = MaterialTheme.typography.titleSmall, color = p.muted)
        Text(
            stringResource(R.string.imam_juz, digits(juz)),
            style = MaterialTheme.typography.headlineSmall,
            color = p.ink,
            modifier = Modifier.semantics { heading() },
        )
        SurahText(
            stringResource(R.string.imam_from, surahName(index, first), digits(first), digits(last)),
            index.surahOfPage(first),
            style = MaterialTheme.typography.bodyMedium,
            color = p.muted,
        )
        if (inside) {
            Spacer(Modifier.height(12.dp))
            val fraction = (lastPage - first + 1).toFloat() / (last - first + 1)
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.track)) {
                Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(if (p.eink) p.ink else p.accent))
            }
        }
        if (ready) {
            Spacer(Modifier.height(12.dp))
            SecondaryButton(
                stringResource(if (inside) R.string.imam_go_on else R.string.imam_read),
                { onRead(if (inside) lastPage else first) },
                Modifier.fillMaxWidth().testTag("imam-read"),
            )
        }
    }
}

/** A mark for each sitting (prayer or set time): gold when it is read, a lit ring for now. */
@Composable
private fun SittingsThread(sittings: List<Sitting>, now: Prayer, h: Hero) {
    val slotNow = sittings.slotNow(now, LocalDayClock.current?.dayMinute ?: 0)
    val eink = LocalPalette.current.eink
    val spoken = pluralStringResource(R.plurals.a11y_sittings, sittings.size, sittings.count { it.done }, sittings.size)
    val names = sittings.map { slotName(it.slot) }
    // One size for all the names (bot, 7 Dec 2026: "Maghrib" alone stepped down at 200 % text).
    SharedFit(names, MaterialTheme.typography.labelMedium, columns = sittings.size, inset = 2.dp) {
    Box(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
        HorizontalDivider(
            color = h.track,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp)
                .padding(top = 9.dp),
        )
        Row(Modifier.fillMaxWidth()) {
            sittings.forEach { s ->
                val current = !s.done && s.slot == slotNow
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                        when {
                            s.done -> Box(
                                Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(h.gold),
                            )
                            current -> Box(
                                Modifier
                                    .size(18.dp)
                                    .then(
                                        if (eink) Modifier else Modifier.shadow(8.dp, CircleShape, ambientColor = h.gold, spotColor = h.gold),
                                    )
                                    .clip(CircleShape)
                                    .background(h.card)
                                    .border(2.dp, h.gold, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(h.gold),
                                )
                            }
                            else -> Box(
                                Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(h.card)
                                    .border(1.5.dp, h.track, CircleShape),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    FitText(
                        slotName(s.slot),
                        MaterialTheme.typography.labelMedium,
                        if (current) h.gold else h.muted,
                        modifier = Modifier.padding(horizontal = 1.dp),
                    )
                }
            }
        }
    }
    }
}

/** The day's (or the Khatma's) seal: the hizb star, the Quran's own words, a short line. */
@Composable
private fun Seal(h: Hero, mushaf: MushafData, ready: Boolean, title: String, body: String) {
    val eink = LocalPalette.current.eink
    var shown by remember { mutableStateOf(eink) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.6f, tween(if (eink) 0 else 700), label = "seal")
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HizbStar(color = h.gold, hole = h.card, size = 52.dp, modifier = Modifier.scale(scale))
        if (ready) {
            QuranLineView(
                mushaf = mushaf,
                line = QuranLines.seal,
                color = h.ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                textSize = 30.dp,
            )
        } else {
            Spacer(Modifier.height(12.dp))
        }
        DateText(title, style = MaterialTheme.typography.headlineSmall, color = h.ink, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = h.muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
    }
}

/** How far the Khatma line stood when Home was last shown, in this process (null: not yet). */
private var ribbonSeen: Int? = null

/**
 * The whole Khatma, without a box and without repeating the card above it: the juz' ribbon and
 * one quiet line (which juz', when it ends). The plan is changed now and then, not daily, so
 * its button sits small beside the title.
 */
@Composable
private fun KhatmaSection(khatma: Khatma, index: QuranIndex, day: Long, onPlan: () -> Unit, ramadanFrom: Long? = null) {
    val p = LocalPalette.current
    val today = khatma.portion(day)
    val formatDay = rememberDayFormat()
    val digits = rememberNumberFormat()
    // The line fills from where it stood when Home was last seen to where it is now, and the star
    // moves with it (design pass, 6 Dec 2026): the first time in a session it fills from the start.
    val pages = remember { Animatable((ribbonSeen ?: 0).coerceAtMost(khatma.pagesDone).toFloat()) }
    LaunchedEffect(khatma.pagesDone) {
        if (p.eink) pages.snapTo(khatma.pagesDone.toFloat()) else pages.animateTo(khatma.pagesDone.toFloat(), tween(1100))
        ribbonSeen = khatma.pagesDone
    }
    val shownPages = pages.value.roundToInt()
    val juz = juzOf(index.juz, minOf(shownPages + 1, TOTAL_PAGES))
    val juzNow = juzOf(index.juz, khatma.nextPage)
    // One rhythm under the card (owner, 8 Dec 2026): which juz' first, beside the plan's button;
    // the line with its star; then when it ends. A Ramadan series names itself above.
    Column(Modifier.padding(horizontal = 4.dp)) {
        // A series names itself while its days last: an unsealed Ramadan Khatma read on after
        // Ramadan is simply the Khatma (tester, build 218: "Ramadan Khatma" in Muharram).
        if (khatma.series != null && day <= khatma.series.endDay) {
            Text(seriesTitle(khatma.series), style = MaterialTheme.typography.titleSmall, color = p.muted)
        }
        TitleBesideButton(
            title = {
                Text(
                    juzTitle(juzNow, digits),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                    color = p.ink,
                    modifier = Modifier.testTag("khatma-juz"),
                )
            },
            button = { EditPlanButton(onPlan) },
        )
        Spacer(Modifier.height(8.dp))
        val fractions = juzFractions(index.juz, shownPages)
        JuzBeads(fractions, current = juz, description = beadsDescription(juz, fractions, digits))
        Spacer(Modifier.height(8.dp))
        Text(
            if (today.overdue) stringResource(R.string.finish_passed) else stringResource(R.string.finish_on, formatDay(today.finishDay)),
            style = MaterialTheme.typography.bodyMedium,
            color = p.muted,
        )
        if (ramadanFrom != null) {
            Text(
                stringResource(R.string.ramadan_ahead_home, formatDay(ramadanFrom)),
                style = MaterialTheme.typography.bodyMedium,
                color = p.muted,
                modifier = Modifier.padding(top = 4.dp).testTag("ramadan-ahead"),
            )
        }
    }
}

/**
 * The juz' title with the plan's button at the row's end; when the title would not fit whole
 * beside it (large text), the title takes the whole width and the button goes under it, at the end.
 */
@Composable
private fun TitleBesideButton(title: @Composable () -> Unit, button: @Composable () -> Unit) {
    Layout(contents = listOf(title, button)) { (t, b), c ->
        val bp = b.first().measure(c.copy(minWidth = 0))
        val full = t.first().maxIntrinsicWidth(c.maxHeight)
        if (full + bp.width <= c.maxWidth) {
            val tp = t.first().measure(c.copy(minWidth = 0, maxWidth = c.maxWidth - bp.width))
            val h = maxOf(tp.height, bp.height)
            layout(c.maxWidth, h) {
                tp.placeRelative(0, (h - tp.height) / 2)
                bp.placeRelative(c.maxWidth - bp.width, (h - bp.height) / 2)
            }
        } else {
            val tp = t.first().measure(c.copy(minWidth = 0))
            layout(c.maxWidth, tp.height + bp.height) {
                tp.placeRelative(0, 0)
                bp.placeRelative(c.maxWidth - bp.width, tp.height)
            }
        }
    }
}

/** «الجزء الحادي عشر» / "Eleventh juz'": its ordinal in words, the number past thirty. */
@Composable
private fun juzTitle(juz: Int, digits: (Int) -> String): String {
    val arabic = isArabicUi()
    val word = if (arabic) Ordinals.arabicMasculine(juz) else Ordinals.englishWord(juz)?.replaceFirstChar { it.uppercase() }
    return if (word != null) stringResource(R.string.juz_named, word) else stringResource(R.string.juz_numbered, digits(juz))
}

/** What TalkBack says of the beads: how many juz' are read whole, and which one is being read. */
@Composable
private fun beadsDescription(juz: Int, fractions: FloatArray, digits: (Int) -> String): String {
    val arabic = isArabicUi()
    val read = fractions.count { it >= 1f }
    val which = (if (arabic) Ordinals.arabicMasculineGenitive(juz) else Ordinals.englishWord(juz)) ?: digits(juz)
    return if (read == 0) stringResource(R.string.juz_beads_first, which, digits(fractions.size))
    else pluralStringResource(R.plurals.juz_beads, read, digits(read), which, digits(fractions.size))
}

/** Small and gold beside the title: easy to find, but not asking for attention every day. */
@Composable
private fun EditPlanButton(onClick: () -> Unit) {
    val p = LocalPalette.current
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier.heightIn(min = 44.dp),
    ) {
        Icon(Icons.Filled.Edit, contentDescription = null, tint = p.accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.edit_plan), style = MaterialTheme.typography.labelLarge, color = p.accent)
    }
}

@Composable
private fun HeroCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier
            .fillMaxWidth()
            .testTag("today-card")
            .then(if (p.eink) Modifier else Modifier.shadow(14.dp, HeroShape, spotColor = Color(0xFF14281F)))
            .clip(HeroShape)
            .background(p.hero.card)
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun GoldButton(text: String, onClick: () -> Unit) {
    val h = LocalPalette.current.hero
    Button(
        onClick = onClick,
        // Grows with large text rather than cutting its letters (tester, build 218, 200 %).
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = h.gold, contentColor = h.card),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Bar(fraction: Float, h: Hero) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(h.track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .background(h.gold),
        )
    }
}

/** A plain row: a Naskh title, a line under it, and a chevron. */
@Composable
private fun PlaceRow(index: QuranIndex, page: Int, surah: Int?, onClick: () -> Unit) {
    val p = LocalPalette.current
    val named = surah?.let(index::surah) ?: index.surahOfPage(page)
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    Column(Modifier.clickable(onClick = onClick).testTag("place-row")) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.place_label), style = MaterialTheme.typography.titleSmall, color = p.muted)
                SurahText(if (surah == null) surahName(index, page) else if (arabic) named.ar else named.en, named, style = MaterialTheme.typography.headlineSmall, color = p.ink)
                Text(
                    // The juz' named as the Khatma's title above names it (tester, build 218: «الجزء ٢» beside «الجزء الثاني»).
                    stringResource(R.string.page_n, page) + stringResource(R.string.list_separator) +
                        juzTitle(juzOf(index.juz, page), rememberNumberFormat()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.muted,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.muted)
        }
        HorizontalDivider(color = p.line)
    }
}

@Composable
private fun QuietRow(title: String, subtitle: String?, onClick: () -> Unit) {
    val p = LocalPalette.current
    // A quiet Body row (design audit, 7 Dec 2026): Naskh is kept for the surah above it, so the
    // two rows under the card do not compete with it.
    Column(Modifier.clickable(onClick = onClick).testTag("history-row")) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = p.ink)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.muted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.muted)
        }
        HorizontalDivider(color = p.line)
    }
}

@Composable
private fun prayerName(prayer: Prayer): String = stringResource(prayer.nameRes())

@Composable
private fun quranSurah(line: QuranLine): String =
    if (LocalConfiguration.current.locales[0]?.language == "ar") line.surahAr else line.surahEn

/** The surah a page opens with, named in the UI language. */
@Composable
fun surahName(index: QuranIndex, page: Int): String {
    val surah = index.surahOfPage(page)
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    return if (arabic) surah.ar else surah.en
}

/** Drawn where it is, but takes no height while [gone]: the words can fade over what follows. */
private fun Modifier.noRoomIf(gone: Boolean): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, if (gone) 0 else placeable.height) { placeable.place(0, 0) }
}

/**
 * Eases to a new height over [millis] instead of jumping (0: jumps). Like animateContentSize,
 * but height only and unclipped, so words fading out over the edge are not cut.
 */
private fun Modifier.easeHeight(millis: Int): Modifier = this then EaseHeightElement(millis)

private data class EaseHeightElement(val millis: Int) : ModifierNodeElement<EaseHeightNode>() {
    override fun create() = EaseHeightNode(millis)
    override fun update(node: EaseHeightNode) { node.millis = millis }
}

private class EaseHeightNode(var millis: Int) : Modifier.Node(), LayoutModifierNode {
    private var height: Animatable<Int, AnimationVector1D>? = null
    private var target = -1

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val anim = height ?: Animatable(placeable.height, Int.VectorConverter).also { height = it; target = placeable.height }
        if (placeable.height != target) {
            target = placeable.height
            val to = target
            if (millis <= 0) coroutineScope.launch { anim.snapTo(to) }
            else coroutineScope.launch { anim.animateTo(to, tween(millis, easing = FastOutSlowInEasing)) }
        }
        val h = (if (millis <= 0) placeable.height else anim.value).coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(placeable.width, h) { placeable.place(0, 0) }
    }

    override fun onDetach() { height = null; target = -1 }
}

/** The introduction's question about reminders, for a reader who began with "Read now": its own words and answers. */
@Composable
private fun RemindNotice(onAnswer: (Boolean) -> Unit) {
    val context = LocalContext.current
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted -> onAnswer(granted) }
    Notice(
        stringResource(R.string.intro_remind_title),
        stringResource(R.string.intro_remind_body),
        listOf<Pair<String, () -> Unit>>(
            stringResource(R.string.intro_remind_yes) to {
                val needsAsking = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                    androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                if (needsAsking) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else onAnswer(true)
            },
            stringResource(R.string.intro_remind_no) to { onAnswer(false) },
        ),
        Modifier.testTag("remind-ask"),
    )
}
