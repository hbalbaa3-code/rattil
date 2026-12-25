package dev.rattil.meaning

import dev.rattil.ui.wordsDirection
import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.data.QuranIndex
import dev.rattil.ui.FitText
import dev.rattil.ui.HizbStar
import dev.rattil.ui.chosenTint
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh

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
    /** The ribbon of where the reader stopped is on this ayah (model/Ribbon.kt). */
    ribboned: Boolean = false,
    /** «توقفتُ هنا»: the ribbon goes on this ayah, or comes off it. Null: not offered. */
    onRibbon: (() -> Unit)? = null,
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
    LaunchedEffect(at.surah, at.ayah) { scroll.scrollTo(0) }

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            Modifier
                .align(if (at.atTop) Alignment.TopCenter else Alignment.BottomCenter)
                .padding(12.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.46f)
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
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = p.accent,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("meaning-close")) {
                    Icon(Icons.Filled.Close, contentDescription = closeLabel, tint = p.muted, modifier = Modifier.size(22.dp))
                }
            }
            // The tafsir itself, as the Complex wrote it: Arabic, right to left, in Naskh. Where an
            // ayah's is missing, the app's own line says so in the app's direction (in English its
            // full stop at the end; ui/Direction.kt).
            val tafsir = text.of(at.surah, at.ayah)
            val words = wordsDirection(LocalLayoutDirection.current)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    tafsir ?: stringResource(R.string.meaning_none),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = Naskh,
                        fontWeight = FontWeight.Normal,
                        fontSize = 20.sp,
                        lineHeight = 36.sp,
                        textDirection = if (tafsir != null) TextDirection.Rtl else words,
                    ),
                    color = p.ink,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(scroll)
                        .padding(horizontal = 20.dp)
                        .testTag("meaning-text"),
                )
            }
            Spacer(Modifier.height(8.dp))
            // Beside the meaning, where the thumb already is: «توقفتُ هنا» (owner, 25 Dec 2026).
            if (onRibbon != null) {
                RibbonChip(set = ribboned, onClick = onRibbon, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(10.dp))
            }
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
 * «توقفتُ هنا» / "I stopped here": on, the ayah carries the ribbon (a chosen chip's light tint, its
 * accent edge, the star filled in the accent); off, a quiet outline. The star is the hizb star,
 * already the juz' ribbon's marker: no new ornament (design rules).
 */
@Composable
private fun RibbonChip(set: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = if (p.eink) RoundedCornerShape(4.dp) else RoundedCornerShape(12.dp)
    val label = stringResource(R.string.ribbon_set)
    val state = if (set) stringResource(R.string.ribbon_on) else stringResource(R.string.ribbon_off)
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (set) chosenTint() else p.surface)
            .border(if (set) (if (p.eink) 2.dp else 1.5.dp) else 1.dp, if (set) p.accent else p.line, shape)
            .toggleable(value = set, role = Role.Switch, onValueChange = { onClick() })
            .semantics { stateDescription = state }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(if (set) "ribbon-on" else "ribbon-set"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HizbStar(color = if (set) p.accent else p.muted, hole = if (set) chosenTint() else p.surface, size = 16.dp)
        FitText(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (set) FontWeight.SemiBold else FontWeight.Medium),
            color = p.ink,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
