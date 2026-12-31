package dev.rattil.ui.reader

import android.content.res.AssetManager
import android.graphics.Canvas as NativeCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.PathParser
import dev.rattil.data.LoadedPage
import dev.rattil.data.PrintedLayout
import dev.rattil.data.PrintedLayout.Companion.UNITS_PER_EM
import dev.rattil.model.AyahSpan
import dev.rattil.model.Quarters
import dev.rattil.ui.MushafPen
import dev.rattil.ui.theme.Palette
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** What the reader asks of a page as it is drawn, whichever way: in lines of the screen's width, or printed. */
internal interface PageDrawing {
    /** The box of the page's first line of verses and its words' size, for the opening. */
    fun firstLine(width: Float, height: Float): Pair<Rect, Float>?

    /** The box of the page's last line of verses: where the Khatma ends, on its last page. */
    fun lastLine(width: Float, height: Float): Rect?

    /** The word under ([x], [y]), by its place in the document's page: its line and token (AyahSpan). */
    fun tokenAt(width: Float, height: Float, x: Float, y: Float): Pair<Int, Int>?

    fun draw(canvas: NativeCanvas, width: Float, height: Float, mark: List<AyahSpan>? = null, lit: Float = 0f)
}

/**
 * The heading's band over a surah as the Complex's 1441H print draws it, its cartouche left open
 * for the name (assets/printed/heading.txt, tools/printed/header_frame.py: the print's own curves).
 */
internal class PrintedHeading(val width: Float, val height: Float, val path: Path) {
    companion object {
        private const val FILE = "printed/heading.txt"

        /** Print points to font units of the page's usual size: 300 / 72 print pixels a point, 64 / 2500 a unit. */
        const val UNITS_PER_POINT = 300f / 72f / (64f / UNITS_PER_EM)

        @Volatile private var read: PrintedHeading? = null

        fun of(assets: AssetManager): PrintedHeading = read ?: synchronized(this) {
            read ?: assets.open(FILE).bufferedReader().use { r ->
                val (w, h) = r.readLine().split(' ').map(String::toFloat)
                PrintedHeading(w, h, PathParser.createPathFromPathData(r.readLine()).apply { fillType = Path.FillType.EVEN_ODD })
            }.also { read = it }
        }
    }
}

/**
 * A page as the Complex's print sets it ([LoadedPage.printed]): each glyph of its QCF4 fonts drawn
 * whole, at one size, where the print has it; nothing stretched, moved or drawn by hand. The page
 * is fitted to the canvas (or to its width, on a page that scrolls), its proportions kept; where
 * the screen is taller than the page, its fifteen lines stand further apart, evenly, so that they
 * begin and end in the same places on every phone (owner, 30 Dec 2026). Only the lines move, whole.
 */
internal class PrintedPainter(
    loaded: LoadedPage,
    private val palette: Palette,
    private val heading: PrintedHeading,
    /** The margin on either side, inside the canvas, where strokes may go. */
    private val inset: Float = 0f,
    /** The same above and below. */
    private val insetY: Float = 0f,
    /** Quarters wholly read (their signs in the accent, those ahead paler); null: all alike. */
    private val quartersDone: Int? = null,
    /** The page as wide as the canvas and as tall as that makes it (a page that scrolls). */
    private val toWidth: Boolean = false,
) : PageDrawing {
    private val printed = checkNotNull(loaded.printed) { "not a printed page" }
    private val page = printed.page
    private val number = page.number
    private val layout = printed.layout

    private val ink = palette.ink.toArgb()
    private val accent = palette.accent.toArgb()
    private val ahead = palette.muted.toArgb()
    private val pens = HashMap<Int, MushafPen>()
    private fun pen(font: Int) = pens.getOrPut(font) { MushafPen(printed.font(font), ink) }

    private val band = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = (if (palette.eink) palette.ink else palette.accent).toArgb()
        alpha = if (palette.eink) 40 else 56
    }
    private val markColor = (if (palette.eink) palette.ink else palette.accent).toArgb()
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rect = RectF()
    private val matrix = Matrix()
    private val bandPath = Path()

    /**
     * The two opening pages stand in the middle of the page, across and down, as their lines do in
     * the print's ornament (there, the ornament is not where the other pages' column is).
     */
    private val across: Int = if (number > 2) 0 else {
        val glyphs = page.lines.flatMap { l -> l.glyphs.map { l to it } }
        val right = glyphs.minOf { (l, g) -> g.x - g.advance * l.em / 1000 }
        val left = glyphs.maxOf { (_, g) -> g.x }
        layout.column / 2 - (left + right) / 2
    }

    private val shift: Int = if (number > 2) 0 else {
        val top = page.lines.first().let { it.baseline - it.em * UNITS_PER_EM / 1000 }
        val bottom = page.lines.last().let { it.baseline + it.em * UNITS_PER_EM / 2000 }
        PrintedLayout.HEIGHT / 2 - (top + bottom) / 2
    }

    /** Pixels per font unit, and where the page's column begins: worked out once for a size. */
    private var fitFor = 0f to 0f
    private var scale = 0f
    private var right = 0f
    private var top = 0f

    /** What each line stands further from the one before it than the print has it, in pixels. */
    private var apart = 0f

    private fun fit(width: Float, height: Float) {
        if (fitFor == width to height && scale > 0f) return
        val w = width - 2 * inset
        val h = height - 2 * insetY
        scale = if (toWidth) w / layout.column else min(w / layout.column, h / PrintedLayout.HEIGHT)
        right = inset + (w + layout.column * scale) / 2f
        val spare = if (toWidth) 0f else max(0f, h - PrintedLayout.HEIGHT * scale)
        // The two opening pages keep the print's lines, in the middle of the page.
        apart = if (number > 2) spare / (LINES - 1) else 0f
        top = if (number > 2) insetY else insetY + spare / 2f
        fitFor = width to height
    }

    private fun baseline(line: PrintedLayout.Line) = top + (line.baseline + shift) * scale + page.lines.indexOf(line) * apart

    /**
     * A line's middle, where its wash is centred: on the print's grid of lines, or
     * on the two opening pages, as far over the baseline as the print's lines stand over theirs.
     */
    private fun middle(line: PrintedLayout.Line): Float {
        val i = page.lines.indexOf(line)
        return if (number > 2) top + (PrintedLayout.TOP + FIRST_MIDDLE + i * layout.pitch) * scale + i * apart
        else baseline(line) - BELOW_MIDDLE * line.em / 1000f * scale
    }

    private fun size(line: PrintedLayout.Line) = UNITS_PER_EM * scale * line.em / 1000f

    private fun left(g: PrintedLayout.Glyph) = right - (g.x + across) * scale

    private fun span(line: PrintedLayout.Line, g: PrintedLayout.Glyph) = g.advance * size(line) / UNITS_PER_EM

    private fun box(line: PrintedLayout.Line): Rect {
        val half = layout.pitch * scale * line.em / 1000f / 2f
        val m = middle(line)
        return Rect(right - layout.column * scale, m - half, right, m + half)
    }

    /** Where [g] of [line] stands drawn on a canvas [width] by [height]: its middle across, and the line's middle. */
    fun middleOf(width: Float, height: Float, line: PrintedLayout.Line, g: PrintedLayout.Glyph): Pair<Float, Float> {
        fit(width, height)
        return left(g) + span(line, g) / 2f to middle(line)
    }

    override fun firstLine(width: Float, height: Float): Pair<Rect, Float>? {
        fit(width, height)
        val line = page.lines.firstOrNull { it.kind == PrintedLayout.Kind.Words } ?: return null
        return box(line) to size(line)
    }

    override fun lastLine(width: Float, height: Float): Rect? {
        fit(width, height)
        return page.lines.lastOrNull { it.kind == PrintedLayout.Kind.Words }?.let(::box)
    }

    override fun tokenAt(width: Float, height: Float, x: Float, y: Float): Pair<Int, Int>? {
        fit(width, height)
        val line = page.lines.filter { it.kind == PrintedLayout.Kind.Words }
            .minByOrNull { abs(middle(it) - y) }
            ?.takeIf { abs(middle(it) - y) <= (layout.pitch * scale * it.em / 1000f + apart) / 2f } ?: return null
        val reach = size(line) * 0.6f
        // The glyph under the finger; where two overlap (the print sets some words into each
        // other), the one whose middle is nearer.
        val g = line.glyphs.minByOrNull { g ->
            val l = left(g)
            val r = l + span(line, g)
            when {
                x < l -> l - x
                x > r -> x - r
                else -> -1f / (1f + abs(x - (l + r) / 2f))
            }
        }?.takeIf { g ->
            val l = left(g)
            x >= l - reach && x <= l + span(line, g) + reach
        } ?: return null
        // The ayah's words on this page, as the document has them: its first piece here.
        val s = printed.ayat.of(g.surah, g.ayah).firstOrNull { it.page == number } ?: return null
        return s.line to s.first
    }

    override fun draw(canvas: NativeCanvas, width: Float, height: Float, mark: List<AyahSpan>?, lit: Float) {
        fit(width, height)
        val lighted = if (lit > 0f) {
            mark.orEmpty().filter { it.page == number }.mapNotNullTo(HashSet()) { printed.ayat.at(number, it.line, it.first) }
        } else {
            emptySet()
        }
        // The page's quarter signs are its quarters, in order; if they ever differ, all alike.
        val opening = if (quartersDone != null && !palette.eink) Quarters.signsOn(number) else null
        val signs = page.lines.sumOf { l -> l.glyphs.count { it.type == PrintedLayout.QUARTER } }
        val quarters = opening?.takeIf { it.size == signs }?.iterator()
        for (line in page.lines) {
            if (line.kind == PrintedLayout.Kind.SurahName) drawBand(canvas, line)
            if (lighted.isNotEmpty()) wash(canvas, line, lighted, lit)
            val size = size(line)
            val y = baseline(line)
            for (g in line.glyphs) {
                val pen = pen(g.font)
                pen.textSize = size
                pen.color = when {
                    g.type != PrintedLayout.QUARTER || palette.eink -> ink
                    else -> {
                        val opens = if (quarters?.hasNext() == true) quarters.next() else null
                        if (opens != null && quartersDone != null && opens - 1 > quartersDone) ahead else accent
                    }
                }
                if (twice(g)) {
                    pen.draw(canvas, outline(g), size / UNITS_PER_EM, left(g), y)
                } else {
                    pen.draw(canvas, g.text, left(g), y)
                }
            }
        }
    }

    /** Whether the font stores [g]'s outlines twice, one on the other: drawn as text, its edges come out heavy. */
    private fun twice(g: PrintedLayout.Glyph) = (layout.fonts[g.font].name to g.code) in TWICE

    private val outlines = HashMap<Pair<Int, Int>, Path>()

    /** The outlines of [g] at [UNITS_PER_EM], as its font has them, each once. */
    private fun outline(g: PrintedLayout.Glyph) =
        outlines.getOrPut(g.font to g.code) { pen(g.font).outline(g.text, UNITS_PER_EM.toFloat()) }

    /**
     * The middle of a surah's name, from its highest stroke to its lowest: its frame is centred
     * there, so the name stands in the middle of it wherever the print's line has it.
     */
    private fun nameMiddle(line: PrintedLayout.Line, name: PrintedLayout.Glyph): Float {
        outline(name).computeBounds(rect, true)
        return baseline(line) + rect.centerY() * size(line) / UNITS_PER_EM
    }

    /** The print's band across the column, its cartouche open for the name, in a soft tone of the accent. */
    private fun drawBand(canvas: NativeCanvas, line: PrintedLayout.Line) {
        val k = PrintedHeading.UNITS_PER_POINT * scale * line.em / 1000f
        matrix.setScale(k, k)
        // Its right edge is the column's; the name's glyph stands centred in it, as in print.
        val name = line.glyphs.first()
        val centre = left(name) + span(line, name) / 2f
        matrix.postTranslate(centre + heading.width * k / 2f, nameMiddle(line, name))
        heading.path.transform(matrix, bandPath)
        canvas.drawPath(bandPath, band)
    }

    /** Behind the lit ayah's words on a line, a soft wash of the accent (grey ink on E-Ink). */
    private fun wash(canvas: NativeCanvas, line: PrintedLayout.Line, lighted: Set<Pair<Int, Int>>, lit: Float) {
        if (line.kind != PrintedLayout.Kind.Words) return
        val marked = line.glyphs.filter { (it.surah to it.ayah) in lighted }
        if (marked.isEmpty()) return
        val pad = size(line) * 0.05f
        val half = layout.pitch * scale * line.em / 1000f * 0.47f
        val m = middle(line)
        rect.set(marked.minOf { left(it) } - pad, m - half, marked.maxOf { left(it) + span(line, it) } + pad, m + half)
        markPaint.color = markColor
        markPaint.alpha = (lit * 0.17f * 255).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(rect, half * 0.48f, half * 0.48f, markPaint)
    }

    companion object {
        /** The glyphs whose outlines their font stores twice (all 48 fonts were searched, 28 Dec 2026). */
        private val TWICE = setOf(
            "QCF4_QBSML" to 0xf100, // the name of al-Fatihah
            "QCF4_Hafs_09_W" to 0xf3cd, // 5:33, two words
            "QCF4_Hafs_09_W" to 0xf3cf,
            "QCF4_Hafs_19_W" to 0xf5dc,
            "QCF4_Hafs_36_W" to 0xf65b, // 39:75, its stop sign
        )

        /** How far a line's baseline stands below its middle on the print, in font units (22.4 print pixels). */
        const val BELOW_MIDDLE = 875

        /** The first line's middle on the print, in font units below the baselines' reference (57 print pixels). */
        const val FIRST_MIDDLE = 2227

        /** The lines of every page but the two opening ones. */
        const val LINES = 15

        /** A printed page's height for [width], fitted to the width, before the margins. */
        fun heightFor(loaded: LoadedPage, width: Float): Float =
            width * PrintedLayout.HEIGHT / checkNotNull(loaded.printed).layout.column

        /** How tall a printed page is within [width] by [height]: all of it, but for the two opening pages. */
        fun linesHeight(loaded: LoadedPage, width: Float, height: Float): Float =
            if (loaded.page.number > 2) height else min(height, heightFor(loaded, width))
    }
}
