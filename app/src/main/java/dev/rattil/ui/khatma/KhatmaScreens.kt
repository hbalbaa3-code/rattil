package dev.rattil.ui.khatma

import dev.rattil.ui.isolated
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.LinearOutSlowInEasing
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import dev.rattil.model.Hijri
import dev.rattil.model.YearLetters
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import dev.rattil.ui.FitText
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
import dev.rattil.ui.DateText
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.rememberHijriFormat
import dev.rattil.ui.rememberHijriRange
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.linkDecoration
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
// In the dark looks the paper is lifted a little more (design pass: dark grey on near-black
// gave the seal nothing to sit on), and its edge drawn lighter.
private fun Palette.paper(): Color = if (eink) background else lerp(background, if (dark) Color.White else Color(0xFFFFFDF6), if (dark) 0.11f else 0.55f)

private fun Palette.paperEdge(): Color = if (dark && !eink) lerp(line, ink, 0.3f) else line

private val Grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * The whole Quran, read: a letter. A sheet comes up with the blessing, addressed by name if the
 * reader gave one («بارك الله فيكم يا فلان، لقد منّ الله عليكم بختم كتابه الكريم»), and from the
 * second Khatma on, which one this is («وهذه ختمتكم الثانية»). At its foot the colophon is written
 * in as a pen would, «تمّ بحمد الله» and the date; then the sheet folds, slides into an envelope,
 * the flap closes and the seal, in the wax of the chosen icon, is pressed on it.
 * On E-Ink, none of the motion: the sealed envelope, still.
 */
@Composable
fun CompletionScreen(
    completed: List<CompletedKhatma>,
    icon: AppIcon,
    mushaf: MushafData,
    ready: Boolean,
    onNext: () -> Unit,
    onHome: () -> Unit,
    /** The next Khatma of a series, begun as this one was sealed: said here, and no new one offered. */
    next: dev.rattil.model.Khatma? = null,
    day: Long = 0,
) {
    val p = LocalPalette.current
    val record = completed.lastOrNull() ?: return
    // The seal is the summit, with no chores beside it: a copy to a file is kept in Settings
    // (design pass, 11 Dec 2026), and Android's own backup carries the Khatma to a new phone.
    val number = completed.size
    val view = LocalView.current
    val dayFormat = rememberDayFormat()
    val digits = rememberNumberFormat()
    var open by rememberSaveable { mutableStateOf(false) }

    // E-Ink tells the same ceremony as stop-motion (owner, 6 Dec 2026): a few hard frames to each
    // move, about six a second, with rests between, so the screen changes cleanly and never smears.
    val stopMotion = p.eink
    val rise = remember { Animatable(if (stopMotion) 1f else 0f) }
    val write = remember { Animatable(0f) }
    val fold = remember { Animatable(0f) }
    val tuck = remember { Animatable(0f) }
    val close = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    val after = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        view.tick()
        if (stopMotion) {
            delay(700)
            write.frames(4)
            view.tick()
            delay(1_800) // time to read it, signed
            fold.frames(3)
            delay(500)
            tuck.frames(4)
            close.frames(3)
            delay(300)
            // The seal over the flap for one frame, then pressed: two frames weigh more than a glide.
            press.snapTo(0.4f)
            delay(250)
            press.snapTo(1f)
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            delay(500)
            after.snapTo(1f)
            return@LaunchedEffect
        }
        rise.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        delay(900)
        write.animateTo(1f, tween(1500, easing = LinearOutSlowInEasing))
        view.tick()
        delay(2_600) // time to read it, signed
        fold.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
        delay(150)
        tuck.animateTo(1f, tween(1300, easing = FastOutSlowInEasing))
        close.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        delay(120)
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
                OpenLetter(record, number, mushaf, ready)
                TextButton(onClick = { open = false }, modifier = Modifier.heightIn(min = 48.dp).padding(top = 8.dp)) {
                    Text(stringResource(R.string.letter_close), color = p.muted)
                }
            }
            return@Box
        }
        // The letter in the space above the buttons, never under them: in the middle of it, or,
        // when large text makes the letter taller than the space, scrolled (R206-03).
        Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val space = maxHeight
        // What stands under the letter, measured: the envelope makes room for all of it.
        var words by remember { mutableIntStateOf(0) }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = space)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                // Folded away, the letter eases down to the room the words leave it, so the dates are
                // never cut by the buttons (English on a phone, 31 Dec 2026). Open, it keeps its size.
                Modifier.layout { measurable, constraints ->
                    val letter = measurable.measure(constraints)
                    val envelope = envelopeHeight(letterWidth(constraints.maxWidth.toDp())).toPx()
                    val size = 1f + (sealedSize(space.roundToPx(), envelope, words) - 1f) * tuck.value
                    val full = letter.height * size
                    // The flap closed, the empty space around the envelope gives way too, if it must.
                    val tall = full + (sealedHeight(space.roundToPx(), full, envelope * size, words) - full) * close.value
                    layout(letter.width, tall.toInt()) {
                        letter.placeWithLayer(0, ((tall - full) / 2).toInt()) {
                            scaleX = size
                            scaleY = size
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        }
                    }
                },
            ) {
                SealingLetter(record, number, icon, mushaf, ready, rise.value, write.value, fold.value, tuck.value, close.value, press.value)
            }
            Column(
                Modifier
                    .onSizeChanged { words = it.height }
                    .padding(top = 18.dp)
                    .graphicsLayer {
                        alpha = after.value
                        translationY = (1f - after.value) * 14.dp.toPx()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.completion_title), style = MaterialTheme.typography.headlineMedium, color = p.ink, textAlign = TextAlign.Center)
                Text(stringResource(R.string.completion_blessing), style = MaterialTheme.typography.bodyLarge, color = p.ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                DateText(
                    khatmaDates(record.startedOn, record.finishedOn),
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
                    modifier = Modifier.testTag("completion-days"),
                )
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
            // With the buttons, always in sight, however long the letter (tester, build 218: with an
            // intention written it fell below the screen's edge).
            TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("letter-read")) {
                Text(stringResource(R.string.letter_read), color = p.accent, textDecoration = linkDecoration())
            }
            // The first of two Khatmas (or of Ramadan's) sealed: the next is already set and named,
            // and Home is the way on (tester 218 #73: only a new Khatma was offered).
            val following = next?.takeIf { it.series != null }
            if (following != null) {
                val series = following.series!!
                Text(
                    stringResource(
                        if (following.planStart > day) R.string.completion_next_tomorrow else R.string.completion_next_today,
                        digits(series.number),
                        digits(series.total),
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = p.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 12.dp).testTag("completion-next-series"),
                )
                PrimaryButton(stringResource(R.string.home), onClick = onHome, modifier = Modifier.fillMaxWidth())
            } else {
                PrimaryButton(stringResource(R.string.completion_next), onClick = onNext, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = onHome, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.home), color = p.muted)
                }
            }
        }
        }
    }
}

/** Steps a move through [count] hard frames, one every [frameMs] (E-Ink's stop-motion). */
private suspend fun Animatable<Float, *>.frames(count: Int, frameMs: Long = 170) {
    for (i in 1..count) {
        snapTo(i / count.toFloat())
        delay(frameMs)
    }
}

/**
 * The sealed envelope's size, 1 its own: smaller only when the [words] under it and the [envelope]
 * with a little air do not both fit in [space], and never under [SEALED_LEAST] (then the screen
 * scrolls, as with the largest text). In pixels.
 */
internal fun sealedSize(space: Int, envelope: Float, words: Int): Float =
    if (envelope <= 0f) 1f else ((space - words) / (envelope * AIR)).coerceIn(SEALED_LEAST, 1f)

/**
 * The height kept for the sealed letter, [letter] tall in all: what the [words] leave of [space],
 * down to the [envelope] and a little air around it.
 */
internal fun sealedHeight(space: Int, letter: Float, envelope: Float, words: Int): Float =
    (space - words).toFloat().coerceIn(minOf(envelope * AIR, letter), letter)

private const val SEALED_LEAST = 0.5f

/** The envelope and the least air above and below it. */
private const val AIR = 1.14f

/** The letter's width on a screen [room] wide. */
private fun letterWidth(room: Dp): Dp = min(room * 0.84f, 380.dp)

/** The envelope's height for a letter [width] wide: a little more than the usual letter folded. */
private fun envelopeHeight(width: Dp): Dp = width * LETTER_RATIO / 2 * 1.14f

/** A letter is this much taller than it is wide. */
private const val LETTER_RATIO = 1.3f

/**
 * The sheet's height for [width]: its usual shape, or taller when the words at the reader's own
 * text size need it, as tall as they need: large text stays large, never set smaller to fit
 * (audit, 14 Dec 2026; R206-03: at 200 % it was still drawn at 9.6 to 12.8 sp). [need] is what the
 * sheet last asked for, 0 until it has.
 */
private fun letterHeight(width: Dp, need: Dp): Dp = max(width * LETTER_RATIO, need)

/**
 * The letter's journey, each move a 0..1 progress: it rises ([rise]), its colophon is written in
 * ([write]), its lower half folds up over the upper one ([fold]: the written side until upright,
 * then the blank back), it slides into an envelope ([tuck]), the flap closes over it ([close]) and
 * the seal comes down onto the flap ([press]). Opened again, the seal breaks ([crack]) and the
 * moves run back. The seal is never on the paper, so never on the words.
 */
@Composable
private fun SealingLetter(
    record: CompletedKhatma,
    number: Int,
    icon: AppIcon,
    mushaf: MushafData,
    ready: Boolean,
    rise: Float,
    write: Float,
    fold: Float,
    tuck: Float,
    close: Float,
    press: Float,
    crack: Float = 0f,
) {
    val p = LocalPalette.current
    // Its usual shape, or as tall as its words need at the reader's text size (the screens it is
    // on scroll): its words are never set smaller to fit (R206-03).
    var need by remember(record, number) { mutableStateOf(0.dp) }
    val onNeed: (Dp) -> Unit = { d -> need = d }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val width = letterWidth(maxWidth)
        val height = letterHeight(width, need)
        val half = height / 2
        val angle = 180f * fold
        // Once folded, the letter is half as tall: it settles to stay centred.
        val settle = (half / 2) * fold
        // The envelope: a little wider than the letter, a little taller than the usual letter folded.
        // It keeps its shape whatever the text size; a taller letter (large text), its blank back
        // up by now, is folded down to the envelope's height as it lifts to go in.
        val envW = width * 1.1f
        val envH = envelopeHeight(width)
        val folded = (width * LETTER_RATIO / 2) / half
        val envTop = (height - envH) / 2
        val apex = envH * 0.56f
        // The envelope comes while the folded letter lifts out of its way, then the letter goes in.
        val come = (tuck / 0.35f).coerceIn(0f, 1f)
        val lift = if (tuck < 0.35f) come else 1f - ((tuck - 0.35f) / 0.65f).coerceIn(0f, 1f)
        val flapAngle = 180f * (1f - close)
        Box(Modifier.size(envW, height)) {
            @Composable
            fun Flap() = Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = envTop)
                    .size(envW, apex)
                    .graphicsLayer {
                        alpha = come
                        translationY = (1f - come) * 24.dp.toPx()
                        rotationX = flapAngle
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        cameraDistance = 16f * density
                    }
                    .drawBehind { envelopeFlap(p.envelope(0.02f), p.line) },
            )
            // Open, the flap stands up behind the letter; closing, it comes down over the front.
            if (tuck > 0f && flapAngle > 90f) Flap()
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .size(width, height)
                    .graphicsLayer {
                        alpha = rise
                        translationY = (1f - rise) * 40.dp.toPx() + settle.toPx() - lift * envH.toPx() * 0.8f
                        // About the middle of the folded half, which is where the envelope waits.
                        scaleY = 1f + (folded - 1f) * come
                        transformOrigin = TransformOrigin(0.5f, 0.25f)
                    },
            ) {
                // Upper half: always the written side, laid out at full size and cut at the fold.
                Box(Modifier.size(width, half).clipToBounds()) {
                    LetterSheet(record, number, mushaf, ready, Modifier.fullSheet(width, height), write, onNeed)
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
                        LetterSheet(record, number, mushaf, ready, Modifier.fullSheet(width, height).offset(y = -half), write, onNeed)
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
            }
            if (tuck > 0f) {
                // The envelope's front: the letter goes in behind it.
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = envTop)
                        .size(envW, envH)
                        .graphicsLayer {
                            alpha = come
                            translationY = (1f - come) * 24.dp.toPx()
                        }
                        .then(if (p.eink) Modifier else Modifier.shadow(6.dp, RoundedCornerShape(3.dp)))
                        .drawBehind { envelopeFront(p.envelope(0.05f), p.paperEdge()) }
                        .testTag("letter-envelope"),
                )
                if (flapAngle <= 90f) Flap()
            }
            // The seal, pressed onto the flap's point; opened again, it breaks in two.
            if (press > 0f) {
                val seal = width * 0.32f
                val picture = painterResource(record.wax(icon).sealPicture())
                val filter = if (p.eink) Grey else null
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = envTop + apex - seal / 2)
                        .size(seal)
                        .testTag("letter-seal"),
                ) {
                    if (crack == 0f) {
                        Image(
                            picture,
                            contentDescription = stringResource(R.string.letter_seal),
                            colorFilter = filter,
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                val s = 1.9f - 0.9f * press
                                scaleX = s
                                scaleY = s
                                alpha = press
                            },
                        )
                    } else {
                        for (side in listOf(-1f, 1f)) {
                            Image(
                                picture,
                                contentDescription = null,
                                colorFilter = filter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationX = side * crack * seal.toPx() * 0.4f
                                        translationY = crack * seal.toPx() * 0.25f
                                        rotationZ = side * 16f * crack
                                        alpha = 1f - crack
                                    }
                                    .drawWithContent {
                                        val mid = size.width / 2
                                        if (side < 0f) clipRect(right = mid) { this@drawWithContent.drawContent() } else clipRect(left = mid) { this@drawWithContent.drawContent() }
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The envelope's paper: the letter's, a shade deeper so the two read apart. */
private fun Palette.envelope(deeper: Float): Color = if (eink) background else lerp(paper(), ink, deeper)

/** The envelope's front: its paper, edge and the two seams that meet under the flap. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.envelopeFront(fill: Color, line: Color) {
    drawRect(fill)
    val stroke = 1.dp.toPx()
    drawRect(line, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
    val meet = androidx.compose.ui.geometry.Offset(size.width / 2, size.height * 0.58f)
    drawLine(line, androidx.compose.ui.geometry.Offset(0f, size.height), meet, stroke)
    drawLine(line, androidx.compose.ui.geometry.Offset(size.width, size.height), meet, stroke)
}

/** The flap: a triangle hanging from the envelope's top edge. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.envelopeFlap(fill: Color, line: Color) {
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(0f, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width / 2, size.height)
        close()
    }
    drawPath(path, fill)
    drawPath(path, line, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
}

/**
 * The whole sheet at its full size inside half of it: a half box would otherwise squeeze it to
 * half its height. It hangs from the top, so each half shows its own part of the letter.
 */
private fun Modifier.fullSheet(width: Dp, height: Dp): Modifier =
    wrapContentSize(Alignment.TopCenter, unbounded = true).size(width, height)

/** The letter unfolded, as written: to read again. */
@Composable
private fun OpenLetter(record: CompletedKhatma, number: Int, mushaf: MushafData, ready: Boolean) {
    // Flat on a page that scrolls, it is as tall as its words need at the reader's text size.
    var need by remember(record, number) { mutableStateOf(0.dp) }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val width = min(maxWidth * 0.84f, 380.dp)
        LetterSheet(record, number, mushaf, ready, Modifier.size(width, letterHeight(width, need)), onNeed = { need = it })
    }
    LetterHadith(record, Modifier.padding(top = 20.dp))
    Spacer(Modifier.height(36.dp))
}

/**
 * Under the opened letter, never on the paper (it is full, and keeps its one verse): deeds are
 * by their intention (al-Bukhari 6689) when the reader wrote the intention they began with;
 * otherwise, the people of the Quran are Allah's own people (Ibn Majah 215).
 */
@Composable
private fun LetterHadith(record: CompletedKhatma, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    HadithView(
        if (record.intention.isNotBlank()) Hadith.Intention else Hadith.People,
        p.ink,
        p.muted,
        modifier.widthIn(max = 380.dp).fillMaxWidth().padding(horizontal = 24.dp).testTag("letter-hadith"),
    )
}

/**
 * The written side: the blessing, which Khatma this is, the verse of the Book, the days it took,
 * and at its foot the colophon, as at the end of a copied Mushaf: «تمّ بحمد الله» and the date,
 * Hijri (the Gregorian dates are in the line above it). [colophon] writes it in from where the line begins (0..1).
 */
@Composable
private fun LetterSheet(
    record: CompletedKhatma,
    number: Int,
    mushaf: MushafData,
    ready: Boolean,
    modifier: Modifier,
    colophon: Float = 1f,
    onNeed: ((Dp) -> Unit)? = null,
) {
    val p = LocalPalette.current
    val dayFormat = rememberDayFormat()
    val hijri = rememberHijriFormat()
    val digits = rememberNumberFormat()
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ordinal = when {
        number < 2 -> null
        isArabicUi() -> Ordinals.arabicFeminine(number)?.let { stringResource(R.string.letter_number, it) }
            ?: stringResource(R.string.letter_number_n, digits(number))
        else -> stringResource(R.string.letter_number, Ordinals.english(number))
    }
    val shape = RoundedCornerShape(if (p.eink) 0.dp else 3.dp)
    Box(
        modifier
            .then(if (p.eink) Modifier else Modifier.shadow(6.dp, shape))
            .clip(shape)
            .background(p.paper())
            .border(1.dp, p.line, shape)
            .padding(horizontal = 26.dp, vertical = 24.dp)
            .testTag("letter"),
    ) {
        // Large text (up to 200 %) must still fit the paper, signature and all: the sheet is told the
        // height its words need and grows to it. Its words are never set smaller (R206-03).
        NaturalHeight(onNatural = onNeed?.let { tell -> { px: Int -> tell(with(density) { px.toDp() } + 48.dp) } }) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Text(
            if (record.name.isNotBlank()) stringResource(R.string.letter_blessing_named, record.name.isolated()) else stringResource(R.string.letter_blessing),
            // The English blessing is twice as long as the Arabic: a size down, so the sheet holds it.
            style = if (isArabicUi()) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
            color = p.ink,
            textAlign = TextAlign.Center,
        )
        if (ordinal != null) {
            Spacer(Modifier.height(12.dp))
            Text(ordinal, style = MaterialTheme.typography.titleMedium, color = p.ink, textAlign = TextAlign.Center)
        }
        // The intention it was begun with, in the reader's own words (optional; owner, 7 Dec 2026).
        if (record.intention.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.letter_intention), style = MaterialTheme.typography.bodySmall, color = p.muted, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.letter_intention_quote, record.intention.isolated()),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh),
                color = if (p.eink) p.ink else p.accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("letter-intention"),
            )
        }
        Spacer(Modifier.weight(1f))
        if (ready) {
            QuranLineView(mushaf, QuranLines.blessed, p.ink, Modifier.fillMaxWidth().height(44.dp), textSize = 22.dp)
            Text(
                stringResource(R.string.letter_verse_ref),
                style = MaterialTheme.typography.bodySmall,
                color = p.muted,
            )
        }
        Spacer(Modifier.weight(1f))
        DateText(
            khatmaDates(record.startedOn, record.finishedOn) + stringResource(R.string.list_separator) +
                pluralStringResource(R.plurals.completion_days, record.days, digits(record.days)),
            style = MaterialTheme.typography.bodySmall,
            color = p.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        // The colophon, written in as a pen would, from where the line begins.
        Column(
            Modifier
                .fillMaxWidth()
                .drawWithContent {
                    when {
                        colophon >= 1f -> drawContent()
                        colophon <= 0f -> Unit
                        rtl -> clipRect(left = size.width * (1f - colophon)) { this@drawWithContent.drawContent() }
                        else -> clipRect(right = size.width * colophon) { this@drawWithContent.drawContent() }
                    }
                }
                .testTag("letter-colophon"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalDivider(Modifier.width(64.dp), color = p.line)
            Spacer(Modifier.height(10.dp))
            if (isArabicUi()) {
                // Signed in the letter's own hand (owner, 1 Dec 2026): «تمّ بحمد الله» as large as the
                // blessing, the Hijri date under it; the Gregorian dates are in the line above.
                Text(stringResource(R.string.letter_colophon), style = MaterialTheme.typography.headlineSmall, color = p.ink, textAlign = TextAlign.Center)
                Text(
                    hijri(record.finishedOn),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = Naskh, fontWeight = FontWeight.Normal),
                    color = if (p.eink) p.ink else p.ink.copy(alpha = 0.8f),
                )
            } else {
                // As in Arabic, the Hijri date alone: the Gregorian one is already in the line above,
                // and a third line ran off the paper's foot (bot, en, the letter signed).
                // Centred when it wraps, as all else on the letter (tester, build 218: "Allah" alone on the left).
                Text(stringResource(R.string.letter_colophon), style = MaterialTheme.typography.titleLarge.copy(fontFamily = Naskh), color = p.ink, textAlign = TextAlign.Center)
                Text(hijri(record.finishedOn), style = MaterialTheme.typography.labelMedium, color = p.muted, textAlign = TextAlign.Center)
            }
        }
    }
        }
    }
}

/**
 * Lays out [content] at the phone's own text size, and tells [onNatural] the height it needs at
 * that size, so its box can grow to it. Never a smaller size to fit (R206-03). Measured once per
 * width and text size, not every frame.
 */
@Composable
private fun NaturalHeight(onNatural: ((Int) -> Unit)? = null, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val told = remember { floatArrayOf(-1f, -1f) } // width, phone scale
    SubcomposeLayout { c ->
        if (onNatural != null && (told[0] != c.maxWidth.toFloat() || told[1] != density.fontScale)) {
            val natural = subcompose("probe") { content() }.first()
                .measure(c.copy(minHeight = 0, maxHeight = Constraints.Infinity)).height
            onNatural(natural)
            told[0] = c.maxWidth.toFloat(); told[1] = density.fontScale
        }
        val placeable = subcompose("sheet") { content() }.first().measure(c)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/**
 * A completed Khatma's letter, opened again from the record: the sealed envelope, its seal breaks,
 * the flap opens and the letter comes out and unfolds. E-Ink: the letter, open and still.
 */
@Composable
fun LetterScreen(completed: List<CompletedKhatma>, number: Int, icon: AppIcon, mushaf: MushafData, ready: Boolean, onBack: () -> Unit) {
    val record = completed.getOrNull(number - 1) ?: return
    val digits = rememberNumberFormat()
    val p = LocalPalette.current
    val view = LocalView.current
    val crack = remember { Animatable(if (p.eink) 1f else 0f) }
    val close = remember { Animatable(if (p.eink) 0f else 1f) }
    val tuck = remember { Animatable(if (p.eink) 0f else 1f) }
    val fold = remember { Animatable(if (p.eink) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (p.eink) return@LaunchedEffect
        delay(500)
        view.tick()
        crack.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        close.animateTo(0f, tween(600, easing = FastOutSlowInEasing))
        tuck.animateTo(0f, tween(1200, easing = FastOutSlowInEasing))
        fold.animateTo(0f, tween(900, easing = FastOutSlowInEasing))
    }
    Column(Modifier.fillMaxSize().testTag("letter-screen")) {
        TopBar(stringResource(R.string.completion_number, digits(number)), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(20.dp))
            SealingLetter(record, number, icon, mushaf, ready, 1f, 1f, fold.value, tuck.value, close.value, 1f, crack.value)
            // Comes in as the letter finishes unfolding.
            LetterHadith(record, Modifier.padding(top = 20.dp).graphicsLayer { alpha = 1f - fold.value })
            Spacer(Modifier.height(36.dp))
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
    /** Hijri years that have ended with some reading, newest first: each has its letter. */
    years: List<Int> = emptyList(),
    onYear: (Int) -> Unit = {},
) {
    val p = LocalPalette.current
    val dayFormat = rememberDayFormat()
    val hijriRange = rememberHijriRange()
    val digits = rememberNumberFormat()
    Column(Modifier.fillMaxSize().testTag("history")) {
        TopBar(stringResource(if (completed.isEmpty()) R.string.reading_title else R.string.history_title), onBack)
        // The list runs under the navigation bar and ends above it: the hadith's source was hidden
        // under the bar on the owner's A56 (7 Dec 2026).
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
            readingRecord(completed)?.let { r ->
                item { RecordPanel(r) }
            }
            // The reader's own reading, quietly: the days, and how they read.
            if (stats != null && !stats.empty) {
                item { ReadingPanel(stats, titled = completed.isNotEmpty(), byClock = byClock) }
            }
            // The letter of each Hijri year that has ended (owner, 7 Dec 2026), newest first.
            if (years.isNotEmpty()) {
                item { Spacer(Modifier.height(8.dp)) }
                items(years) { year -> YearRow(year, digits) { onYear(year) } }
            }
            // The sealed letters on a shelf, two to a row, newest first (design pass, 6 Dec 2026):
            // the app's most beautiful object, larger than a list's thumbnail.
            item { Spacer(Modifier.height(8.dp)) }
            itemsIndexed(completed.reversed().chunked(2)) { row, pair ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // The only letter sits in the middle, not on one side of an empty shelf.
                    val alone = completed.size == 1
                    if (alone) Spacer(Modifier.weight(0.5f))
                    pair.forEachIndexed { j, record ->
                        val number = completed.size - (row * 2 + j)
                        ShelfLetter(record, number, icon, dayFormat, hijriRange, digits, onOpen, Modifier.weight(1f))
                    }
                    if (alone) Spacer(Modifier.weight(0.5f)) else if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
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

/** A year's letter on the record: one quiet row. */
@Composable
private fun YearRow(year: Int, digits: (Int) -> String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.clickable(onClick = onClick).testTag("history-year-$year")) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.year_letter_row, digits(year)), style = MaterialTheme.typography.bodyLarge, color = p.ink, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.muted)
        }
        HorizontalDivider(color = p.line)
    }
}

/**
 * The letter of Hijri year [year] (owner, 7 Dec 2026): what the year held, numbers only, as the
 * record tells them, on the letter's paper. Every figure comes from the logs (YearLetters.of).
 */
@Composable
fun YearLetterScreen(year: YearLetters.Year?, hijriYear: Int, name: String, onBack: () -> Unit) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val arabic = isArabicUi()
    Column(Modifier.fillMaxSize().testTag("year-letter")) {
        TopBar(stringResource(R.string.year_letter_heading), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
        ) {
            val shape = RoundedCornerShape(if (p.eink) 0.dp else 3.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (p.eink) Modifier else Modifier.shadow(6.dp, shape))
                    .clip(shape)
                    .background(p.paper())
                    .border(1.dp, p.line, shape)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.year_letter_title, digits(hijriYear)),
                    style = MaterialTheme.typography.headlineMedium,
                    color = p.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    if (name.isNotBlank()) stringResource(R.string.year_letter_named, name.isolated()) else stringResource(R.string.year_letter_unnamed),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh),
                    color = p.ink,
                    textAlign = TextAlign.Center,
                )
                if (year != null) {
                    Spacer(Modifier.height(24.dp))
                    HorizontalDivider(Modifier.width(64.dp), color = p.line)
                    Spacer(Modifier.height(24.dp))
                    val figures = listOfNotNull(
                        year.khatmas.takeIf { it > 0 }?.let { it to R.plurals.record_khatmas },
                        year.daysRead to R.plurals.record_days,
                        year.longestRun to R.string.record_streak,
                        year.pages to R.plurals.record_pages,
                    )
                    // Two to a row: every word under a figure has room, at any text size.
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        figures.chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { (n, label) ->
                                    Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        FitText(digits(n), MaterialTheme.typography.headlineMedium.copy(fontFamily = Naskh), p.ink)
                                        Text(figureWord(label, n), style = MaterialTheme.typography.labelMedium, color = p.muted, textAlign = TextAlign.Center)
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    year.dearestMonth?.let { m ->
                        Spacer(Modifier.height(24.dp))
                        Text(
                            stringResource(R.string.year_letter_month, (if (arabic) Hijri.arabicMonths else Hijri.englishMonths)[m - 1]),
                            style = MaterialTheme.typography.bodyLarge,
                            color = p.ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("year-letter-month"),
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                HorizontalDivider(Modifier.width(64.dp), color = p.line)
                Spacer(Modifier.height(10.dp))
                // A year's own closing: a year may hold no sealed Khatma (tester, build 218).
                Text(stringResource(R.string.year_letter_colophon), style = MaterialTheme.typography.titleLarge.copy(fontFamily = Naskh), color = p.ink, textAlign = TextAlign.Center)
            }
        }
    }
}

/** One sealed letter on the record's shelf: the envelope, its number, its days and its story. */
@Composable
private fun ShelfLetter(
    record: CompletedKhatma,
    number: Int,
    icon: AppIcon,
    dayFormat: (Long) -> String,
    hijriRange: (Long, Long) -> Pair<String, String>?,
    digits: (Int) -> String,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onOpen(number) }
            .padding(vertical = 12.dp, horizontal = 4.dp)
            .testTag("history-letter-$number"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            SealedEnvelope(record.wax(icon), size = min(maxWidth / 1.3f, 120.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.completion_number, digits(number)), style = MaterialTheme.typography.titleLarge, color = p.ink, textAlign = TextAlign.Center)
        // The days it took, and nothing more (owner, 13 Dec 2026: «أنهيتها في ٤٠ يومًا»; simple).
        Text(
            pluralStringResource(R.plurals.record_took, record.days, digits(record.days)),
            style = MaterialTheme.typography.labelLarge,
            color = p.accent,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        // One date on the shelf, the day it was sealed (owner, 8 Dec 2026: four lines of small grey
        // dates under every letter): in Arabic the Hijri one, as written in the letter's colophon;
        // in English the Gregorian. The whole span, in both calendars, is in the letter itself.
        val arabic = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language == "ar"
        val sealed = (if (arabic) hijriRange(record.finishedOn, record.finishedOn)?.second else null) ?: dayFormat(record.finishedOn)
        Text(
            sealed.breakable(),
            style = MaterialTheme.typography.bodyMedium,
            color = p.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("history-dates-$number"),
        )
    }
}

/** A small sealed envelope: one entry in the record. */
@Composable
private fun SealedEnvelope(wax: AppIcon, size: Dp) {
    val p = LocalPalette.current
    Box(Modifier.size(size * 1.3f, size), contentAlignment = Alignment.TopCenter) {
        val envH = size * 0.8f
        Box(
            Modifier
                .offset(y = size * 0.1f)
                .size(size * 1.3f, envH)
                .drawBehind {
                    envelopeFront(p.envelope(0.05f), p.paperEdge())
                    val flapH = this.size.height * 0.56f
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(0f, 0f)
                        lineTo(this@drawBehind.size.width, 0f)
                        lineTo(this@drawBehind.size.width / 2, flapH)
                        close()
                    }
                    drawPath(path, p.envelope(0.02f))
                    drawPath(path, p.line, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                },
        )
        Image(
            painterResource(wax.sealPicture()),
            contentDescription = null,
            colorFilter = if (p.eink) Grey else null,
            modifier = Modifier
                .offset(y = size * 0.1f + envH * 0.56f - size * 0.24f)
                .size(size * 0.48f),
        )
    }
}

private fun android.view.View.tick() {
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS,
    )
}

/**
 * The word under a figure: a count's own form where the word is counted («١ ختمة», "1 Khatma",
 * never "1 Khatmas"; audit of build 205), else the plain label (the longest streak).
 */
@Composable
private fun figureWord(label: Int, n: Int): String =
    if (LocalContext.current.resources.getResourceTypeName(label) == "plurals") pluralStringResource(label, n)
    else stringResource(label)

/** The record at a glance: a few numbers in Amiri, each with a word under it. No charts. */
@Composable
private fun RecordPanel(r: ReadingRecord) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val figures = listOfNotNull(
        r.khatmas to R.plurals.record_khatmas,
        r.pages to R.plurals.record_pages,
        r.daysRead?.let { it to R.plurals.record_days },
        r.longestStreak?.let { it to R.string.record_streak },
    )
    // Four in a row at the usual size; at large text two rows of two, so every word under a
    // figure has room and no number is ever broken.
    val perRow = if (LocalDensity.current.fontScale > 1.15f) 2 else 4
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 16.dp)
            .testTag("record"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        figures.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (n, label) ->
                    Column(Modifier.weight(1f).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        FitText(digits(n), MaterialTheme.typography.headlineMedium.copy(fontFamily = Naskh), p.ink)
                        Text(
                            figureWord(label, n),
                            style = MaterialTheme.typography.labelMedium,
                            color = p.muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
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
    // Each label agrees with its number (tester, build 218: «٥ دقيقة» for «٥ دقائق»).
    val figures = listOfNotNull(
        stats.daysThisMonth to stringResource(R.string.reading_fig_days),
        stats.usualPages?.let { it to pluralStringResource(R.plurals.reading_fig_pages_n, it) },
        stats.juzMinutes?.let { it to pluralStringResource(R.plurals.reading_fig_juz_n, it) },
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
                    FitText(digits(n), MaterialTheme.typography.titleLarge.copy(fontFamily = Naskh), p.ink)
                    Text(
                        label,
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
 * signed the day the plan finishes. It is read a moment, then folds, goes into its envelope and
 * is sealed. E-Ink: the letter, open and still.
 */
@Composable
internal fun LetterPreview(name: String, icon: AppIcon, startDay: Long, finishDay: Long, mushaf: MushafData, ready: Boolean) {
    val p = LocalPalette.current
    val record = CompletedKhatma(startDay, finishDay, name, icon.current)
    if (p.eink) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            OpenLetter(record, number = 1, mushaf = mushaf, ready = ready)
        }
        return
    }
    val view = LocalView.current
    val rise = remember { Animatable(0f) }
    val write = remember { Animatable(0f) }
    val fold = remember { Animatable(0f) }
    val tuck = remember { Animatable(0f) }
    val close = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        rise.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        delay(400)
        write.animateTo(1f, tween(1400, easing = LinearOutSlowInEasing))
        view.tick()
        delay(1_800) // time to read it
        fold.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
        delay(150)
        tuck.animateTo(1f, tween(1200, easing = FastOutSlowInEasing))
        close.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        delay(100)
        press.animateTo(1f, tween(320, easing = FastOutLinearInEasing))
        view.tick()
    }
    Box(Modifier.testTag("intro-letter")) {
        SealingLetter(record, 1, icon, mushaf, ready, rise.value, write.value, fold.value, tuck.value, close.value, press.value)
    }
}

/**
 * A date that may wrap between its parts in a narrow column: a number stays with the word after
 * it («٧ ديسمبر», "1448 AH"), anything else may go to the next line, and no word or number is
 * ever split (A56, 7 Dec 2026: a date kept whole on one line broke as "144 / 8 AH").
 */
internal fun String.breakable(): String = replace('\u00A0', ' ').replace(Regex("(?<=[0-9\u0660-\u0669]) (?=\\p{L})"), "\u00A0")

/**
 * The days a Khatma took, as its letter keeps them: each date whole with its year on one
 * line wherever it fits ([DateText]), and one date when it was begun and sealed on the same day (tester, build 218:
 * "Thursday 24 December to Thursday 24 December", the year left off the end).
 */
@Composable
private fun khatmaDates(start: Long, end: Long): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0] ?: java.util.Locale.getDefault()
    val format = remember(locale) {
        java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale).withDecimalStyle(java.time.format.DecimalStyle.of(locale))
    }
    fun whole(day: Long) = format.format(java.time.LocalDate.ofEpochDay(day)).replace(' ', '\u00A0')
    return if (start == end) whole(end) else stringResource(R.string.completion_dates, whole(start), whole(end))
}
