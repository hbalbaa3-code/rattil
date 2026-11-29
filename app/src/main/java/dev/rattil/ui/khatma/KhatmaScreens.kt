package dev.rattil.ui.khatma

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.rattil.R
import dev.rattil.ui.HadithView
import dev.rattil.model.Hadith
import dev.rattil.ui.theme.Naskh
import dev.rattil.model.readingRecord
import dev.rattil.model.Stats
import dev.rattil.ui.nameRes
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import dev.rattil.model.ReadingRecord
import dev.rattil.data.MushafData
import dev.rattil.model.AppIcon
import dev.rattil.model.CompletedKhatma
import dev.rattil.model.Ordinals
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.QuranLineView
import dev.rattil.ui.QuranLines
import dev.rattil.ui.TopBar
import dev.rattil.ui.isArabicUi
import dev.rattil.ui.paperGrain
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.rememberHijriFormat
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The days a Khatma took, its first and last day both counted. */
val CompletedKhatma.days: Int get() = (finishedOn - startedOn + 1).toInt().coerceAtLeast(1)

/** The wax a letter is sealed with: its own, or (Khatmas sealed before letters) the icon's. */
private fun CompletedKhatma.wax(icon: AppIcon): AppIcon = (seal ?: icon).current

private fun AppIcon.sealPicture(): Int = when (current) {
    AppIcon.Emerald, AppIcon.EmeraldPlain -> R.drawable.seal_letter_emerald
    AppIcon.Oxblood -> R.drawable.seal_letter_oxblood
    AppIcon.Sapphire -> R.drawable.seal_letter_sapphire
    AppIcon.Gold -> R.drawable.seal_letter_gold
    AppIcon.Pearl -> R.drawable.seal_letter_pearl
}

/** The letter's paper: a shade off the page, in every look (a cream sheet would glare at night). */
private fun Palette.paper(): Color = if (eink) background else lerp(background, if (dark) Color.White else Color(0xFFFFFDF6), if (dark) 0.06f else 0.55f)

private val Grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * The whole Quran, read: a letter. A sheet comes up with the blessing, addressed by name if the
 * reader gave one («بارك الله فيكم يا فلان، لقد منّ الله عليكم بختم كتابه الكريم»), and from the
 * second Khatma on, which one this is («وهذه ختمتكم الثانية»). After a moment to read it, the
 * sheet folds and the seal, in the wax of the chosen icon, is pressed onto it with the date.
 * On E-Ink, none of the motion: the sealed letter, still.
 */
@Composable
fun CompletionScreen(
    completed: List<CompletedKhatma>,
    icon: AppIcon,
    mushaf: MushafData,
    ready: Boolean,
    onNext: () -> Unit,
    onHome: () -> Unit,
    onBackup: ((android.net.Uri, (Boolean) -> Unit) -> Unit)? = null,
) {
    val p = LocalPalette.current
    val record = completed.lastOrNull() ?: return
    // A Khatma sealed is worth keeping safe: a copy to a file is offered, once, here.
    var saved by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val save = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) onBackup?.invoke(uri) { ok -> saved = ok } }
    val number = completed.size
    val view = LocalView.current
    val dayFormat = rememberDayFormat()
    val digits = rememberNumberFormat()
    var open by rememberSaveable { mutableStateOf(false) }

    val rise = remember { Animatable(if (p.eink) 1f else 0f) }
    val fold = remember { Animatable(if (p.eink) 1f else 0f) }
    val press = remember { Animatable(if (p.eink) 1f else 0f) }
    val after = remember { Animatable(if (p.eink) 1f else 0f) }
    LaunchedEffect(Unit) {
        view.tick()
        if (p.eink) return@LaunchedEffect
        rise.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        delay(3_200) // time to read it
        fold.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
        delay(250)
        press.animateTo(1f, tween(320, easing = FastOutLinearInEasing))
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        launch {
            delay(110)
            view.tick()
        }
        after.animateTo(1f, tween(800, delayMillis = 300, easing = FastOutSlowInEasing))
    }

    val grain = if (p.grain) rememberGrain() else null
    Box(
        Modifier
            .fillMaxSize()
            .paperGrain(grain)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("completion"),
    ) {
        if (open) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(28.dp))
                OpenLetter(record, number, icon, mushaf, ready, sealed = true)
                TextButton(onClick = { open = false }, modifier = Modifier.heightIn(min = 48.dp).padding(top = 8.dp)) {
                    Text(stringResource(R.string.letter_close), color = p.muted)
                }
            }
            return@Box
        }
        // The letter in the space above the buttons, never under them.
        Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            FoldingLetter(record, number, icon, mushaf, ready, rise.value, fold.value, press.value)
            Column(
                Modifier
                    .padding(top = 18.dp)
                    .graphicsLayer {
                        alpha = after.value
                        translationY = (1f - after.value) * 14.dp.toPx()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.completion_title), style = MaterialTheme.typography.headlineMedium, color = p.ink)
                Text(stringResource(R.string.completion_blessing), style = MaterialTheme.typography.bodyLarge, color = p.ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.completion_dates, dayFormat(record.startedOn), dayFormat(record.finishedOn)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.muted,
                    textAlign = TextAlign.Center,
                )
                Text(
                    pluralStringResource(R.plurals.completion_days, record.days, digits(record.days)) +
                        stringResource(R.string.list_separator) + pluralStringResource(R.plurals.completion_pages, TOTAL_PAGES, digits(TOTAL_PAGES)),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.letter_read), color = p.accent)
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .graphicsLayer { alpha = after.value },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PrimaryButton(stringResource(R.string.completion_next), onClick = onNext, modifier = Modifier.fillMaxWidth())
            if (onBackup != null) {
                if (saved == true) {
                    Text(
                        stringResource(R.string.backup_saved),
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.muted,
                        modifier = Modifier.padding(top = 14.dp).heightIn(min = 34.dp),
                    )
                } else {
                    TextButton(
                        onClick = { save.launch(dev.rattil.data.KhatmaFile.name(java.time.LocalDate.now())) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("completion-backup"),
                    ) {
                        Text(stringResource(if (saved == false) R.string.backup_failed else R.string.completion_backup), color = p.accent)
                    }
                }
            }
            TextButton(onClick = onHome, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.home), color = p.muted)
            }
        }
        }
    }
}

/**
 * The letter in three moves: it rises ([rise]), its lower half folds up over the upper one
 * ([fold]: the written side until it stands upright, then the blank back), and the seal comes
 * down onto the fold ([press]).
 */
@Composable
private fun FoldingLetter(
    record: CompletedKhatma,
    number: Int,
    icon: AppIcon,
    mushaf: MushafData,
    ready: Boolean,
    rise: Float,
    fold: Float,
    press: Float,
) {
    val p = LocalPalette.current
    val dayFormat = rememberDayFormat()
    val hijri = rememberHijriFormat()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val width = min(maxWidth * 0.9f, 400.dp)
        val height = width * 1.22f
        val half = height / 2
        val angle = 180f * fold
        // Once folded, the letter is half as tall: it settles to stay centred.
        val settle = (half / 2) * fold
        Box(
            Modifier
                .size(width, height)
                .graphicsLayer {
                    alpha = rise
                    translationY = (1f - rise) * 40.dp.toPx() + settle.toPx()
                },
        ) {
            // Upper half: always the written side, laid out at full size and cut at the fold.
            Box(Modifier.size(width, half).clipToBounds()) {
                LetterSheet(record, number, mushaf, ready, Modifier.fullSheet(width, height))
            }
            // Lower half: written side until upright, then the back of the paper.
            Box(
                Modifier
                    .offset(y = half)
                    .size(width, half)
                    .graphicsLayer {
                        rotationX = angle
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        cameraDistance = 14f * density
                    }
                    .clipToBounds(),
            ) {
                if (angle < 90f) {
                    LetterSheet(record, number, mushaf, ready, Modifier.fullSheet(width, height).offset(y = -half))
                    // The paper darkens a little as it turns away from the light.
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f * (angle / 90f))))
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(p.paper())
                            .background(Color.Black.copy(alpha = 0.10f * ((180f - angle) / 90f)))
                            .border(1.dp, p.line),
                    )
                }
            }
            // The seal, pressed onto the folded letter, with the date beneath it.
            if (press > 0f) {
                val seal = width * 0.36f
                Column(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = half / 2 - seal / 2)
                        .testTag("letter-seal"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painterResource(record.wax(icon).sealPicture()),
                        contentDescription = stringResource(R.string.letter_seal),
                        colorFilter = if (p.eink) Grey else null,
                        modifier = Modifier
                            .size(seal)
                            .graphicsLayer {
                                val s = 1.9f - 0.9f * press
                                scaleX = s
                                scaleY = s
                                alpha = press
                            },
                    )
                    Text(
                        dayFormat(record.finishedOn),
                        style = MaterialTheme.typography.labelMedium,
                        color = p.muted,
                        modifier = Modifier.graphicsLayer { alpha = press },
                    )
                    Text(
                        hijri(record.finishedOn),
                        style = MaterialTheme.typography.labelSmall,
                        color = p.muted,
                        modifier = Modifier.graphicsLayer { alpha = press },
                    )
                }
            }
        }
    }
}

/**
 * The whole sheet at its full size inside half of it: a half box would otherwise squeeze it to
 * half its height. It hangs from the top, so each half shows its own part of the letter.
 */
private fun Modifier.fullSheet(width: Dp, height: Dp): Modifier =
    wrapContentSize(Alignment.TopCenter, unbounded = true).size(width, height)

/** The letter unfolded, as written: to read again, its seal at the foot when [sealed]. */
@Composable
private fun OpenLetter(record: CompletedKhatma, number: Int, icon: AppIcon, mushaf: MushafData, ready: Boolean, sealed: Boolean) {
    val p = LocalPalette.current
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val width = min(maxWidth * 0.9f, 400.dp)
        val seal = width * 0.26f
        Box(Modifier.width(width)) {
            LetterSheet(
                record, number, mushaf, ready,
                Modifier.size(width, width * 1.22f + if (sealed) seal * 0.4f else 0.dp),
                footRoom = if (sealed) seal * 0.45f else 0.dp,
            )
            if (sealed) {
                Image(
                    painterResource(record.wax(icon).sealPicture()),
                    contentDescription = stringResource(R.string.letter_seal),
                    colorFilter = if (p.eink) Grey else null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = seal * 0.5f)
                        .size(seal),
                )
            }
        }
    }
    Spacer(Modifier.height(36.dp))
}

/** The written side: the blessing, which Khatma this is, the verse of the Book, and the dates. */
@Composable
private fun LetterSheet(record: CompletedKhatma, number: Int, mushaf: MushafData, ready: Boolean, modifier: Modifier, footRoom: Dp = 0.dp) {
    val p = LocalPalette.current
    val dayFormat = rememberDayFormat()
    val hijri = rememberHijriFormat()
    val digits = rememberNumberFormat()
    val ordinal = when {
        number < 2 -> null
        isArabicUi() -> Ordinals.arabicFeminine(number)?.let { stringResource(R.string.letter_number, it) }
            ?: stringResource(R.string.letter_number_n, digits(number))
        else -> stringResource(R.string.letter_number, Ordinals.english(number))
    }
    val shape = RoundedCornerShape(if (p.eink) 0.dp else 3.dp)
    Column(
        modifier
            .then(if (p.eink) Modifier else Modifier.shadow(6.dp, shape))
            .clip(shape)
            .background(p.paper())
            .border(1.dp, p.line, shape)
            .padding(horizontal = 26.dp, vertical = 24.dp)
            .testTag("letter"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            dayFormat(record.finishedOn),
            style = MaterialTheme.typography.labelMedium,
            color = p.muted,
            modifier = Modifier.align(Alignment.End),
        )
        Text(
            hijri(record.finishedOn),
            style = MaterialTheme.typography.labelSmall,
            color = p.muted,
            modifier = Modifier.align(Alignment.End),
        )
        Spacer(Modifier.weight(1f))
        Text(
            if (record.name.isNotBlank()) stringResource(R.string.letter_blessing_named, record.name) else stringResource(R.string.letter_blessing),
            // The English blessing is twice as long as the Arabic: a size down, so the sheet holds it.
            style = if (isArabicUi()) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
            color = p.ink,
            textAlign = TextAlign.Center,
        )
        if (ordinal != null) {
            Spacer(Modifier.height(12.dp))
            Text(ordinal, style = MaterialTheme.typography.titleMedium, color = p.ink, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.weight(1f))
        if (ready) {
            QuranLineView(mushaf, QuranLines.blessed, p.ink, Modifier.fillMaxWidth().height(44.dp), textSize = 22.dp)
            Text(
                stringResource(R.string.letter_verse_ref),
                style = MaterialTheme.typography.labelSmall,
                color = p.muted,
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.completion_dates, dayFormat(record.startedOn), dayFormat(record.finishedOn)) + stringResource(R.string.list_separator) +
                pluralStringResource(R.plurals.completion_days, record.days, digits(record.days)),
            style = MaterialTheme.typography.bodySmall,
            color = p.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(footRoom))
    }
}

/** A completed Khatma's letter, opened again from the record. */
@Composable
fun LetterScreen(completed: List<CompletedKhatma>, number: Int, icon: AppIcon, mushaf: MushafData, ready: Boolean, onBack: () -> Unit) {
    val record = completed.getOrNull(number - 1) ?: return
    val digits = rememberNumberFormat()
    Column(Modifier.fillMaxSize().testTag("letter-screen")) {
        TopBar(stringResource(R.string.completion_number, digits(number)), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(12.dp))
            OpenLetter(record, number, icon, mushaf, ready, sealed = true)
        }
    }
}

/** Every Khatma completed, the latest first: each a sealed letter that opens again. */
@Composable
fun HistoryScreen(
    completed: List<CompletedKhatma>,
    icon: AppIcon,
    onOpen: (number: Int) -> Unit,
    onBack: () -> Unit,
    stats: Stats.View? = null,
    /** The day is read at set times: say when by the clock, not after which prayer. */
    byClock: Boolean = false,
) {
    val p = LocalPalette.current
    val dayFormat = rememberDayFormat()
    val hijri = rememberHijriFormat()
    val digits = rememberNumberFormat()
    Column(Modifier.fillMaxSize().testTag("history")) {
        TopBar(stringResource(if (completed.isEmpty()) R.string.reading_title else R.string.history_title), onBack)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            readingRecord(completed)?.let { r ->
                item { RecordPanel(r) }
            }
            // The reader's own reading, quietly: the days, and how they read.
            if (stats != null && !stats.empty) {
                item { ReadingPanel(stats, titled = completed.isNotEmpty(), byClock = byClock) }
            }
            itemsIndexed(completed.reversed()) { i, record ->
                val number = completed.size - i
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(number) }
                        .padding(vertical = 14.dp)
                        .testTag("history-letter-$number"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SealedEnvelope(record.wax(icon), size = 52.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 16.dp),
                    ) {
                        Text(
                            stringResource(R.string.completion_number, digits(number)),
                            style = MaterialTheme.typography.titleLarge,
                            color = p.ink,
                        )
                        Text(
                            stringResource(R.string.completion_dates, dayFormat(record.startedOn), dayFormat(record.finishedOn)),
                            style = MaterialTheme.typography.bodySmall,
                            color = p.muted,
                        )
                        Text(hijri(record.finishedOn), style = MaterialTheme.typography.bodySmall, color = p.muted)
                        // Its story: what the plan gave it, and the days it was read on.
                        val story = listOfNotNull(
                            record.plannedDays.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.record_planned, it, digits(it)) },
                            record.daysRead.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.record_read_on, it, digits(it)) },
                        )
                        if (story.isNotEmpty()) {
                            Text(
                                story.joinToString(stringResource(R.string.list_separator)),
                                style = MaterialTheme.typography.bodySmall,
                                color = p.muted,
                                modifier = Modifier.testTag("history-story-$number"),
                            )
                        }
                    }
                    Text(
                        pluralStringResource(R.plurals.completion_days, record.days, digits(record.days)),
                        style = MaterialTheme.typography.labelLarge,
                        color = p.ink,
                    )
                }
                HorizontalDivider(color = p.line)
            }
            // The man given the Book who stands with it through the night: the record's last word.
            item {
                HadithView(
                    Hadith.TwoOnly,
                    p.ink,
                    p.muted,
                    Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 32.dp).testTag("history-hadith"),
                )
            }
        }
    }
}

/** A folded letter, small, with its seal on it: one entry in the record. */
@Composable
private fun SealedEnvelope(wax: AppIcon, size: Dp) {
    val p = LocalPalette.current
    Box(Modifier.size(size * 1.25f, size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size * 1.25f, size * 0.78f)
                .clip(RoundedCornerShape(2.dp))
                .background(p.paper())
                .border(1.dp, p.line, RoundedCornerShape(2.dp)),
        )
        Image(
            painterResource(wax.sealPicture()),
            contentDescription = null,
            colorFilter = if (p.eink) Grey else null,
            modifier = Modifier.size(size * 0.72f),
        )
    }
}

private fun android.view.View.tick() {
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS,
    )
}

/** The record at a glance: a few numbers in Amiri, each with a word under it. No charts. */
@Composable
private fun RecordPanel(r: ReadingRecord) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val figures = listOfNotNull(
        r.khatmas to R.string.record_khatmas,
        r.pages to R.string.record_pages,
        r.daysRead?.let { it to R.string.record_days },
        r.longestStreak?.let { it to R.string.record_streak },
    )
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 16.dp)
            .testTag("record"),
    ) {
        figures.forEach { (n, label) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(digits(n), style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Naskh), color = p.ink)
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelMedium,
                    color = p.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
    HorizontalDivider(color = p.line)
}

/**
 * The reader's own reading, as the record's totals are told: three figures in Amiri, a word
 * under each, and one line on when they read (owner: numbers only, design 1). A figure not
 * known yet is left out, never shown empty. A title ([titled]) only when the screen's own title is
 * another (sealed Khatmas above).
 */
@Composable
private fun ReadingPanel(stats: Stats.View, titled: Boolean, byClock: Boolean = false) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val figures = listOfNotNull(
        stats.daysThisMonth to R.string.reading_fig_days,
        stats.usualPages?.let { it to R.string.reading_fig_pages },
        stats.juzMinutes?.let { it to R.string.reading_fig_juz },
    )
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = if (titled) 16.dp else 8.dp, bottom = 16.dp)
            .testTag("reading"),
    ) {
        if (titled) {
            Text(
                stringResource(R.string.reading_title),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh),
                color = p.ink,
                modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
            )
        }
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            figures.forEachIndexed { i, (n, label) ->
                if (i > 0) {
                    Box(
                        Modifier
                            .padding(vertical = 8.dp)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(p.line),
                    )
                }
                Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(digits(n), style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Naskh), color = p.ink)
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = p.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        val format = dev.rattil.ui.rememberMinuteFormat()
        val mostly = when {
            byClock -> stats.mostlyAround?.let { stringResource(R.string.reading_mostly_around, format(it)) }
            else -> stats.mostlyAfter?.let { stringResource(R.string.reading_mostly_after, stringResource(it.nameRes())) }
        }
        mostly?.let { line ->
            HorizontalDivider(color = p.line, modifier = Modifier.padding(top = 16.dp))
            Text(
                line,
                style = MaterialTheme.typography.bodyLarge,
                color = p.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            )
        }
    }
    HorizontalDivider(color = p.line)
}

/**
 * The letter that waits at the end of the Khatma, as the intro shows it: written to [name] and
 * dated the day the plan finishes. It is read a moment, then folds and the seal is pressed on its
 * blank back, never on its words. E-Ink: open and still, the seal below the words.
 */
@Composable
internal fun LetterPreview(name: String, icon: AppIcon, startDay: Long, finishDay: Long, mushaf: MushafData, ready: Boolean) {
    val p = LocalPalette.current
    val record = CompletedKhatma(startDay, finishDay, name, icon.current)
    if (p.eink) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            OpenLetter(record, number = 1, icon = icon, mushaf = mushaf, ready = ready, sealed = true)
        }
        return
    }
    val view = LocalView.current
    val rise = remember { Animatable(0f) }
    val fold = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        rise.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        delay(2_600) // time to read it
        fold.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
        delay(250)
        press.animateTo(1f, tween(320, easing = FastOutLinearInEasing))
        view.tick()
    }
    Box(Modifier.testTag("intro-letter")) {
        FoldingLetter(record, 1, icon, mushaf, ready, rise.value, fold.value, press.value)
    }
}
