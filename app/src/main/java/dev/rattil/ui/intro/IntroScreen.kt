@file:OptIn(ExperimentalLayoutApi::class)

package dev.rattil.ui.intro

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.QuranLineView
import dev.rattil.ui.QuranLines
import dev.rattil.ui.isArabicUi
import dev.rattil.ui.khatma.LetterPreview
import dev.rattil.ui.nameRes
import dev.rattil.ui.paperGrain
import dev.rattil.ui.plan.FinishDateDialog
import dev.rattil.ui.plan.Stepper
import dev.rattil.ui.plan.WherePanel
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh
import kotlinx.coroutines.delay

/** The frames, in order. */
private enum class Frame { Dawn, Name, Where, Finish, Day, Letter }

/** The answers to "When would you like to finish?". */
private enum class Finish { Month, Date, Pages, Ramadan }

/**
 * The first launch, once. The name «وَرَتِّلِ» is written in as a pen would, with its verse
 * and what Rattil is; then the reader is asked their name, where they are in their Khatma, when
 * they would like to finish and after which prayers they read (today's portion shared out as
 * they choose), and is shown the letter that waits at the end, written to them and sealed.
 * «ابدأ» makes the Khatma ([onFinish] with the answers); «تخطَّ» on any frame makes the plain one
 * (null: a month from the first page). The Mushaf download starts at the first frame. E-Ink:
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
) {
    val p = LocalPalette.current
    var frame by rememberSaveable { mutableStateOf(Frame.Dawn) }
    var name by rememberSaveable { mutableStateOf("") }
    var startPage by rememberSaveable { mutableIntStateOf(1) }
    var finish by rememberSaveable { mutableStateOf(Finish.Month) }
    var target by rememberSaveable { mutableLongStateOf(day + IntroPlan.MONTH_DAYS - 1) }
    var pace by rememberSaveable { mutableIntStateOf(IntroPlan.DEFAULT_PACE) }
    // The prayers read after, as a bit per prayer: all five to begin with.
    var prayerBits by rememberSaveable { mutableIntStateOf((1 shl Prayer.entries.size) - 1) }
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
    val planned = remember(plan, startPage, day, month) { plan.khatma(day, startPage, month) }
    val shown = name.trim()
    val choice = IntroChoice(shown, startPage, plan, prayers)

    val frames = Frame.entries
    val last = frame == frames.last()
    fun next() { frame = frames[(frame.ordinal + 1).coerceAtMost(frames.size - 1)] }
    BackHandler(enabled = frame != Frame.Dawn) { frame = frames[frame.ordinal - 1] }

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
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                frames.forEach { f ->
                    Box(
                        Modifier
                            .size(if (f == frame) 18.dp else 6.dp, 6.dp)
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
                    (fadeIn(tween(320, delayMillis = 80)) + slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { it / 10 * rtl }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(320)) { -it / 12 * rtl })
                }
            },
            label = "intro",
        ) { f ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (f == Frame.Dawn || f == Frame.Name) Arrangement.Center else Arrangement.Top,
            ) {
                when (f) {
                    Frame.Dawn -> Dawn(mushaf)
                    Frame.Name -> NameFrame(name, { name = it.take(40) }, onDone = ::next)
                    Frame.Where -> {
                        Question(if (shown.isEmpty()) stringResource(R.string.intro_where) else stringResource(R.string.intro_where_named, shown))
                        WherePanel(index, startPage, editing = false, onChange = { startPage = it }, titled = false)
                    }
                    Frame.Finish -> FinishFrame(
                        title = if (shown.isEmpty()) stringResource(R.string.intro_finish) else stringResource(R.string.intro_finish_named, shown),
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
                    )
                    Frame.Day -> DayFrame(
                        prayers = prayers,
                        onToggle = { prayer ->
                            val bit = 1 shl prayer.ordinal
                            val next = prayerBits xor bit
                            if (next != 0) prayerBits = next
                        },
                        portion = planned.portion(day),
                    )
                    Frame.Letter -> {
                        Question(stringResource(if (shown.isEmpty()) R.string.intro_letter else R.string.intro_letter_named))
                        // The letter at the size the ceremony gives it: smaller, its last line is cut.
                        LetterPreview(shown, icon, day, planned.targetDay, mushaf, ready)
                    }
                }
            }
        }

        // The way on: always in the same place, under the thumb.
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val keyboard = LocalSoftwareKeyboardController.current
            if (last) {
                PrimaryButton(stringResource(R.string.intro_begin), onClick = { onFinish(choice) }, modifier = Modifier.testTag("intro-begin"))
                Text(
                    stringResource(R.string.intro_free),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            } else {
                PrimaryButton(
                    stringResource(if (frame == Frame.Dawn) R.string.intro_continue else R.string.intro_next),
                    onClick = {
                        keyboard?.hide()
                        next()
                    },
                    modifier = Modifier.testTag("intro-next"),
                )
                // The name is never asked for twice: «لاحقًا» goes on without one (Settings has it).
                if (frame == Frame.Name) {
                    TextButton(
                        onClick = {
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
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 22.dp).semantics { heading() },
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
        style = MaterialTheme.typography.labelSmall,
        color = LocalPalette.current.muted,
        modifier = Modifier.heightIn(min = 48.dp).padding(top = 14.dp),
    )
}

/** The name written in from the right as a pen would, its verse, then what Rattil is. */
@Composable
private fun Dawn(mushaf: MushafData) {
    val p = LocalPalette.current
    val write = remember { Animatable(if (p.eink) 1f else 0f) }
    val verse = remember { Animatable(if (p.eink) 1f else 0f) }
    val rest = remember { Animatable(if (p.eink) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (p.eink) return@LaunchedEffect
        delay(350)
        write.animateTo(1f, tween(1700, easing = LinearOutSlowInEasing))
        delay(200)
        verse.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
        delay(250)
        rest.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    val arabic = isArabicUi()
    MushafGlyphs(
        mushaf = mushaf,
        page = QuranLines.wordmark.page,
        glyphs = QuranLines.wordmark.glyphs,
        color = p.ink,
        textSize = 112.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .drawWithContent {
                clipRect(left = size.width * (1f - write.value)) { this@drawWithContent.drawContent() }
            },
    )
    Spacer(Modifier.height(18.dp))
    Column(
        Modifier.graphicsLayer {
            alpha = verse.value
            translationY = (1f - verse.value) * 10.dp.toPx()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        QuranLineView(mushaf, QuranLines.seal, p.ink, Modifier.fillMaxWidth().height(54.dp), textSize = 32.dp)
        Text(
            stringResource(R.string.quran_ref, if (arabic) QuranLines.seal.surahAr else QuranLines.seal.surahEn, QuranLines.seal.ayah),
            style = MaterialTheme.typography.bodySmall,
            color = p.muted,
        )
    }
    Column(
        Modifier
            .padding(top = 40.dp)
            .graphicsLayer {
                alpha = rest.value
                translationY = (1f - rest.value) * 8.dp.toPx()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.intro_line), style = MaterialTheme.typography.titleMedium, color = p.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.intro_what),
            style = MaterialTheme.typography.bodyMedium,
            color = p.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 340.dp),
        )
    }
}

/** «بماذا نناديك؟»: one quiet line to write on, and why it is asked. */
@Composable
private fun NameFrame(name: String, onName: (String) -> Unit, onDone: () -> Unit) {
    val p = LocalPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    val hint = stringResource(R.string.intro_name_field)
    Question(stringResource(R.string.intro_name_title))
    BasicTextField(
        value = name,
        onValueChange = onName,
        singleLine = true,
        textStyle = TextStyle(fontFamily = Naskh, fontSize = 30.sp, color = p.ink, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(p.accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = {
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
        style = MaterialTheme.typography.bodySmall,
        color = p.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 14.dp).widthIn(max = 320.dp),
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
) {
    val p = LocalPalette.current
    val formatDay = rememberDayFormat()
    val digits = rememberNumberFormat()
    var pickDate by remember { mutableStateOf(false) }
    Question(title)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        OptionChip(stringResource(R.string.intro_in_month), finish == Finish.Month, { onFinish(Finish.Month) })
        OptionChip(stringResource(R.string.intro_on_date), finish == Finish.Date, {
            onFinish(Finish.Date)
            pickDate = true
        })
        OptionChip(stringResource(R.string.intro_pages), finish == Finish.Pages, { onFinish(Finish.Pages) })
        if (ramadan) OptionChip(stringResource(R.string.intro_ramadan), finish == Finish.Ramadan, { onFinish(Finish.Ramadan) })
    }
    Spacer(Modifier.height(24.dp))
    when (finish) {
        Finish.Date -> TextButton(onClick = { pickDate = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(formatDay(target), style = MaterialTheme.typography.titleMedium, color = p.accent)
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
    Text(
        pluralStringResource(R.plurals.intro_pages_daily, goal, digits(goal)) + stringResource(R.string.list_separator) +
            stringResource(R.string.intro_finish_on, formatDay(finishDay)),
        style = MaterialTheme.typography.bodyLarge,
        color = p.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("intro-finish-summary"),
    )
    if (pickDate) {
        FinishDateDialog(day = day, initial = target, onPick = onTarget, onDismiss = { pickDate = false })
    }
}

/** «بعد أي صلاة تقرأ؟»: the five prayers, and today's portion shared out as they are chosen. */
@Composable
private fun DayFrame(prayers: List<Prayer>, onToggle: (Prayer) -> Unit, portion: dev.rattil.model.DayPortion) {
    val p = LocalPalette.current
    Question(stringResource(R.string.intro_day))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Prayer.entries.forEach { prayer ->
            OptionChip(stringResource(prayer.nameRes()), prayer in prayers, { onToggle(prayer) })
        }
    }
    Spacer(Modifier.height(28.dp))
    val sittings = portion.sittings(prayers)
    Column(Modifier.widthIn(max = 320.dp).fillMaxWidth().testTag("intro-split")) {
        if (sittings == null) {
            Text(
                pluralStringResource(R.plurals.pages_in_portion, portion.goal, portion.goal),
                style = MaterialTheme.typography.titleMedium,
                color = p.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            sittings.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(color = p.line)
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(s.prayer.nameRes()), style = MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh), color = p.ink)
                    Spacer(Modifier.weight(1f))
                    Text(pluralStringResource(R.plurals.pages_in_portion, s.pages, s.pages), style = MaterialTheme.typography.bodyMedium, color = p.muted)
                }
            }
        }
    }
}
