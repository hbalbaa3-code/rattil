package dev.rattil.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import dev.rattil.data.PrintedLayout
import java.nio.IntBuffer
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Measures and draws the words of the Mushaf in the Complex's own font, exactly as the font has
 * them: joining and kerning on, nothing moved, stretched or drawn by hand. Every place that draws
 * them goes through it: the reader, Home, search and the widgets.
 *
 * A word is always one run from right to left, whatever the phone's language. Hinting is off: at a
 * phone's sizes it bends the outlines, which are drawn as designed instead.
 */
internal class MushafPen(typeface: Typeface, color: Int) {
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        this.typeface = typeface
        this.color = color
        hinting = Paint.HINTING_OFF
    }

    var textSize: Float
        get() = paint.textSize
        set(value) { paint.textSize = value }

    var color: Int
        get() = paint.color
        set(value) { paint.color = value }

    /** The font's own space, between words. */
    val space: Float get() = width(" ")

    fun width(text: String): Float = paint.getRunAdvance(text, 0, text.length, 0, text.length, true, text.length)

    /** Whether the font itself has [text]'s glyph (no other font standing in for it). */
    fun hasGlyph(text: String): Boolean = paint.hasGlyph(text)

    fun widths(words: List<String>) = FloatArray(words.size) { width(words[it]) }

    /** The ink's box about the word's left end on the baseline. */
    fun bounds(text: String, box: Rect) = paint.getTextBounds(text, 0, text.length, box)

    /** The baseline that centres a line of words on [centerY], room above and below for every mark of the font. */
    fun baseline(centerY: Float): Float = centerY + (HIGHEST - LOWEST) / 2f * paint.textSize

    /** Draws [text] with its left edge at [x]. */
    fun draw(canvas: Canvas, text: String, x: Float, y: Float) =
        canvas.drawTextRun(text, 0, text.length, 0, text.length, x, y, true, paint)

    /**
     * The outlines of [text]'s glyph as the font has them, at [size], from its left end on the
     * baseline; an outline the font stores twice over is there once.
     */
    fun outline(text: String, size: Float): Path {
        val whole = Path()
        val before = paint.textSize
        paint.textSize = size
        paint.getTextPath(text, 0, text.length, 0f, 0f, whole)
        paint.textSize = before
        val seen = HashSet<List<Int>>()
        val once = Path()
        val box = RectF()
        val measure = PathMeasure(whole, false)
        do {
            val one = Path()
            if (!measure.getSegment(0f, measure.length, one, true)) continue
            one.close()
            one.computeBounds(box, true)
            // A twin lies on the very same points: the same box and the same length round.
            val key = listOf(box.left, box.top, box.right, box.bottom, measure.length).map { (it * 8f / size * PrintedLayout.UNITS_PER_EM).roundToInt() }
            if (seen.add(key)) once.addPath(one)
        } while (measure.nextContour())
        return once
    }

    /** Draws [outline], scaled by [scale], with its left end at [x] on the baseline [y], in this pen's colour. */
    fun draw(canvas: Canvas, outline: Path, scale: Float, x: Float, y: Float) {
        matrix.setScale(scale, scale)
        matrix.postTranslate(x, y)
        outline.transform(matrix, placed)
        canvas.drawPath(placed, paint)
    }

    private val matrix = Matrix()
    private val placed = Path()

    companion object {
        /** How far any word's marks reach above the baseline and below it, in ems (MushafDocumentTest): together, just under one PageFlow.MIN_PITCH. */
        const val HIGHEST = 1.2183f
        const val LOWEST = 0.6215f
    }
}

/**
 * How far the ink of a word reaches, from the word as [pen] draws it, pixel by pixel. The phone's own
 * answer ([MushafPen.bounds]) is not of that drawing: Android 10 and 11 round it coarsely, and lay a
 * word with its ayah's number out in another order than the one drawn. Not for two threads at once.
 */
internal class InkRuler(private val pen: MushafPen) {
    private var picture: Bitmap? = null
    private var pixels = IntArray(0)

    /** The ink's box about the word's left end on the baseline, in whole pixels; empty if nothing is drawn. */
    fun measure(text: String, box: Rect) {
        // Room all round, so that ink out of its place is still in the picture: an em at the sides, as
        // the line over the words of a prostration passes its own word by nearly one.
        val side = ceil(pen.textSize).toInt()
        val room = side / 8
        // Four pixels to a number: a whole number of numbers to a row.
        val across = (ceil(pen.width(text)).toInt() + 2 * side) / 4 + 1
        val width = across * 4
        val up = ceil(pen.textSize * MushafPen.HIGHEST).toInt() + room
        val height = up + ceil(pen.textSize * MushafPen.LOWEST).toInt() + room
        val bitmap = picture?.takeIf { it.allocationByteCount >= width * height }
            ?.apply { reconfigure(width, height, Bitmap.Config.ALPHA_8) }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8).also { picture = it }
        check(bitmap.rowBytes == width)
        bitmap.eraseColor(0)
        pen.draw(Canvas(bitmap), text, side.toFloat(), up.toFloat())
        if (pixels.size < across * height) pixels = IntArray(across * height)
        val ink = pixels
        bitmap.copyPixelsToBuffer(IntBuffer.wrap(ink))

        var left = width
        var right = -1
        var top = -1
        var bottom = -1
        for (y in 0 until height) {
            val start = y * across
            val end = start + across - 1
            var a = start
            while (a <= end && ink[a] == 0) a++
            if (a > end) continue
            var b = end
            while (ink[b] == 0) b--
            // The leftmost pixel of the four is the number's lowest byte.
            left = minOf(left, (a - start) * 4 + ink[a].countTrailingZeroBits() / 8)
            right = maxOf(right, (b - start) * 4 + 3 - ink[b].countLeadingZeroBits() / 8)
            if (top < 0) top = y
            bottom = y
        }
        if (top < 0) box.setEmpty() else box.set(left - side, top - up, right + 1 - side, bottom + 1 - up)
    }
}
