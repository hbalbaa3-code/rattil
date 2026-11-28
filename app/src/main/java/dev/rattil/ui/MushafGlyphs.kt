package dev.rattil.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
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
 * Draws words of the Quran in their own Mushaf page font, right to left, with hinting off (the
 * QPC hint programs blot glyphs at phone sizes). Shared by the app's screens and the widgets.
 */
class GlyphRun(typeface: Typeface, color: Int) {
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.typeface = typeface
        this.color = color
        hinting = Paint.HINTING_OFF
    }

    private val ellipsis = TextPaint(Paint.ANTI_ALIAS_FLAG)

    init {
        tint(color)
    }

    /** Changes the colour of the words (the ellipsis keeps 60 % of its opacity). */
    fun tint(color: Int) {
        paint.color = color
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
    ) {
        if (glyphs.isEmpty() || width <= 0f) return
        paint.textSize = textSize
        val gap = textSize * 0.12f
        var words = glyphs
        var widths = FloatArray(words.size) { paint.measureText(words[it]) }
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
        } else if (total() > width) {
            paint.textSize = textSize * width / total()
            widths = FloatArray(words.size) { paint.measureText(words[it]) }
        }
        val scale = paint.textSize / textSize
        val run = widths.sum() + gap * scale * (words.size - 1) +
            if (mark.isEmpty()) 0f else gap + ellipsis.measureText(mark)
        val metrics = paint.fontMetrics
        val baseline = height / 2f - (metrics.ascent + metrics.descent) / 2f
        // Right to left: the first word on the right.
        var x = when {
            !alignStart -> min(width, (width + run) / 2f)
            rtlLayout -> width
            else -> min(width, run)
        }
        words.forEachIndexed { i, word ->
            x -= widths[i]
            canvas.drawTextRun(word, 0, word.length, 0, word.length, x, baseline, true, paint)
            x -= gap * scale
        }
        if (mark.isNotEmpty()) {
            x -= ellipsis.measureText(mark)
            canvas.drawText(mark, x, baseline, ellipsis)
        }
    }

    /** The run as an image, for places that cannot draw text in a custom font (widgets). */
    fun bitmap(glyphs: List<String>, width: Int, height: Int, textSize: Float, fit: GlyphFit): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            draw(Canvas(it), glyphs, width.toFloat(), height.toFloat(), textSize, fit, alignStart = false, rtlLayout = true)
        }
}

/**
 * Words of the Quran drawn in their own Mushaf page font, centred in the box (or at the
 * layout's start). Draws nothing until the font is loaded; the box keeps its size meanwhile.
 */
@Composable
fun MushafGlyphs(
    mushaf: MushafData,
    page: Int,
    glyphs: List<String>,
    color: Color,
    textSize: Dp,
    modifier: Modifier = Modifier,
    fit: GlyphFit = GlyphFit.Scale,
    alignStart: Boolean = false,
) {
    val run by produceState<GlyphRun?>(null, page, color) {
        value = try {
            GlyphRun(mushaf.typeface(page), color.toArgb())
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
            glyphRun.draw(it.nativeCanvas, glyphs, size.width, size.height, textSize.toPx(), fit, alignStart, rtlLayout)
        }
    }
}

/** Convenience for one of [QuranLines]. */
@Composable
fun QuranLineView(mushaf: MushafData, line: QuranLine, color: Color, modifier: Modifier = Modifier, textSize: Dp = 22.dp) {
    MushafGlyphs(mushaf, line.page, line.glyphs, color, textSize, modifier)
}
