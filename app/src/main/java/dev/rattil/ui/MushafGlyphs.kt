package dev.rattil.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.rattil.data.MushafData
import dev.rattil.data.MushafDocument
import kotlinx.coroutines.CancellationException
import kotlin.math.min

/** How a run of Mushaf words is fitted into its box. */
enum class GlyphFit {
    /** Shrink the whole run until it fits. */
    Scale,

    /** Keep the size and show as many words as fit, then an ellipsis. */
    Truncate,
}

/**
 * Draws words of the Quran in the Mushaf's font, right to left, the font's own space between them
 * ([MushafPen]). Shared by the app's screens and the widgets.
 */
class GlyphRun(typeface: Typeface, color: Int) {
    private val pen = MushafPen(typeface, color)

    private val ellipsis = TextPaint(Paint.ANTI_ALIAS_FLAG)

    init {
        tint(color)
    }

    /** Changes the colour of the words (the ellipsis keeps 60 % of its opacity). */
    fun tint(color: Int) {
        pen.color = color
        ellipsis.color = (((color ushr 24) * 3 / 5) shl 24) or (color and 0xFFFFFF)
    }

    /**
     * Draws [glyphs] into a [width] × [height] box at [textSize] px: centred, or from the start
     * edge ([alignStart]: the right in an [rtlLayout], else the left).
     */
    fun draw(
        canvas: Canvas,
        glyphs: List<String>,
        width: Float,
        height: Float,
        textSize: Float,
        fit: GlyphFit,
        alignStart: Boolean,
        rtlLayout: Boolean,
        /** Told where the ink of the words stands in the box, for what is lined up with the letters. */
        onInk: ((RectF) -> Unit)? = null,
    ) {
        if (glyphs.isEmpty() || width <= 0f) return
        pen.textSize = textSize
        var words = MushafDocument.units(glyphs)
        var widths = pen.widths(words)
        var gap = pen.space
        fun total() = widths.sum() + gap * (words.size - 1)

        var mark = ""
        if (fit == GlyphFit.Truncate && total() > width) {
            ellipsis.textSize = textSize * 0.8f
            mark = "…"
            val room = width - ellipsis.measureText(mark) - gap
            var n = words.size
            while (n > 1 && widths.take(n).sum() + gap * (n - 1) > room) n--
            words = words.take(n)
            widths = widths.copyOf(n)
        }
        // Smaller where the box is narrower than the words, or lower than their marks: never cut.
        val across = width - if (mark.isEmpty()) 0f else gap + ellipsis.measureText(mark)
        val (above, below) = reach(words)
        val scale = minOf(1f, across / total(), height / (above + below))
        if (scale < 1f) {
            pen.textSize = textSize * scale
            ellipsis.textSize *= scale
            widths = pen.widths(words)
            gap = pen.space
        }
        val run = total() + if (mark.isEmpty()) 0f else gap + ellipsis.measureText(mark)
        // On the font's own middle, moved only as far as a mark would leave the box.
        val baseline = pen.baseline(height / 2f).coerceAtMost(height - below * scale).coerceAtLeast(above * scale)
        // Right to left: the first word on the right.
        var x = when {
            !alignStart -> min(width, (width + run) / 2f)
            rtlLayout -> width
            else -> min(width, run)
        }
        val ink = if (onInk != null) RectF() else null
        val box = Rect()
        words.forEachIndexed { i, word ->
            x -= widths[i]
            pen.draw(canvas, word, x, baseline)
            if (ink != null) {
                pen.bounds(word, box)
                ink.union(x + box.left, baseline + box.top, x + box.right, baseline + box.bottom)
            }
            x -= gap
        }
        if (mark.isNotEmpty()) {
            x -= ellipsis.measureText(mark)
            canvas.drawText(mark, x, baseline, ellipsis)
        }
        if (ink != null) onInk?.invoke(ink)
    }

    /** How far the ink of [words] goes above the baseline and below it, with a pixel to spare. */
    private fun reach(words: List<String>): Pair<Float, Float> {
        val box = Rect()
        var above = 1f
        var below = 1f
        for (word in words) {
            pen.bounds(word, box)
            above = maxOf(above, 1f - box.top)
            below = maxOf(below, 1f + box.bottom)
        }
        return above to below
    }

    /** The run as an image, for places that cannot draw text in a custom font (widgets). */
    fun bitmap(glyphs: List<String>, width: Int, height: Int, textSize: Float, fit: GlyphFit): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            // A picture is cut at its edge: room at either side for the strokes that pass a word's own.
            val side = textSize * 0.2f
            val canvas = Canvas(it).apply { translate(side, 0f) }
            draw(canvas, glyphs, width - 2 * side, height.toFloat(), textSize, fit, alignStart = false, rtlLayout = true)
        }
}

/**
 * Words of the Quran drawn in the Mushaf's font, centred in the box (or at the
 * layout's start). Draws nothing until the font is loaded; the box keeps its size meanwhile.
 */
@Composable
fun MushafGlyphs(
    mushaf: MushafData,
    glyphs: List<String>,
    color: Color,
    textSize: Dp,
    modifier: Modifier = Modifier,
    fit: GlyphFit = GlyphFit.Scale,
    alignStart: Boolean = false,
    onInk: ((RectF) -> Unit)? = null,
) {
    val run by produceState<GlyphRun?>(null, color) {
        value = try {
            GlyphRun(mushaf.typeface(), color.toArgb())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    val rtlLayout = LocalLayoutDirection.current == LayoutDirection.Rtl
    androidx.compose.foundation.Canvas(modifier) {
        val glyphRun = run ?: return@Canvas
        drawIntoCanvas {
            glyphRun.draw(it.nativeCanvas, glyphs, size.width, size.height, textSize.toPx(), fit, alignStart, rtlLayout, onInk)
        }
    }
}

/** One of [QuranLines], its words taken from the Mushaf itself. */
@Composable
fun QuranLineView(
    mushaf: MushafData,
    line: QuranLine,
    color: Color,
    modifier: Modifier = Modifier,
    textSize: Dp = 22.dp,
    alignStart: Boolean = false,
    onInk: ((RectF) -> Unit)? = null,
) {
    val words by produceState(emptyList<String>(), line) {
        value = try {
            mushaf.words(line)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
    MushafGlyphs(mushaf, words, color, textSize, modifier, alignStart = alignStart, onInk = onInk)
}