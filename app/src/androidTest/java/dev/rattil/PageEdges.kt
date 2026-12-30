package dev.rattil

import android.graphics.Bitmap
import android.graphics.Canvas
import dev.rattil.model.Look
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.model.TextSteps
import dev.rattil.ui.SurahName
import dev.rattil.ui.reader.PageFlow
import dev.rattil.ui.reader.PagePainter
import dev.rattil.ui.reader.mushafPageHeight
import dev.rattil.ui.theme.paletteOf
import java.io.File

/**
 * Every one of the 604 pages drawn as the reader draws it, on phones 360 and 412 dp wide, whole and
 * at the largest size of the words: no stroke may touch the edge of the page's own layer, where it would be cut
 * (owner, build 153: first letters cut on pages 12, 14 and 15, which the proof, drawn on a
 * larger sheet, never showed). Pages that do are listed in `edges.txt` beside the screenshots.
 */
object PageEdges {
    private class Phone(val name: String, val widthDp: Int, val heightDp: Int)

    private val PHONES = listOf(Phone("360dp", 360, 740), Phone("412dp", 412, 915))
    private const val DENSITY = 2.625f
    private const val MARGIN_DP = 10f
    private const val MARGIN_Y_DP = 6f

    // What the reader takes from the screen's height around the page: its margins, the surah
    // and juz' line above and the page number below (ReaderPage).
    private const val FURNITURE_DP = 100

    suspend fun cut(app: RattilApp, out: File): List<String> {
        val mushaf = app.container.mushaf
        val palette = paletteOf(Look.Paper)
        val found = mutableListOf<String>()
        for (phone in PHONES) {
            val width = (phone.widthDp * DENSITY).toInt()
            val height = ((phone.heightDp - FURNITURE_DP + 2 * MARGIN_Y_DP) * DENSITY).toInt()
            val inner = width - 2 * MARGIN_DP * DENSITY
            val largest = TextSteps.size(PageFlow.usualSize(inner, height - 2 * MARGIN_Y_DP * DENSITY), TextSteps.COUNT - 1, inner, 16f * DENSITY)
            for (size in listOf(null, largest)) for (page in 1..TOTAL_PAGES) {
                val loaded = mushaf.load(page)
                val tall = if (size == null) height else (mushafPageHeight(loaded, width.toFloat(), MARGIN_DP * DENSITY, size) + 2 * MARGIN_Y_DP * DENSITY).toInt()
                val bitmap = Bitmap.createBitmap(width, tall, Bitmap.Config.ALPHA_8)
                val canvas = Canvas(bitmap)
                val column = IntArray(tall)
                val row = IntArray(width)
                PagePainter(loaded = loaded, palette = palette,
                    surahName = { SurahName.of(app.assets, it) }, density = DENSITY,
                    least = MARGIN_DP * DENSITY, insetY = MARGIN_Y_DP * DENSITY, textSize = size,
                ).draw(canvas, width.toFloat(), tall.toFloat())
                val sides = mutableListOf<String>()
                fun inked(pixels: IntArray) = pixels.any { (it ushr 24) > 24 }
                bitmap.getPixels(column, 0, 1, 0, 0, 1, tall)
                if (inked(column)) sides += "left"
                bitmap.getPixels(column, 0, 1, width - 1, 0, 1, tall)
                if (inked(column)) sides += "right"
                bitmap.getPixels(row, 0, width, 0, 0, width, 1)
                if (inked(row)) sides += "top"
                bitmap.getPixels(row, 0, width, 0, tall - 1, width, 1)
                if (inked(row)) sides += "bottom"
                bitmap.recycle()
                if (sides.isNotEmpty()) found += "page $page at ${phone.name}${if (size == null) "" else ", largest"}: ${sides.joinToString()}"
            }
        }
        out.mkdirs()
        File(out, "edges.txt").writeText(if (found.isEmpty()) "No page touches its edge.\n" else found.joinToString("\n", postfix = "\n"))
        return found
    }
}
