package dev.rattil.data

import android.app.DownloadManager
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.util.Log
import androidx.annotation.VisibleForTesting
import dev.rattil.model.AyahIndex
import dev.rattil.model.AyahSpan
import dev.rattil.ui.InkRuler
import dev.rattil.ui.MushafPen
import dev.rattil.ui.QuranLine
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * A page and the font it is drawn in; with [printed], the same page as the Complex's print sets it,
 * which is then what is drawn (the document's page still says which ayat are on it).
 */
class LoadedPage(val page: MushafPage, val font: Typeface, val printed: PrintedPage? = null)

/** A page of the printed Mushaf (PrintedLayout), its QCF4 fonts checked, and where its ayat are in the document. */
class PrintedPage(
    val page: PrintedLayout.Page,
    val layout: PrintedLayout,
    private val fonts: Map<Int, Typeface>,
    val ayat: AyahIndex,
) {
    fun font(index: Int): Typeface = fonts.getValue(index)
}

/**
 * The Mushaf: the King Fahd Complex's own text and font (KFGQPC Hafs 3.0), inside the app byte for
 * byte as published, read each time the app starts ([MushafDocument]). There is nothing to
 * download and nothing to update apart from the app itself.
 *
 * It is shown whole and right, or not at all: the two files must be the Complex's (their SHA-256),
 * the text must hold every page, surah and ayah in order, and every word is measured by the
 * phone's own text engine and compared with the font ([WordShapes]) before it is drawn anywhere.
 * If any of that fails the Mushaf stays closed and the app says so ([Status.Failed]).
 */
class MushafData(private val context: Context) {

    sealed interface Status {
        data object Ready : Status
        data class Failed(val reason: Reason) : Status
    }

    enum class Reason {
        /** The files are not the Complex's, or not whole. */
        Files,

        /** This phone would draw a word otherwise than the font has it. */
        Drawing,
    }

    /** The Mushaf may not be shown; [status] says so from now on. */
    class Closed(val reason: Reason, message: String) : IOException(message)

    private val state = MutableStateFlow<Status>(Status.Ready)
    val status: StateFlow<Status> = state.asStateFlow()

    /** For the test bot's tour only: shows what is said when the Mushaf stays closed. */
    @VisibleForTesting
    fun showForTour(status: Status) {
        state.value = status
    }

    private class Book(val pages: List<MushafPage>, val font: Typeface, val shapes: WordShapes, val ayat: AyahIndex)

    private val opened: Result<Book> by lazy {
        runCatching {
            val font = bytes(MushafDocument.FONT_FILE)
            if (MushafDocument.sha256(font) != MushafDocument.FONT_SHA256) throw IOException("not the Complex's font")
            val pages = MushafDocument.open(bytes(MushafDocument.TEXT_FILE))
            Book(
                pages,
                Typeface.createFromAsset(context.assets, MushafDocument.FONT_FILE),
                WordShapes.read(bytes(WordShapes.FILE), pages),
                MushafDocument.index(pages),
            )
        }.onFailure { close(Reason.Files, it) }
    }

    private fun bytes(file: String) = context.assets.open(file).use { it.readBytes() }

    private fun close(reason: Reason, why: Throwable) {
        Log.e("Rattil", "the Mushaf stays closed", why)
        state.value = Status.Failed(reason)
    }

    private fun book(): Book = opened.getOrElse { throw Closed(Reason.Files, it.message ?: "closed") }

    /** Reads the Mushaf ahead of its first use, off the main thread. */
    suspend fun open() = withContext(Dispatchers.IO) {
        forgetDownloads()
        opened.isSuccess
    }

    /** A page; [printed]: as the Complex's print sets it (PrintedLayout), else in lines of the screen's width. */
    suspend fun load(number: Int, printed: Boolean = false): LoadedPage = withContext(Dispatchers.Default) {
        val book = book()
        val page = book.pages[number - 1]
        for (line in page.lines) when (line) {
            is MushafLine.SurahHeader -> {}
            is MushafLine.Basmala -> check(book, listOf(line.text))
            is MushafLine.Text -> check(book, line.tokens)
        }
        LoadedPage(page, book.font, if (printed) printedPage(book, number) else null)
    }

    // ---- The printed page: the Complex's QCF4 page fonts, set as its 1441H print sets them.

    private val layout: Result<PrintedLayout> by lazy {
        runCatching {
            val layout = context.assets.open(PrintedLayout.FILE).use { PrintedLayout.read(it) }
            val ayat = book().ayat
            layout.fault(ayat::range)?.let { throw IOException("the printed layout: $it") }
            layout
        }.onFailure { close(Reason.Files, it) }
    }

    private val printedFonts = ConcurrentHashMap<Int, Typeface>()
    private val glyphsMeasured = ConcurrentHashMap.newKeySet<Long>()

    private fun printedPage(book: Book, number: Int): PrintedPage {
        val layout = layout.getOrElse { throw Closed(Reason.Files, it.message ?: "closed") }
        val page = layout.pages[number - 1]
        val fonts = page.fonts.associateWith { printedFont(layout, it) }
        checkGlyphs(page, fonts)
        return PrintedPage(page, layout, fonts, book.ayat)
    }

    /** A QCF4 font, only if it is the Complex's file byte for byte (its SHA-256, as the layout was made with). */
    private fun printedFont(layout: PrintedLayout, index: Int): Typeface = printedFonts[index] ?: synchronized(printedFonts) {
        printedFonts.getOrPut(index) {
            val font = layout.fonts[index]
            val bytes = try {
                bytes(font.file)
            } catch (e: IOException) {
                close(Reason.Files, e)
                throw Closed(Reason.Files, "no ${font.name}")
            }
            if (!MessageDigest.isEqual(MessageDigest.getInstance("SHA-256").digest(bytes), font.sha256)) {
                val e = Closed(Reason.Files, "not the Complex's ${font.name}")
                close(Reason.Files, e)
                throw e
            }
            Typeface.createFromAsset(context.assets, font.file)
        }
    }

    /** Throws, and closes the Mushaf, unless this phone has every glyph of the page at the font's own width. */
    private fun checkGlyphs(page: PrintedLayout.Page, fonts: Map<Int, Typeface>) {
        val pens = HashMap<Int, MushafPen>()
        for (line in page.lines) for (g in line.glyphs) {
            val key = g.font.toLong() shl 32 or g.code.toLong()
            if (key in glyphsMeasured) continue
            val pen = pens.getOrPut(g.font) { MushafPen(fonts.getValue(g.font), Color.BLACK).apply { textSize = PrintedLayout.UNITS_PER_EM.toFloat() } }
            val text = g.text
            val width = pen.width(text)
            // The stored advance is rounded to a unit where the font's em is not 2500 (QCF4_QBSML).
            if (!pen.hasGlyph(text) || kotlin.math.abs(width - g.advance) > 0.75f) {
                val e = Closed(Reason.Drawing, "page ${page.number}: a glyph is drawn otherwise here: $width for ${g.advance}")
                close(Reason.Drawing, e)
                throw e
            }
            glyphsMeasured += key
        }
    }

    /** The Mushaf's font, for words that came from here. */
    suspend fun typeface(): Typeface = withContext(Dispatchers.IO) { book().font }

    /** The words of the first line of verses on a page. */
    suspend fun firstLine(number: Int): List<String> = withContext(Dispatchers.Default) {
        val book = book()
        book.pages[number - 1].lines.firstNotNullOfOrNull { (it as? MushafLine.Text)?.tokens }.orEmpty().also { check(book, it) }
    }

    /** The words of an ayah, in order (search results). */
    suspend fun ayah(spans: List<AyahSpan>): List<String> = withContext(Dispatchers.Default) {
        val book = book()
        words(book, spans).also { check(book, it) }
    }

    /** The words of one of the app's few lines of the Quran, taken from the document by their place. */
    suspend fun words(line: QuranLine): List<String> = withContext(Dispatchers.Default) {
        val book = book()
        line.of(words(book, book.ayat.of(line.surah, line.ayah))).also { check(book, it) }
    }

    private fun words(book: Book, spans: List<AyahSpan>): List<String> = spans.flatMap { s ->
        (book.pages[s.page - 1].lines[s.line] as MushafLine.Text).tokens.subList(s.first, s.last + 1)
    }

    /** Where every ayah is; empty if the Mushaf stays closed. Read on first use: not on the main thread. */
    val ayat: AyahIndex get() = opened.getOrNull()?.ayat ?: AyahIndex.of(emptyMap())

    // ---- The phone's own drawing of each word, against the font.

    private val measured = ConcurrentHashMap.newKeySet<String>()

    /**
     * Throws, and closes the Mushaf, unless this phone draws every one of [words] as the font has it.
     * Stops at the next word once its page is left, so that the page now asked for does not wait
     * behind it; each word that passed is not measured again.
     */
    private suspend fun check(book: Book, words: List<String>) {
        val new = words.filter { it !in measured }
        if (new.isEmpty()) return
        val pen = MushafPen(book.font, Color.BLACK).apply { textSize = WordShapes.MEASURE_SIZE }
        val ruler = InkRuler(pen)
        val box = Rect()
        val asked = currentCoroutineContext()
        for (word in new) {
            asked.ensureActive()
            val shape = book.shapes.of(word) ?: throw IOException("a word that is not in the document")
            ruler.measure(word, box)
            if (!WordShapes.same(shape, pen.width(word), box.left, box.top, box.right, box.bottom)) {
                val e = Closed(Reason.Drawing, "a word is drawn otherwise here: ${pen.width(word)} for ${shape.advance}, $box")
                close(Reason.Drawing, e)
                throw e
            }
            measured += word
        }
    }

    /**
     * Up to build 220 the Mushaf was downloaded into the app's own storage (page fonts, about
     * 180 MB): none of it is read any more, so it is given back, with any download still under way.
     */
    private fun forgetDownloads() {
        runCatching {
            val old = File(context.filesDir, "mushaf")
            if (old.exists()) old.deleteRecursively()
            context.getExternalFilesDir(null)?.listFiles { f -> f.name.startsWith("mushaf-v") }?.forEach { it.delete() }
            val prefs = File(context.dataDir, "shared_prefs")
            if (File(prefs, "mushaf-download.xml").exists()) {
                val id = context.getSharedPreferences("mushaf-download", Context.MODE_PRIVATE).getLong("id", -1)
                if (id >= 0) context.getSystemService(DownloadManager::class.java)?.remove(id)
                context.deleteSharedPreferences("mushaf-download")
            }
            if (File(prefs, "mushaf-update.xml").exists()) context.deleteSharedPreferences("mushaf-update")
        }
    }
}