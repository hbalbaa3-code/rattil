@file:OptIn(ExperimentalLayoutApi::class)

package dev.rattil.ui.intro

import dev.rattil.ui.ReaderTyping
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.DateRange
import dev.rattil.ui.DaySplit
import dev.rattil.ui.UiLanguage
import dev.rattil.ui.PrayerChips
import dev.rattil.ui.ReadingModeChips
import dev.rattil.model.sittingsAt
import dev.rattil.model.Settings
import dev.rattil.model.ReadingMode
import androidx.appcompat.app.AppCompatDelegate
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.model.AppIcon
import dev.rattil.model.IntroChoice
import dev.rattil.ui.SplitChoice
import dev.rattil.model.quartersPossible
import dev.rattil.model.Slot
import dev.rattil.model.IntroPlan
import dev.rattil.model.Prayer
import dev.rattil.model.Ramadan
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.model.isNow
import dev.rattil.model.khatma
import dev.rattil.model.portion
import dev.rattil.model.sittings
import dev.rattil.ui.MushafGlyphs
import dev.rattil.ui.OptionChip
import dev.rattil.ui.ChipGrid
import dev.rattil.ui.Segmented
import androidx.compose.ui.text.style.LineBreak
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.QuranLineView
import dev.rattil.ui.QuranLines
import dev.rattil.ui.SurahText
import dev.rattil.ui.isArabicUi
import dev.rattil.ui.khatma.LetterPreview
import dev.rattil.ui.nameRes
import dev.rattil.ui.paperGrain
import dev.rattil.ui.plan.FinishDateDialog
import dev.rattil.ui.plan.dailyShare
import dev.rattil.ui.plan.Stepper
import dev.rattil.ui.plan.WherePanel
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh
import kotlinx.coroutines.delay

/** The frames, in order. */
private enum class Frame { Language, First, Name, Where, Finish, Day, Remind, Letter }

/** The answers to "When would you like to finish?". */
private enum class Finish { Month, Date, Pages, Ramadan }

/**
 * The first launch, once. The name «وَرَتِّلِ» is written in as a pen would, with its verse
 * and the line that says what Rattil is, over the language choice (owner, 8 Dec 2026: language
 * first, the name shown once); then the Mushaf's first page with «أتجعلها ختمة؟» (FirstPage.kt:
 * [onReadNow] reads at once, the plan left for later); then the reader is asked their name, where they are in their Khatma, when
 * they would like to finish and after which prayers they read (today's portion shared out as
 * they choose), and is shown the letter that waits at the end, written to them and sealed.
 * «ابدأ» makes the Khatma ([onFinish] with the answers); «تخطَّ» on any frame makes the plain one
 * (null: a month from the first page). The Mushaf download starts at the first frame, unless the
 * phone is on mobile data (then Home offers it, MushafData.download). E-Ink:
 * still frames.
 */
@Composable
fun IntroScreen(
    mushaf: MushafData,
    index: QuranIndex,
    icon: AppIcon,
    day: Long,
    hijriShift: Int,
    onDownload: () -> Unit,
    onFinish: (IntroChoice?) -> Unit,
    onReadNow: () -> Unit = {},
) {
    val p = LocalPalette.current
    val langContext = LocalContext.current
    var frame by rememberSaveable { mutableStateOf(Frame.Language) }
    var name by rememberSaveable { mutableStateOf("") }
    var startPage by rememberSaveable { mutableIntStateOf(1) }
    var finish by rememberSaveable { mutableStateOf(Finish.Month) }
    var target by rememberSaveable { mutableLongStateOf(day + IntroPlan.MONTH_DAYS - 1) }
    var pace by rememberSaveable { mutableIntStateOf(IntroPlan.DEFAULT_PACE) }
    // The prayers read after, as a bit per prayer: all five to begin with.
    var prayerBits by rememberSaveable { mutableIntStateOf((1 shl Prayer.entries.size) - 1) }
    var mode by rememberSaveable { mutableStateOf(ReadingMode.Prayers) }
    // Half a juz' a day or more: read in quarters unless the reader picks pages.
    var quarters by rememberSaveable { mutableStateOf(true) }
    // «أنذكّرك؟»: the reminders, the daily ones and those after days away, asked for once.
    var reminders by rememberSaveable { mutableStateOf(false) }
    // The set times, kept as text so they survive the language switch (the activity restarts).
    var timesText by rememberSaveable { mutableStateOf(Settings.DEFAULT_TIMES.joinToString(",")) }
    val times = timesText.split(',').mapNotNull { it.toIntOrNull() }.ifEmpty { Settings.DEFAULT_TIMES }
    // A phone in neither language: Arabic, the app's own, until the reader says otherwise.
    LaunchedEffect(Unit) {
        val phone = android.content.res.Resources.getSystem().configuration.locales[0]?.language
        if (AppCompatDelegate.getApplicationLocales().isEmpty && phone != "ar" && phone != "en") {
            UiLanguage.choose(langContext, "ar")
        }
    }
    val status by mushaf.status.collectAsState()
    val ready = status == MushafData.Status.Ready
    LaunchedEffect(Unit) { onDownload() }
    // No network yet (a phone just set up): try again quietly while the questions are answered.
    LaunchedEffect(status) {
        if ((status as? MushafData.Status.Failed)?.reason == MushafData.Reason.Network) {
            delay(10_000)
            onDownload()
        }
    }

    val month = remember(day, hijriShift) { Ramadan.of(day, hijriShift) }
    val ramadanNow = month.isNow(day)
    if (!ramadanNow && finish == Finish.Ramadan) finish = Finish.Month
    val plan = when (finish) {
        Finish.Month -> IntroPlan.Month
        Finish.Date -> IntroPlan.ByDate(target)
        Finish.Pages -> IntroPlan.Pages(pace)
        Finish.Ramadan -> IntroPlan.Ramadan
    }
    val prayers = Prayer.entries.filter { prayerBits and (1 shl it.ordinal) != 0 }
    val planned = remember(plan, startPage, day, month, quarters) { plan.khatma(day, startPage, month).copy(quarters = quarters) }
    val shown = name.trim()
    val choice = IntroChoice(shown, startPage, plan, prayers, mode, times, quarters, reminders)

    val frames = Frame.entries
    val last = frame == frames.last()
    fun next() { frame = frames[(frame.ordinal + 1).coerceAtMost(frames.size - 1)] }
    // «نعم، ذكّرني»: Android 13 and later ask for notifications first; older phones need not.
    val context = LocalContext.current
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        reminders = granted
        next()
    }
    fun remindYes() {
        val asking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (asking) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            reminders = true
            next()
        }
    }
    BackHandler(enabled = frame != frames.first()) { frame = frames[frame.ordinal - 1] }
    // The name's keyboard never stays up over the next question (bot, 3 of 4 passes: it was up
    // over «أين وصلت في ختمتك؟»): dropped as the frame changes, and once more after the frames
    // have changed places, when the outgoing field could have taken it back.
    val introFocus = LocalFocusManager.current
    val introKeyboard = LocalSoftwareKeyboardController.current
    val introView = androidx.compose.ui.platform.LocalView.current
    // The keyboard goes with the name. A keyboard still coming up when the question changes takes
    // no hide (the bot, build 184: asked mid-show, Android cancels it and the show finishes over
    // «أين وصلت»), so it is asked again while one is still on screen, for up to three seconds.
    val imeOnScreen by rememberUpdatedState(WindowInsets.isImeVisible)
    LaunchedEffect(frame) {
        if (frame == Frame.Name) return@LaunchedEffect
        for (i in 0 until 12) {
            if (i > 0) {
                delay(250)
                if (!imeOnScreen && i > 2) break
            }
            introFocus.clearFocus(force = true)
            introKeyboard?.hide()
            (context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
                ?.hideSoftInputFromWindow(introView.windowToken, 0)
        }
    }

    // The Mushaf's first page fills the screen, the question under it: no dots, no skip.
    if (frame == Frame.First) {
        FirstPageScreen(mushaf, index, status, onPlan = ::next, onRead = onReadNow)
        return
    }

    val grain = if (p.grain) rememberGrain() else null
    Column(
        Modifier
            .fillMaxSize()
            .paperGrain(grain)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("intro"),
    ) {
        // Where the reader is in the introduction, and the way out of it.
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.clearAndSetSemantics {}) {
                frames.filter { it != Frame.First }.forEach { f ->
                    Box(
                        Modifier
                            .size(if (f == frame) 24.dp else 8.dp, 8.dp)
                            .clip(CircleShape)
                            .background(if (f.ordinal <= frame.ordinal) p.accent else p.line),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (!last) {
                TextButton(onClick = { onFinish(null) }, modifier = Modifier.heightIn(min = 48.dp).testTag("intro-skip")) {
                    Text(stringResource(R.string.intro_skip), color = p.muted)
                }
            }
        }

        AnimatedContent(
            targetState = frame,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                if (p.eink) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    // The next question comes in from the side reading goes on to.
                    val forward = targetState.ordinal > initialState.ordinal
                    val rtl = if (forward) -1 else 1
                    (fadeIn(tween(300, easing = dev.rattil.ui.EmphasizedDecelerate)) + slideInHorizontally(tween(300, easing = dev.rattil.ui.EmphasizedDecelerate)) { it / 10 * rtl }) togetherWith
                        (fadeOut(tween(300, easing = FastOutSlowInEasing)) + slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 12 * rtl })
                }
            },
            label = "intro",
        ) { f ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val centered = f == Frame.Language || f == Frame.Name
            val frameScroll = rememberScrollState()
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(frameScroll)
                    .padding(horizontal = 24.dp)
                    // A question starts a little way down, not pressed to the top with an empty
                    // band under it; fixed, so it never jumps as the choices change.
                    .padding(top = if (f == Frame.Where || f == Frame.Finish || f == Frame.Day || f == Frame.Remind) maxHeight * 0.08f else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (centered) Arrangement.Center else Arrangement.Top,
            ) {
                when (f) {
                    Frame.Language -> LanguageFrame(mushaf)
                    Frame.First -> Unit
                    Frame.Name -> NameFrame(name, { name = it.take(40) }, onDone = ::next)
                    Frame.Where -> {
                        Question(if (shown.isEmpty()) stringResource(R.string.intro_where) else stringResource(R.string.intro_where_named, shown))
                        // English readers meet the words Khatma and juz' here for the first time, so one
                        // quiet line says what they are (audit round 2, owner 11 Dec 2026). Arabic needs none.
                        if (!isArabicUi()) {
                            Text(
                                stringResource(R.string.intro_terms),
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalPalette.current.muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).testTag("intro-terms"),
                            )
                        }
                        WherePanel(index, startPage, editing = false, onChange = { startPage = it }, titled = false)
                    }
                    Frame.Finish -> FinishFrame(
                        title = stringResource(R.string.intro_finish),
                        day = day,
                        finish = finish,
                        ramadan = ramadanNow,
                        target = target,
                        pace = pace,
                        goal = planned.portion(day).goal,
                        finishDay = planned.targetDay,
                        onFinish = { finish = it },
                        onTarget = { target = it },
                        onPace = { pace = it },
                        share = { t -> IntroPlan.ByDate(t).khatma(day, startPage, month).copy(quarters = quarters).dailyShare() },
                    )
                    Frame.Day -> DayFrame(
                        mode = mode,
                        onMode = { mode = it },
                        prayers = prayers,
                        onToggle = { prayer ->
                            val bit = 1 shl prayer.ordinal
                            val next = prayerBits xor bit
                            if (next != 0) prayerBits = next
                        },
                        times = times,
                        onTimes = { list -> timesText = list.joinToString(",") },
                        portion = planned.portion(day),
                        quartersPossible = planned.quartersPossible,
                        quarters = quarters,
                        onQuarters = { quarters = it },
                    )
                    Frame.Remind -> {
                        Question(stringResource(R.string.intro_remind_title))
                        Text(
                            stringResource(R.string.intro_remind_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = p.ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().testTag("intro-remind"),
                        )
                    }
                    Frame.Letter -> {
                        Question(stringResource(if (shown.isEmpty()) R.string.intro_letter else R.string.intro_letter_named))
                        // The letter at the size the ceremony gives it: smaller, its last line is cut.
                        LetterPreview(shown, icon, day, planned.targetDay, mushaf, ready)
                    }
                }
            }
            // More below: a thin rule across the frame's foot (a fade there read as a card cut off,
            // owner's A56, 7 Dec 2026).
            if (frameScroll.canScrollForward) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(p.line),
                )
            }
            }
        }

        // The way on: always in the same place, under the thumb.
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val keyboard = LocalSoftwareKeyboardController.current
            val focus = LocalFocusManager.current
            if (last) {
                PrimaryButton(stringResource(R.string.intro_begin), onClick = { onFinish(choice) }, modifier = Modifier.testTag("intro-begin"))
                Text(
                    stringResource(R.string.intro_free),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            } else if (frame == Frame.Remind) {
                PrimaryButton(stringResource(R.string.intro_remind_yes), onClick = ::remindYes, modifier = Modifier.testTag("remind-yes"))
                TextButton(
                    onClick = {
                        reminders = false
                        next()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("remind-later"),
                ) { Text(stringResource(R.string.intro_remind_no), color = p.muted) }
            } else {
                PrimaryButton(
                    stringResource(if (frame == Frame.Language) R.string.intro_continue else R.string.intro_next),
                    onClick = {
                        // Focus off the name too: a hide alone is sometimes lost as the field goes.
                        focus.clearFocus(force = true)
                        keyboard?.hide()
                        next()
                    },
                    modifier = Modifier.testTag("intro-next"),
                )
                // The name is never asked for twice: «لاحقًا» goes on without one (Settings has it).
                if (frame == Frame.Name) {
                    TextButton(
                        onClick = {
                            focus.clearFocus(force = true)
                            keyboard?.hide()
                            name = ""
                            next()
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("intro-later"),
                    ) { Text(stringResource(R.string.intro_later), color = p.muted) }
                } else {
                    Downloading(status)
                }
            }
        }
    }
}

/** A frame's question, in Naskh, as a heading for TalkBack. */
@Composable
private fun Question(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Naskh),
        color = LocalPalette.current.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp).semantics { heading() },
    )
}

/** While the Mushaf comes down, a quiet line says so (it is a large download). */
@Composable
private fun Downloading(status: MushafData.Status) {
    val digits = rememberNumberFormat()
    val line = (status as? MushafData.Status.Downloading)?.takeIf { it.total > 0 && it.done > 0 }?.let {
        stringResource(R.string.intro_mushaf_coming, digits((it.done * 100 / it.total).toInt()))
    }
    Text(
        line ?: "",
        style = MaterialTheme.typography.bodySmall,
        color = LocalPalette.current.muted,
        modifier = Modifier.heightIn(min = 48.dp).padding(top = 16.dp),
    )
}

/** «بماذا نناديك؟»: one quiet line to write on, and why it is asked. */
@Composable
private fun NameFrame(name: String, onName: (String) -> Unit, onDone: () -> Unit) {
    val p = LocalPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val hint = stringResource(R.string.intro_name_field)
    Question(stringResource(R.string.intro_name_title))
    BasicTextField(
        value = name,
        onValueChange = onName,
        singleLine = true,
        textStyle = TextStyle(fontFamily = Naskh, fontSize = 30.sp, color = p.ink, textAlign = TextAlign.Center, textDirection = ReaderTyping),
        cursorBrush = SolidColor(p.accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = {
            focus.clearFocus(force = true)
            keyboard?.hide()
            onDone()
        }),
        modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().semantics { contentDescription = hint }.testTag("intro-name"),
        decorationBox = { field ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    if (name.isEmpty()) {
                        Text(hint, style = TextStyle(fontFamily = Naskh, fontSize = 30.sp), color = p.line, textAlign = TextAlign.Center)
                    }
                    field()
                }
                HorizontalDivider(color = if (name.isEmpty()) p.line else p.accent)
            }
        },
    )
    Text(
        stringResource(R.string.intro_name_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = p.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 16.dp).widthIn(max = 320.dp),
    )
}

/** «متى تحب أن تختم؟»: a month, a date, pages a day, and Ramadan only while it is Ramadan. */
@Composable
private fun FinishFrame(
    title: String,
    day: Long,
    finish: Finish,
    ramadan: Boolean,
    target: Long,
    pace: Int,
    goal: Int,
    finishDay: Long,
    onFinish: (Finish) -> Unit,
    onTarget: (Long) -> Unit,
    onPace: (Int) -> Unit,
    share: ((Long) -> Pair<Int, Boolean>)? = null,
) {
    val p = LocalPalette.current
    val formatDay = rememberDayFormat()
    val digits = rememberNumberFormat()
    var pickDate by remember { mutableStateOf(false) }
    Question(title)
    // Three ways of one question: a segmented frame (design rules §5); in Ramadan a fourth, so
    // two rows of two. Choosing a date opens the calendar at once.
    val ways = buildList {
        add(Finish.Month); add(Finish.Date); add(Finish.Pages)
        if (ramadan) add(Finish.Ramadan)
    }
    val choose: (Finish) -> Unit = { f ->
        onFinish(f)
        if (f == Finish.Date) pickDate = true
    }
    val name: @Composable (Finish) -> String = { f ->
        stringResource(
            when (f) {
                Finish.Month -> R.string.intro_in_month
                Finish.Date -> R.string.intro_on_date
                Finish.Pages -> R.string.intro_pages
                Finish.Ramadan -> R.string.intro_ramadan
            },
        )
    }
    if (ways.size <= 3) {
        Segmented(labels = ways.map { name(it) }, selected = ways.indexOf(finish), onSelect = { choose(ways[it]) })
    } else {
        ChipGrid(ways, label = name, perRow = 2) { f, label -> OptionChip(label, finish == f, { choose(f) }) }
    }
    Spacer(Modifier.height(24.dp))
    when (finish) {
        // The day, once, in a field that plainly opens the calendar (the gold line read as text,
        // and the answer under it said the same date again: owner's A56, 7 Dec 2026).
        Finish.Date -> {
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(if (p.eink) 4.dp else 12.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .border(1.dp, p.accent, shape)
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.intro_on_date)) { pickDate = true }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("intro-date"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    formatDay(target).yearWithMonth(),
                    style = MaterialTheme.typography.titleMedium,
                    color = p.ink,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Filled.DateRange,
                    contentDescription = null,
                    tint = if (p.eink) p.ink else p.accent,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
        Finish.Pages -> Stepper(
            value = pace,
            range = 1..TOTAL_PAGES,
            unit = pluralStringResource(R.plurals.unit_pages_a_day, pace),
            onChange = onPace,
        )
        else -> Unit
    }
    Spacer(Modifier.height(12.dp))
    // What the answer comes to: the day's pages, and the day the Khatma is sealed.
    // Pages a day: the stepper already says the pace, and today's whole quarters can come to a
    // page more (21 under 20), so the answer here is the days and the finish date; today's split
    // is on the reading page (owner, 7 Dec 2026, after the outside audits).
    val days = (finishDay - day + 1).toInt().coerceAtLeast(1)
    val first = if (finish == Finish.Pages) pluralStringResource(R.plurals.days, days, days) else pluralStringResource(R.plurals.intro_pages_daily, goal, digits(goal))
    // The date picked is in its field above: the answer says the pages only.
    Text(
        if (finish == Finish.Date) {
            first
        } else {
            first + stringResource(R.string.list_separator) +
                stringResource(R.string.intro_finish_on, formatDay(finishDay).yearWithMonth())
        },
        // The answer, in the app's voice and large (design audit P7), its lines balanced, the year
        // never alone on the last one (bot, 7 Dec 2026: «٢٠٢٧» by itself).
        style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading),
        color = p.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("intro-finish-summary"),
    )
    if (pickDate) {
        FinishDateDialog(day = day, initial = target, onPick = onTarget, onDismiss = { pickDate = false }, share = share)
    }
}

/**
 * «كيف تقرأ وِردك؟»: after the prayers (which ones), once a day, or at times of the reader's own,
 * with today's portion shared out as they choose.
 */
@Composable
private fun DayFrame(
    mode: ReadingMode,
    onMode: (ReadingMode) -> Unit,
    prayers: List<Prayer>,
    onToggle: (Prayer) -> Unit,
    times: List<Int>,
    onTimes: (List<Int>) -> Unit,
    portion: dev.rattil.model.DayPortion,
    quartersPossible: Boolean,
    quarters: Boolean,
    onQuarters: (Boolean) -> Unit,
) {
    Question(stringResource(R.string.reading_mode_question))
    ReadingModeChips(mode, onMode, centered = true)
    Spacer(Modifier.height(24.dp))
    if (mode == ReadingMode.Prayers) {
        PrayerChips(prayers, onToggle, centered = true)
        Spacer(Modifier.height(24.dp))
    }
    if (quartersPossible) {
        SplitChoice(quarters, onQuarters, centered = true)
        Spacer(Modifier.height(16.dp))
    } else {
        Spacer(Modifier.height(4.dp))
    }
    when (mode) {
        ReadingMode.Prayers -> DaySplit(portion, portion.sittings(prayers), slots = prayers.map { Slot.After(it) })
        ReadingMode.Times -> DaySplit(portion, portion.sittingsAt(times), times, onTimes)
        ReadingMode.Once -> DaySplit(portion, null)
    }
}

/**
 * The very first frame: the name, and the language to go on in. Arabic is offered first and
 * taken unless the phone itself speaks English; a choice switches everything at once.
 */
@Composable
private fun LanguageFrame(mushaf: MushafData) {
    val context = LocalContext.current
    val p = LocalPalette.current
    // Written in once: a language switch restarts the screen, and the name is not written again.
    var written by rememberSaveable { mutableStateOf(p.eink) }
    val write = remember { Animatable(if (written) 1f else 0f) }
    val verse = remember { Animatable(if (written) 1f else 0f) }
    val rest = remember { Animatable(if (written) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (written) return@LaunchedEffect
        delay(350)
        write.animateTo(1f, tween(1700, easing = LinearOutSlowInEasing))
        delay(200)
        verse.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
        delay(150)
        rest.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        written = true
    }
    val arabic = isArabicUi()
    MushafGlyphs(
        mushaf = mushaf,
        page = QuranLines.wordmark.page,
        glyphs = QuranLines.wordmark.glyphs,
        color = p.ink,
        textSize = 104.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .drawWithContent {
                clipRect(left = size.width * (1f - write.value)) { this@drawWithContent.drawContent() }
            },
    )
    Spacer(Modifier.height(12.dp))
    Column(
        Modifier.graphicsLayer {
            alpha = verse.value
            translationY = (1f - verse.value) * 10.dp.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        QuranLineView(mushaf, QuranLines.seal, p.ink, Modifier.fillMaxWidth().height(54.dp), textSize = 32.dp)
        SurahText(
            stringResource(R.string.quran_ref, if (arabic) QuranLines.seal.surahAr else QuranLines.seal.surahEn, QuranLines.seal.ayah),
            QuranLines.seal.surah,
            QuranLines.seal.surahAr,
            style = MaterialTheme.typography.bodySmall,
            color = p.muted,
        )
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.intro_line), style = MaterialTheme.typography.titleMedium, color = p.ink, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(32.dp))
    // Each language written in itself; a choice switches the whole app at once.
    Column(
        Modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .graphicsLayer { alpha = rest.value },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // A language tapped is chosen, even the phone's own: Settings then names it, not "Phone's
        // language" (tester, build 218).
        // The phone's own language tapped is noted, not set: setting it would draw the page again
        // for nothing. Settings then names it while the phone keeps it (tester, build 218).
        val following = AppCompatDelegate.getApplicationLocales().isEmpty
        fun pick(language: String) {
            val phone = android.os.LocaleList.getDefault()
            if (following && phone.size() > 0 && phone[0].language == language) {
                UiLanguage.notePicked(context, language)
            } else if (following || (language == "ar") != arabic) {
                UiLanguage.choose(context, language)
            }
        }
        LanguageChoice("العربية", selected = arabic, tag = "intro-lang-ar") { pick("ar") }
        LanguageChoice("English", selected = !arabic, tag = "intro-lang-en") { pick("en") }
    }
}

/** One language, written in itself, as a large choice. */
@Composable
private fun LanguageChoice(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(if (p.eink) 4.dp else 16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(if (selected) p.accent.copy(alpha = if (p.eink) 1f else 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
            .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = Naskh),
            color = if (selected && p.eink) p.background else p.ink,
        )
    }
}

/** A date that may break before its weekday or day, but keeps its month and year together. */
internal fun String.yearWithMonth(): String = replace(Regex(" (?=[0-9\u0660-\u0669]{4}$)"), "\u00A0")

/**
 * A date kept whole on its line, weekday to year (tester 218 #67: the plan's finish date broke
 * after its weekday). For a date with a line of its own room, as the plan's answer gives it.
 */
internal fun String.wholeDate(): String = replace(' ', '\u00A0')
