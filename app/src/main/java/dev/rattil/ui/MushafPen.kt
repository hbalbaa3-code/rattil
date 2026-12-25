package dev.rattil.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import dev.rattil.data.PrintPlaces

/**
 * Measures and draws the words of one Mushaf page in its own font, as the page is printed. Every
 * place that draws them goes through it: the reader, Home, search and the widgets.
 *
 * - Hinting off: the fonts' hint programs were made for low-resolution screens and blot glyphs at
 *   phone sizes; the outlines are drawn as designed instead.
 * - Kerning off: on seven pages (208, 249, 262, 377, 453, 518, 569) the fonts carry a kerning pair
 *   that pulls a stop sign off its word; the print has none.
 * - The few glyphs the print places otherwise than the font: [PrintPlaces].
 */
internal class MushafPen(private val page: Int, typeface: Typeface, color: Int) {
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.typeface = typeface
        this.color = color
        hinting = Paint.HINTING_OFF
        fontFeatureSettings = "'kern' 0"
    }

    var textSize: Float
        get() = paint.textSize
        set(value) { paint.textSize = value }

    var color: Int
        get() = paint.color
        set(value) { paint.color = value }

    private fun px(units: Int) = units * paint.textSize / PrintPlaces.UNITS_PER_EM

    fun width(token: String): Float = paint.measureText(token) + px(PrintPlaces.extraWidth(page, token))

    fun widths(tokens: List<String>) = FloatArray(tokens.size) { width(tokens[it]) }

    /** The baseline that centres a line of words on [centerY]. */
    fun baseline(centerY: Float): Float {
        val metrics = paint.fontMetrics
        return centerY - (metrics.ascent + metrics.descent) / 2f
    }

    /** Draws [token] with its left edge at [x]. */
    fun draw(canvas: Canvas, token: String, x: Float, y: Float) {
        val shift = PrintPlaces.signShift(page, token)
        if (shift == 0) {
            run(canvas, token, x, y)
        } else {
            // The sign has no width: the word before it keeps its place, the sign takes the print's.
            run(canvas, token.dropLast(1), x, y)
            run(canvas, token.takeLast(1), x + px(shift), y)
        }
    }

    private fun run(canvas: Canvas, text: String, x: Float, y: Float) =
        canvas.drawTextRun(text, 0, text.length, 0, text.length, x, y, true, paint)
}