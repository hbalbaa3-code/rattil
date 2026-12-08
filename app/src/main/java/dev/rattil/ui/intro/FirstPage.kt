package dev.rattil.ui.intro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.data.LoadedPage
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.ui.MushafText
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.SecondaryButton
import dev.rattil.ui.paperGrain
import dev.rattil.ui.reader.MushafCanvas
import dev.rattil.ui.reader.PAGE_MARGIN
import dev.rattil.ui.reader.PAGE_MARGIN_Y
import dev.rattil.ui.reader.overMargins
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh
import kotlinx.coroutines.CancellationException

/**
 * The Mushaf's first page, the second step of the very first launch (owner, 7 Dec 2026, "read at
 * once, plan after"), after the language: page 1 as the reader draws it, at the reader's own size
 * (a Play install has it from its pack, a GitHub one from the pages shipped inside), and under
 * it, never over its words, «أتجعلها ختمة؟». Yes: the introduction's questions. Read now: the
 * reader on page 1, the plan left for later (Home offers it).
 */
@Composable
fun FirstPageScreen(
    mushaf: MushafData,
    index: QuranIndex,
    status: MushafData.Status,
    onPlan: () -> Unit,
    onRead: () -> Unit,
) {
    val p = LocalPalette.current
    val page by produceState<LoadedPage?>(null) {
        value = try {
            mushaf.load(1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    val grain = if (p.grain) rememberGrain() else null
    val surah = index.surah(1)
    val arabic = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language == "ar"
    // The whole window, as the reader has it (full screen): the page is drawn at the height the
    // reader gives it, so the Fatiha here is the very size it is there (owner, 8 Dec 2026: it was
    // still smaller, laid out in the room left by the question).
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val cutout = with(density) { WindowInsets.displayCutout.getTop(this).toDp() }
    val furnitureLine = with(density) { 26.sp.toDp() }
    // ReaderScreen's PageFrame: cut-out, 10 dp, the furniture row, the page (its canvas reaches
    // over PAGE_MARGIN_Y above and below), the page number's row, 12 dp.
    val readerH = maxHeight - cutout - 10.dp - furnitureLine * 2 - 12.dp
    Column(
        Modifier
            .fillMaxSize()
            .paperGrain(grain)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("first-page"),
    ) {
        // The page's furniture as in the Mushaf (always Arabic, laid out right to left).
        val furniture = TextStyle(fontFamily = Naskh, fontSize = 16.sp, lineHeight = 26.sp)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = PAGE_MARGIN + 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(MushafText.surahTitle(surah.ar), style = furniture, color = p.muted)
                Text(MushafText.juzTitle(1), style = furniture, color = p.muted)
            }
        }
        // The page as the reader draws it, width and height. Its lines sit in the middle of the page
        // as in print (half its height, measured on the bot's shots); they are brought up under
        // the furniture, so only the empty paper above and below them passes out of sight. Only
        // when the room is shorter than the lines (large text) is the page drawn smaller.
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().clipToBounds(),
        ) {
            val fullW = maxWidth
            val fullH = readerH
            val linesH = fullH * LINES_SHARE
            val scale = (maxHeight / linesH).coerceAtMost(1f)
            val w = fullW * scale
            val h = fullH * scale
            val spoken = stringResource(R.string.a11y_page, 1, if (arabic) surah.ar else surah.en)
            page?.let {
                MushafCanvas(
                    loaded = it,
                    palette = p,
                    surahTitle = { n -> MushafText.surahTitle(index.surah(n).ar) },
                    margin = PAGE_MARGIN,
                    marginY = PAGE_MARGIN_Y,
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(Constraints.fixed(w.roundToPx(), h.roundToPx()))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                // The lines' middle at half their height below the top.
                                placeable.place((constraints.maxWidth - placeable.width) / 2, ((linesH * scale - h) / 2).roundToPx())
                            }
                        }
                        .testTag("first-page-mushaf")
                        .semantics { contentDescription = spoken },
                )
            }
        }
        // The question, under the page.
        val shape = RoundedCornerShape(topStart = if (p.eink) 0.dp else 16.dp, topEnd = if (p.eink) 0.dp else 16.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (p.eink) Modifier.border(1.dp, p.line, shape) else Modifier.shadow(12.dp, shape))
                .clip(shape)
                .background(p.background)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("first-sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.first_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Naskh),
                color = p.ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.first_body), style = MaterialTheme.typography.bodyLarge, color = p.ink)
            DownloadLine(status)
            PrimaryButton(stringResource(R.string.first_plan), onPlan, Modifier.fillMaxWidth().testTag("first-plan"))
            SecondaryButton(stringResource(R.string.first_read), onRead, Modifier.fillMaxWidth().testTag("first-read"))
        }
    }
    }
}

/**
 * How much of the reader's page height page 1's lines take, frame to last line, with a little
 * paper for the strokes: 0.50 measured (build 174's shots: 1,035 of 2,072 px), 0.52 kept.
 */
private const val LINES_SHARE = 0.52f

/** While the rest of the Mushaf comes down: a thin bar and its share, quietly. */
@Composable
private fun DownloadLine(status: MushafData.Status) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val d = (status as? MushafData.Status.Downloading)?.takeIf { it.total > 0 } ?: return
    // From the first whole percent: «0%» says nothing.
    val share = (d.done * 100 / d.total).toInt().coerceIn(0, 99)
    if (share < 1) return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("first-download")) {
        Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.track)) {
            Box(Modifier.fillMaxWidth(share / 100f).fillMaxHeight().background(if (p.eink) p.ink else p.accent))
        }
        Text(
            stringResource(R.string.intro_mushaf_coming, digits(share)),
            style = MaterialTheme.typography.bodySmall,
            color = p.muted,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
