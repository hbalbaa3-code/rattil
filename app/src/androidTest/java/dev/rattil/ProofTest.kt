package dev.rattil

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.data.MushafData
import dev.rattil.model.Look
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.ui.MushafText
import dev.rattil.ui.reader.PagePainter
import dev.rattil.ui.theme.paletteOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The proof: every one of the 604 pages, drawn exactly as the reader draws it, saved as an
 * image for a person who knows the Mushaf to look through. Not part of the regular bot run;
 * started by hand (Actions -> Test bot -> Run workflow, "proof").
 */
@RunWith(AndroidJUnit4::class)
class ProofTest {
    @Test
    fun drawEveryPage() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as RattilApp
        val mushaf = app.container.mushaf
        val index = app.container.index
        if (mushaf.status.value != MushafData.Status.Ready) {
            mushaf.download()
            withTimeout(15 * 60_000L) {
                mushaf.status.first { it == MushafData.Status.Ready || it is MushafData.Status.Failed }
            }
        }
        assertEquals(MushafData.Status.Ready, mushaf.status.value)

        val dir = File(app.getExternalFilesDir(null), "proof").apply {
            deleteRecursively()
            mkdirs()
        }
        val palette = paletteOf(Look.Paper)
        val naskh = ResourcesCompat.getFont(app, R.font.amiri_bold) ?: Typeface.SERIF
        val width = 760
        val height = 1240
        val density = 2f
        val number = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = naskh
            textSize = 30f
            color = palette.muted.toArgb()
            textAlign = Paint.Align.CENTER
        }
        for (page in 1..TOTAL_PAGES) {
            val loaded = mushaf.load(page)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(palette.background.toArgb())
            canvas.save()
            canvas.translate(28f, 44f)
            PagePainter(loaded, palette, naskh, { MushafText.surahTitle(index.surah(it).ar) }, density)
                .draw(canvas, width - 56f, height - 110f)
            canvas.restore()
            canvas.drawText(MushafText.digits(page), width / 2f, height - 24f, number)
            File(dir, "p" + page.toString().padStart(3, '0') + ".jpg").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it)
            }
            bitmap.recycle()
        }
    }
}
