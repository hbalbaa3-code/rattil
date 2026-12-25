package dev.rattil.ui.search

import dev.rattil.ui.ReaderTyping
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.rattil.R
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.model.AyahIndex
import dev.rattil.model.QuranSearch
import dev.rattil.ui.TopBar
import dev.rattil.ui.theme.LocalPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Search the Quran: what the reader types is matched against Tanzil's plain text, and each
 * ayah found is shown from the Mushaf, in its own page's glyphs (never typed Arabic). A tap
 * opens its page with the ayah lit.
 */
@Composable
fun SearchScreen(
    index: QuranIndex,
    mushaf: MushafData,
    ready: Boolean,
    search: () -> QuranSearch,
    ayat: () -> AyahIndex,
    onOpen: (surah: Int, ayah: Int) -> Unit,
    onBack: () -> Unit,
) {
    val p = LocalPalette.current
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }

    // Null while the text is first read or a search is under way; a short pause after typing.
    val results by produceState<List<QuranSearch.Result>?>(null, query) {
        if (query.isNotBlank()) delay(220)
        value = withContext(Dispatchers.Default) { search().search(query) }
    }
    val where by produceState<AyahIndex?>(null) { value = withContext(Dispatchers.IO) { ayat() } }
    val list = rememberLazyListState()
    LaunchedEffect(query) { list.scrollToItem(0) }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(stringResource(R.string.search_quran), onBack)
        // A quiet field in the app's own shape, not a form's: the icon, the words, nothing more.
        val shape = RoundedCornerShape(if (p.eink) 4.dp else 16.dp)
        val hint = stringResource(R.string.search_hint)
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            // Arabic words searched from the English app (or English from the Arabic) read in their own direction.
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.ink, textDirection = ReaderTyping),
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .focusRequester(focus)
                .semantics { contentDescription = hint }
                .testTag("search-field"),
            decorationBox = { field ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(p.surface)
                        .border(1.dp, p.line, shape)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = p.muted, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = p.muted)
                        field()
                    }
                    // A way to clear what is typed (tester, build 218).
                    if (query.isNotEmpty()) {
                        val clear = stringResource(R.string.search_clear)
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = clear,
                            tint = p.muted,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(22.dp)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = clear) { query = ""; focus.requestFocus() }
                                .testTag("search-clear"),
                        )
                    }
                }
            },
        )

        val found = results
        val note = when {
            query.isBlank() || found == null -> null
            // Words in another script: the Mushaf's text is searched in Arabic letters, said so
            // rather than "no ayah has these words" (tester, build 218: "mercy").
            found.isEmpty() && query.none { it in '\u0600'..'\u06FF' } && query.any { it.isLetter() } -> stringResource(R.string.search_needs_arabic)
            found.isEmpty() -> stringResource(R.string.search_none)
            else -> pluralStringResource(R.plurals.search_found, found.size, found.size) +
                (if (found.size > MAX_SHOWN) stringResource(R.string.list_separator) + stringResource(R.string.search_first, MAX_SHOWN) else "") +
                if (!ready) "\n" + stringResource(R.string.search_needs_mushaf) else ""
        }
        if (note != null) {
            Text(
                note,
                style = MaterialTheme.typography.bodyMedium,
                color = p.muted,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp).testTag("search-note"),
            )
        }

        val spans = where
        LazyColumn(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars),
            state = list,
        ) {
            if (found != null && spans != null && query.isNotBlank()) {
                // A word found in thousands of ayat: the first two hundred, drawn as they come.
                items(found.take(MAX_SHOWN), key = { it.surah * 1000 + it.ayah }) { r ->
                    ResultRow(index, mushaf, ready, spans, r, onClick = { keyboard?.hide(); onOpen(r.surah, r.ayah) })
                }
            }
        }
    }
}

@Composable
private fun ResultRow(
    index: QuranIndex,
    mushaf: MushafData,
    ready: Boolean,
    ayat: AyahIndex,
    result: QuranSearch.Result,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    val surah = index.surah(result.surah)
    val spans = remember(result) { ayat.of(result.surah, result.ayah) }
    val page = spans.firstOrNull()?.page ?: return
    val label = stringResource(R.string.search_where, if (arabic) surah.ar else surah.en, result.ayah, page)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("search-result"),
    ) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = p.accent, modifier = Modifier.clearAndSetSemantics {})
            if (ready) {
                val runs by produceState<List<Pair<Typeface, List<String>>>?>(null, result) {
                    value = try {
                        mushaf.ayah(spans)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
                Spacer(Modifier.height(6.dp))
                AyahGlyphs(runs.orEmpty(), p.ink, 24.dp, maxLines = 3, lines = (spans.size).coerceIn(1, 3))
            }
        }
        HorizontalDivider(color = p.line, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

/**
 * An ayah's glyphs, each word in its own page's font, wrapped right to left onto at most
 * [maxLines] lines (an ellipsis if it runs on). Keeps the room of [lines] lines until loaded.
 */
@Composable
fun AyahGlyphs(runs: List<Pair<Typeface, List<String>>>, color: Color, textSize: Dp, maxLines: Int, lines: Int = 1) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val textPx = with(density) { textSize.toPx() }
        val lineHeight = textPx * 1.75f
        val argb = color.toArgb()
        val layout = remember(runs, width, textPx, argb) { GlyphWrap(runs, width, textPx, maxLines, argb) }
        val shown = if (runs.isEmpty()) lines else layout.lines.size.coerceAtLeast(1)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(with(density) { (lineHeight * shown).toDp() }),
        ) {
            drawIntoCanvas { layout.draw(it.nativeCanvas, size.width, lineHeight) }
        }
    }
}

/** The words laid into lines: greedy, right to left, the first word on the right. */
private class GlyphWrap(runs: List<Pair<Typeface, List<String>>>, width: Float, textSize: Float, maxLines: Int, color: Int) {
    class Word(val text: String, val paint: TextPaint, val width: Float)

    private val paints = HashMap<Typeface, TextPaint>()
    private val ellipsis = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = textSize * 0.8f
        this.color = (((color ushr 24) * 3 / 5) shl 24) or (color and 0xFFFFFF)
    }
    private val gap = textSize * 0.14f
    val lines = mutableListOf<MutableList<Word>>()
    private var cut = false

    init {
        val words = runs.flatMap { (face, glyphs) ->
            val paint = paints.getOrPut(face) {
                TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                    typeface = face
                    this.textSize = textSize
                    this.color = color
                    hinting = Paint.HINTING_OFF
                }
            }
            glyphs.map { Word(it, paint, paint.measureText(it)) }
        }
        var line = mutableListOf<Word>()
        var used = 0f
        for (w in words) {
            val need = if (line.isEmpty()) w.width else used + gap + w.width
            if (line.isNotEmpty() && need > width) {
                lines += line
                if (lines.size == maxLines) {
                    cut = true
                    break
                }
                line = mutableListOf()
                used = 0f
            }
            used = if (line.isEmpty()) w.width else used + gap + w.width
            line += w
        }
        if (!cut && line.isNotEmpty()) lines += line
        if (cut) {
            // Room for the ellipsis at the end (the left) of the last line.
            val last = lines.last()
            val room = width - ellipsis.measureText("…") - gap
            while (last.size > 1 && last.sumOf { it.width.toDouble() } + gap * (last.size - 1) > room) last.removeAt(last.lastIndex)
        }
    }

    fun draw(canvas: android.graphics.Canvas, width: Float, lineHeight: Float) {
        lines.forEachIndexed { i, line ->
            val any = line.firstOrNull() ?: return@forEachIndexed
            val m = any.paint.fontMetrics
            val baseline = lineHeight * (i + 0.5f) - (m.ascent + m.descent) / 2f
            var x = width
            for (w in line) {
                x -= w.width
                canvas.drawTextRun(w.text, 0, w.text.length, 0, w.text.length, x, baseline, true, w.paint)
                x -= gap
            }
            if (cut && i == lines.lastIndex) {
                x -= ellipsis.measureText("…")
                canvas.drawText("…", x, baseline, ellipsis)
            }
        }
    }
}

/** Results drawn at most; more words narrow them down. */
private const val MAX_SHOWN = 200
