package dev.rattil

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.data.MushafData
import dev.rattil.data.MushafDocument
import dev.rattil.data.MushafLine
import dev.rattil.data.WordShapes
import dev.rattil.meaning.Meaning
import dev.rattil.model.AppState
import dev.rattil.model.Look
import dev.rattil.model.QuranSearch
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.model.TextSteps
import dev.rattil.ui.InkRuler
import dev.rattil.ui.MushafPen
import dev.rattil.ui.SurahName
import dev.rattil.ui.reader.PageFlow
import dev.rattil.ui.reader.PagePainter
import dev.rattil.ui.reader.mushafPageHeight
import dev.rattil.ui.theme.paletteOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil

/**
 * The proof that this phone draws the Mushaf as the Complex's font has it. Pictures and measures for
 * another program to hold to the font itself (tools/check_proof.py), so what the app says of
 * itself is never the judge. Started by hand, one test at a time. It asks the screen itself, without
 * Espresso, whose version here does not start on Android 17.
 */
@RunWith(AndroidJUnit4::class)
class ProofTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as RattilApp
    private val mushaf = app.container.mushaf
    private val arguments = InstrumentationRegistry.getArguments()

    private fun folder(name: String) = File(app.getExternalFilesDir(null), "proof/$name").apply {
        deleteRecursively()
        mkdirs()
    }

    private fun save(bitmap: Bitmap, file: File) = file.outputStream().buffered(1 shl 16).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    /** Every different word, one after another on sheets, and how far this phone's measures are from the font's. */
    @Test
    fun everyWord() = runBlocking {
        val dir = folder("words")
        val began = System.currentTimeMillis()
        val opens = mushaf.open()
        val opened = System.currentTimeMillis()
        val pages = MushafDocument.open(app.assets.open(MushafDocument.TEXT_FILE).use { it.readBytes() })
        val words = LinkedHashSet<String>()
        for (page in pages) for (line in page.lines) when (line) {
            is MushafLine.Basmala -> words += line.text
            is MushafLine.Text -> words += line.tokens
            else -> {}
        }
        val shapes = WordShapes.read(app.assets.open(WordShapes.FILE).use { it.readBytes() }, pages)
        val pen = MushafPen(mushaf.typeface(), Color.BLACK).apply { textSize = WordShapes.MEASURE_SIZE }
        val box = Rect()
        val worst = FloatArray(5)
        val ruler = InkRuler(pen)
        for (w in words) {
            val s = shapes.of(w)!!
            ruler.measure(w, box)
            val off = WordShapes.off(s, pen.width(w), box.left, box.top, box.right, box.bottom)
            for (i in off.indices) if (abs(off[i]) > abs(worst[i])) worst[i] = off[i]
        }
        // The words as drawn, at 48 px, each in its own cell: tools/check_proof.py lays the same cells.
        val size = 48f
        pen.textSize = size
        val cellH = 96
        val sheetW = 2048
        val perSheet = 24
        var x = 0
        var row = 0
        var n = 0
        var bitmap = Bitmap.createBitmap(sheetW, cellH * perSheet, Bitmap.Config.ARGB_8888)
        var canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
        for (w in words) {
            val cell = ceil(shapes.of(w)!!.advance * size / WordShapes.UNITS_PER_EM).toInt() + 2 * PAD
            if (x + cell > sheetW) {
                x = 0
                if (++row == perSheet) {
                    save(bitmap, File(dir, "w%03d.png".format(Locale.ROOT, n++)))
                    canvas.drawColor(Color.WHITE)
                    row = 0
                }
            }
            pen.draw(canvas, w, (x + PAD).toFloat(), (row * cellH + 60).toFloat())
            x += cell
        }
        save(bitmap, File(dir, "w%03d.png".format(Locale.ROOT, n)))
        val before = System.currentTimeMillis()
        val refused = runCatching { for (p in 1..TOTAL_PAGES) mushaf.load(p) }.exceptionOrNull()
        val loaded = System.currentTimeMillis()
        File(dir, "measures.txt").writeText(
            "sdk ${android.os.Build.VERSION.SDK_INT}\nwords ${words.size}\nworst ${worst.joinToString(" ")}\nopen ${opened - began} ms\nevery page checked ${loaded - before} ms\nrefused $refused\n",
        )
        check(opens && refused == null) { "the Mushaf stays closed here: $refused" }
        assertEquals(MushafData.Status.Ready, mushaf.status.value)
    }

    /** How far each word's ink reaches, against the font: as drawn (the way the app measures it), and by the outlines the phone lays out. */
    @Test
    fun everyMeasure() = runBlocking<Unit> {
        val dir = folder("measure")
        val pages = MushafDocument.open(app.assets.open(MushafDocument.TEXT_FILE).use { it.readBytes() })
        val words = LinkedHashSet<String>()
        for (page in pages) for (line in page.lines) when (line) {
            is MushafLine.Basmala -> words += line.text
            is MushafLine.Text -> words += line.tokens
            else -> {}
        }
        val shapes = WordShapes.read(app.assets.open(WordShapes.FILE).use { it.readBytes() }, pages)
        val pen = MushafPen(mushaf.typeface(), Color.BLACK).apply { textSize = WordShapes.MEASURE_SIZE }
        val ruler = InkRuler(pen)
        val paint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.SUBPIXEL_TEXT_FLAG or android.graphics.Paint.LINEAR_TEXT_FLAG)
        paint.typeface = mushaf.typeface()
        paint.hinting = android.graphics.Paint.HINTING_OFF
        paint.textSize = 256f
        val box = Rect()
        val ink = android.graphics.RectF()
        val path = android.graphics.Path()
        val lines = File(dir, "lines.txt").bufferedWriter()
        var boundsNanos = 0L
        var pathNanos = 0L
        words.forEachIndexed { i, w ->
            val s = shapes.of(w)!!
            var t = System.nanoTime()
            ruler.measure(w, box)
            boundsNanos += System.nanoTime() - t
            t = System.nanoTime()
            path.rewind()
            paint.getTextPath(w, 0, w.length, 0f, 0f, path)
            path.computeBounds(ink, true)
            pathNanos += System.nanoTime() - t
            val off = WordShapes.off(s, pen.width(w), box.left, box.top, box.right, box.bottom)
            lines.write("$i ${off[1]} ${off[2]} ${off[3]} ${off[4]} ${ink.left * 8 - s.left} ${-ink.top * 8 - s.top} ${ink.right * 8 - s.right} ${-ink.bottom * 8 - s.bottom} ${s.advance} ${w.map { "%04X".format(Locale.ROOT, it.code) }.joinToString(",")}\n")
        }
        lines.close()
        File(dir, "measure.txt").bufferedWriter().use { all ->
            all.write("ms ${boundsNanos / 1_000_000} ${pathNanos / 1_000_000}\n")
            File(dir, "lines.txt").bufferedReader().use { it.copyTo(all) }
        }
    }

    /**
     * Every page on paper of a phone's size: "size" (0 the whole page, or a text step), "dp" wide and
     * "tall" dp; or "as" a run of [everyScreen], each page in the frame the reader gave it. Beside each picture, where each piece stands, as the layout says.
     */
    @Test
    fun everyPage() = runBlocking {
        val step = arguments.getString("size")?.toInt() ?: 0
        val dp = arguments.getString("dp")?.toInt() ?: 412
        val tall = arguments.getString("tall")?.toFloat() ?: 803f
        val dir = folder("pages-$dp-$step")
        val density = arguments.getString("density")?.toFloat() ?: 2f
        val frames = arguments.getString("as")?.let { run ->
            File(app.getExternalFilesDir(null), "proof/$run/bounds.txt").readLines().associate { l -> l.split(' ').let { it[0].toInt() to it[4].toFloat() } }
        }
        val margin = 10f * density
        val marginY = 6f * density
        val width = (dp * density).toInt()
        val palette = paletteOf(Look.Paper)
        val places = StringBuilder()
        for (number in 1..TOTAL_PAGES) {
            val loaded = mushaf.load(number)
            val inner = width - 2 * margin
            val tallest = frames?.getValue(number) ?: (tall * density)
            val size = if (step == 0) null else TextSteps.size(PageFlow.usualSize(inner, tallest - 2 * marginY), step, inner, 16f * density)
            val height = if (size == null) Math.round(tallest) else ceil(mushafPageHeight(loaded, width.toFloat(), margin, size) + 2 * marginY).toInt()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
            val painter = PagePainter(loaded, palette, { SurahName.of(app.assets, it) }, density, margin, marginY, null, size)
            painter.draw(canvas, width.toFloat(), height.toFloat())
            save(bitmap, File(dir, "p%03d.png".format(Locale.ROOT, number)))
            bitmap.recycle()
            val flow = painter.flow(width.toFloat(), height.toFloat())
            places.append("page $number ${flow.textSize} ${flow.pitch} ${flow.top} ${painter.inset}\n")
            flow.rows.forEach { r ->
                when (r) {
                    is PageFlow.Row.Header -> places.append("h ${r.surah}\n")
                    is PageFlow.Row.Basmala -> places.append("b ${r.text}\n")
                    is PageFlow.Row.Words -> places.append("t " + r.pieces.joinToString("|") { "${it.x};${it.text}" } + "\n")
                }
            }
        }
        File(dir, "places.txt").writeText(places.toString())
    }

    /**
     * A finger on every word of every page, at three sizes on two phones: the ayah it opens is the one
     * the page's own numbers say (counted here from the drawn lines, not asked of the app's index), its
     * meaning is there, and search leads to that ayah, on its page, with exactly its words lit.
     */
    @Test
    fun everyPress() = runBlocking {
        check(mushaf.open())
        val ayat = mushaf.ayat
        val meaning = checkNotNull(Meaning.load(app.assets)) { "no meaning in this build" }
        val search = app.assets.open("search/quran-simple-clean.txt").bufferedReader().useLines { QuranSearch.load(it) }
        val wrong = ArrayList<String>()
        var presses = 0
        val numbers = Regex("[\\u0660-\\u0669]+")
        for ((w, h, density) in listOf(Triple(1080f, 2100f, 2.8125f), Triple(720f, 1150f, 2f))) for (step in listOf(0, 2, 4)) {
            val words = LinkedHashMap<Pair<Int, Int>, MutableSet<Triple<Int, Int, Int>>>()
            var surah = 0
            var ayah = 1
            for (number in 1..TOTAL_PAGES) {
                val loaded = mushaf.load(number)
                val margin = 10f * density
                val marginY = 6f * density
                val size = if (step == 0) null else TextSteps.size(PageFlow.usualSize(w - 2 * margin, h - 2 * marginY), step, w - 2 * margin, 16f * density)
                val tall = if (size == null) h else ceil(mushafPageHeight(loaded, w, margin, size) + 2 * marginY)
                val painter = PagePainter(loaded, paletteOf(Look.Paper), { SurahName.of(app.assets, it) }, density, margin, marginY, null, size)
                val flow = painter.flow(w, tall)
                flow.rows.forEachIndexed { i, row ->
                    val top = marginY + flow.rowTop(i)
                    when (row) {
                        is PageFlow.Row.Header -> {
                            surah++
                            ayah = 1
                            if (row.surah != surah) wrong += "page $number: heading ${row.surah}, not $surah"
                        }
                        is PageFlow.Row.Basmala -> if (painter.tokenAt(w, tall, w / 2, top + flow.pitch / 2) != null) wrong += "page $number: the basmala over $surah opens an ayah"
                        is PageFlow.Row.Words -> for (piece in row.pieces) {
                            for (x in listOf(0.02f, 0.5f, 0.98f)) for (y in listOf(0.05f, 0.5f, 0.95f)) {
                                val at = painter.tokenAt(w, tall, painter.inset + piece.x + piece.width * x, top + flow.pitch * y)?.let { ayat.at(number, it.first, it.second) }
                                presses++
                                if (at != surah to ayah) wrong += "page $number size $step: ${piece.text} opens $at, not $surah:$ayah"
                            }
                            words.getOrPut(surah to ayah) { HashSet() } += piece.words.map { Triple(number, it.line, it.token) }
                            numbers.find(piece.text)?.let { n ->
                                if (n.value.fold(0) { v, c -> v * 10 + (c - '\u0660') } != ayah) wrong += "page $number: the number ${n.value} ends $surah:$ayah"
                                ayah++
                            }
                        }
                    }
                }
            }
            if (words.size != MushafDocument.AYAT) wrong += "${words.size} ayat"
            for ((k, v) in words) {
                val (s, a) = k
                val lit = ayat.of(s, a).flatMap { p -> (p.first..p.last).map { Triple(p.page, p.line, it) } }
                if (lit.size != v.size || lit.toSet() != v) wrong += "$s:$a lights other words than its own"
                if (ayat.page(s, a) != v.minOf { it.first }) wrong += "$s:$a opens page ${ayat.page(s, a)}"
                if (meaning.of(s, a).isNullOrBlank()) wrong += "$s:$a has no meaning"
                if (search.search("$s:$a") != listOf(QuranSearch.Result(s, a))) wrong += "search does not find $s:$a"
            }
        }
        val dir = folder("press")
        File(dir, "press.txt").writeText("$presses presses, ${wrong.size} wrong\n" + wrong.take(200).joinToString("\n"))
        assertEquals(wrong.take(5).joinToString("\n"), 0, wrong.size)
    }

    /** What TalkBack is given to say of each page. */
    @Test
    fun everySpoken() {
        val dir = folder("spoken")
        runBlocking {
            app.container.store.update { s: AppState -> s.copy(khatma = null, settings = s.settings.copy(introSeen = true, textStep = 0)) }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val said = StringBuilder()
            for (page in 1..TOTAL_PAGES) {
                scenario.onActivity { androidx.lifecycle.ViewModelProvider(it)[MainViewModel::class.java].openReader(page) }
                scenario.still("mushaf-page-$page")
                said.append("$page\t${scenario.onTag("mushaf-page-$page") { n -> n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() }}\n")
            }
            File(dir, "spoken.txt").writeText(said.toString())
        }
    }

    /** Where a piece of the screen stands: its place in the window and its size. */
    private data class Spot(val x: Float, val y: Float, val width: Int, val height: Int)

    private fun <T> ActivityScenario<MainActivity>.onTag(tag: String, read: (SemanticsNode) -> T): T? {
        var found: T? = null
        onActivity { activity ->
            fun roots(v: View): List<RootForTest> = when (v) {
                is RootForTest -> listOf(v)
                is ViewGroup -> (0 until v.childCount).flatMap { roots(v.getChildAt(it)) }
                else -> emptyList()
            }
            found = roots(activity.window.decorView).firstNotNullOfOrNull { root ->
                root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
                    .firstOrNull { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
            }?.let(read)
        }
        return found
    }

    /** The place of [tag], once it is there and has stopped moving. */
    private fun ActivityScenario<MainActivity>.still(tag: String): Spot {
        val end = System.currentTimeMillis() + 15_000
        var last: Spot? = null
        while (System.currentTimeMillis() < end) {
            val now = onTag(tag) { n -> n.positionInRoot.let { Spot(it.x, it.y, n.size.width, n.size.height) } }
            if (now != null && now == last) return now
            last = now
            Thread.sleep(60)
        }
        error("$tag did not come to rest")
    }

    /** The real reader, page after page, photographed whole: "size" the text step, "from" and "to" the pages. */
    @Test
    fun everyScreen() {
        val step = arguments.getString("size")?.toInt() ?: 0
        val from = arguments.getString("from")?.toInt() ?: 1
        val to = arguments.getString("to")?.toInt() ?: TOTAL_PAGES
        val dir = folder("screens-$step-$from")
        runBlocking {
            app.container.store.update { s: AppState ->
                s.copy(khatma = null, settings = s.settings.copy(introSeen = true, look = Look.Paper, textStep = step))
            }
        }
        app.getSharedPreferences("session", android.content.Context.MODE_PRIVATE).edit().putBoolean("controls_hint_seen", true).commit()
        val savers = Executors.newFixedThreadPool(3)
        // No more than a few pictures waiting to be saved: each is ten megabytes.
        val waiting = Semaphore(5)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val bounds = StringBuilder()
            for (page in from..to) {
                scenario.onActivity { androidx.lifecycle.ViewModelProvider(it)[MainViewModel::class.java].openReader(page) }
                val tag = if (step == 0) "mushaf-page-$page" else "large-page-$page"
                scenario.still(tag)
                // A page taller than the screen is photographed part by part, down to its foot.
                var part = 0
                while (true) {
                    var at = scenario.still("mushaf-page-$page")
                    // Until two pictures in a row are the same.
                    var last: Bitmap? = null
                    var tries = 0
                    while (tries++ < 60) {
                        Thread.sleep(50)
                        val now = instrumentation.uiAutomation.takeScreenshot()?.copy(Bitmap.Config.ARGB_8888, false) ?: continue
                        // And the page stands where it stood before them.
                        val place = scenario.still("mushaf-page-$page")
                        if (last?.sameAs(now) == true && place == at) break
                        last = now
                        at = place
                    }
                    check(tries <= 60) { "page $page never came to rest" }
                    val picture = last!!
                    bounds.append("$page ${at.x} ${at.y} ${at.width} ${at.height} $part\n")
                    val file = File(dir, "s%03d%s.png".format(Locale.ROOT, page, if (step == 0) "" else "-$part"))
                    waiting.acquire()
                    savers.execute {
                        save(picture, file)
                        waiting.release()
                    }
                    if (step == 0 || at.y + at.height <= picture.height) break
                    scenario.onTag(tag) { it.config[SemanticsActions.ScrollBy].action!!.invoke(0f, picture.height * 0.85f) }
                    Thread.sleep(150)
                    if (scenario.still("mushaf-page-$page").y == at.y) break
                    part++
                }
            }
            File(dir, "bounds.txt").writeText(bounds.toString())
        }
        savers.shutdown()
        check(savers.awaitTermination(2, TimeUnit.MINUTES)) { "the pictures were not saved" }
    }

    private companion object {
        const val PAD = 48
    }
}
