package dev.rattil.ui.reader

import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.rattil.data.LoadedPage
import dev.rattil.data.MushafDocument
import dev.rattil.model.AyahSpan
import dev.rattil.model.Quarters
import dev.rattil.ui.MushafPen
import dev.rattil.ui.StarGeometry
import dev.rattil.ui.SurahName
import dev.rattil.ui.theme.Palette
import kotlin.math.min

/**
 * Where each page on screen is drawn, and how: so a press on the reader can be traced to the word
 * under it (the ayah meaning). Only provided when that is on; plain map, read only on a press.
 */
internal class PageHits {
    class Hit(val coordinates: LayoutCoordinates, val painter: PageDrawing)

    val pages = HashMap<Int, Hit>()
}

internal val LocalPageHits = compositionLocalOf<PageHits?> { null }

/**
 * One Mushaf page, its words set in lines of the screen's width ([PageFlow]), coloured by the
 * look. [margin] is the page's margin, inside the canvas: the canvas is its own layer, which cuts
 * whatever is drawn past its edge, and a letter's stroke may reach past the line's end (owner,
 * build 153: first letters cut on pages 12, 14, 15).
 */
@Composable
fun MushafCanvas(
    loaded: LoadedPage,
    palette: Palette,
    modifier: Modifier = Modifier,
    margin: Dp = 0.dp,
    marginY: Dp = 0.dp,
    mark: Mark? = null,
    onFirstLine: ((bounds: Rect, textSize: Float) -> Unit)? = null,
    onLastLine: ((bounds: Rect) -> Unit)? = null,
    /**
     * Read in quarters: how many are wholly read in this Khatma. The signs (۞) of those still
     * ahead are paler. Null: every sign alike, as in print.
     */
    quartersDone: Int? = null,
    /** The words' size when the page scrolls, in pixels; null: the whole page within the canvas. */
    textSize: Float? = null,
) {
    val density = LocalDensity.current.density
    val assets = LocalContext.current.assets
    val inset = margin.value * density
    val insetY = marginY.value * density
    val painter: PageDrawing = remember(loaded, palette, density, inset, insetY, quartersDone, textSize) {
        if (loaded.printed != null) {
            PrintedPainter(loaded, palette, PrintedHeading.of(assets), inset, insetY, quartersDone, toWidth = textSize != null)
        } else {
            PagePainter(loaded, palette, { SurahName.of(assets, it) }, density, inset, insetY, quartersDone, textSize)
        }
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
    // picture instead of drawing the page's words again on every frame of the turn.
    Canvas(modifier.then(report).then(reportLast).then(register).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val lit = mark?.alpha?.invoke() ?: 0f
        drawIntoCanvas { painter.draw(it.nativeCanvas, size.width, size.height, mark?.spans, lit) }
    }
}

/** How tall [loaded]'s lines are with its words at [textSize] on a page [width] wide, [margin] or more of it on either side (printed: fitted to the width). */
internal fun mushafPageHeight(loaded: LoadedPage, width: Float, margin: Float, textSize: Float): Float =
    if (loaded.printed != null) PrintedPainter.heightFor(loaded, width - 2 * margin)
    else PageFlow.of(loaded.page, width - 2 * PageFlow.side(margin, textSize), null, textSize, emsOf(loaded)).height

/** How tall [loaded]'s lines are where the whole page is fitted into [width] by [height], [margin] or more of the width on either side. */
internal fun mushafLinesHeight(loaded: LoadedPage, width: Float, margin: Float, height: Float): Float {
    if (loaded.printed != null) return PrintedPainter.linesHeight(loaded, width - 2 * margin, height)
    val w = width - 2 * wholeSide(margin, width)
    return PageFlow.of(loaded.page, w, height, PageFlow.usualSize(w, height), emsOf(loaded)).height
}

/** The margin beside a page shown whole, [width] wide: [least], more on a wide tablet, where the letters are large. */
private fun wholeSide(least: Float, width: Float): Float = PageFlow.side(least, PageFlow.widestSize(width - 2 * least))

/** A text's width in ems, as the phone's text engine measures it in the Mushaf's font. */
private fun emsOf(loaded: LoadedPage): (String) -> Float {
    val pen = MushafPen(loaded.font, 0).apply { textSize = EM }
    return { pen.width(it) / EM }
}

private const val EM = 2048f

/** Draws a page onto any canvas: the reader, and the proof renders of all 604 pages. */
internal class PagePainter(
    private val loaded: LoadedPage,
    private val palette: Palette,
    /** A surah's name as the print draws it, for the heading over the surah. */
    private val surahName: (Int) -> SurahName,
    private val density: Float,
    /** The least margin on either side, inside the canvas, where strokes may go: larger letters have more. */
    private val least: Float = 0f,
    /** The same above and below. */
    private val insetY: Float = 0f,
    /** Quarters wholly read (their signs in the accent, those ahead paler); null: all alike. */
    private val quartersDone: Int? = null,
    /** The size of the words on a page that scrolls; null: the whole page fitted to the canvas. */
    private val textSize: Float? = null,
) : PageDrawing {
    private val ink = palette.ink.toArgb()
    private val accent = palette.accent.toArgb()
    private val ahead = palette.muted.toArgb()
    private val paper = palette.background.toArgb()

    private val text = MushafPen(loaded.font, ink)
    private val title = SurahName.ink(ink)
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
    private val rect = RectF()
    private val path = Path()
    private val markColor = (if (palette.eink) palette.ink else palette.accent).toArgb()
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val ems = emsOf(loaded)
    private var laid: PageFlow? = null
    private var laidFor = 0f to 0f

    /** The margin on either side of the lines last laid. */
    var inset = least
        private set

    /** The page's lines on a canvas [width] by [height]; worked out once for a size. */
    fun flow(width: Float, height: Float): PageFlow {
        laid?.let { if (laidFor == width to height) return it }
        inset = if (textSize == null) wholeSide(least, width) else PageFlow.side(least, textSize)
        val w = width - 2 * inset
        val h = height - 2 * insetY
        return PageFlow.of(loaded.page, w, if (textSize == null) h else null, textSize ?: PageFlow.usualSize(w, h), ems).also {
            laid = it
            laidFor = width to height
        }
    }

    /** The box of the page's first line of verses and its text size, for the opening. */
    override fun firstLine(width: Float, height: Float): Pair<Rect, Float>? {
        val flow = flow(width, height)
        val i = flow.rows.indexOfFirst { it is PageFlow.Row.Words }
        return if (i < 0) null else box(flow, i, width) to flow.textSize
    }

    /** The box of the page's last line of verses: where the Khatma ends, on its last page. */
    override fun lastLine(width: Float, height: Float): Rect? {
        val flow = flow(width, height)
        val i = flow.rows.indexOfLast { it is PageFlow.Row.Words }
        return if (i < 0) null else box(flow, i, width)
    }

    private fun box(flow: PageFlow, row: Int, width: Float): Rect {
        val top = insetY + flow.rowTop(row)
        return Rect(inset, top, width - inset, top + flow.pitch)
    }

    /**
     * The word under ([x], [y]) on a page drawn [width] by [height], by its place in the
     * document's page: its line and its number in that line (AyahSpan). Null off the lines of verses.
     */
    override fun tokenAt(width: Float, height: Float, x: Float, y: Float): Pair<Int, Int>? {
        val flow = flow(width, height)
        val row = flow.rowAt(y - insetY)?.let { flow.rows[it] } as? PageFlow.Row.Words ?: return null
        val piece = PageFlow.nearest(row.pieces, x - inset, reach = flow.textSize * 0.6f) ?: return null
        return piece.words.first().let { it.line to it.token }
    }

    override fun draw(canvas: NativeCanvas, width: Float, height: Float, mark: List<AyahSpan>?, lit: Float) {
        val flow = flow(width, height)
        val spans = if (lit > 0f) mark?.filter { it.page == loaded.page.number }.orEmpty() else emptyList()
        frame.strokeWidth = density
        // The signs on the page are its quarters, in order.
        val signs = if (quartersDone != null && !palette.eink) Quarters.signsOn(loaded.page.number).iterator() else null
        flow.rows.forEachIndexed { i, row ->
            val top = insetY + flow.rowTop(i)
            val centerY = top + flow.pitch / 2f
            when (row) {
                is PageFlow.Row.Header -> {
                    // No taller than the frame's width allows the longest name.
                    val tall = min(flow.pitch, (width - 2 * inset) * HEADER_SHARE)
                    drawHeader(canvas, row.surah, inset, width - inset, centerY - tall / 2f, tall)
                }
                is PageFlow.Row.Basmala -> {
                    text.color = ink
                    text.textSize = flow.textSize
                    val natural = text.width(row.text)
                    if (natural > width - 2 * inset) text.textSize = flow.textSize * (width - 2 * inset) / natural
                    text.draw(canvas, row.text, (width - text.width(row.text)) / 2f, text.baseline(centerY))
                }
                is PageFlow.Row.Words -> {
                    text.textSize = flow.textSize
                    val y = text.baseline(centerY)
                    if (spans.isNotEmpty()) wash(canvas, row, spans, centerY, flow, lit)
                    for (piece in row.pieces) drawPiece(canvas, piece, y, signs)
                }
            }
        }
    }

    /** Behind the lit ayah's words, a soft wash of the accent (grey ink on E-Ink). */
    private fun wash(canvas: NativeCanvas, row: PageFlow.Row.Words, spans: List<AyahSpan>, centerY: Float, flow: PageFlow, lit: Float) {
        val marked = row.pieces.filter { p -> p.words.any { w -> spans.any { it.line == w.line && w.token in it.first..it.last } } }
        if (marked.isEmpty()) return
        val pad = flow.textSize * 0.12f
        val half = min(flow.pitch, flow.textSize * PageFlow.READING_PITCH) * 0.47f
        rect.set(inset + marked.minOf { it.x } - pad, centerY - half, inset + marked.maxOf { it.x + it.width } + pad, centerY + half)
        markPaint.color = markColor
        markPaint.alpha = (lit * 0.17f * 255).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(rect, half * 0.48f, half * 0.48f, markPaint)
    }

    /**
     * A word, or words never parted, as the font draws them. Where a quarter of a hizb begins, its
     * sign (۞) is in the accent, or paler while the quarter before it is still to be read: the
     * same glyph in the same place, in another ink (E-Ink: the same ink).
     */
    private fun drawPiece(canvas: NativeCanvas, piece: PageFlow.Piece, y: Float, signs: Iterator<Int>?) {
        val x = inset + piece.x
        text.color = ink
        if (piece.text[0] != MushafDocument.QUARTER) {
            text.draw(canvas, piece.text, x, y)
            return
        }
        val rest = piece.text.substring(1)
        text.draw(canvas, rest, x, y)
        val opens = if (signs?.hasNext() == true) signs.next() else null
        text.color = when {
            palette.eink -> ink
            opens != null && quartersDone != null && opens - 1 > quartersDone -> ahead
            else -> accent
        }
        text.draw(canvas, MushafDocument.QUARTER.toString(), x + text.width(rest), y)
        text.color = ink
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
        // «سورة» and the name as the print draws them, inside the inner frame at any size.
        surahName(surah).drawHeading(canvas, title, (left + right) / 2f, centerY, rect.height() * 0.9f)
    }

    /** The hizb star (۞), as everywhere else in Rattil. */
    private fun star(canvas: NativeCanvas, cx: Float, cy: Float, r: Float) {
        val points = StarGeometry.points(cx, cy, r)
        path.reset()
        path.moveTo(points[0], points[1])
        for (k in 1 until StarGeometry.CORNERS) path.lineTo(points[2 * k], points[2 * k + 1])
        path.close()
        canvas.drawPath(path, ornament)
        canvas.drawCircle(cx, cy, r * 0.3f, hole)
    }

    private companion object {
        /** A surah's heading, at most this share of its width tall. */
        const val HEADER_SHARE = 0.11f
    }
}
