package dev.rattil.meaning

import dev.rattil.ui.wordsDirection
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.data.QuranIndex
import dev.rattil.ui.FitText
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** The ayah whose meaning is open, and whether the sheet sits at the top (the ayah is below). */
data class MeaningAt(val surah: Int, val ayah: Int, val atTop: Boolean)

/**
 * The meaning of one ayah, over the half of the page away from it: the ayah stays in sight, lit.
 * Sideways to the next or previous ayah (as the pages turn: towards the left is on); towards the
 * screen's edge, the ✕, Back or a tap on the page close it. Nothing turns, nothing is counted.
 */
@Composable
fun MeaningSheet(
    at: MeaningAt,
    text: MeaningText,
    index: QuranIndex,
    onMove: (MeaningAt) -> Unit,
    onClose: () -> Unit,
    /** Whether the ribbon of where the reader stopped is on this ayah (model/Ribbon.kt). */
    ribbonOn: Boolean = false,
    /** «توقفتُ هنا»: puts the ribbon on this ayah, or takes it off. */
    onRibbon: () -> Unit = {},
) {
    val p = LocalPalette.current
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    val surah = index.surah(at.surah)
    val count: (Int) -> Int = { index.surah(it).ayat }
    val next = AyahOrder.next(at.surah, at.ayah, count)
    val previous = AyahOrder.previous(at.surah, at.ayah, count)
    val onMoveNow by rememberUpdatedState(onMove)
    val atNow by rememberUpdatedState(at)
    // Read at the moment of the gesture: the drag handler outlives the ayah it was set up on.
    fun move(forward: Boolean) {
        val a = atNow
        val to = if (forward) AyahOrder.next(a.surah, a.ayah, count) else AyahOrder.previous(a.surah, a.ayah, count)
        if (to != null) onMoveNow(a.copy(surah = to.first, ayah = to.second))
    }
    val close by rememberUpdatedState(onClose)
    val where = stringResource(R.string.meaning_where, if (arabic) surah.ar else surah.en, at.ayah)
    val nextLabel = stringResource(R.string.meaning_next)
    val previousLabel = stringResource(R.string.meaning_previous)
    val closeLabel = stringResource(R.string.meaning_close)
    val shape = RoundedCornerShape(if (p.eink) 4.dp else 20.dp)
    val scroll = rememberScrollState()
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        // On its side the sheet is short: the ribbon's button goes beside the ayah's name, so the
        // tafsir keeps its lines. At large text it may take the whole half of the page.
        val low = maxWidth > maxHeight
        val share = if (!low && LocalDensity.current.fontScale > 1.3f) 0.5f else 0.46f
        Column(
            Modifier
                .align(if (at.atTop) Alignment.TopCenter else Alignment.BottomCenter)
                .padding(12.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight * share)
                .then(if (p.eink) Modifier else Modifier.shadow(10.dp, shape, spotColor = Color.Black.copy(alpha = 0.25f)))
                .clip(shape)
                .background(p.surface)
                .then(if (p.eink) Modifier.border(1.dp, p.ink, shape) else Modifier)
                // Sideways: the next ayah or the one before (a reader of Arabic moves on leftwards).
                .pointerInput(Unit) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onDragEnd = {
                            val far = 56.dp.toPx()
                            if (dx > far) move(forward = true) else if (dx < -far) move(forward = false)
                        },
                    ) { change, amount ->
                        change.consume()
                        dx += amount
                    }
                }
                .semantics {
                    customActions = listOfNotNull(
                        next?.let { CustomAccessibilityAction(nextLabel) { move(forward = true); true } },
                        previous?.let { CustomAccessibilityAction(previousLabel) { move(forward = false); true } },
                        CustomAccessibilityAction(closeLabel) { close(); true },
                    )
                }
                .testTag("meaning-sheet"),
        ) {
            // The head: where this is, and ✕. Pulled towards the screen's edge, the sheet goes.
            Row(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(at.atTop) {
                        var dy = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dy = 0f },
                            onDragEnd = {
                                val far = 48.dp.toPx()
                                if (if (at.atTop) dy < -far else dy > far) close()
                            },
                        ) { change, amount ->
                            change.consume()
                            dy += amount
                        }
                    }
                    .padding(start = 20.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FitText(
                    where,
                    surah = surah,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = p.accent,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (low) RibbonButton(ribbonOn, onRibbon)
                IconButton(onClick = onClose, modifier = Modifier.testTag("meaning-close")) {
                    Icon(Icons.Filled.Close, contentDescription = closeLabel, tint = p.muted, modifier = Modifier.size(22.dp))
                }
            }
            // The tafsir itself, as the Complex wrote it: Arabic, right to left, in Naskh. Where an
            // ayah's is missing, the app's own line says so in the app's direction (in English its
            // full stop at the end; ui/Direction.kt).
            // The whole passage where one sentence runs over several ayat; the ayat it quotes in the
            // Complex's own Quran font.
            val assets = LocalContext.current.assets
            val quran = remember(assets) { FontFamily(Font(Meaning.QURAN_FONT, assets)) }
            val tafsir = remember(text, at.surah, at.ayah) {
                text.pieces(at.surah, at.ayah)?.let { pieces ->
                    buildAnnotatedString {
                        for (piece in pieces) {
                            if (piece.quran) withStyle(SpanStyle(fontFamily = quran)) { append(piece.text) } else append(piece.text)
                        }
                    }
                }
            }
            // From the passage's start; an ayah too far down it to be seen from there is brought up.
            LaunchedEffect(at.surah, at.ayah) {
                val (start, end) = text.place(at.surah, at.ayah)
                val lines = snapshotFlow { laid.takeIf { scroll.viewportSize > 0 && (tafsir == null || it?.layoutInput?.text == tafsir) } }
                    .filterNotNull().first()
                val far = tafsir != null && start > 0 && lines.getLineBottom(lines.getLineForOffset(end - 1)) > scroll.viewportSize
                scroll.scrollTo(if (far) lines.getLineTop(lines.getLineForOffset(start)).toInt() else 0)
            }
            val words = wordsDirection(LocalLayoutDirection.current)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    tafsir ?: AnnotatedString(stringResource(R.string.meaning_none)),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = Naskh,
                        fontWeight = FontWeight.Normal,
                        fontSize = 20.sp,
                        lineHeight = 36.sp,
                        textDirection = if (tafsir != null) TextDirection.Rtl else words,
                    ),
                    color = p.ink,
                    textAlign = TextAlign.Start,
                    onTextLayout = { laid = it },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(scroll)
                        .padding(horizontal = 20.dp)
                        .testTag("meaning-text"),
                )
            }
            if (low) Spacer(Modifier.height(8.dp)) else RibbonButton(ribbonOn, onRibbon, Modifier.padding(horizontal = 8.dp))
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(18.dp).height(1.dp).background(p.line))
                Text(
                    stringResource(R.string.meaning_credit),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted,
                    modifier = Modifier.weight(1f).testTag("meaning-credit"),
                )
            }
        }
    }
}

/**
 * «توقفتُ هنا»: a small ribbon and its words. Outlined until this ayah has the ribbon; then filled,
 * and the button takes it off.
 */
@Composable
private fun RibbonButton(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Row(
        modifier
            .clip(RoundedCornerShape(if (p.eink) 4.dp else 12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp)
            .testTag(if (on) "ribbon-remove" else "ribbon-set"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(width = 11.dp, height = 16.dp)) {
            val line = 1.5.dp.toPx()
            val i = line / 2f
            val ribbon = Path().apply {
                moveTo(i, i)
                lineTo(size.width - i, i)
                lineTo(size.width - i, size.height - i)
                lineTo(size.width / 2f, size.height * 0.72f)
                lineTo(i, size.height - i)
                close()
            }
            if (on) drawPath(ribbon, p.accent, style = Fill)
            drawPath(ribbon, p.accent, style = Stroke(line))
        }
        Text(
            stringResource(if (on) R.string.ribbon_remove else R.string.ribbon_set),
            style = MaterialTheme.typography.titleSmall,
            color = p.accent,
        )
    }
}
