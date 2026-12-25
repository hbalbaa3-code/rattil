package dev.rattil.ui.reader

import dev.rattil.model.Quarters
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import dev.rattil.R
import dev.rattil.data.LoadedPage
import dev.rattil.data.MushafLine
import dev.rattil.model.AyahSpan
import dev.rattil.ui.StarGeometry
import dev.rattil.ui.theme.Palette
import kotlin.math.floor
import kotlin.math.min

/**
 * Where each page on screen is drawn, and how: so a press on the reader can be traced to the word
 * under it (the ayah meaning). Only provided when that is on; plain map, read only on a press.
 */
internal class PageHits {
    class Hit(val coordinates: LayoutCoordinates, val painter: PagePainter)

    val pages = HashMap<Int, Hit>()
}

internal val LocalPageHits = compositionLocalOf<PageHits?> { null }

// The QPC V2 fonts use 2,500 units per em; the widest printed line is ~39,950 units.
private const val UNITS_PER_EM = 2_500f
private const val LINE_UNITS = 40_000f

// Height one line needs, in ems, before the page is limited by height instead of width.
private const val LINE_EMS = 1.5f
private const val LINES_PER_PAGE = 15

/** How tall a page drawn [width] wide is, every line at the full width (one large page). */
internal fun mushafPageHeight(width: Float): Float = LINES_PER_PAGE * LINE_EMS * width * UNITS_PER_EM / LINE_UNITS

/**
 * One Mushaf page, drawn line by line in its own QPC V2 font, coloured by the look. [margin] is
 * the page's margin, inside the canvas: the canvas is its own layer, which cuts whatever is drawn
 * past its edge, and a letter's stroke may reach past the line's end, as the quarter stars sit
 * past it (owner, build 153: first letters cut on pages 12, 14, 15).
 */
@Composable
fun MushafCanvas(
    loaded: LoadedPage,
    palette: Palette,
    surahTitle: (Int) -> String,
    modifier: Modifier = Modifier,
    margin: Dp = 0.dp,
    marginY: Dp = 0.dp,
    mark: Mark? = null,
    /** Where the reader stopped, set by hand (model/Ribbon.kt): its ayah's spans, lit for as long as it is set. */
    ribbon: List<AyahSpan>? = null,
    onFirstLine: ((bounds: Rect, textSize: Float) -> Unit)? = null,
    onLastLine: ((bounds: Rect) -> Unit)? = null,
    /**
     * Read in quarters: how many are wholly read in this Khatma. Their margin stars are filled,
     * the ones still ahead drawn in outline. Null: every star filled, as in print.
     */
    quartersDone: Int? = null,
) {
    val density = LocalDensity.current.density
    val context = LocalContext.current
    val naskh = remember { ResourcesCompat.getFont(context, R.font.amiri_bold) ?: Typeface.SERIF }
    val inset = margin.value * density
    val insetY = marginY.value * density
    val painter = remember(loaded, palette, density, inset, insetY, quartersDone) {
        PagePainter(loaded, palette, naskh, surahTitle, density, inset, insetY, quartersDone)
    }
    val report = onFirstLine?.let { callback ->
        Modifier.onGloballyPositioned { coordinates ->
            val size = coordinates.size
            painter.firstLine(size.width.toFloat(), size.height.toFloat())?.let { (line, textSize) ->
                callback(line.translate(coordinates.positionInRoot()), textSize)
            }
        }
    } ?: Modifier
    val reportLast = onLastLine?.let { callback ->
        Modifier.onGloballyPositioned { coordinates ->
            val size = coordinates.size
            painter.lastLine(size.width.toFloat(), size.height.toFloat())?.let { callback(it.translate(coordinates.positionInRoot())) }
        }
    } ?: Modifier
    val hits = LocalPageHits.current
    val number = loaded.page.number
    if (hits != null) {
        DisposableEffect(hits, number, painter) {
            onDispose { if (hits.pages[number]?.painter === painter) hits.pages.remove(number) }
        }
    }
    val register = hits?.let { Modifier.onGloballyPositioned { c -> it.pages[number] = PageHits.Hit(c, painter) } } ?: Modifier
    // Own layer, kept as a picture once drawn (offscreen): swiping between pages moves the
    // picture instead of drawing the page's glyphs again on every frame of the turn.
    Canvas(modifier.then(report).then(reportLast).then(register).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val lit = mark?.alpha?.invoke() ?: 0f
        drawIntoCanvas { painter.draw(it.nativeCanvas, size.width, size.height, mark?.spans, lit, ribbon) }
    }
}

/** Draws a page onto any canvas: the reader, and the proof renders of all 604 pages. */
internal class PagePainter(
    private val loaded: LoadedPage,
    palette: Palette,
    naskh: Typeface,
    private val surahTitle: (Int) -> String,
    private val density: Float,
    /** The margin on either side, inside the canvas, where strokes and the quarter stars may go. */
    private val inset: Float = 0f,
    /** The same above and below: the marks over the top line reach above its slot. */
    private val insetY: Float = 0f,
    /** Quarters wholly read (stars filled up to their end, outlined beyond); null: all filled. */
    private val quartersDone: Int? = null,
) {
    private val ink = palette.ink.toArgb()
    private val accent = palette.accent.toArgb()
    private val paper = palette.background.toArgb()

    private val text = textPaint(loaded.font, ink)
    private val basmala = textPaint(loaded.basmala, ink).apply { textAlign = Paint.Align.CENTER }
    private val title = textPaint(naskh, ink).apply {
        textAlign = Paint.Align.CENTER
    }
    private val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = accent
    }
    private val ornament = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = accent
    }
    private val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = paper
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = accent
        strokeWidth = 1f * density
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val bounds = android.graphics.Rect()
    private val path = Path()
    private val markColor = (if (palette.eink) palette.ink else palette.accent).toArgb()
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    // The ribbon's wash: the gold of the juz' ribbon, light under the words (grey ink on E-Ink).
    private val ribbonColor = (if (palette.eink) palette.ink else palette.hero.gold).toArgb()
    private val ribbonAlpha = ((if (palette.eink) 0.12f else if (palette.dark) 0.24f else 0.34f) * 255).toInt()

    /** The box of the page's first line of verses and its text size, for the opening. */
    fun firstLine(width: Float, height: Float): Pair<Rect, Float>? {
        val slot = (height - 2 * insetY) / LINES_PER_PAGE
        val size = min((width - 2 * inset) * UNITS_PER_EM / LINE_UNITS, slot / LINE_EMS)
        val lineWidth = size * LINE_UNITS / UNITS_PER_EM
        val lines = loaded.page.lines
        val i = lines.indexOfFirst { it is MushafLine.Text }
        if (i < 0) return null
        val top = insetY + ((LINES_PER_PAGE - lines.size) / 2f + i) * slot
        val left = (width - lineWidth) / 2f
        return Rect(left, top, left + lineWidth, top + slot) to size
    }

    /** The box of the page's last line of verses: where the Khatma ends, on its last page. */
    fun lastLine(width: Float, height: Float): Rect? {
        val slot = (height - 2 * insetY) / LINES_PER_PAGE
        val size = min((width - 2 * inset) * UNITS_PER_EM / LINE_UNITS, slot / LINE_EMS)
        val lineWidth = size * LINE_UNITS / UNITS_PER_EM
        val lines = loaded.page.lines
        val i = lines.indexOfLast { it is MushafLine.Text }
        if (i < 0) return null
        val top = insetY + ((LINES_PER_PAGE - lines.size) / 2f + i) * slot
        val left = (width - lineWidth) / 2f
        return Rect(left, top, left + lineWidth, top + slot)
    }

    /**
     * The word under ([x], [y]) on a page drawn [width] by [height]: its line (index among the
     * page's lines, as in ayat.txt) and its place in that line. Null off the lines of verses.
     */
    fun tokenAt(width: Float, height: Float, x: Float, y: Float): Pair<Int, Int>? {
        val slot = (height - 2 * insetY) / LINES_PER_PAGE
        val size = min((width - 2 * inset) * UNITS_PER_EM / LINE_UNITS, slot / LINE_EMS)
        val lineWidth = size * LINE_UNITS / UNITS_PER_EM
        val left = (width - lineWidth) / 2f
        val lines = loaded.page.lines
        val firstSlot = (LINES_PER_PAGE - lines.size) / 2f
        val i = floor((y - insetY) / slot - firstSlot).toInt()
        val line = lines.getOrNull(i) as? MushafLine.Text ?: return null
        text.textSize = size
        val widths = FloatArray(line.tokens.size) { text.measureText(line.tokens[it]) }
        val gap = size * 0.06f
        val justify = LineLayout.shouldJustify(widths, lineWidth, gap, loaded.page.number <= 2)
        val xs = LineLayout.place(widths, left, left + lineWidth, gap, justify)
        val k = LineLayout.indexAt(xs, widths, x, reach = size * 0.6f) ?: return null
        return i to k
    }

    fun draw(canvas: NativeCanvas, width: Float, height: Float, mark: List<AyahSpan>? = null, lit: Float = 0f, ribbon: List<AyahSpan>? = null) {
        val slot = (height - 2 * insetY) / LINES_PER_PAGE
        val size = min((width - 2 * inset) * UNITS_PER_EM / LINE_UNITS, slot / LINE_EMS)
        val lineWidth = size * LINE_UNITS / UNITS_PER_EM
        val left = (width - lineWidth) / 2f
        val right = left + lineWidth
        text.textSize = size
        basmala.textSize = size
        title.textSize = size * 0.7f
        frame.strokeWidth = density

        val lines = loaded.page.lines
        // The two opening pages have 8 lines, set in the middle of the page as in print.
        val firstSlot = (LINES_PER_PAGE - lines.size) / 2f
        val opening = loaded.page.number <= 2
        lines.forEachIndexed { i, line ->
            val top = insetY + (firstSlot + i) * slot
            val centerY = top + slot / 2f
            when (line) {
                is MushafLine.SurahHeader -> drawHeader(canvas, line.surah, left, right, top, slot)
                is MushafLine.Basmala -> canvas.drawText(line.glyphs, width / 2f, baseline(basmala, centerY), basmala)
                is MushafLine.Text -> {
                    val marked = if (lit > 0f) mark?.firstOrNull { it.page == loaded.page.number && it.line == i } else null
                    val ribboned = ribbon?.firstOrNull { it.page == loaded.page.number && it.line == i }
                    drawLine(canvas, line.tokens, left, right, centerY, size, opening, marked?.let { it.first..it.last }, slot, lit, ribboned?.let { it.first..it.last })
                }
            }
        }
        // A quarter of a hizb begins: the star in the margin beside its line, as in print.
        for (n in QuarterMarks.on(loaded.page.number)) {
            val i = n - 1
            if (i !in lines.indices) continue
            // In quarters, the star closes the quarter before it: filled once that one is read.
            val read = quartersDone?.let { done -> Quarters.at(loaded.page.number, n)?.let { it - 1 <= done } ?: true } ?: true
            star(canvas, right + 9f * density, insetY + (firstSlot + i + 0.5f) * slot, 5.6f * density, read)
        }
    }

    private fun drawLine(
        canvas: NativeCanvas,
        tokens: List<String>,
        left: Float,
        right: Float,
        centerY: Float,
        size: Float,
        opening: Boolean,
        marked: IntRange? = null,
        slot: Float = 0f,
        lit: Float = 0f,
        ribboned: IntRange? = null,
    ) {
        val widths = FloatArray(tokens.size) { text.measureText(tokens[it]) }
        val gap = size * 0.06f
        val justify = LineLayout.shouldJustify(widths, right - left, gap, opening)
        val xs = LineLayout.place(widths, left, right, gap, justify)
        val y = baseline(text, centerY)
        // Where the reader stopped: a soft gold wash behind the ayah's words, drawn first, under
        // everything; the glyphs are drawn as they always are (owner, 25 Dec 2026).
        if (ribboned != null && !ribboned.isEmpty() && ribboned.last < tokens.size) {
            val from = ribboned.minOf { xs[it] }
            val to = ribboned.maxOf { xs[it] + widths[it] }
            val pad = gap * 2f
            rect.set(from - pad, centerY - slot * 0.46f, to + pad, centerY + slot * 0.46f)
            markPaint.color = ribbonColor
            markPaint.alpha = ribbonAlpha
            canvas.drawRoundRect(rect, slot * 0.22f, slot * 0.22f, markPaint)
        }
        if (marked != null && !marked.isEmpty() && marked.last < tokens.size) {
            // Behind the ayah's words, a soft wash of the accent (grey ink on E-Ink).
            val from = marked.minOf { xs[it] }
            val to = marked.maxOf { xs[it] + widths[it] }
            val pad = gap * 2f
            rect.set(from - pad, centerY - slot * 0.46f, to + pad, centerY + slot * 0.46f)
            markPaint.color = markColor
            markPaint.alpha = (lit * 0.17f * 255).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(rect, slot * 0.22f, slot * 0.22f, markPaint)
        }
        tokens.forEachIndexed { k, token ->
            canvas.drawTextRun(token, 0, token.length, 0, token.length, xs[k], y, true, text)
        }
    }

    private fun drawHeader(canvas: NativeCanvas, surah: Int, left: Float, right: Float, top: Float, slot: Float) {
        val inset = slot * 0.14f
        rect.set(left, top + inset, right, top + slot - inset)
        val radius = rect.height() / 2f
        canvas.drawRoundRect(rect, radius, radius, frame)
        // The inner frame's gap keeps to the frame's own scale on a small page (split screen, the
        // first page's sheet): a fixed 3 dp ate the frame there and the title touched it.
        val gap = min(3f * density, slot * 0.1f)
        rect.inset(gap, gap)
        canvas.drawRoundRect(rect, radius - gap, radius - gap, frame)

        val centerY = top + slot / 2f
        val r = rect.height() * 0.3f
        star(canvas, left + radius + r, centerY, r)
        star(canvas, right - radius - r, centerY, r)
        // The title's ink stays inside the inner frame at any size (unchanged at the reader's own).
        val name = surahTitle(surah)
        title.getTextBounds(name, 0, name.length, bounds)
        val room = rect.height() * 0.9f
        if (bounds.height() > room) title.textSize *= room / bounds.height()
        canvas.drawText(name, (left + right) / 2f, baseline(title, centerY), title)
    }

    /** The hizb star (۞), as everywhere else in Rattil. */
    private fun star(canvas: NativeCanvas, cx: Float, cy: Float, r: Float, filled: Boolean = true) {
        val points = StarGeometry.points(cx, cy, r)
        path.reset()
        path.moveTo(points[0], points[1])
        for (k in 1 until StarGeometry.CORNERS) path.lineTo(points[2 * k], points[2 * k + 1])
        path.close()
        if (filled) {
            canvas.drawPath(path, ornament)
            canvas.drawCircle(cx, cy, r * 0.3f, hole)
        } else {
            // Still ahead: the same star in outline, inside its own edge so it reaches no further.
            canvas.save()
            val k = (r - outline.strokeWidth / 2f) / r
            canvas.scale(k, k, cx, cy)
            canvas.drawPath(path, outline)
            canvas.restore()
        }
    }

    private fun baseline(paint: Paint, centerY: Float): Float {
        val metrics = paint.fontMetrics
        return centerY - (metrics.ascent + metrics.descent) / 2f
    }

    private fun textPaint(typeface: Typeface, color: Int) =
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            this.color = color
            // The QPC fonts' hint programs were made for low-resolution screens and blot
            // glyphs at phone sizes; draw the outlines as designed instead.
            hinting = Paint.HINTING_OFF
        }
}
