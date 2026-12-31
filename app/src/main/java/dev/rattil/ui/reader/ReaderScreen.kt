package dev.rattil.ui.reader

import dev.rattil.ui.isolated
import dev.rattil.ui.wordsDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import dev.rattil.ui.FitText
import dev.rattil.meaning.Meaning
import dev.rattil.meaning.MeaningAt
import dev.rattil.meaning.MeaningSheet
import dev.rattil.meaning.MeaningText
import androidx.activity.compose.BackHandler
import androidx.compose.ui.layout.LayoutCoordinates
import dev.rattil.ui.slotName
import dev.rattil.ui.shareSize
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import dev.rattil.model.AyahIndex
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import dev.rattil.model.DayPortion
import dev.rattil.model.NextShare
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.rattil.ui.drawHizbStar
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.material.icons.filled.Search
import dev.rattil.R
import dev.rattil.data.LoadedPage
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.model.AyahSpan
import dev.rattil.model.Ahead
import dev.rattil.model.Khatma
import dev.rattil.model.Look
import dev.rattil.model.count
import dev.rattil.model.Prayer
import dev.rattil.model.Settings
import dev.rattil.model.MushafView
import dev.rattil.model.TextSteps
import dev.rattil.ui.MushafViewChoice
import dev.rattil.ui.TextSizeRow
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.model.Quarters
import dev.rattil.model.inQuarters
import dev.rattil.model.nextShare
import dev.rattil.model.portion
import dev.rattil.model.Hadith
import dev.rattil.model.Milestone
import dev.rattil.model.Milestones
import dev.rattil.model.Ribbon
import dev.rattil.model.prayerAt
import dev.rattil.model.sittings
import dev.rattil.model.skyAt
import dev.rattil.ui.GlyphFit
import dev.rattil.ui.GlyphRun
import dev.rattil.ui.HizbStar
import dev.rattil.ui.InkBar
import dev.rattil.ui.MushafText
import dev.rattil.ui.SurahText
import dev.rattil.data.Surah
import dev.rattil.ui.QuranLineView
import dev.rattil.ui.QuranLines
import dev.rattil.ui.HadithView
import dev.rattil.ui.juzDoneTitle
import dev.rattil.ui.findActivity
import dev.rattil.ui.nameRes
import dev.rattil.ui.paperGrain
import dev.rattil.ui.LocalDayClock
import dev.rattil.ui.currentDayClock
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.settings.drawAutoHalf
import dev.rattil.ui.settings.label
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh
import dev.rattil.ui.theme.Palette
import dev.rattil.ui.theme.inLight
import dev.rattil.ui.theme.paletteOf
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Surah, juz' and page number around the page, in Naskh like a printed Mushaf. */
private val Furniture = TextStyle(fontFamily = Naskh, fontSize = 16.sp, lineHeight = 26.sp)

/**
 * Where a tap lands: the outer strips turn the page (the Mushaf reads right to left, so the
 * next page is on the left); the middle shows or hides the controls.
 */
private enum class TapZone {
    Next, Previous, Middle;

    companion object {
        private const val EDGE = 0.22f

        fun of(fraction: Float) = when {
            fraction < EDGE -> Next
            fraction > 1f - EDGE -> Previous
            else -> Middle
        }
    }
}

/** A page turn: follows the finger, then settles flat like paper, without a bounce. */
private val Settle = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/**
 * What the reader says when a step of the Khatma has just been read: a sitting, the whole day's
 * portion, a juz', or a streak of days. The larger the step, the warmer the card and the
 * stronger the tick ([ticks]).
 */
private sealed interface Closing {
    val page: Int
    val ticks: Int

    /**
     * [back]: read in quarters, where the next quarter begins partway down the page just
     * finished (its page, and its first ayah): reading on goes back there.
     */
    data class Sitting(
        override val page: Int,
        val done: Int,
        val of: Int,
        val next: dev.rattil.model.Slot?,
        val nextPages: Int,
        val nextQuarters: Int = 0,
        val back: Pair<Int, Pair<Int, Int>>? = null,
        /** The pages of the sitting just done, for its star filling from where it stood. */
        val pages: Int = 0,
    ) : Closing {
        override val ticks get() = 1
    }

    data class Day(override val page: Int, val back: Pair<Int, Pair<Int, Int>>? = null) : Closing {
        override val ticks get() = 1
    }

    /** [more]: today's portion still has pages to read, so reading on is the main choice. */
    data class Juz(override val page: Int, val juz: Int, val of: Int, val more: Boolean = false) : Closing {
        override val ticks get() = 2
    }

    /** [juz]: a juz' finished with the streak, said on its card. */
    data class Streak(override val page: Int, val days: Int, val more: Boolean = false, val juz: Int? = null) : Closing {
        override val ticks get() = 3
    }

    /**
     * Past the day's portion, another stretch the size of the reader's sittings is read (Ahead):
     * [extra] past the day, in pages or ([quarters]) quarters. Stop, one more, or no more stops.
     * [back] as for a sitting read in quarters.
     */
    data class Extra(
        override val page: Int,
        val extra: Int,
        val quarters: Boolean,
        val back: Pair<Int, Pair<Int, Int>>? = null,
    ) : Closing {
        override val ticks get() = 1
    }

    /** Opened for "one page now", and that page is read. */
    data class OnePage(override val page: Int) : Closing {
        override val ticks get() = 1
    }

}

/**
 * The Mushaf, full screen. Nothing but the page until the middle of it is tapped; then the
 * controls (and the system bars) come back over it, without moving the page.
 */
@Composable
fun ReaderScreen(
    startPage: Int,
    mark: List<AyahSpan>? = null,
    onePage: Boolean = false,
    /** Opened from a reminder: a word of welcome at the first page's foot, for a few seconds. */
    greet: Greeting? = null,
    /** Where the reader stopped, if marked: an ayah's ribbon lies softly under its words. */
    ribbon: Ribbon? = null,
    /** Opened to go on at that ayah: a page that scrolls comes to it, once. */
    toRibbon: Boolean = false,
    /** «توقفتُ هنا» on an ayah, on the page it is held on: sets the ribbon there, or takes it off. */
    onRibbon: (page: Int, surah: Int, ayah: Int) -> Unit = { _, _, _ -> },
    index: QuranIndex,
    mushaf: MushafData,
    settings: Settings,
    khatma: Khatma?,
    day: Long,
    turns: Flow<Int>,
    onPageSettled: (from: Int, to: Int, leaves: Int) -> Unit,
    onCompleteKhatma: (passed: Int) -> Unit,
    onLook: (Look) -> Unit,
    onDim: (Float) -> Unit,
    onIndex: () -> Unit,
    onSearch: () -> Unit = {},
    onBack: () -> Unit,
    ayat: (() -> AyahIndex)? = null,
    /** A size for the words, chosen from the controls (TextSteps). */
    onTextStep: (Int) -> Unit = {},
    /** The printed page or the flowing words, chosen from the controls. */
    onMushafView: (MushafView) -> Unit = {},
) {
    val clock = currentDayClock(settings)
    // Which ayat each page holds, for TalkBack (read off the main thread, once).
    val ayahIndex by produceState<AyahIndex?>(null, ayat) {
        value = ayat?.let { load -> withContext(Dispatchers.Default) { runCatching { load() }.getOrNull() } }
    }
    val phase = clock.times.skyAt(clock.minute)
    val now = clock.times.prayerAt(clock.minute)
    val base = LocalPalette.current
    val p = remember(base, phase) { base.inLight(phase) }
    // An ayah found by search (or where a quarter begins): lit softly behind its words when the
    // page opens, then let go. Reading on after a sitting in quarters lights the next one.
    val lit = remember { Animatable(0f) }
    var marked by remember { mutableStateOf(mark?.let { MarkRequest(it) }) }
    LaunchedEffect(marked) {
        if (marked == null) return@LaunchedEffect
        lit.snapTo(0f)
        if (p.eink) {
            lit.snapTo(1f)
            delay(MarkHoldMillis + 1000L)
            lit.snapTo(0f)
        } else {
            delay(300)
            lit.animateTo(1f, tween(600))
            delay(MarkHoldMillis)
            lit.animateTo(0f, tween(1800))
        }
        // Let go, so the ribbon's light, which gave way to it, comes back.
        marked = null
    }
    // Said once: not again when the screen turns or the reader is rebuilt.
    var greeting by rememberSaveable { mutableStateOf(greet) }
    CompositionLocalProvider(
        LocalPalette provides p,
        LocalMark provides marked?.let { Mark(it.spans) { lit.value } },
        LocalOnePage provides onePage,
        LocalGreeting provides GreetingRequest(greeting) { greeting = null },
        LocalAyahIndex provides ayahIndex,
        LocalRibbon provides RibbonHold(ribbon, onRibbon),
        LocalToRibbon provides rememberSaveable { mutableStateOf(toRibbon) },
    ) {
        Reader(startPage, index, mushaf, settings, khatma, day, now, turns, onPageSettled, onCompleteKhatma, onLook, onDim, onTextStep, onMushafView, onIndex, onSearch, onBack) { spans ->
            marked = spans?.takeIf { it.isNotEmpty() }?.let { MarkRequest(it) }
        }
    }
}

/** One request to light an ayah: a new one lights it again even if it is the same ayah. */
private class MarkRequest(val spans: List<AyahSpan>)

@Composable
private fun Reader(
    startPage: Int,
    index: QuranIndex,
    mushaf: MushafData,
    settings: Settings,
    khatma: Khatma?,
    day: Long,
    now: Prayer,
    turns: Flow<Int>,
    onPageSettled: (from: Int, to: Int, leaves: Int) -> Unit,
    onCompleteKhatma: (passed: Int) -> Unit,
    onLook: (Look) -> Unit,
    onDim: (Float) -> Unit,
    onTextStep: (Int) -> Unit,
    onMushafView: (MushafView) -> Unit,
    onIndex: () -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
    onMark: (List<AyahSpan>?) -> Unit,
) {
    // On its side (a phone turned, a tablet, an open foldable): one large page across the whole
    // width, scrolled down, for larger words (owner: what a reader turning the phone expects;
    // the two-page spread and its setting are gone). The place is kept when the screen turns.
    val configuration = LocalConfiguration.current
    val large = configuration.screenWidthDp > configuration.screenHeightDp
    // The same page, scrolled down, holds words larger than a whole page has room for. The
    // printed page is the print's own: whole on the screen, or across a screen on its side.
    val printed = settings.mushafViewNow == MushafView.Printed
    val scrolling = large || (!printed && settings.textStep > 0)
    val place = rememberSaveable { mutableIntStateOf(startPage) }
    // A choice in the controls' bar that rebuilds the reader (the first step past the whole page, or
    // the printed page and the flowing words) leaves the bar open for the next one (owner, 27 Dec 2026).
    val barStays = remember { booleanArrayOf(false) }
    LaunchedEffect(large, scrolling, printed) { barStays[0] = false }
    val chooseSize: (Int) -> Unit = { step ->
        barStays[0] = !large && (step > 0) != scrolling
        onTextStep(step)
    }
    val chooseView: (MushafView) -> Unit = { view ->
        barStays[0] = view != settings.mushafViewNow
        onMushafView(view)
    }
    key(large, scrolling, printed) {
        ReaderBody(
            startPage, place, barStays[0], 1, large, scrolling, index, mushaf, settings, khatma, day, now, turns,
            onPageSettled, onCompleteKhatma, onLook, onDim, chooseSize, chooseView, onIndex, onSearch, onBack, onMark,
        )
    }
}

/**
 * The reader for one layout: [leaves] pages per pager item (1, or 2 for an open Mushaf);
 * [scrolling]: one large page across the width, scrolled down ([sideways], or the words larger).
 */
@Composable
private fun ReaderBody(
    startPage: Int,
    place: MutableIntState,
    barOpen: Boolean,
    leaves: Int,
    sideways: Boolean,
    scrolling: Boolean,
    index: QuranIndex,
    mushaf: MushafData,
    settings: Settings,
    khatma: Khatma?,
    day: Long,
    now: Prayer,
    turns: Flow<Int>,
    onPageSettled: (from: Int, to: Int, leaves: Int) -> Unit,
    onCompleteKhatma: (passed: Int) -> Unit,
    onLook: (Look) -> Unit,
    onDim: (Float) -> Unit,
    onTextStep: (Int) -> Unit,
    onMushafView: (MushafView) -> Unit,
    onIndex: () -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
    onMark: (List<AyahSpan>?) -> Unit,
) {
    val ayahs = LocalAyahIndex.current
    val p = LocalPalette.current
    val view = LocalView.current
    val context = LocalContext.current
    val count = TOTAL_PAGES / leaves
    // The first (right-hand) page of pager item [i]; an open Mushaf starts on an odd page.
    fun firstOf(i: Int) = i * leaves + 1
    val pager = rememberPagerState(initialPage = (place.intValue - 1) / leaves) { count }
    val scope = rememberCoroutineScope()
    val settled by rememberUpdatedState(onPageSettled)
    val instant by rememberUpdatedState(p.eink)
    var controls by remember { mutableStateOf(barOpen) }
    var closing by remember { mutableStateOf<Closing?>(null) }
    // The last card shown, kept while it slides away after `closing` is cleared.
    var lastClosing by remember { mutableStateOf<Closing?>(null) }

    // The first page of the page (or open spread) the reader turned on from onto the last one:
    // that turn counts however quick it was (audit R206-06: 603 flicked past, no seal).
    var arrivedFrom by remember { mutableStateOf<Int?>(null) }
    // The last page with all the others read: turning past it brings the seal card. Nothing is
    // ever laid over the page's words to ask for it (build 38 had a button over An-Nas).
    val passed = arrivedFrom ?: TOTAL_PAGES
    val sealable = khatma != null && khatma.pagesDone < TOTAL_PAGES && khatma.pagesDone + 1 >= passed
    val sealNow by rememberUpdatedState(sealable)

    // The Khatma's end has its own entrance, not a card (design pass, 11 Dec 2026): turned past
    // the last page, the page stays, its last line holds a soft light for a breath, the words
    // give way to the bare paper, and the letter rises from it (the ceremony's own first move).
    var ending by remember { mutableStateOf(false) }
    // Where the last line of the last page is, in the window, once it is drawn.
    var endLine by remember { mutableStateOf<Rect?>(null) }
    val endLight = remember { Animatable(0f) }
    val endWords = remember { Animatable(1f) }
    val complete by rememberUpdatedState(onCompleteKhatma)
    val sealFrom by rememberUpdatedState(passed)
    fun seal() {
        if (ending) return
        controls = false
        ending = true
    }
    LaunchedEffect(ending) {
        if (!ending) return@LaunchedEffect
        if (instant) {
            // E-Ink: no light that fades, only a still moment on the page before the letter.
            delay(700)
        } else {
            endLight.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
            delay(1_100) // a breath on the last line
            endWords.animateTo(0f, tween(600, easing = FastOutSlowInEasing))
        }
        complete(sealFrom)
    }

    fun go(delta: Int) {
        // A card is up (a sitting done, the day's portion, a juz'...): it stays until one of its
        // buttons is pressed, so a quick tap never reads past it unseen (owner, build 153).
        if (closing != null || ending) return
        if (delta > 0 && pager.currentPage == count - 1 && sealNow) {
            seal()
            return
        }
        val target = (pager.currentPage + delta).coerceIn(0, count - 1)
        scope.launch {
            if (instant) pager.scrollToPage(target) else pager.animateScrollToPage(target, animationSpec = Settle)
        }
    }

    fun toggleControls() {
        if (closing != null || ending) return
        controls = !controls
    }

    // One large page: each pager item scrolls on its own; the volume keys read down the page
    // before they turn it.
    val scrolls = remember { mutableMapOf<Int, ScrollState>() }
    // Pinch to zoom (one page, not scrolled): turning waits while a page is enlarged.
    val zoom = remember { PageZoom() }
    val zoomable = leaves == 1 && !scrolling
    // Read in composition only when it crosses the line, not on every frame of a pinch.
    val anyZoom by remember { derivedStateOf { zoom.zoomed } }

    fun step(delta: Int) {
        if (closing != null) return
        if (anyZoom) zoom.reset()
        val vs = if (scrolling) scrolls[pager.currentPage] else null
        if (vs != null && vs.viewportSize > 0) {
            val by = vs.viewportSize * 0.85f
            if (delta > 0 && vs.value < vs.maxValue) {
                scope.launch { if (instant) vs.scrollBy(by) else vs.animateScrollBy(by) }
                return
            }
            if (delta < 0 && vs.value > 0) {
                scope.launch { if (instant) vs.scrollBy(-by) else vs.animateScrollBy(-by) }
                return
            }
        }
        go(delta)
    }

    // Where reading stopped on a large page: the place is kept when the reader is left, and
    // coming back to that page scrolls there and marks it softly for a moment.
    val session = remember { context.getSharedPreferences("session", android.content.Context.MODE_PRIVATE) }
    // Larger words (model/LargePrint.kt): a page enlarged with two fingers is counted, and a
    // reader who has turned the phone to the large page knows it is there.
    LaunchedEffect(anyZoom) {
        if (anyZoom) session.edit().putInt(ZOOMS, session.getInt(ZOOMS, 0) + 1).apply()
    }
    if (sideways) {
        LaunchedEffect(Unit) { if (!session.getBoolean(SIDEWAYS, false)) session.edit().putBoolean(SIDEWAYS, true).apply() }
    }
    // Opened to go on at the ribbon: this large page comes to its ayah instead (once, then as ever).
    val hold = LocalRibbon.current
    val toRibbon = LocalToRibbon.current
    val seek = remember { hold.ribbon?.takeIf { scrolling && toRibbon.value && it.byHand } }
    val stopped = remember {
        // Stopped at the very top is no place to show again: the page opens there anyway.
        if (!scrolling || seek?.page == startPage) null else session.getInt(STOP_PAGE, 0).takeIf { it == startPage }?.let { it to session.getFloat(STOP_AT, 0f) }?.takeIf { it.second > 0.02f }
    }
    var stopMark by remember { mutableStateOf(false) }
    // The one-time hint about the controls is still to be said (read once, as this reader opened).
    val controlsHintDue = remember { !session.getBoolean(CONTROLS_HINT_SEEN, false) }

    // The ayah meaning (al-Tafsir al-Muyassar): hold on an ayah to read it. Only when this build
    // carries it (Meaning.enabled); off, nothing below is shown or listens.
    val meaningText by produceState<MeaningText?>(null) {
        value = withContext(Dispatchers.IO) { if (Meaning.enabled(context.assets)) Meaning.load(context.assets) else null }
    }
    val meaningOn = meaningText != null && ayahs != null
    // Kept when the phone turns (tester 218 #61: turning it sideways closed the open meaning).
    var meaningAt by rememberSaveable(stateSaver = MeaningAtSaver) { mutableStateOf<MeaningAt?>(null) }
    val outerMark = LocalMark.current
    // The ayah whose meaning is open stays lit for as long as it is open.
    val held = remember { Animatable(0f) }
    LaunchedEffect(meaningAt?.surah, meaningAt?.ayah) {
        if (meaningAt == null) held.snapTo(0f) else if (instant) held.snapTo(1f) else held.animateTo(1f, tween(220))
    }
    // The ribbon lies under its ayah's words in the same light, and steps aside while another ayah is lit.
    val ribbonMark = remember(hold.ribbon, ayahs) {
        hold.ribbon?.takeIf { it.byHand }?.let { ayahs?.of(it.surah, it.ayah) }?.takeIf { it.isNotEmpty() }?.let { Mark(it) { 1f } }
    }
    val heldMark = meaningAt?.let { at -> ayahs?.of(at.surah, at.ayah)?.let { spans -> Mark(spans) { held.value } } }
    val pageHits = remember { PageHits() }
    val itemCoordinates = remember { HashMap<Int, LayoutCoordinates>() }
    // The pager item [i] was held at [at]: the ayah under the finger, if any, opens its meaning.
    fun holdAt(i: Int, at: androidx.compose.ui.geometry.Offset) {
        if (!meaningOn || closing != null || ending) return
        val item = itemCoordinates[i]?.takeIf { it.isAttached } ?: return
        val pages = if (leaves == 2) listOf(firstOf(i), firstOf(i) + 1) else listOf(firstOf(i))
        for (number in pages) {
            val hit = pageHits.pages[number] ?: continue
            if (!hit.coordinates.isAttached) continue
            val local = hit.coordinates.localPositionOf(item, at)
            val size = hit.coordinates.size
            if (local.x < 0f || local.y < 0f || local.x > size.width || local.y > size.height) continue
            val (line, token) = hit.painter.tokenAt(size.width.toFloat(), size.height.toFloat(), local.x, local.y) ?: continue
            val ayah = ayahs?.at(number, line, token) ?: continue
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            controls = false
            // The sheet takes the half of the screen away from the ayah.
            meaningAt = MeaningAt(ayah.first, ayah.second, atTop = at.y > item.size.height / 2f)
            session.edit().putBoolean(MEANING_HINT_SEEN, true).apply()
            return
        }
    }
    BackHandler(enabled = meaningAt != null) { meaningAt = null }
    LaunchedEffect(pager) {
        var previous = pager.settledPage
        snapshotFlow { pager.settledPage }.collect { current ->
            if (current != previous) {
                val from = firstOf(previous)
                val to = firstOf(current)
                // A turn past an open spread reads both its pages (the view model counts them).
                settled(from, to, leaves)
                arrivedFrom = if (current == pager.pageCount - 1 && current == previous + 1) from else null
                previous = current
                place.intValue = to
                zoom.reset()
                // Turning on means reading on: the controls and any closing card step aside.
                controls = false
                val shown = closing
                if (shown == null || shown.page - to !in 0 until leaves) closing = null
            }
        }
    }
    LaunchedEffect(turns) { turns.collect { step(it) } }

    // The paper sound, if chosen: as the turn passes its middle, not after it has settled.
    val sound = remember { PageSound(context) }
    DisposableEffect(sound) { onDispose { sound.release() } }
    val soundOn by rememberUpdatedState(settings.pageSound)
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.drop(1).collect { if (soundOn) sound.play() }
    }

    // The night dimmer: slid along either edge of the page; kept when the slide ends.
    var dim by remember { mutableFloatStateOf(settings.dim) }
    var dimming by remember { mutableStateOf(false) }
    val keepDim by rememberUpdatedState(onDim)
    // Remembered: a new one on every frame of the slide would restart the gesture.
    val dimmer = remember(p.eink) {
        if (p.eink) {
            null
        } else {
            Dimmer(
                start = { dimming = true },
                by = { delta -> dim = (dim + delta).coerceIn(0f, 1f) },
                end = {
                    dimming = false
                    keepDim(dim)
                },
            )
        }
    }
    // The screen stays on while reading goes on: ten minutes with no turn and no tap, and the
    // phone may sleep as it would (the reader fell asleep, or put it down).
    var awake by remember { mutableStateOf(true) }
    LaunchedEffect(pager.settledPage, controls) {
        awake = true
        delay(AWAKE_MILLIS)
        awake = false
    }
    ImmersiveReading(keepScreenOn = awake, barsShown = controls)

    // Today, as the home card sees it: where the next sitting ends, and when one is finished.
    val page = firstOf(pager.settledPage)
    val portion = khatma?.portion(day)
    val sittings = settings.sittingsOf(portion)
    val share = sittings?.nextShare(now, LocalDayClock.current?.dayMinute ?: 0)
    val endPage = when {
        portion == null || portion.done || portion.waiting -> null
        share != null -> share.sitting.lastPage
        else -> portion.lastPage
    }
    // Read in quarters, a share ending partway down its last page ends at the next quarter's
    // sign (۞), or at the surah that opens it, which carries none.
    val endsMid = if (khatma?.inQuarters == true && endPage != null) Quarters.endingMidPage(endPage) else null
    val nextSurah = endsMid?.let { q -> Quarters.firstAyah(q + 1).takeIf { it.second == 1 }?.first }
    val nextSurahName = nextSurah?.let { index.surah(it).let { s -> if (LocalConfiguration.current.locales[0]?.language == "ar") s.ar else s.en } }
    val endLabel = when {
        share != null && nextSurahName != null -> stringResource(R.string.sitting_ends_surah, nextSurahName)
        share != null && endsMid != null -> stringResource(R.string.sitting_ends_quarter)
        share != null -> stringResource(R.string.sitting_ends_here, slotName(share.nameAfter))
        nextSurahName != null -> stringResource(R.string.portion_ends_surah, nextSurahName)
        endsMid != null -> stringResource(R.string.portion_ends_quarter)
        else -> stringResource(R.string.portion_ends_here)
    }
    // Each page read of the share fills its star a little: on every page of it, at the foot, and
    // on its last page beside where it ends (owner, 11 Dec 2026: small signs for each step).
    val stepFrom = when {
        endPage == null -> null
        share != null -> share.sitting.firstPage
        else -> portion?.firstPage
    }
    val stepTarget = when {
        endPage == null -> 0f
        share != null -> share.sitting.read / share.sitting.pages.coerceAtLeast(1).toFloat()
        else -> portion?.let { it.read / it.goal.coerceAtLeast(1).toFloat() } ?: 0f
    }.coerceIn(0f, 1f)
    val stepFill = if (p.eink) stepTarget else animateFloatAsState(stepTarget, tween(600, easing = FastOutSlowInEasing), label = "step").value
    val stepCount = share?.sitting?.count ?: portion?.count
    val stepSaid = stepCount?.let {
        pluralStringResource(if (it.quarters) R.plurals.today_read_quarters else R.plurals.today_read_pages, it.goal, it.read, it.goal)
    }
    // Read in quarters: the margin's stars, filled for the quarters read and outlined ahead.
    val quartersDone = khatma?.takeIf { it.inQuarters }?.let { Quarters.doneBy(it.pagesDone) }

    // Opened from a reminder: a word of welcome at the first page's foot, until the page is
    // turned or a few seconds pass, then the foot as it was. No card, nothing over the words.
    val greetRequest = LocalGreeting.current
    val greetLine = greetRequest.greet?.let { greetingLine(it, settings.readerName, share, portion) }
    var greetSaid by remember { mutableStateOf<List<String>?>(null) }
    val greetAlpha = remember { Animatable(0f) }
    LaunchedEffect(greetRequest.greet) {
        val line = greetLine
        if (greetRequest.greet == null || line.isNullOrEmpty()) {
            if (greetRequest.greet != null) greetRequest.end()
            return@LaunchedEffect
        }
        greetSaid = line
        try {
            if (p.eink) greetAlpha.snapTo(1f) else greetAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
            delay(GREETING_MILLIS)
            if (p.eink) greetAlpha.snapTo(0f) else greetAlpha.animateTo(0f, tween(700))
        } finally {
            greetSaid = null
            greetRequest.end()
        }
    }
    LaunchedEffect(pager.settledPage) {
        if (greetSaid != null && firstOf(pager.settledPage) != startPage) {
            greetSaid = null
            greetRequest.end()
        }
    }

    // Once, ever (polish, 13 Dec 2026: the middle tap had to be found by chance): the first page's
    // foot says, in the welcome's place and way, that a tap in the middle shows the controls. Not
    // when a reminder's welcome is to be said; gone when the page is turned or the controls come.
    var controlsHint by remember { mutableStateOf(false) }
    val controlsHintLines = listOf(stringResource(R.string.reader_controls_hint), stringResource(R.string.reader_controls_hint_short))
    LaunchedEffect(Unit) {
        if (greetRequest.greet != null || !controlsHintDue) return@LaunchedEffect
        session.edit().putBoolean(CONTROLS_HINT_SEEN, true).apply()
        delay(CONTROLS_HINT_DELAY)
        if (controls || closing != null || ending || firstOf(pager.settledPage) != startPage) return@LaunchedEffect
        controlsHint = true
        greetSaid = controlsHintLines
        try {
            if (p.eink) greetAlpha.snapTo(1f) else greetAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
            delay(GREETING_MILLIS)
            if (p.eink) greetAlpha.snapTo(0f) else greetAlpha.animateTo(0f, tween(700))
        } finally {
            if (controlsHint) greetSaid = null
            controlsHint = false
        }
    }
    // Once, the first time the reader opens with the meaning in it: how to reach it, at the first
    // page's foot in the welcome's place and way, like the controls' hint (13 Dec 2026: a pill over
    // the page's foot covered the page number at large text, and a juz' card's button). Never with
    // the controls' hint, which is said first, nor a reminder's welcome, nor over a card or the
    // controls: then it waits for a later opening.
    var meaningHint by remember { mutableStateOf(false) }
    val meaningHintLines = listOf(stringResource(R.string.meaning_hint), stringResource(R.string.meaning_hint_short))
    LaunchedEffect(meaningOn) {
        if (!meaningOn || greetRequest.greet != null || controlsHintDue || session.getBoolean(MEANING_HINT_SEEN, false)) return@LaunchedEffect
        delay(CONTROLS_HINT_DELAY)
        if (controls || closing != null || ending || meaningAt != null || greetSaid != null || firstOf(pager.settledPage) != startPage) return@LaunchedEffect
        session.edit().putBoolean(MEANING_HINT_SEEN, true).apply()
        meaningHint = true
        greetSaid = meaningHintLines
        try {
            if (p.eink) greetAlpha.snapTo(1f) else greetAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
            delay(GREETING_MILLIS)
            if (p.eink) greetAlpha.snapTo(0f) else greetAlpha.animateTo(0f, tween(700))
        } finally {
            if (meaningHint) greetSaid = null
            meaningHint = false
        }
    }
    LaunchedEffect(controls, closing, ending, meaningAt) {
        val away = controls || closing != null || ending || meaningAt != null
        if (away && (controlsHint || meaningHint)) {
            greetSaid = null
            controlsHint = false
            meaningHint = false
        }
    }

    // Where the next quarter begins when the share just finished ended partway down [last].
    fun backTo(last: Int?): Pair<Int, Pair<Int, Int>>? {
        if (last == null || khatma?.inQuarters != true) return null
        val q = Quarters.endingMidPage(last) ?: return null
        return last to Quarters.firstAyah(q + 1)
    }
    val sealLabel = stringResource(R.string.seal_turn)
    val doneSittings = sittings?.count { it.done } ?: 0
    val dayDone = portion?.done == true
    var seenSittings by remember { mutableIntStateOf(doneSittings) }
    var seenDay by remember { mutableStateOf(dayDone) }
    var seenKhatma by remember { mutableStateOf(khatma) }
    // Past the day's portion (owner, 20 Dec 2026): a card at the end of each stretch the size of
    // the reader's sittings, until they choose to read on with no more stops (this visit only).
    val stretch = portion?.let { Ahead.stretch(it, sittings) } ?: 1
    val stretches = khatma?.let { Ahead.extra(it, day) / stretch } ?: 0
    var seenStretches by remember { mutableIntStateOf(stretches) }
    var noStops by rememberSaveable { mutableStateOf(false) }
    // A sitting just done, said in the margin of the page it was done on, until that page is left.
    var marginMoment by remember { mutableStateOf<Closing.Sitting?>(null) }
    LaunchedEffect(pager.settledPage) {
        if (marginMoment != null && firstOf(pager.settledPage) != marginMoment?.page) marginMoment = null
    }
    // "One page now": a quiet word once that one page is read (unless a larger moment came).
    val onePage = LocalOnePage.current
    val openedAt = remember { khatma?.pagesDone }
    var onePageSaid by remember { mutableStateOf(!onePage) }
    LaunchedEffect(doneSittings, dayDone, khatma?.pagesDone, stretches) {
        val milestone = if (khatma != null && seenKhatma != null) Milestones.reached(seenKhatma!!, khatma, day, index.juz) else null
        val firstPage = !onePageSaid && khatma != null && openedAt != null && khatma.pagesDone > openedAt
        val finished = when {
            milestone is Milestone.Streak -> Closing.Streak(page, milestone.days, more = portion?.done == false, juz = milestone.juz)
            milestone is Milestone.JuzDone -> Closing.Juz(page, milestone.juz, index.juz.size, more = portion?.done == false)
            dayDone && !seenDay -> Closing.Day(page, backTo(portion?.lastPage))
            doneSittings > seenSittings && sittings != null ->
                Closing.Sitting(
                    page, doneSittings, sittings.size, share?.nameAfter, share?.sitting?.pages ?: 0, share?.sitting?.quarters ?: 0,
                    backTo(sittings.getOrNull(doneSittings - 1)?.lastPage),
                    pages = sittings.getOrNull(doneSittings - 1)?.pages ?: 0,
                )
            stretches > seenStretches && !noStops && khatma != null ->
                Closing.Extra(
                    page,
                    Ahead.extra(khatma, day),
                    portion?.quarters?.let { it > 0 } == true,
                    backTo(Ahead.stretchEnd(khatma, day, stretches, stretch)),
                )
            firstPage -> Closing.OnePage(page)
            else -> null
        }
        if (firstPage || (finished != null && khatma != null && openedAt != null && khatma.pagesDone > openedAt)) onePageSaid = true
        seenSittings = doneSittings
        seenDay = dayDone
        seenStretches = stretches
        seenKhatma = khatma
        if (finished != null) {
            // Moments have a scale (design pass, 11 Dec 2026): a sitting done is a word in the
            // margin at the page's foot, its star filling, and the page stays; the day, a juz' and
            // a streak keep a card. In quarters, where reading on must go back up the page to the
            // next quarter, the sitting keeps its card for that choice.
            if (finished is Closing.Sitting && finished.back == null) {
                marginMoment = finished
            } else {
                controls = false
                closing = finished
                lastClosing = finished
            }
            // One tick for a sitting or the day, two for a juz', three for a streak.
            repeat(finished.ticks) { i ->
                if (i > 0) delay(140)
                view.performHapticFeedback(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS,
                )
            }
        }
    }

    // Opening: the words from Home's card travel to their line on the page.
    val opening = LocalOpening.current
    val carry = remember { if (p.eink) null else opening.take(startPage) }
    val arrival = remember { Animatable(if (carry == null) 1f else 0f) }
    var target by remember { mutableStateOf<Pair<Rect, Float>?>(null) }
    LaunchedEffect(target) {
        if (target != null && arrival.value < 1f) arrival.animateTo(1f, tween(720, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        // If the page never reports its first line (no verses on it, or it failed to load).
        delay(1_200)
        if (arrival.value == 0f) arrival.snapTo(1f)
    }

    // A swipe on past the last page: whatever the pager could not take, once the finger lifts.
    val pullNeeded = with(LocalDensity.current) { 56.dp.toPx() }
    val pullPastEnd = remember(pager, count) {
        object : NestedScrollConnection {
            var pulled = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && pager.currentPage == count - 1) pulled += abs(available.x)
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled > pullNeeded && sealNow) seal()
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    val grain = if (p.grain) rememberGrain() else null
    // TalkBack cannot aim at the page's edges: it gets the turns, and the controls, as actions.
    val nextLabel = stringResource(R.string.a11y_next_page)
    val previousLabel = stringResource(R.string.a11y_previous_page)
    val controlsLabel = stringResource(R.string.a11y_controls)
    val meaningLabel = stringResource(R.string.a11y_meaning)
    // The page frame is laid out right to left in both languages, as the Mushaf is; the words at
    // its foot still read in the app's own direction (ui/Direction.kt; owner, build 216).
    val words = wordsDirection(LocalLayoutDirection.current)
    // While the controls show, the page draws a little smaller from its top, so its last line and
    // its number stay in sight above the bar (tester 218 #68). Drawn only: nothing is laid out again.
    var barHeight by remember { mutableIntStateOf(0) }
    val lift by animateFloatAsState(if (controls && !scrolling && barHeight > 0) 1f else 0f, tween(if (p.eink) 0 else 240), label = "lift")
    Box(
        Modifier
            .fillMaxSize()
            .background(p.background)
            .paperGrain(grain)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(nextLabel) { step(1); true },
                    CustomAccessibilityAction(previousLabel) { step(-1); true },
                    CustomAccessibilityAction(controlsLabel) { controls = !controls; true },
                ) + if (meaningOn) {
                    listOf(
                        CustomAccessibilityAction(meaningLabel) {
                            val first = ayahs?.range(page)?.first
                            if (first != null) meaningAt = MeaningAt(first.first, first.second, atTop = false)
                            first != null
                        },
                    )
                } else {
                    emptyList()
                }
            }
            .testTag("reader-page-$page"),
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalMark provides (heldMark ?: outerMark ?: ribbonMark),
            LocalPageHits provides if (meaningOn) pageHits else null,
        ) {
            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(pullPastEnd)
                    .graphicsLayer {
                        alpha = ((arrival.value - 0.3f) / 0.7f).coerceIn(0f, 1f) * endWords.value
                        if (lift > 0f && size.height > 0f) {
                            val scale = 1f - lift * barHeight / size.height
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                        }
                    },
                beyondViewportPageCount = 2,
                userScrollEnabled = !anyZoom && closing == null && !ending && meaningAt == null,
                flingBehavior = PagerDefaults.flingBehavior(state = pager, snapAnimationSpec = Settle),
                key = { it },
            ) { i ->
                // Taps and the dimmer belong to the whole item: on an open Mushaf, the outer
                // strips are the outer edges of the two pages together.
                val zoomed = anyZoom
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (zoomable) Modifier.clipToBounds().pinchZoom(zoom) else Modifier)
                        .then(if (p.eink) Modifier else Modifier.turnShadow(pager, i, p))
                        .then(if (meaningOn) Modifier.onGloballyPositioned { itemCoordinates[i] = it } else Modifier)
                        .pointerInput(zoomed, meaningOn) {
                            // Enlarged, a page does not turn: a tap in the middle still brings
                            // the controls, and a double tap gives the whole page back. Held, an
                            // ayah opens its meaning; while that is open, a tap only closes it.
                            detectTapGestures(
                                onDoubleTap = if (zoomed) { _ -> zoom.reset() } else null,
                                onLongPress = if (meaningOn) { at -> holdAt(i, at) } else null,
                            ) {
                                if (meaningAt != null) {
                                    meaningAt = null
                                    return@detectTapGestures
                                }
                                when (TapZone.of(it.x / size.width)) {
                                    TapZone.Next -> if (!zoomed) go(1)
                                    TapZone.Previous -> if (!zoomed) go(-1)
                                    TapZone.Middle -> toggleControls()
                                }
                            }
                        }
                        .then(if (dimmer != null) Modifier.dimGesture(dimmer) else Modifier),
                ) {
                    val leaf: @Composable (Int, Modifier, Float?) -> Unit = { number, modifier, textSize ->
                        PageFrame(
                            textSize = textSize,
                            printed = settings.mushafViewNow == MushafView.Printed,
                            number = number,
                            index = index,
                            mushaf = mushaf,
                            endsHere = when {
                                sealable && number == TOTAL_PAGES -> sealLabel
                                number == endPage -> endLabel
                                else -> null
                            },
                            endsSurah = if (number == endPage) nextSurah?.let(index::surah) else null,
                            modifier = modifier,
                            onFirstLine = if (carry != null && number == startPage) { bounds, size -> target = bounds to size } else null,
                            onLastLine = if (sealable && number == TOTAL_PAGES) { bounds -> endLine = bounds } else null,
                            moment = marginMoment?.takeIf { it.page == number },
                            step = if (stepFrom != null && endPage != null && number in stepFrom..endPage) Step(stepFill, stepSaid) else null,
                            quartersDone = quartersDone,
                            greeting = greetSaid?.takeIf { number == startPage }?.let { FootWord(it, when { controlsHint -> "reader-hint"; meaningHint -> "meaning-hint"; else -> "reader-greeting" }) { greetAlpha.value } },
                            words = words,
                        )
                    }
                    if (scrolling) {
                        // One large page: as wide as the screen, as tall as its lines need.
                        val vs = rememberScrollState()
                        DisposableEffect(i) {
                            scrolls[i] = vs
                            onDispose {
                                // The page on screen goes only when the reader is left: its place is kept.
                                if (i == pager.currentPage && vs.maxValue > 0) {
                                    session.edit().putInt(STOP_PAGE, firstOf(i)).putFloat(STOP_AT, vs.value / vs.maxValue.toFloat()).apply()
                                }
                                if (scrolls[i] === vs) scrolls.remove(i)
                            }
                        }
                        // Going on at the ribbon: the page comes to its ayah, once it is drawn.
                        if (seek != null && seek.page == firstOf(i) && ayahs != null) {
                            LaunchedEffect(Unit) {
                                snapshotFlow { vs.maxValue }.first { it in 1 until Int.MAX_VALUE }
                                val span = ayahs.of(seek.surah, seek.ayah).firstOrNull { it.page == seek.page }
                                // The page registers itself as it is laid out (PageHits): looked for a few times, then let be.
                                var top: Float? = null
                                var tries = 0
                                while (top == null && span != null && tries++ < 60) {
                                    val item = itemCoordinates[i]?.takeIf { it.isAttached }
                                    val hit = pageHits.pages[seek.page]?.takeIf { it.coordinates.isAttached }
                                    if (item != null && hit != null) {
                                        top = topOf(hit, span)?.let { y -> item.localPositionOf(hit.coordinates, Offset(0f, y)).y + vs.value }
                                    }
                                    if (top == null) delay(50)
                                }
                                // Its line a little down the screen, the words before it in sight.
                                top?.let { vs.scrollTo((it - vs.viewportSize * 0.2f).roundToInt().coerceIn(0, vs.maxValue)) }
                                toRibbon.value = false
                            }
                        } else if (stopped != null && firstOf(i) == stopped.first) {
                            LaunchedEffect(Unit) {
                                snapshotFlow { vs.maxValue }.first { it > 0 }
                                vs.scrollTo((stopped.second * vs.maxValue).toInt())
                                stopMark = true
                                delay(1_600)
                                stopMark = false
                            }
                        }
                        // A page turned away from opens again at its top.
                        LaunchedEffect(pager.settledPage) { if (i != pager.settledPage) vs.scrollTo(0) }
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val words = with(LocalDensity.current) {
                                val width = (maxWidth - THIN_MARGIN * 2).toPx()
                                // What the page's furniture leaves of the height, where a whole page is the measure.
                                val height = (maxHeight - 10.dp - 12.dp - PAGE_MARGIN_Y * 2).toPx() - 52.sp.toPx()
                                TextSteps.size(if (sideways) PageFlow.widestSize(width) else PageFlow.usualSize(width, height), settings.textStep, width, PAGE_MARGIN.toPx())
                            }
                            // Another size: the page keeps its place, the same words at the top.
                            var laidAt by remember { mutableStateOf<Pair<Float, Int>?>(null) }
                            LaunchedEffect(words) {
                                val before = laidAt
                                val tall = snapshotFlow { vs.maxValue + vs.viewportSize }.first { it > 0 && it != before?.second && vs.maxValue < Int.MAX_VALUE }
                                if (before != null && before.first != words) vs.scrollTo((vs.value.toFloat() * tall / before.second).roundToInt())
                                laidAt = words to tall
                            }
                            Box(Modifier.fillMaxSize().verticalScroll(vs).testTag("large-page-${firstOf(i)}")) {
                                leaf(firstOf(i), Modifier.fillMaxWidth(), words)
                            }
                            // Where reading stopped: a soft wash across the top of the view.
                            if (stopMark && firstOf(i) == stopped?.first) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(with(LocalDensity.current) { (words * PageFlow.READING_PITCH).toDp() })
                                        .background((if (p.eink) p.ink else p.accent).copy(alpha = if (p.eink) 0.10f else 0.14f))
                                        .testTag("stopped-here"),
                                )
                            }
                        }
                    } else if (leaves == 1) {
                        leaf(
                            firstOf(i),
                            Modifier.fillMaxSize().then(
                                if (zoomable && i == pager.currentPage) {
                                    Modifier.graphicsLayer {
                                        scaleX = zoom.scale
                                        scaleY = zoom.scale
                                        translationX = zoom.offset.x
                                        translationY = zoom.offset.y
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                            null,
                        )
                    } else {
                        // As printed: the odd page on the right, the even one on the left.
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(Modifier.fillMaxSize().then(if (p.eink) Modifier else Modifier.spine(p))) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    leaf(firstOf(i) + 1, Modifier.weight(1f).fillMaxHeight(), null)
                                    leaf(firstOf(i), Modifier.weight(1f).fillMaxHeight(), null)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!p.eink && dim > 0f) {
            // Never quite black: at most three quarters of the light is taken away.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = dim * 0.75f }
                    .background(Color.Black),
            )
        }
        if (dimming) DimLevel(dim, Modifier.align(Alignment.CenterEnd))

        if (carry != null && arrival.value < 1f) {
            Carrying(carry, target, arrival.value, mushaf, startPage, p)
        }

        // The Khatma's end: a soft light on the last line of the last page, for a breath, fading
        // with the words as the letter comes (the reader turned past it: asked for).
        if (ending && !p.eink) {
            var origin by remember { mutableStateOf(Offset.Zero) }
            val light = p.hero.gold
            Canvas(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }.testTag("khatma-end")) {
                val line = endLine?.translate(-origin.x, -origin.y) ?: return@Canvas
                val strength = endLight.value * endWords.value * (if (p.dark) 0.3f else 0.42f)
                if (strength <= 0f) return@Canvas
                val padX = line.width * 0.06f
                val padY = line.height * 0.18f
                val box = Rect(line.left - padX, line.top - padY, line.right + padX, line.bottom + padY)
                drawRoundRect(
                    Brush.horizontalGradient(
                        0f to light.copy(alpha = 0f),
                        0.25f to light.copy(alpha = strength),
                        0.75f to light.copy(alpha = strength),
                        1f to light.copy(alpha = 0f),
                        startX = box.left,
                        endX = box.right,
                    ),
                    topLeft = box.topLeft,
                    size = box.size,
                    cornerRadius = CornerRadius(box.height / 2f),
                )
            }
        }

        // Nothing lies over the page's words unasked: while a card is up, the page steps back
        // behind a veil of its own paper (E-Ink: hidden, never grey). It takes no touches, so
        // turning on still reads on.
        AnimatedVisibility(
            visible = closing != null,
            enter = if (p.eink) EnterTransition.None else fadeIn(tween(420)),
            exit = if (p.eink) ExitTransition.None else fadeOut(tween(260)),
        ) {
            // Light enough that the page behind stays readable (design pass, 11 Dec 2026: at 0.9
            // the page was gone and every moment felt like an interruption).
            Box(Modifier.fillMaxSize().background(p.background.copy(alpha = if (p.eink) 1f else 0.6f)).testTag("closing-veil"))
        }

        AnimatedVisibility(
            visible = closing != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (p.eink) EnterTransition.None else slideInVertically(tween(520, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(420)),
            exit = if (p.eink) ExitTransition.None else slideOutVertically(tween(320)) { it / 3 } + fadeOut(tween(260)),
        ) {
            lastClosing?.let { shown ->
                ClosingCard(
                    shown,
                    mushaf,
                    onContinue = {
                        closing = null
                        // Read in quarters: back to where the next quarter begins, its ayah lit.
                        val back = (shown as? Closing.Sitting)?.back ?: (shown as? Closing.Day)?.back ?: (shown as? Closing.Extra)?.back
                        if (back != null) {
                            scope.launch { pager.animateScrollToPage(((back.first - 1) / leaves).coerceIn(0, count - 1), animationSpec = Settle) }
                            onMark(ayahs?.of(back.second.first, back.second.second))
                        }
                    },
                    onHome = onBack,
                    onNoStops = { noStops = true },
                )
            }
        }

        val meaningShown = meaningAt
        val meaningLoaded = meaningText
        if (meaningShown != null && meaningLoaded != null) {
            MeaningSheet(
                at = meaningShown,
                text = meaningLoaded,
                index = index,
                onMove = { meaningAt = it },
                onClose = { meaningAt = null },
                ribbonOn = hold.ribbon?.on(meaningShown.surah, meaningShown.ayah) == true,
                onRibbon = {
                    val spans = ayahs?.of(meaningShown.surah, meaningShown.ayah).orEmpty()
                    // An ayah over two pages is marked on the one it is held on.
                    val on = (spans.firstOrNull { it.page == page } ?: spans.firstOrNull())?.page
                    if (on != null) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        val setting = hold.ribbon?.on(meaningShown.surah, meaningShown.ayah) != true
                        hold.toggle(on, meaningShown.surah, meaningShown.ayah)
                        // Set, the sheet goes and the ayah stays lit; taken off, the button says so.
                        if (setting) meaningAt = null
                    }
                },
            )
        }
        AnimatedVisibility(
            visible = controls,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (p.eink) EnterTransition.None else slideInVertically(tween(260)) { it } + fadeIn(tween(200)),
            exit = if (p.eink) ExitTransition.None else slideOutVertically(tween(220)) { it } + fadeOut(tween(180)),
        ) {
            Box(Modifier.onSizeChanged { if (it.height > 0) barHeight = it.height }) {
                ReaderBar(khatma = khatma, day = day, look = settings.look, now = now, textStep = settings.textStep, onTextStep = onTextStep, view = settings.mushafViewNow, onView = onMushafView, onLook = onLook, onSearch = onSearch, onIndex = onIndex, onHome = onBack)
            }
        }
    }
}

/** What a slide along the page's edge does to its light. */
private class Dimmer(val start: () -> Unit, val by: (Float) -> Unit, val end: () -> Unit)

/**
 * A slide up or down that starts in either outer strip dims or brightens the page: down is
 * darker. Slides from the middle, and every sideways movement, are left to the pager.
 */
private fun Modifier.dimGesture(dimmer: Dimmer): Modifier = pointerInput(dimmer) {
    var active = false
    detectVerticalDragGestures(
        onDragStart = { at ->
            active = TapZone.of(at.x / size.width) != TapZone.Middle
            if (active) dimmer.start()
        },
        onDragEnd = { if (active) dimmer.end() },
        onDragCancel = { if (active) dimmer.end() },
        onVerticalDrag = { change, dy ->
            if (active) {
                change.consume()
                dimmer.by(dy / size.height * 1.4f)
            }
        },
    )
}

/** While dimming: a slim gauge of the light left, beside the thumb. */
@Composable
private fun DimLevel(dim: Float, modifier: Modifier) {
    val p = LocalPalette.current
    Box(
        modifier
            .padding(end = 14.dp)
            .size(width = 6.dp, height = 160.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(p.ink.copy(alpha = 0.18f)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(1f - dim)
                .background(p.accent),
        )
    }
}

/**
 * The seam between two pages while one turns: each page darkens softly towards its edges,
 * most at the middle of the turn, like the curve of paper near the spine. Drawn, not
 * recomposed: the pager's offset is read in the draw phase only.
 */
private fun Modifier.turnShadow(pager: PagerState, index: Int, p: Palette): Modifier = drawWithContent {
    drawContent()
    val offset = abs((pager.currentPage - index) + pager.currentPageOffsetFraction).coerceAtMost(1f)
    if (offset < 0.002f) return@drawWithContent
    val strength = (if (p.dark) 0.45f else 0.16f) * sin(PI * offset).toFloat()
    val shade = Color.Black.copy(alpha = strength)
    val width = 30.dp.toPx()
    drawRect(
        Brush.horizontalGradient(listOf(shade, Color.Transparent), startX = 0f, endX = width),
        size = Size(width, size.height),
    )
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, shade), startX = size.width - width, endX = size.width),
        topLeft = Offset(size.width - width, 0f),
        size = Size(width, size.height),
    )
}

/** The fold of an open Mushaf: the two pages darken softly towards the spine. */
private fun Modifier.spine(p: Palette): Modifier = drawWithContent {
    drawContent()
    val half = 28.dp.toPx()
    val shade = Color.Black.copy(alpha = if (p.dark) 0.35f else 0.10f)
    val mid = size.width / 2f
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, shade, Color.Transparent), startX = mid - half, endX = mid + half),
        topLeft = Offset(mid - half, 0f),
        size = Size(2 * half, size.height),
    )
}

/** One page with its printed furniture: surah and juz' above, page number below. */
@Composable
private fun PageFrame(
    /** The words' size on a page that scrolls, in pixels; null: the whole page within the screen. */
    textSize: Float? = null,
    /** As the Complex's print sets it, in its page fonts; else the words in lines of the screen's width. */
    printed: Boolean = false,
    number: Int,
    index: QuranIndex,
    mushaf: MushafData,
    endsHere: String?,
    /** The surah [endsHere] names, if it names one. */
    endsSurah: Surah? = null,
    modifier: Modifier,
    onFirstLine: ((Rect, Float) -> Unit)?,
    onLastLine: ((Rect) -> Unit)? = null,
    moment: Closing.Sitting? = null,
    /** On a page of the share being read: its star, filled as far as the share is read. */
    step: Step? = null,
    quartersDone: Int? = null,
    /** The word of welcome (or the one-time hint) and how far it has come in, in place of the foot for a while. */
    greeting: FootWord? = null,
    /** The direction the words at the foot are read in: the app's, though the frame is right to left. */
    words: TextDirection = TextDirection.Rtl,
) {
    val p = LocalPalette.current
    val mark = LocalMark.current?.takeIf { m -> m.spans.any { it.page == number } }
    val loaded by produceState<Result<LoadedPage>?>(null, number, printed) {
        value = try {
            Result.success(mushaf.load(number, printed))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // How tall the page is at a width, once it is loaded: worked out once for each.
    val heights = remember(loaded, textSize) { HashMap<Int, Int>() }
    // Thin sides: the words a little larger, or more of them on a line. A printed page scrolled
    // sideways keeps the wider ones.
    val side = if (printed && textSize != null) PAGE_MARGIN else THIN_MARGIN
    Column(
        modifier
            // Only the camera cut-out: the system bars come and go over the page, and the page
            // must not move when they do.
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            // A printed page has margins: keep the justified lines clear of the screen edge.
            .padding(start = PAGE_MARGIN, end = PAGE_MARGIN, top = 10.dp, bottom = 12.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            index.surahOfPage(number).let { SurahText(MushafText.surahTitle(it.ar), it, style = Furniture, color = p.muted) }
            Text(MushafText.juzTitle(index.juzOfPage(number)), style = Furniture, color = p.muted)
        }
        Box(
            Modifier
                // One large page: as tall as its lines need at the full width, not the screen's height.
                .then(
                    if (textSize != null) {
                        Modifier.layout { measurable, constraints ->
                            val h = heights.getOrPut(constraints.maxWidth) {
                                loaded?.getOrNull()?.let { mushafPageHeight(it, (constraints.maxWidth + 2 * PAGE_MARGIN.roundToPx()).toFloat(), side.toPx(), textSize).roundToInt() } ?: 0
                            } + (PAGE_MARGIN_Y * 2).roundToPx()
                            val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                            layout(placeable.width, h) { placeable.place(0, 0) }
                        }
                    } else {
                        Modifier.weight(1f)
                    },
                )
                .fillMaxWidth()
                .padding(vertical = PAGE_MARGIN_Y),
            contentAlignment = Alignment.Center,
        ) {
            val result = loaded
            val page = result?.getOrNull()
            val surah = index.surahOfPage(number)
            val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
            // The page, its surah, and the ayat on it: never the ayat themselves, which a voice
            // made for prose would mispronounce.
            val range = LocalAyahIndex.current?.range(number)
            val name: (Int) -> String = { n -> index.surah(n).let { if (arabic) it.ar else it.en } }
            val spoken = stringResource(R.string.a11y_page, number, if (arabic) surah.ar else surah.en) + when {
                range == null -> ""
                // One ayah alone on its page (2:282): "ayah 282", not "ayat 282 to 282" (tester, build 218).
                range.first == range.second ->
                    stringResource(R.string.list_separator) + stringResource(R.string.a11y_ayah, range.first.second)
                range.first.first == range.second.first ->
                    stringResource(R.string.list_separator) + stringResource(R.string.a11y_ayat, range.first.second, range.second.second)
                else -> stringResource(R.string.list_separator) +
                    stringResource(R.string.a11y_ayat_across, name(range.first.first), range.first.second, name(range.second.first), range.second.second)
            } + (
                // The ribbon on this page is heard as well as seen.
                LocalRibbon.current.ribbon?.takeIf { it.byHand && LocalAyahIndex.current?.of(it.surah, it.ayah)?.any { s -> s.page == number } == true }
                    ?.let { stringResource(R.string.list_separator) + stringResource(R.string.a11y_ribbon, stringResource(R.string.meaning_where, name(it.surah), it.ayah)) }
                    ?: ""
                )
            when {
                page != null -> MushafCanvas(
                    loaded = page,
                    palette = p,
                    mark = mark,
                    // The canvas reaches over the page's margins and keeps them inside itself.
                    margin = side,
                    marginY = PAGE_MARGIN_Y,
                    modifier = Modifier
                        .fillMaxSize()
                        .overMargins(PAGE_MARGIN, PAGE_MARGIN_Y)
                        .testTag("mushaf-page-$number")
                        .semantics { contentDescription = spoken },
                    onFirstLine = onFirstLine,
                    onLastLine = onLastLine,
                    quartersDone = quartersDone,
                    textSize = textSize,
                )
                result != null -> Text(stringResource(R.string.reader_page_error), color = p.muted)
            }
        }
        // The page number in the middle; the share's note fills the side to its left, where the
        // page's last line ends (End in this RTL frame), at 14 sp (owner, 8 Dec 2026: 12 sp on two
        // short lines was hard to read). Equal sides keep the number centred.
        // A welcome from a reminder takes the whole foot for a few seconds, over the number and
        // the note, which fade while it shows; it takes no room of its own, so nothing moves.
        val greetingIn = greeting?.alpha
        Box(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    // While the welcome shows, the number and note are faded under it and say
                    // nothing to TalkBack: the welcome is what is heard.
                    .then(if (greetingIn != null) Modifier.graphicsLayer { alpha = 1f - greetingIn() }.clearAndSetSemantics {} else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                Text(MushafText.digits(number), style = Furniture, color = p.muted, modifier = Modifier.padding(horizontal = 8.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (moment != null) {
                        MarginMoment(moment, words)
                    } else if (endsHere == null && step != null) {
                        StepStar(step)
                    } else if (endsHere != null) {
                        Row(
                            Modifier.testTag("ends-here"),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // One line beside the number at the usual text sizes (tester 218 #57,
                            // #58: two or three lines, in English throughout); at a large text
                            // size it may still take two rather than shrink past reading.
                            FitText(
                                endsHere,
                                style = MaterialTheme.typography.bodySmall.copy(textDirection = words),
                                color = p.accent,
                                textAlign = TextAlign.End,
                                min = 9.sp,
                                wrap = LocalDensity.current.fontScale > 1.15f,
                                surah = endsSurah,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(6.dp))
                            if (step != null) StepStar(step, said = false) else HizbStar(color = p.accent, hole = p.background, size = 15.dp)
                        }
                    }
                }
            }
            if (greeting != null) {
                GreetingText(
                    greeting.lines,
                    words,
                    modifier = Modifier
                        .matchParentSize()
                        .wrapContentHeight()
                        .padding(horizontal = 8.dp)
                        .testTag(greeting.tag)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .graphicsLayer { alpha = greeting.alpha() },
                )
            }
        }
    }
}

/** Words said for a while at the page's foot, over its number: [lines] best first, its [tag], how far faded in. */
private class FootWord(val lines: List<String>, val tag: String, val alpha: () -> Float)

/** How far the share being read has come (0 to 1), and the same said for TalkBack. */
private class Step(val fill: Float, val said: String?)

/**
 * The share's star at the page's foot: a faint star, and the gold one inside it growing from its
 * heart as pages are read, until the sitting is done and [MarginMoment] fills it.
 */
@Composable
private fun StepStar(step: Step, said: Boolean = true) {
    val p = LocalPalette.current
    Canvas(
        Modifier
            .size(15.dp)
            .testTag("step-star")
            .then(if (said && step.said != null) Modifier.semantics { contentDescription = step.said } else Modifier),
    ) {
        val r = size.minDimension / 2f
        drawStepStar(center, r, step.fill, p)
    }
}

/** A star's outline in the track's tone, and the accent's star inside it as large as [fill] says. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStepStar(at: Offset, r: Float, fill: Float, p: Palette) {
    drawHizbStar(at, r, if (p.eink) p.muted else p.track, p.background)
    if (fill > 0f) drawHizbStar(at, r * (0.35f + 0.65f * fill.coerceIn(0f, 1f)), lerp(p.track, p.accent, (0.5f + fill).coerceAtMost(1f)), p.background)
}

/** The word of welcome when a reminder opens the reader (null when there is nothing to say). */
@Composable
private fun greetingLine(greet: Greeting, name: String, share: NextShare?, portion: DayPortion?): List<String>? {
    // Best first: with the name, then without it, then (for a sitting) the share alone. The foot
    // shows the first that fits on one line at a size that can be read.
    val who = name.trim().takeIf { it.isNotEmpty() }
    if (greet == Greeting.Away) {
        return listOfNotNull(who?.let { stringResource(R.string.greet_away_name, it.isolated()) }, stringResource(R.string.greet_away))
    }
    if (greet == Greeting.Stopped) return listOf(stringResource(R.string.ribbon_page), stringResource(R.string.ribbon_page_short))
    if (portion == null || portion.done || portion.waiting) return null
    val count = share?.sitting?.count ?: portion.count
    val left = count.goal - count.read
    if (left <= 0) return null
    val amount = pluralStringResource(if (count.quarters) R.plurals.quarters_count else R.plurals.pages_in_portion, left, left)
    val what = when {
        share != null && count.read == 0 -> stringResource(R.string.greet_sitting, slotName(share.nameAfter), amount)
        share != null -> stringResource(R.string.greet_sitting_left, slotName(share.nameAfter), amount)
        count.read == 0 -> stringResource(R.string.greet_portion, amount)
        else -> stringResource(R.string.greet_portion_left, amount)
    }
    return listOfNotNull(who?.let { stringResource(R.string.greet_name, it.isolated(), what) }, stringResource(R.string.greet_plain, what), what)
}

/**
 * The welcome at the page's foot: one line, never wrapped (the foot keeps its height), and never
 * smaller than 14 sp looks at the usual text size. The first of [lines] that fits is drawn; the
 * last, the shortest, may step down a little further rather than be cut. Laid out at the foot's
 * whole width, so a line that fits is never broken by its own measuring.
 */
@Composable
private fun GreetingText(lines: List<String>, words: TextDirection, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val measurer = rememberTextMeasurer()
    // The app's direction (the page frame is right to left): an English line keeps its full stop at
    // the end. Not Content, which would follow a name written in the other language.
    val style = MaterialTheme.typography.bodySmall.copy(color = p.accent, textAlign = TextAlign.Center, textDirection = words)
    val drawn = remember { GreetingDrawn() }
    val policy = remember(lines, style) {
        MeasurePolicy { _, constraints ->
            fun at(text: String, size: Float, width: Int) = measurer.measure(
                text,
                style.copy(fontSize = size.sp),
                maxLines = 1,
                constraints = Constraints(minWidth = width, maxWidth = width),
            )
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
            val top = style.fontSize.value
            // 14 sp as it looks at the usual text size, wherever the phone's text size is set
            // (measured as drawn: Android scales large text less than small).
            val floor = 14.dp.toPx()
            var chosen: Pair<String, TextLayoutResult>? = null // the line and how it was laid out
            if (width > 0) {
                for ((i, text) in lines.withIndex()) {
                    val last = i == lines.lastIndex
                    val least = if (last) floor * 0.85f else floor
                    var size = top
                    var result = at(text, size, width)
                    while (result.multiParagraph.didExceedMaxLines && (size - 0.5f).sp.toPx() >= least) {
                        size -= 0.5f
                        result = at(text, size, width)
                    }
                    if (!result.multiParagraph.didExceedMaxLines || last) {
                        chosen = text to result
                        break
                    }
                }
            }
            drawn.result = chosen?.second
            val h = (chosen?.second?.size?.height ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(width, h) {}
        }
    }
    Layout(
        content = {},
        modifier = modifier
            .semantics {
                // TalkBack hears the fullest line, the name with it.
                lines.firstOrNull()?.let { this.text = AnnotatedString(it) }
                getTextLayoutResult { out -> drawn.result?.let { out.add(it); true } ?: false }
            }
            .drawBehind { drawn.result?.let { drawText(it) } },
        measurePolicy = policy,
    )
}

private class GreetingDrawn {
    var result: TextLayoutResult? = null
}

/**
 * A sitting done, in the page's margin: its star fills where the share's note would stand, with
 * one line under the page's words, and nothing over them. Read aloud once by TalkBack.
 */
@Composable
private fun MarginMoment(moment: Closing.Sitting, words: TextDirection) {
    val p = LocalPalette.current
    // From where the share's star stood on this page (all but its last page read) to full.
    val from = if (moment.pages > 0) (moment.pages - 1f) / moment.pages else 0f
    val fill = remember { Animatable(if (p.eink) 1f else from) }
    LaunchedEffect(Unit) { if (!p.eink) fill.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
    val said = stringResource(R.string.margin_sitting_done, moment.done, moment.of)
    Row(
        Modifier
            .testTag("margin-moment")
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // One line, stepping its size down rather than wrapping: the foot keeps its height, so the
        // page above never moves when the word comes.
        FitText(
            said,
            style = MaterialTheme.typography.bodySmall.copy(textDirection = words),
            color = p.accent,
            textAlign = TextAlign.End,
            min = 10.sp,
            wrap = false,
            modifier = Modifier.weight(1f, fill = false).graphicsLayer { alpha = fill.value },
        )
        Spacer(Modifier.width(6.dp))
        Canvas(Modifier.size(15.dp)) {
            val r = size.minDimension / 2f
            // The share's star, filling from its heart outwards to the full star.
            drawStepStar(center, r, fill.value, p)
        }
    }
}

/**
 * The opening: Home's card dissolves while its words rise to their line on the page; the page
 * fades in underneath and takes over.
 */
@Composable
private fun Carrying(carry: Opening.Carry, target: Pair<Rect, Float>?, t: Float, mushaf: MushafData, page: Int, p: Palette) {
    val prepared by produceState<Pair<GlyphRun, List<String>>?>(null, page) {
        value = try {
            GlyphRun(mushaf.typeface(), carry.ink.toArgb()) to mushaf.firstLine(page)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Canvas(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        carry.card?.let { card ->
            val fade = (1f - t * 2.2f).coerceIn(0f, 1f)
            if (fade > 0f) {
                drawRoundRect(
                    carry.cardColor.copy(alpha = fade),
                    topLeft = card.topLeft - origin,
                    size = card.size,
                    cornerRadius = CornerRadius(24.dp.toPx()),
                )
            }
        }
        val (glyphs, words) = prepared ?: return@Canvas
        val to = target?.first ?: carry.words
        val box = Rect(
            lerp(carry.words.left, to.left, t),
            lerp(carry.words.top, to.top, t),
            lerp(carry.words.right, to.right, t),
            lerp(carry.words.bottom, to.bottom, t),
        ).translate(-origin)
        val size = lerp(carry.textSize, target?.second ?: carry.textSize, t)
        // Fades out at the very end, as the page's own line comes in beneath it.
        val alpha = ((1f - t) / 0.2f).coerceIn(0f, 1f)
        glyphs.tint(lerp(carry.ink, p.ink, (t * 1.6f).coerceAtMost(1f)).copy(alpha = alpha).toArgb())
        drawIntoCanvas {
            it.nativeCanvas.save()
            it.nativeCanvas.translate(box.left, box.top)
            glyphs.draw(it.nativeCanvas, words, box.width, box.height, size, GlyphFit.Truncate, alignStart = false, rtlLayout = true)
            it.nativeCanvas.restore()
        }
    }
}

/** How many readers are on screen: two for a moment when one opens over another. */
private object ReaderWindows {
    var open = 0
}

/** A sitting (or the whole day) just finished: a quiet card over the page, gone on the next turn. */
@Composable
private fun ClosingCard(closing: Closing, mushaf: MushafData, onContinue: () -> Unit, onHome: () -> Unit, onNoStops: () -> Unit = {}) {
    val p = LocalPalette.current
    val h = p.hero
    // TalkBack hears the card come, by its title, as it does a dialog (accessibility review,
    // 11 Dec 2026: the card rose over the page in silence).
    val title = when (closing) {
        is Closing.Day -> stringResource(R.string.today_done)
        is Closing.Juz -> juzDoneTitle(closing.juz)
        is Closing.Streak -> pluralStringResource(R.plurals.moment_streak, closing.days, closing.days)
        is Closing.OnePage -> stringResource(R.string.one_page_title)
        is Closing.Sitting -> stringResource(R.string.moment_sitting_done, closing.done, closing.of)
        is Closing.Extra -> stringResource(R.string.ahead_card_title)
    }
    Column(
        Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 18.dp, vertical = 18.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (p.eink) 4.dp else 24.dp))
            .background(h.card)
            .then(if (p.eink) Modifier.border(1.dp, p.ink, RoundedCornerShape(4.dp)) else Modifier)
            .padding(horizontal = 22.dp, vertical = 18.dp)
            .semantics { paneTitle = title }
            .testTag("closing-card"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HizbStar(color = h.gold, hole = h.card, size = 34.dp)
        Spacer(Modifier.height(10.dp))
        when (closing) {
            is Closing.Day -> {
                Text(stringResource(R.string.today_done), style = MaterialTheme.typography.titleLarge, color = h.ink)
                QuranLineView(mushaf, QuranLines.seal, h.gold, Modifier.fillMaxWidth().height(48.dp), textSize = 26.dp)
            }
            is Closing.Juz -> {
                Text(
                    juzDoneTitle(closing.juz),
                    style = MaterialTheme.typography.titleLarge,
                    color = h.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                JuzClosing(closing.juz, closing.of)
                Spacer(Modifier.height(10.dp))
                val left = closing.of - closing.juz
                Text(
                    pluralStringResource(R.plurals.moment_juz_left, left, left),
                    style = MaterialTheme.typography.bodyMedium,
                    color = h.muted,
                )
                // The day's portion ended with the juz': said here too, as the day's own card
                // does not come (tester, build 218).
                if (!closing.more) {
                    Text(
                        stringResource(R.string.moment_day_done_too),
                        style = MaterialTheme.typography.bodyMedium,
                        color = h.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("juz-day-done"),
                    )
                }
                QuranLineView(mushaf, QuranLines.easy, h.gold, Modifier.fillMaxWidth().height(48.dp), textSize = 24.dp)
            }
            is Closing.Streak -> {
                Text(
                    pluralStringResource(R.plurals.moment_streak, closing.days, closing.days),
                    style = MaterialTheme.typography.titleLarge,
                    color = h.ink,
                    textAlign = TextAlign.Center,
                )
                closing.juz?.let { juz ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        juzDoneTitle(juz),
                        style = MaterialTheme.typography.bodyMedium,
                        color = h.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("streak-juz"),
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (dev.rattil.model.Milestones.streakHadith(closing.days)) {
                    HadithView(Hadith.Consistency, h.ink, h.muted)
                } else {
                    QuranLineView(mushaf, QuranLines.seal, h.gold, Modifier.fillMaxWidth().height(48.dp), textSize = 26.dp)
                }
            }
            is Closing.OnePage -> {
                Text(stringResource(R.string.one_page_title), style = MaterialTheme.typography.titleLarge, color = h.ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                // Whoever means a good deed has it written, and ten if they do it (al-Bukhari
                // 6491): before the question of going on.
                HadithView(Hadith.Intended, h.ink, h.muted, Modifier.testTag("one-page-hadith"))
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.one_page_body), style = MaterialTheme.typography.bodyMedium, color = h.muted, textAlign = TextAlign.Center)
            }
            is Closing.Extra -> {
                Text(stringResource(R.string.ahead_card_title), style = MaterialTheme.typography.titleLarge, color = h.ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    pluralStringResource(if (closing.quarters) R.plurals.ahead_card_quarters else R.plurals.ahead_card_pages, closing.extra, closing.extra),
                    style = MaterialTheme.typography.bodyMedium,
                    color = h.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("ahead-card-extra"),
                )
            }
            is Closing.Sitting -> {
                Text(
                    stringResource(R.string.moment_sitting_done, closing.done, closing.of),
                    style = MaterialTheme.typography.titleLarge,
                    color = h.ink,
                )
                if (closing.next != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(
                            R.string.moment_next,
                            slotName(closing.next),
                            shareSize(closing.nextPages, closing.nextQuarters),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = h.muted,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        // The buttons keep their places in both languages; their words read in the app's direction.
        val words = wordsDirection(LocalLayoutDirection.current)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            // The main choice is always the filled button on the physical right, within the thumb's
            // reach, and the other a quiet one on the left: mid-portion (a juz' or a streak reached
            // with pages still to read) reading on, otherwise Home (design pass, 11 Dec 2026: the
            // filled button used to change sides between cards).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Past the day (Ahead): one more sitting is the main choice, stopping the quiet one.
                val extra = closing is Closing.Extra
                val readOn = extra || (closing as? Closing.Juz)?.more == true || (closing as? Closing.Streak)?.more == true
                val shape = RoundedCornerShape(if (p.eink) 4.dp else 14.dp)
                val filled = ButtonDefaults.buttonColors(containerColor = h.gold, contentColor = h.card)
                val quiet = when {
                    extra -> R.string.ahead_stop
                    readOn -> R.string.home
                    else -> R.string.moment_continue
                }
                val main = when {
                    extra -> R.string.ahead_more
                    readOn -> R.string.moment_continue
                    else -> R.string.home
                }
                TextButton(onClick = if (readOn) onHome else onContinue, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("closing-quiet")) {
                    Text(stringResource(quiet), color = h.muted, style = MaterialTheme.typography.titleSmall.copy(textDirection = words), textAlign = TextAlign.Center)
                }
                Button(onClick = if (readOn) onContinue else onHome, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("closing-main"), shape = shape, colors = filled) {
                    Text(stringResource(main), style = MaterialTheme.typography.titleSmall.copy(textDirection = words), textAlign = TextAlign.Center)
                }
            }
        }
        if (closing is Closing.Extra) {
            // Read on with no more cards until the reader leaves it (this visit).
            TextButton(
                onClick = {
                    onNoStops()
                    onContinue()
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("ahead-no-stops"),
            ) {
                Text(stringResource(R.string.ahead_no_stops), color = h.muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * In the juz' card: the Khatma's ribbon, its thirty parts, the one just read closing as the card
 * comes (still on E-Ink). Runs right to left in Arabic.
 */
@Composable
private fun JuzClosing(juz: Int, of: Int) {
    val p = LocalPalette.current
    val h = p.hero
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val close = remember { Animatable(if (p.eink) 1f else 0f) }
    LaunchedEffect(Unit) { if (!p.eink) close.animateTo(1f, tween(600, delayMillis = 300, easing = FastOutSlowInEasing)) }
    Canvas(Modifier.fillMaxWidth(0.8f).height(10.dp).testTag("juz-closing")) {
        val n = of.coerceAtLeast(1)
        val band = 4.dp.toPx()
        val top = (size.height - band) / 2f
        val radius = CornerRadius(band / 2f)
        drawRoundRect(h.track, Offset(0f, top), Size(size.width, band), radius)
        val done = size.width * ((juz - 1).coerceAtLeast(0) + close.value) / n
        if (done > 0f) drawRoundRect(h.gold, Offset(if (rtl) size.width - done else 0f, top), Size(done, band), radius)
        // The part just read, marked by a hairline at each of its ends.
        val step = size.width / n
        for (edge in listOf(juz - 1, juz)) {
            val x = step * edge
            val at = if (rtl) size.width - x else x
            drawLine(h.ink.copy(alpha = 0.6f * close.value), Offset(at, 0f), Offset(at, size.height), strokeWidth = 1.dp.toPx())
        }
    }
}

/**
 * The controls, over the page when called: one quiet bar floating above the page's foot (owner,
 * 8 Dec 2026: four boxes of different widths read as clutter). Laid out the same in both
 * languages: the look on the left, today's count, search and the index, Home on the right within
 * the thumb's reach, hairlines between. One height in every look and language ([BAR_HEIGHT]).
 */
@Composable
private fun ReaderBar(khatma: Khatma?, day: Long, look: Look, now: Prayer, textStep: Int, onTextStep: (Int) -> Unit, view: MushafView, onView: (MushafView) -> Unit, onLook: (Look) -> Unit, onSearch: () -> Unit, onIndex: () -> Unit, onHome: () -> Unit) {
    val p = LocalPalette.current
    // The bar's parts keep their places in both languages, but the count reads in the UI's own
    // direction: «وِرد اليوم» to the right of its figure in Arabic, its track filling from there.
    val ui = LocalLayoutDirection.current
    val shape = RoundedCornerShape(if (p.eink) 4.dp else 16.dp)
    val cell = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            .testTag("reader-bar"),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (p.eink) Modifier else Modifier.shadow(10.dp, shape, spotColor = Color.Black.copy(alpha = 0.25f)))
                .clip(shape)
                .background(p.surface)
                .border(1.dp, p.line, shape),
        ) {
        // The printed page or the flowing words; the flowing words' size under them.
        MushafViewChoice(view, onView, Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = if (view == MushafView.Flowing) 0.dp else 8.dp))
        if (view == MushafView.Flowing) TextSizeRow(textStep, onTextStep, Modifier.padding(horizontal = 4.dp))
        HorizontalDivider(color = p.line)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .height(BAR_HEIGHT)
                    .testTag("reader-bar-row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LookButton(look, now, cell) { onLook(Look.choices[(Look.choices.indexOf(look) + 1) % Look.choices.size]) }
                BarRule()
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val today = khatma?.portion(day)
                    if (khatma != null && today != null && !today.waiting) {
                        val measurer = rememberTextMeasurer()
                        val room = constraints.maxWidth
                        // The same unit as Home's card: quarters when read in them, else pages.
                        val count = today.count
                        val label = stringResource(R.string.today_title)
                        // Of what: pages or quarters (tester, build 218: «٢ من ٣٥» said nothing of what).
                        val figure = pluralStringResource(if (count.quarters) R.plurals.reader_count_quarters else R.plurals.reader_count_pages, count.goal, count.read, count.goal)
                        val labelStyle = MaterialTheme.typography.bodySmall
                        val figureStyle = MaterialTheme.typography.titleSmall
                        val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
                        // The name of the count beside its figure when both fit on one line; else
                        // the longest form that fits (BarCounter), stepping down only at the largest text.
                        val both = remember(label, figure, room) {
                            measurer.measure(label, labelStyle, softWrap = false, maxLines = 1).size.width +
                                measurer.measure(figure, figureStyle, softWrap = false, maxLines = 1).size.width + gap <= room
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides ui) {
                        Column(Modifier.testTag("reader-today")) {
                            if (both) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, style = labelStyle, color = p.muted, maxLines = 1, modifier = Modifier.weight(1f))
                                    Text(figure, style = figureStyle, color = p.ink, maxLines = 1)
                                }
                            } else {
                                val forms = listOf(
                                    figure,
                                    stringResource(R.string.reader_today_short, count.read, count.goal),
                                    stringResource(R.string.reader_today_min, count.read, count.goal),
                                )
                                val fits = { form: String ->
                                    BarCounter.fits(
                                        form, room.toFloat(), 1,
                                        wordWidth = { w -> measurer.measure(w, figureStyle, softWrap = false, maxLines = 1).size.width.toFloat() },
                                        linesUsed = { t -> measurer.measure(t, figureStyle, constraints = Constraints(maxWidth = room)).lineCount },
                                    )
                                }
                                val text = remember(forms, room) { BarCounter.pick(forms, fits) }
                                if (remember(text, room) { fits(text) }) {
                                    Text(text, style = figureStyle, color = p.ink, maxLines = 1, overflow = TextOverflow.Clip)
                                } else {
                                    // The bar keeps one height: one line, stepping down.
                                    FitText(text, figureStyle, p.ink, wrap = false)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            InkBar(if (today.goal == 0) 1f else today.read / today.goal.toFloat())
                        }
                        }
                    }
                }
                BarRule()
                // Search, then the index, to go to an ayah, a surah or a juz' without going Home.
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(cell)
                        .clickable(onClick = onSearch)
                        .testTag("reader-search"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search_quran), tint = p.ink, modifier = Modifier.size(22.dp))
                }
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(cell)
                        .clickable(onClick = onIndex)
                        .testTag("reader-index"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.index), tint = p.ink, modifier = Modifier.size(22.dp))
                }
                BarRule()
                // At large text the word gives its room to today's count: the house alone says
                // Home (and TalkBack still hears it).
                val roomy = LocalDensity.current.fontScale <= 1.3f
                Column(
                    Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 56.dp)
                        .clip(cell)
                        .clickable(onClick = onHome)
                        .padding(horizontal = 8.dp)
                        .testTag("reader-home"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.Home, contentDescription = if (roomy) null else stringResource(R.string.home), tint = p.ink, modifier = Modifier.size(22.dp))
                    if (roomy) {
                        Text(stringResource(R.string.home), style = MaterialTheme.typography.labelMedium, color = p.ink, maxLines = 1)
                    }
                }
            }
        }
        }
    }
}

/** A hairline between the bar's parts. */
@Composable
private fun BarRule() {
    Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(28.dp).background(LocalPalette.current.line))
}

/** The bar's height in every look and language: the buttons' 48 dp and two lines of the count. */
private val BAR_HEIGHT = 56.dp

/** The look, shown as what it is: a swatch of its page. A tap moves on to the next look. */
@Composable
private fun LookButton(look: Look, now: Prayer, shape: RoundedCornerShape, onClick: () -> Unit) {
    val p = LocalPalette.current
    // The look's colours alone (design audit P4: its name took the bar's most room for its least
    // used control); TalkBack hears the whole name, and that a tap changes it (accessibility
    // review, 11 Dec 2026: it heard only "Paper").
    val fullName = stringResource(R.string.reader_look, stringResource(look.label()))
    val change = stringResource(R.string.a11y_change_look)
    val swatch = paletteOf(look.at(now))
    Box(
        Modifier
            .size(48.dp)
            .clip(shape)
            .clickable(onClickLabel = change, onClick = onClick)
            .semantics { contentDescription = fullName }
            .testTag("reader-look"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(swatch.background)
                .then(if (look == Look.Auto) Modifier.drawBehind { drawAutoHalf() } else Modifier)
                .border(1.dp, p.ink.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(swatch.ink),
            )
        }
    }
}

/** How long the screen stays on in the reader without a turn or a tap. */
private const val AWAKE_MILLIS = 10 * 60_000L

/**
 * The system bars stay hidden while reading, and come back with the controls. Swiping from
 * an edge still shows them for a moment. If asked, keeps the screen awake.
 */
@Composable
private fun ImmersiveReading(keepScreenOn: Boolean, barsShown: Boolean) {
    val view = LocalView.current
    val controller = remember(view) {
        view.context.findActivity()?.window?.let { WindowCompat.getInsetsController(it, view) }
    }
    DisposableEffect(controller, keepScreenOn) {
        ReaderWindows.open++
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        view.keepScreenOn = keepScreenOn
        onDispose {
            ReaderWindows.open--
            // A reader opened over this one (from a widget or a reminder) keeps the page full
            // screen: the old one fades out after the new one has hidden the bars.
            if (ReaderWindows.open == 0) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                view.keepScreenOn = false
            }
        }
    }
    LaunchedEffect(controller, barsShown) {
        // With the controls, only the navigation bar returns: the status bar would sit on the
        // page's own header (the surah and the juz'), and the page never moves out of its way.
        controller?.hide(WindowInsetsCompat.Type.statusBars())
        if (barsShown) {
            controller?.show(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller?.hide(WindowInsetsCompat.Type.navigationBars())
        }
    }
}

/** The ayah search opened the reader at: its [spans], lit with the strength [alpha] reads. */
class Mark(val spans: List<AyahSpan>, val alpha: () -> Float)

val LocalMark = compositionLocalOf<Mark?> { null }

/** The reader was opened for "one page now" (Home, on a day that has fallen behind). */
val LocalOnePage = compositionLocalOf { false }

/** Which reminder opened the reader, for the word of welcome at its first page's foot. */
enum class Greeting {
    /** A sitting's reminder: the sitting and what is left of it. */
    Sitting,

    /** The reminder after days away: one page is enough. */
    Away,

    /** Going on, on the page left partway through a sitting (model/Ribbon.kt). */
    Stopped,
}

/** The welcome still to be said, if any, and how to let it go. */
private class GreetingRequest(val greet: Greeting?, val end: () -> Unit)

private val LocalGreeting = compositionLocalOf { GreetingRequest(null) {} }

/** The ribbon, and what sets it on an ayah or takes it off. */
private class RibbonHold(val ribbon: Ribbon?, val toggle: (page: Int, surah: Int, ayah: Int) -> Unit)

private val LocalRibbon = compositionLocalOf { RibbonHold(null) { _, _, _ -> } }

/** The reader was opened on the ribbon's ayah and has still to come to it (a page that scrolls). */
private val LocalToRibbon = compositionLocalOf<androidx.compose.runtime.MutableState<Boolean>> { mutableStateOf(false) }

/**
 * How far down its page the first line of [span] is drawn. Asked of the page as a press asks it
 * (tokenAt), a little further down each time; nothing is drawn or changed.
 */
private fun topOf(hit: PageHits.Hit, span: AyahSpan): Float? {
    val w = hit.coordinates.size.width.toFloat()
    val h = hit.coordinates.size.height.toFloat()
    if (w <= 0f || h <= 0f) return null
    val step = w / 60f
    var y = 0f
    while (y < h) {
        for (k in 1 until 60) {
            val (line, token) = hit.painter.tokenAt(w, h, k * step, y) ?: continue
            if (line == span.line && token in span.first..span.last) return y
        }
        y += step
    }
    return null
}

/** How long the welcome stays at the page's foot unless the page is turned first. */
private const val GREETING_MILLIS = 6_000L

private const val MarkHoldMillis = 4500L
private const val MEANING_HINT_SEEN = "meaning_hint_seen"
private const val CONTROLS_HINT_SEEN = "controls_hint_seen"

/** How long the first page rests before the one-time hint about the controls comes. */
private const val CONTROLS_HINT_DELAY = 1_200L

/** Which ayat each page holds (for TalkBack's page label); null until it is read. */
private val LocalAyahIndex = androidx.compose.runtime.compositionLocalOf<AyahIndex?> { null }

private const val STOP_PAGE = "stopPage"
private const val STOP_AT = "stopAt"
internal const val ZOOMS = "zooms"
internal const val SIDEWAYS = "sideways"

/** How far one page is enlarged by pinching, and where it is moved to. */
private class PageZoom {
    var scale by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    val zoomed get() = scale > 1.01f

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    /** Pinched by [by] around [centroid] and moved by [pan], in a box of [size]: kept on the page. */
    fun change(by: Float, pan: Offset, centroid: Offset, size: IntSize) {
        val old = scale
        val next = (old * by).coerceIn(1f, 3f)
        val center = Offset(size.width / 2f, size.height / 2f)
        val focus = if (centroid.isSpecified) centroid - center else Offset.Zero
        var o = (offset - focus) * (next / old) + focus + pan
        val maxX = (next - 1f) * size.width / 2f
        val maxY = (next - 1f) * size.height / 2f
        o = Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
        scale = next
        offset = if (next <= 1.01f) Offset.Zero else o
    }
}

/**
 * Two fingers enlarge the page (up to three times) and one finger moves an enlarged page. Seen
 * before the pager and the taps, so neither turns a page while it is enlarged.
 */
private fun Modifier.pinchZoom(zoom: PageZoom): Modifier = pointerInput(zoom) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val fingers = event.changes.count { it.pressed }
            if (fingers >= 2) {
                zoom.change(event.calculateZoom(), event.calculatePan(), event.calculateCentroid(useCurrent = true), size)
                event.changes.forEach { it.consume() }
            } else if (zoom.zoomed) {
                val pan = event.calculatePan()
                if (pan != Offset.Zero) {
                    zoom.change(1f, pan, Offset.Unspecified, size)
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

/** The margin on either side of the words over and under a page, and the most its lines have. */
internal val PAGE_MARGIN = 16.dp

/** The least margin beside a page's lines. */
internal val THIN_MARGIN = 10.dp

/** The room above and below a page's lines. */
internal val PAGE_MARGIN_Y = 6.dp

/** The layout's room plus [margin] on either side and [marginY] above and below: over the margins. */
internal fun Modifier.overMargins(margin: androidx.compose.ui.unit.Dp, marginY: androidx.compose.ui.unit.Dp) =
    layout { measurable, constraints ->
        val x = margin.roundToPx()
        val y = marginY.roundToPx()
        val width = constraints.maxWidth + 2 * x
        val height = constraints.maxHeight + 2 * y
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width, minHeight = height, maxHeight = height))
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-x, -y) }
    }

/** An open meaning, kept across the screen turning: surah, ayah and which half it takes. */
private val MeaningAtSaver = androidx.compose.runtime.saveable.Saver<MeaningAt?, List<Int>>(
    save = { at -> at?.let { listOf(it.surah, it.ayah, if (it.atTop) 1 else 0) } ?: emptyList() },
    restore = { list -> if (list.size == 3) MeaningAt(list[0], list[1], list[2] == 1) else null },
)
