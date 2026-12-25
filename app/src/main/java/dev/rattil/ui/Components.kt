package dev.rattil.ui

import dev.rattil.data.Surah
import dev.rattil.data.SurahSpan
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layoutId
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.ui.theme.LocalPalette

private val PanelShape = RoundedCornerShape(16.dp)
private val InkShape = RoundedCornerShape(4.dp)

/** A grouped block of content. On E-Ink it is a plain black-ruled box. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = if (p.eink) InkShape else PanelShape
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.surface)
            .border(1.dp, p.line, shape)
            .padding(16.dp),
        content = content,
    )
}

/** A thin progress bar that reads clearly on every look, E-Ink included. */
@Composable
fun InkBar(fraction: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(3.dp)
    val track = if (p.eink) Modifier.border(1.dp, p.ink, shape) else Modifier.background(p.track)
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(shape)
            .then(track),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(p.accent),
        )
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = if (p.eink) InkShape else RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.background),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * One choice in a row of options (presets, prayers). Chosen is a light tint of the accent with
 * an accent edge and the words in ink, never solid: solid accent belongs to the one main action
 * on a screen (design rules §4). E-Ink: a heavier black edge.
 */
@Composable
fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = if (p.eink) InkShape else RoundedCornerShape(12.dp)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) chosenTint() else p.background)
            .border(if (selected) (if (p.eink) 2.dp else 1.5.dp) else 1.dp, if (selected) p.accent else p.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = ChipPadding, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        // A word never breaks inside a chip ("المغر / ب", build 61), and at large text it is
        // never cut either. In a grid of equal cells the words wrap, whole, and the group shares
        // one size (ChipGrid); loose in a row, the label steps down to fit.
        if (LocalChipWrap.current) FitWrapText(label, style, p.ink) else FitText(label, style, p.ink)
    }
}

private val ChipPadding = 12.dp

/** Inside a [ChipGrid]: chips wrap their words instead of stepping down alone. */
internal val LocalChipWrap = staticCompositionLocalOf { false }

/**
 * Choices in rows of equal width, none alone at a different size (design rules §5): one row when
 * every label fits whole in it ([oneRow]), else [perRow] to a row, a shorter last row centred.
 * All labels share one size: if one long word must step down at large text, they all do, so no
 * chip looks smaller than its neighbours (bot, 7 Dec 2026: «صفحة واحدة يوميًا», "Maghrib").
 */
@Composable
fun <T> ChipGrid(
    items: List<T>,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    perRow: Int = 3,
    oneRow: Boolean = false,
    item: @Composable (T, String) -> Unit,
) {
    val labels = items.map { label(it) }
    val share = remember { FitShare() }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            CompositionLocalProvider(LocalFitShare provides share, LocalChipWrap provides true) {
                items.forEachIndexed { i, it -> Box(Modifier.layoutId(i), propagateMinConstraints = true) { item(it, labels[i]) } }
            }
        },
    ) { measurables, constraints ->
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else 360.dp.roundToPx()
        val gap = 8.dp.roundToPx()
        val inset = (ChipPadding * 2 + 3.dp).roundToPx()
        fun cell(cols: Int) = (width - gap * (cols - 1)) / cols
        val single = oneRow && items.size > perRow &&
            labels.all { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= cell(items.size) - inset }
        val cols = if (single) items.size else perRow.coerceAtMost(items.size.coerceAtLeast(1))
        share.cap = fitCap(measurer, labels, style, cell(cols) - inset, this, words = true)
        val minHeight = 48.dp.roundToPx()
        val c = cell(cols)
        val rows = measurables.indices.chunked(cols).map { row ->
            val h = maxOf(minHeight, row.maxOf { measurables[it].maxIntrinsicHeight(c) })
            row.map { measurables[it].measure(Constraints.fixed(c, h)) }
        }
        val height = rows.sumOf { r -> r.maxOf { it.height } } + gap * (rows.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            rows.forEach { row ->
                val used = row.size * c + gap * (row.size - 1)
                var x = (width - used) / 2
                row.forEach { it.placeRelative(x, y); x += c + gap }
                y += row.maxOf { it.height } + gap
            }
        }
    }
}

/**
 * The smallest a single word may look, as it would at 100 % text, when it cannot fit its room
 * whole: 10 sp (was 8 sp; audit round 2, owner 11 Dec 2026). A word is never broken, so only a
 * word steps down this far; a label of several words stops at [READABLE] and wraps instead.
 */
internal val LABEL_FLOOR = 10.sp

/**
 * 14 sp as it looks at the usual text size, measured as drawn (Android grows large text less
 * than small): a fitted label of several words never steps below it, nor below its own size; it
 * wraps between its words instead (polish item 8, 13 Dec 2026: no sentence below 14 sp).
 */
internal val READABLE = 14.dp

/** The smallest [size] (sp) may step down to while the text can still wrap: [READABLE], or its own size if smaller. */
internal fun Density.readableFloor(size: Float): Float {
    val px = READABLE.toPx()
    if (size.sp.toPx() <= px) return size
    var s = size
    while (s - 0.5f > 0f && (s - 0.5f).sp.toPx() >= px) s -= 0.5f
    return s
}

/** The smallest a word may step down to when it cannot fit whole: [min] as it looks at 100 %, or its own size if smaller. */
internal fun Density.wordFloor(size: Float, min: TextUnit): Float = minOf(size, min.value / fontScale.coerceAtLeast(1f))

/**
 * The size a group of labels shares (design rules §1: one style, one size): the largest at which
 * every label fits [room] — whole on one line down to [READABLE] (unless [words]: chips that wrap
 * anyway), then word by word, never a word below [min] as it looks at 100 %. Infinite when all
 * fit at the style's own size.
 */
internal fun fitCap(measurer: TextMeasurer, labels: List<String>, style: TextStyle, room: Int, density: Density, words: Boolean, min: TextUnit = LABEL_FLOOR): Float {
    if (!style.fontSize.isSp || room <= 0) return Float.POSITIVE_INFINITY
    val full = style.fontSize.value
    val readable = density.readableFloor(full)
    val least = density.wordFloor(full, min)
    fun width(text: String, size: Float) = measurer.measure(text, style.copy(fontSize = size.sp), softWrap = false, maxLines = 1).size.width
    var cap = full
    labels.forEach { label ->
        var size = cap
        // Whole on one line while it can be read; past that it wraps between its words.
        if (!words) while (size - 0.5f >= readable && width(label, size) > room) size -= 0.5f
        label.split(' ').filter { it.isNotEmpty() }.forEach { part ->
            while (size > least && width(part, size) > room) size -= 0.5f
        }
        cap = minOf(cap, size)
    }
    return if (cap >= full) Float.POSITIVE_INFINITY else cap
}

/** One size for a group of labels, set by the group's own layout just before they are measured. */
class FitShare {
    var cap by mutableFloatStateOf(Float.POSITIVE_INFINITY)
}

internal val LocalFitShare = staticCompositionLocalOf<FitShare?> { null }

/**
 * Labels side by side in [columns] equal parts (the prayer beads) at one shared size: when one
 * name must step down at large text, they all do.
 */
@Composable
fun SharedFit(labels: List<String>, style: TextStyle, columns: Int, inset: Dp, content: @Composable () -> Unit) {
    val share = remember { FitShare() }
    val measurer = rememberTextMeasurer()
    Layout(content = { CompositionLocalProvider(LocalFitShare provides share) { content() } }) { measurables, constraints ->
        share.cap = if (constraints.hasBoundedWidth && columns > 0) {
            fitCap(measurer, labels, style, constraints.maxWidth / columns - inset.roundToPx(), this, words = false)
        } else {
            Float.POSITIVE_INFINITY
        }
        val placeables = measurables.map { it.measure(constraints) }
        val w = if (constraints.hasBoundedWidth) constraints.maxWidth else placeables.maxOfOrNull { it.width } ?: 0
        layout(w, placeables.maxOfOrNull { it.height } ?: 0) { placeables.forEach { it.placeRelative(0, 0) } }
    }
}

/** On E-Ink a link is underlined: in black and white, colour alone does not say "tap me". */
@Composable
fun linkDecoration(): androidx.compose.ui.text.style.TextDecoration? =
    if (LocalPalette.current.eink) androidx.compose.ui.text.style.TextDecoration.Underline else null

/** The tint behind a chosen chip or segment: the accent, light, over the page (none on E-Ink). */
@Composable
fun chosenTint(): Color {
    val p = LocalPalette.current
    return if (p.eink) p.background else p.accent.copy(alpha = if (p.dark) 0.22f else 0.13f).compositeOver(p.background)
}

/**
 * Two or three ways of the same thing, side by side in one frame, equal widths: days or pages a
 * day, quarters or pages, surahs or juz', how the day is read, the language. [tags] name each part
 * for the bot. A label too long for its third wraps, whole words, and every part takes the height
 * of the tallest; all share one size, so none looks smaller (design rules §5).
 */
@Composable
fun Segmented(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tags: List<String?> = emptyList(),
) {
    val p = LocalPalette.current
    val outer = if (p.eink) InkShape else RoundedCornerShape(12.dp)
    val inner = if (p.eink) InkShape else RoundedCornerShape(10.dp)
    val share = remember { FitShare() }
    val measurer = rememberTextMeasurer()
    val widest = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    Box(
        modifier
            .fillMaxWidth()
            .clip(outer)
            .background(p.background)
            .border(1.dp, p.line, outer)
            .padding(4.dp),
    ) {
        Layout(
            content = {
                CompositionLocalProvider(LocalFitShare provides share) {
                    labels.forEachIndexed { i, label ->
                        val chosen = i == selected
                        Box(
                            Modifier
                                .clip(inner)
                                .background(if (chosen) chosenTint() else p.background)
                                .then(if (chosen) Modifier.border(if (p.eink) 2.dp else 1.5.dp, p.accent, inner) else Modifier)
                                .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(i) })
                                .then(tags.getOrNull(i)?.let { Modifier.testTag(it) } ?: Modifier)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            FitWrapText(label, widest.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium), if (chosen) p.ink else p.muted)
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val n = measurables.size.coerceAtLeast(1)
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else 360.dp.roundToPx()
            val part = width / n
            share.cap = fitCap(measurer, labels, widest, part - (16 + 3).dp.roundToPx(), this, words = true)
            // 48 dp: a touch target (rules §2), not 44.
            val h = maxOf(48.dp.roundToPx(), measurables.maxOfOrNull { it.maxIntrinsicHeight(part) } ?: 0)
            val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(if (i == n - 1) width - part * (n - 1) else part, h)) }
            layout(width, h) {
                var x = 0
                placeables.forEach { it.placeRelative(x, 0); x += it.width }
            }
        }
    }
}

/** The second action beside a main one, or the only action in a quiet card: outlined. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = LocalPalette.current.accent) {
    val p = LocalPalette.current
    val shape = if (p.eink) InkShape else RoundedCornerShape(14.dp)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .border(1.dp, color, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = LocalPalette.current.muted,
    )
}

/** Back arrow and title for the inner screens. */
@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("top-back")) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = p.ink,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = p.ink, modifier = Modifier.semantics { heading() })
    }
}

/**
 * A short label that always shows whole, at any text size the phone is set to: when it would not
 * fit one line, it steps its size down only as far as it must and never below [READABLE] (or its
 * own size), then wraps between its words (polish item 8, 13 Dec 2026: no label of several words
 * drawn under 14 sp); only a single word too wide for its room even so steps further, never below
 * [min], instead of being cut or broken. [wrap] false keeps it to one line where the line's
 * height must not change (the reader's foot and bar): it steps down as far as [min] instead.
 * Its own small layout: measured for the room it is given, drawn once, and fine inside rows that
 * ask for intrinsic sizes (Compose's auto-size and BoxWithConstraints were not).
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Unspecified,
    min: TextUnit = LABEL_FLOOR,
    wrap: Boolean = true,
    /** Its Arabic name, where it stands in [text], is drawn as the Mushaf draws it ([SurahText]). */
    surah: Surah? = null,
) {
    val measurer = rememberTextMeasurer()
    val share = LocalFitShare.current
    val base = style.copy(color = color)
    val drawn = remember { FitDrawn() }
    val assets = LocalContext.current.assets
    val span = remember(text, surah) { surah?.let { SurahSpan.of(text, it.ar) } }
    val name = remember(span, surah) { if (span != null && surah != null) SurahName.of(assets, surah.n) else null }
    val policy = remember(text, base, min, textAlign, share, wrap, span, name) {
        object : MeasurePolicy {
            // The drawn name is one word, whatever its spaces.
            val words = if (span == null) text.split(' ').filter { it.isNotEmpty() } else
                (text.substring(0, span.start) + ' ' + text.substring(span.end)).split(' ').filter { it.isNotEmpty() }
            val line = AnnotatedString(text)
            val places = if (span == null || name == null) emptyList() else
                listOf(AnnotatedString.Range(name.placeholder(span.withSura), span.start, span.end))
            val nameWord = if (span == null || name == null) null else AnnotatedString(text.substring(span.start, span.end)) to
                listOf(AnnotatedString.Range(name.placeholder(span.withSura), 0, span.end - span.start))

            // A group's shared size (FitShare) is where it starts: never larger than its neighbours.
            fun start(): TextStyle {
                val cap = share?.cap ?: Float.POSITIVE_INFINITY
                return if (base.fontSize.isSp && cap < base.fontSize.value) base.copy(fontSize = cap.sp) else base
            }
            fun natural() = measurer.measure(line, start(), softWrap = false, maxLines = 1, placeholders = places)
            fun oneLine(size: Float) = measurer.measure(line, base.copy(fontSize = size.sp), softWrap = false, maxLines = 1, placeholders = places)

            /** Laid out for [width] (null: unbounded), and whether it wrapped. */
            fun Density.fit(width: Int?): Pair<TextLayoutResult, Boolean> {
                var result = natural()
                if (!base.fontSize.isSp || width == null || result.size.width <= width) return result to false
                var size = start().fontSize.value
                // One line, as long as it can still be read.
                val readable = readableFloor(size)
                while (result.size.width > width && size - 0.5f >= readable) {
                    size -= 0.5f
                    result = oneLine(size)
                }
                if (result.size.width <= width) return result to false
                val least = wordFloor(size, min)
                if (wrap && words.size + (if (nameWord != null) 1 else 0) > 1) {
                    // Between its words, each word whole: a word wider than the room steps down alone.
                    fun widest(s: Float) = maxOf(
                        words.maxOfOrNull { measurer.measure(it, base.copy(fontSize = s.sp), softWrap = false, maxLines = 1).size.width } ?: 0,
                        nameWord?.let { (w, p) -> measurer.measure(w, base.copy(fontSize = s.sp), softWrap = false, maxLines = 1, placeholders = p).size.width } ?: 0,
                    )
                    while (widest(size) > width && size > least) size -= 0.5f
                    val alignment = if (textAlign == TextAlign.Unspecified) base.textAlign else textAlign
                    return measurer.measure(line, base.copy(fontSize = size.sp, textAlign = alignment), constraints = Constraints(maxWidth = width), placeholders = places) to true
                }
                // One word (or one line by need): it steps down as far as [min] allows.
                while (result.size.width > width && size > least) {
                    size -= 0.5f
                    result = oneLine(size)
                }
                return result to false
            }

            override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
                val (result, wrapped) = fit(if (constraints.hasBoundedWidth) constraints.maxWidth else null)
                val w = result.size.width.coerceIn(constraints.minWidth, constraints.maxWidth)
                val h = result.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                val spare = (w - result.size.width).coerceAtLeast(0).toFloat()
                drawn.result = result
                drawn.x = when {
                    wrapped -> 0f // laid out at the room's width, aligned within it
                    textAlign == TextAlign.Center -> spare / 2f
                    layoutDirection == LayoutDirection.Rtl -> spare
                    else -> 0f
                }
                return layout(w, h) {}
            }

            fun bounded(width: Int) = if (width == Constraints.Infinity) null else width

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = natural().size.width
            override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = natural().size.width
            override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = fit(bounded(width)).first.size.height
            override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = fit(bounded(width)).first.size.height
        }
    }
    Layout(
        content = {},
        modifier = modifier
            .semantics {
                this.text = AnnotatedString(text)
                // The word check (TextAudit) reads what was drawn: a label wider than its room
                // even at its smallest is a fault it reports.
                getTextLayoutResult { out -> drawn.result?.let { out.add(it); true } ?: false }
            }
            .drawBehind {
                drawn.result?.let { result ->
                    drawText(result, topLeft = Offset(drawn.x, 0f))
                    if (span != null && name != null) result.placeholderRects.firstOrNull()?.let { r ->
                        surahName(name, span.withSura, color, drawn.x + r.left, r.top, r.height)
                    }
                }
            },
        measurePolicy = policy,
    )
}

/**
 * A short label that wraps at word boundaries, centred, and never breaks a word: when its longest
 * word would not fit the room, the size steps down only as far as it must (never below [min]).
 * Respects a group's shared size ([FitShare]). For a segment or a chip in a grid.
 */
@Composable
fun FitWrapText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, min: TextUnit = LABEL_FLOOR) {
    val measurer = rememberTextMeasurer()
    val share = LocalFitShare.current
    val base = style.copy(color = color, textAlign = TextAlign.Center)
    val drawn = remember { FitDrawn() }
    val policy = remember(text, base, min, share) {
        object : MeasurePolicy {
            val words = text.split(' ').filter { it.isNotEmpty() }

            fun sizeFor(width: Int?, fontScale: Float): TextStyle {
                if (!base.fontSize.isSp) return base
                var size = minOf(base.fontSize.value, share?.cap ?: Float.POSITIVE_INFINITY)
                if (width != null) {
                    val floor = min.value / fontScale.coerceAtLeast(1f)
                    fun widest(s: Float) = words.maxOfOrNull { measurer.measure(it, base.copy(fontSize = s.sp), softWrap = false, maxLines = 1).size.width } ?: 0
                    while (widest(size) > width && size > floor) size -= 0.5f
                }
                return base.copy(fontSize = size.sp)
            }

            fun laidOut(width: Int?, fontScale: Float): TextLayoutResult {
                val s = sizeFor(width, fontScale)
                return if (width != null) measurer.measure(text, s, constraints = Constraints(maxWidth = width)) else measurer.measure(text, s, softWrap = false)
            }

            fun bounded(width: Int) = if (width == Constraints.Infinity) null else width

            override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
                val result = laidOut(if (constraints.hasBoundedWidth) constraints.maxWidth else null, fontScale)
                val w = result.size.width.coerceIn(constraints.minWidth, constraints.maxWidth)
                val h = result.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                drawn.result = result
                drawn.x = ((w - result.size.width) / 2f).coerceAtLeast(0f)
                return layout(w, h) {}
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
                words.maxOfOrNull { measurer.measure(it, sizeFor(null, fontScale), softWrap = false, maxLines = 1).size.width } ?: 0
            override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = laidOut(null, fontScale).size.width
            override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = laidOut(bounded(width), fontScale).size.height
            override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = laidOut(bounded(width), fontScale).size.height
        }
    }
    Layout(
        content = {},
        modifier = modifier
            .semantics {
                this.text = AnnotatedString(text)
                getTextLayoutResult { out -> drawn.result?.let { out.add(it); true } ?: false }
            }
            .drawBehind { drawn.result?.let { drawText(it, topLeft = Offset(drawn.x, 0f)) } },
        measurePolicy = policy,
    )
}

/** What FitText measured, for its drawing (state: new words of the same size are drawn again). */
private class FitDrawn {
    var result by mutableStateOf<TextLayoutResult?>(null)
    var x by mutableFloatStateOf(0f)
}
