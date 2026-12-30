package dev.rattil

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.data.PrintedLayout
import dev.rattil.model.Look
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.ui.reader.PrintedHeading
import dev.rattil.ui.reader.PrintedPainter
import dev.rattil.ui.theme.paletteOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale
import kotlin.math.ceil

/**
 * The proof that this phone draws the printed page as the Complex's print has it: every one of the
 * 604 pages drawn by the app itself, on this Android's own text engine, at the print's own scale
 * (300 dpi), for another program to lay over the Complex's 1441H print (tools/printed/check_device.py).
 * Loading each page runs the app's own checks of the fonts (SHA-256) and of every glyph's width.
 * And a finger on every word of every page opens that word's own ayah.
 */
@RunWith(AndroidJUnit4::class)
class PrintedProofTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as RattilApp
    private val mushaf = app.container.mushaf

    @Test
    fun everyPage() = runBlocking {
        check(mushaf.open())
        val dir = File(app.getExternalFilesDir(null), "printed-proof").apply {
            deleteRecursively()
            mkdirs()
        }
        val ayat = mushaf.ayat
        val palette = paletteOf(Look.Paper)
        val heading = PrintedHeading.of(app.assets)
        val wrong = ArrayList<String>()
        var presses = 0
        for (number in 1..TOTAL_PAGES) {
            val loaded = mushaf.load(number, printed = true)
            val printed = checkNotNull(loaded.printed)
            val layout = printed.layout
            // The canvas exactly the print's size, the bitmap the whole pixels that hold it.
            val w = layout.column * SCALE + 2 * MARGIN
            val h = PrintedLayout.HEIGHT * SCALE + 2 * MARGIN
            val width = ceil(w).toInt()
            val height = ceil(h).toInt()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
            val painter = PrintedPainter(loaded, palette, heading, MARGIN, MARGIN, null, toWidth = true)
            painter.draw(canvas, w, h, null, 0f)
            File(dir, "p%03d.png".format(Locale.ROOT, number)).outputStream().buffered(1 shl 16).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            // Every word, pressed in its middle, opens its own ayah.
            printed.page.lines.forEachIndexed { i, line ->
                if (line.kind != PrintedLayout.Kind.Words) return@forEachIndexed
                for (g in line.glyphs) {
                    val (x, middle) = painter.middleOf(w, h, line, g)
                    val at = painter.tokenAt(w, h, x, middle)?.let { ayat.at(number, it.first, it.second) }
                    presses++
                    if (at != g.surah to g.ayah) wrong += "page $number line ${i + 1}: a glyph of ${g.surah}:${g.ayah} opens $at"
                }
            }
        }
        File(dir, "device.txt").writeText(
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                "pages $TOTAL_PAGES, scale $SCALE px a font unit, margin $MARGIN px\n" +
                "presses $presses, wrong ${wrong.size}\n" + wrong.take(200).joinToString("\n") + "\n",
        )
        assertEquals("presses that open another ayah: ${wrong.take(20)}", 0, wrong.size)
    }

    /**
     * The page as the reader shows it whole, on small, middle and large phones and tablets: its
     * lines apart as far as the screen allows. A finger on every word opens that word's own ayah,
     * no stroke reaches the canvas's edge, and the lines begin and end in the page's own places.
     */
    @Test
    fun everySize() = runBlocking {
        check(mushaf.open())
        val ayat = mushaf.ayat
        val palette = paletteOf(Look.Paper)
        val heading = PrintedHeading.of(app.assets)
        val wrong = ArrayList<String>()
        for (number in 1..TOTAL_PAGES) {
            val loaded = mushaf.load(number, printed = true)
            val printed = checkNotNull(loaded.printed)
            for ((name, w, h) in SIZES) {
                val painter = PrintedPainter(loaded, palette, heading, 10f, 6f)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                painter.draw(Canvas(bitmap).apply { drawColor(Color.WHITE) }, w.toFloat(), h.toFloat(), null, 0f)
                val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
                bitmap.recycle()
                for (y in 0 until h) if (px[y * w] != Color.WHITE || px[y * w + w - 1] != Color.WHITE) { wrong += "$name page $number: ink at the side, row $y"; break }
                for (x in 0 until w) if (px[x] != Color.WHITE || px[(h - 1) * w + x] != Color.WHITE) { wrong += "$name page $number: ink at the top or foot, column $x"; break }
                printed.page.lines.forEachIndexed { i, line ->
                    if (line.kind != PrintedLayout.Kind.Words) return@forEachIndexed
                    for (g in line.glyphs) {
                        val (x, middle) = painter.middleOf(w.toFloat(), h.toFloat(), line, g)
                        val at = painter.tokenAt(w.toFloat(), h.toFloat(), x, middle)?.let { ayat.at(number, it.first, it.second) }
                        if (at != g.surah to g.ayah) wrong += "$name page $number line ${i + 1}: ${g.surah}:${g.ayah} opens $at"
                    }
                }
            }
        }
        assertEquals("${wrong.size}: ${wrong.take(20)}", 0, wrong.size)
    }

    private companion object {
        /** The page's canvas in dp, between the furniture above and below it. */
        val SIZES = listOf(
            Triple("small phone", 360, 566),
            Triple("middle phone", 384, 726),
            Triple("large phone", 411, 785),
            Triple("small tablet", 600, 886),
            Triple("middle tablet", 800, 1206),
            Triple("large tablet", 924, 1406),
        )
        /** The print's own scale at 300 dpi: an em of the page fonts is 64 pixels. */
        const val SCALE = 64f / PrintedLayout.UNITS_PER_EM
        const val MARGIN = 40f
    }
}
