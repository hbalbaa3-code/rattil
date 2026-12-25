package dev.rattil.ui

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import androidx.core.graphics.PathParser
import dev.rattil.data.Surah
import dev.rattil.data.SurahDrawing
import dev.rattil.data.SurahSpan
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/**
 * The surahs' Arabic names, drawn as the printed Mushaf draws them (owner, 25 Dec 2026: "exactly
 * the same way they are written … drawing wise too"). Wherever the app shows one it is drawn from
 * here; only what is text alone (notifications, TalkBack, search) keeps the typed name.
 */
class SurahName(private val drawing: SurahDrawing) {
    private val sura = path(drawing.suraPath)
    private val name = path(drawing.namePath)

    private fun path(data: String): Path =
        PathParser.createPathFromPathData(data).apply { fillType = Path.FillType.EVEN_ODD }

    fun box(withSura: Boolean) = drawing.box(withSura)

    /** Its width in ems, a hair of room on either side. */
    fun width(withSura: Boolean): Float = box(withSura).width / SurahDrawing.EM + 2 * SIDE

    /** How far its ink reaches above the line the letters stand on, in ems, and below it. */
    fun ascent(withSura: Boolean): Float = (SurahDrawing.BASELINE - box(withSura).top) / SurahDrawing.EM
    fun descent(withSura: Boolean): Float = (box(withSura).bottom - SurahDrawing.BASELINE) / SurahDrawing.EM

    /** Beside text of size [em]: from [left], its letters standing on [baseline]. */
    fun draw(canvas: Canvas, paint: Paint, left: Float, baseline: Float, em: Float, withSura: Boolean) {
        val k = em / SurahDrawing.EM
        drawAt(canvas, paint, left + SIDE * em - box(withSura).left * k, baseline - SurahDrawing.BASELINE * k, k, withSura)
    }

    /** The whole heading, «سورة» and the name, its ink centred on ([cx], [cy]) and at most [room] tall. */
    fun drawHeading(canvas: Canvas, paint: Paint, cx: Float, cy: Float, room: Float) {
        val b = box(true)
        // One size for all, as in print; only the few taller than most (الليل) step down to fit.
        val k = room / maxOf(USUAL_HEIGHT, b.height.toFloat())
        drawAt(canvas, paint, cx - (b.left + b.right) / 2f * k, cy - (b.top + b.bottom) / 2f * k, k, true)
    }

    private fun drawAt(canvas: Canvas, paint: Paint, x: Float, y: Float, k: Float, withSura: Boolean) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(k, k)
        if (withSura) canvas.drawPath(sura, paint)
        canvas.drawPath(name, paint)
        canvas.restore()
    }

    /** The name alone on a clear picture, for a widget: beside text of size [em]. */
    fun bitmap(em: Float, color: Int): Bitmap {
        val up = ascent(false) * em
        val picture = Bitmap.createBitmap(
            ceil(width(false) * em).toInt().coerceAtLeast(1),
            ceil(up + descent(false) * em).toInt().coerceAtLeast(1) + 2,
            Bitmap.Config.ARGB_8888,
        )
        draw(Canvas(picture), ink(color), 0f, up + 1f, em, false)
        return picture
    }

    companion object {
        private const val SIDE = 0.03f
        private const val USUAL_HEIGHT = 1_400f
        private val kept = ConcurrentHashMap<Int, SurahName>()

        /** Surah [number]'s, read once (about 12 KB each) and kept. */
        fun of(assets: AssetManager, number: Int): SurahName = kept.getOrPut(number) {
            SurahName(SurahDrawing.parse(number, assets.open(SurahDrawing.file(number)).use { it.readBytes().decodeToString() }))
        }

        fun ink(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
    }
}

/** The room a drawn name takes in a line of text: its ink above the line, as wide as it is. */
internal fun SurahName.placeholder(withSura: Boolean) =
    Placeholder(width(withSura).em, ascent(withSura).em, PlaceholderVerticalAlign.AboveBaseline)

/** Draws it in the room [placeholder] kept, [height] tall, at ([left], [top]). */
internal fun DrawScope.surahName(name: SurahName, withSura: Boolean, color: Color, left: Float, top: Float, height: Float) {
    val em = height / name.ascent(withSura)
    drawIntoCanvas { name.draw(it.nativeCanvas, SurahName.ink(color.toArgb()), left, top + height, em, withSura) }
}

/**
 * [text] with [surah]'s Arabic name, wherever it stands in it, drawn as the Mushaf draws it, «سورة»
 * before it too. In a line without it (in English) it is plain text. TalkBack, and the tests, still
 * read the typed name.
 */
@Composable
fun SurahText(
    text: String,
    surah: Surah,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
) = SurahText(text, surah.n, surah.ar, color, modifier, style, textAlign)

/** The same for surah [number], typed [arabic]. */
@Composable
fun SurahText(
    text: String,
    number: Int,
    arabic: String,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
) {
    val span = remember(text, arabic) { SurahSpan.of(text, arabic) }
    if (span == null) {
        Text(text, style = style, color = color, modifier = modifier, textAlign = textAlign)
        return
    }
    val assets = LocalContext.current.assets
    val name = remember(number) { SurahName.of(assets, number) }
    val words = remember(text, span) {
        buildAnnotatedString {
            append(text.substring(0, span.start))
            appendInlineContent(NAME, text.substring(span.start, span.end))
            append(text.substring(span.end))
        }
    }
    Text(
        words,
        style = style,
        color = color,
        modifier = modifier,
        textAlign = textAlign,
        inlineContent = mapOf(
            NAME to InlineTextContent(name.placeholder(span.withSura)) {
                Canvas(Modifier.fillMaxSize()) { surahName(name, span.withSura, color, 0f, 0f, size.height) }
            },
        ),
    )
}

private const val NAME = "surah"
