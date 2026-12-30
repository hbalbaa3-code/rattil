package dev.rattil.ui.reader

import dev.rattil.data.Hafs
import dev.rattil.data.MushafDocument
import dev.rattil.data.MushafLine
import dev.rattil.data.MushafPage
import dev.rattil.data.WordShapes
import dev.rattil.model.TextSteps
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicLong
import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Whatever the width and the size, a page's lines hold the document's words, all of them, in their
 * order, and nothing touches or leaves the page. [faults] does not trust the layout: it reads the
 * lines back and holds them to the document. It is itself tested, on mistakes planted in it.
 */
class PageFlowTest {
    private class Laid(val rows: List<PageFlow.Row>, val size: Float, val pitch: Float, val top: Float)

    private fun PageFlow.laid() = Laid(rows, textSize, pitch, top)

    /** What is wrong with [laid] as [page] with lines [width] wide, [margin] outside them. */
    private fun faults(page: MushafPage, laid: Laid, width: Float, height: Float?, margin: Float): String? {
        val e = 0.01f + laid.size * 0.001f
        // Read back in reading order, every line of the document must come out as it stands there.
        val back = ArrayList<Pair<Int, String>>()
        var next = 0
        val lines = page.lines
        var l = 0
        var t = 0
        for ((r, row) in laid.rows.withIndex()) when (row) {
            is PageFlow.Row.Header -> {
                if (t != 0 || (lines.getOrNull(l) as? MushafLine.SurahHeader)?.surah != row.surah) return "row $r: surah ${row.surah} is not due"
                l++
            }
            is PageFlow.Row.Basmala -> {
                if (t != 0 || (lines.getOrNull(l) as? MushafLine.Basmala)?.text != row.text) return "row $r: a basmala is not due"
                l++
            }
            is PageFlow.Row.Words -> {
                if (row.pieces.isEmpty()) return "row $r: empty"
                var edge = width
                var even = -1f
                for ((i, piece) in row.pieces.withIndex()) {
                    val said = StringBuilder()
                    for (w in piece.words) {
                        val line = lines.getOrNull(l) as? MushafLine.Text ?: return "row $r: words past the page's text"
                        if (w.line != l || w.token != t || w.text != line.tokens[t]) return "row $r: a word out of its place"
                        if (said.isNotEmpty()) said.append(' ')
                        said.append(line.tokens[t])
                        next++
                        if (++t == line.tokens.size) {
                            t = 0
                            l++
                        }
                    }
                    if (piece.text != said.toString()) return "row $r: a piece drawn otherwise than its words"
                    if (piece.text.startsWith(MushafDocument.AYAH_END)) return "row $r: a number without its word"
                    if (abs(piece.width - Hafs.ems(piece.text) * laid.size) > e) return "row $r: a word of another width"
                    // Right to left, a space of the font's or more between, no gap too wide.
                    val gap = edge - (piece.x + piece.width)
                    if (i == 0 && page.number > 2 && abs(gap) > e) return "row $r: does not begin at the right edge"
                    if (i > 0 && gap < Hafs.SPACE * laid.size - e) return "row $r: words too near"
                    if (i > 0 && gap > 0.75f * laid.size + e) return "row $r: words too far apart"
                    if (i > 0 && even >= 0f && abs(gap - even) > 2 * e) return "row $r: spaces that are not alike"
                    if (i > 0) even = gap
                    edge = piece.x
                    // The strokes that pass a word's own sides stay within the margin.
                    val ink = ink(piece.text)
                    if (piece.x + ink.first * laid.size < -margin || piece.x + ink.second * laid.size > width + margin) return "row $r: ink past the margin"
                }
                if (edge < -e) return "row $r: past the left edge"
                // Words under one line are never parted.
                val last = row.pieces.last().words.last().text
                val after = (laid.rows.getOrNull(r + 1) as? PageFlow.Row.Words)?.pieces?.first()?.words?.first()?.text
                if (after != null && over(last) && over(after)) return "row $r: a prostration's line broken"
                row.pieces.zipWithNext { a, b -> if (over(a.words.last().text) && over(b.words.first().text)) return "row $r: a prostration's line parted" }
            }
        }
        if (l != lines.size || t != 0) return "the page's end is missing"
        if (laid.pitch < 1.8399f * laid.size) return "lines too near"
        if (laid.top < 0f) return "above the page"
        if (height != null && laid.top + laid.pitch * laid.rows.size > height + e) return "below the page"
        return null
    }

    private fun over(word: String) = '\u06E4' in word && !(word.contains(MushafDocument.AYAH_END))

    private val inks = java.util.concurrent.ConcurrentHashMap<String, Pair<Float, Float>>()

    /** How far a piece's ink reaches from its left edge, in ems. */
    private fun ink(text: String): Pair<Float, Float> = inks.getOrPut(text) {
        var x = Hafs.ems(text)
        var left = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        for (w in text.split(' ')) {
            val s = Hafs.shapes.of(w)!!
            x -= s.advance.toFloat() / WordShapes.UNITS_PER_EM
            left = minOf(left, x + s.left.toFloat() / WordShapes.UNITS_PER_EM)
            right = maxOf(right, x + s.right.toFloat() / WordShapes.UNITS_PER_EM)
            x -= Hafs.SPACE
        }
        left to right
    }

    private val known = java.util.concurrent.ConcurrentHashMap<String, Float>()
    private val ems = { text: String -> known.getOrPut(text) { Hafs.ems(text) } }

    /** A page as the app sets it on a screen [screen] dp wide: whole within [height], or at [step] of the words' size, scrolled. */
    private class Set(val flow: PageFlow, val width: Float, val height: Float?, val margin: Float)

    private fun set(page: MushafPage, screen: Float, height: Float?, step: Int = 0): Set {
        val w = screen - 2 * THIN
        val size = if (height != null) PageFlow.widestSize(w) else TextSteps.size(PageFlow.widestSize(w), step, w, MARGIN)
        val margin = PageFlow.side(THIN, size)
        val width = screen - 2 * margin
        return Set(PageFlow.of(page, width, height, if (height != null) PageFlow.usualSize(width, height) else size, ems), width, height, margin)
    }

    /** All pages on every screen of [widths], by [lay]; what is wrong, and how many layouts were held to the document. */
    private fun prove(widths: List<Float>, lay: (MushafPage, Float) -> List<Set>): Pair<List<String>, Long> {
        val wrong = ConcurrentLinkedQueue<String>()
        val count = AtomicLong()
        IntStream.range(0, 604).parallel().forEach { p ->
            val page = Hafs.pages[p]
            for (w in widths) for (s in lay(page, w)) {
                count.incrementAndGet()
                faults(page, s.flow.laid(), s.width, s.height, s.margin)?.let { wrong += "page ${p + 1}, $w wide, ${s.flow.textSize}: $it" }
            }
        }
        return wrong.toList() to count.get()
    }

    @Test
    fun `every page at every width and size, scrolled`() {
        Hafs.shapes
        // From a 240 dp split screen to a 1,400 dp tablet on its side, every whole width, all sizes.
        val (wrong, count) = prove((240..1400).map { it.toFloat() }) { page, w ->
            (0 until TextSteps.COUNT).map { step -> set(page, w, null, step) }
        }
        println("$count layouts, ${wrong.size} wrong")
        assertEquals("${wrong.size} of $count: ${wrong.take(12)}", 0, wrong.size)
    }

    @Test
    fun `every page whole on every screen`() {
        Hafs.shapes
        val widths = (240..900 step 6).map { it.toFloat() }
        val (wrong, count) = prove(widths) { page, w ->
            listOf(0.6f, 1f, 1.3f, 1.6f, 1.78f, 2f, 2.2f, 2.5f).map { tall -> set(page, w, w * tall - 80f) }
        }
        println("$count layouts, ${wrong.size} wrong")
        assertEquals("${wrong.size} of $count: ${wrong.take(12)}", 0, wrong.size)
    }

    @Test
    fun `an ordinary phone shows every page whole at its usual size`() {
        val w = 412f - 2 * THIN
        val h = 892f - 40f - 74f - 12f
        val usual = PageFlow.usualSize(w, h)
        val sizes = Hafs.pages.map { PageFlow.of(it, w, h, usual, ems).textSize }
        println("usual $usual, smallest ${sizes.min()}, pages below usual ${sizes.count { it < usual - 0.01f }}")
        assertTrue("${sizes.min()} of $usual", sizes.min() > usual * 0.9199f)
        assertTrue("${sizes.max()} of $usual", sizes.max() < usual * 1.0401f)
    }

    /** The spaces a page's lines were opened to, in ems. */
    private fun gaps(flow: PageFlow) = flow.rows.filterIsInstance<PageFlow.Row.Words>().filter { it.justified }
        .map { (it.pieces[0].x - it.pieces[1].x - it.pieces[1].width) / flow.textSize }

    @Test
    fun `few spaces are wide, and a whole page reaches its foot`() {
        val pages = Hafs.pages.drop(2)
        val h = 726f
        for ((step, most) in listOf(0 to 0.05, 1 to 0.13, 2 to 0.23, 3 to 0.33, 4 to 0.39)) {
            val laid = pages.map { set(it, 384f, if (step == 0) h else null, step).flow }
            val all = laid.flatMap(::gaps)
            val wide = all.count { it > 0.45f }.toDouble() / all.size
            println("step $step: typical ${all.sorted()[all.size / 2]}, wide %.3f, widest ${all.max()}, sizes ${laid.minOf { it.textSize }}..${laid.maxOf { it.textSize }}, line gap ${laid.minOf { it.pitch / it.textSize }}..${laid.maxOf { it.pitch / it.textSize }}".format(wide))
            assertTrue("step $step: $wide", wide <= most)
            if (step == 0) laid.forEach { assertEquals(h, it.height, 0.1f) }
        }
    }

    /** One mistake planted in a page's lines. */
    private fun plant(kind: Int, laid: Laid, random: Random): Laid? {
        val rows = laid.rows.toMutableList()
        val text = rows.indices.filter { rows[it] is PageFlow.Row.Words }
        val r = text.random(random)
        val row = rows[r] as PageFlow.Row.Words
        val pieces = row.pieces.toMutableList()
        val i = random.nextInt(pieces.size)
        val p = pieces[i]
        fun row(list: List<PageFlow.Piece>) { rows[r] = PageFlow.Row.Words(list, row.justified) }
        fun word(change: (String) -> String): Boolean {
            val k = random.nextInt(p.words.size)
            val w = p.words[k]
            val new = change(w.text)
            if (new == w.text) return false
            pieces[i] = PageFlow.Piece(p.words.toMutableList().also { it[k] = PageFlow.Word(new, w.line, w.token) }, p.x, p.width)
            row(pieces)
            return true
        }
        when (kind) {
            0 -> { if (pieces.size < 2) return null; row(pieces - p) } // a word missing
            1 -> { row(pieces + PageFlow.Piece(p.words, p.x, p.width)) } // a word twice
            2 -> { // two words changed places, each where the other stood
                if (i == 0) return null
                val q = pieces[i - 1]
                pieces[i - 1] = PageFlow.Piece(p.words, q.x, p.width); pieces[i] = PageFlow.Piece(q.words, p.x, q.width)
                row(pieces)
            }
            3 -> { if (rows.size < 2) return null; rows.removeAt(r) } // a line missing
            4 -> rows.add(r, rows[r]) // a line twice
            5 -> if (!word { w -> val k = w.indexOfFirst { it in '\u064B'..'\u0652' }; if (k < 0) w else w.removeRange(k, k + 1) }) return null // a mark lost
            6 -> if (!word { w -> val k = w.indexOf('\u064E'); if (k < 0) w else w.replaceRange(k, k + 1, "\u0650") }) return null // a fatha made a kasra
            7 -> { // a number on a line of its own
                val w = p.words.last(); val at = w.text.indexOf(MushafDocument.TIE)
                if (at < 1 || !w.text.contains(MushafDocument.AYAH_END)) return null
                pieces[i] = PageFlow.Piece(listOf(PageFlow.Word(w.text.substring(0, at), w.line, w.token)), p.x, p.width)
                pieces.add(i + 1, PageFlow.Piece(listOf(PageFlow.Word(w.text.substring(at + 1), w.line, w.token)), p.x, p.width))
                row(pieces)
            }
            8 -> { if (pieces.size < 2 || i == 0) return null; pieces[i] = PageFlow.Piece(p.words, p.x + laid.size * 0.4f, p.width); row(pieces) } // over its neighbour
            9 -> { pieces[pieces.lastIndex] = pieces.last().let { PageFlow.Piece(it.words, -laid.size * 0.6f, it.width) }; row(pieces) } // past the edge
            10 -> return Laid(rows, laid.size, laid.size * 1.7f, laid.top) // lines too near
            11 -> { // two lines changed places
                if (r + 1 >= rows.size || rows[r + 1] !is PageFlow.Row.Words) return null
                rows[r] = rows[r + 1]; rows[r + 1] = row
            }
            12 -> { if (pieces.size < 2 || i == 0) return null; pieces[i] = PageFlow.Piece(p.words, p.x, p.width * 0.9f); row(pieces) } // squeezed
        }
        return Laid(rows, laid.size, laid.pitch, laid.top)
    }

    @Test
    fun `mistakes planted in the lines are all seen`() {
        val random = Random(1441)
        val missed = ArrayList<String>()
        val planted = IntArray(13)
        while (planted.sum() < 2600) {
            val kind = planted.indices.minBy { planted[it] }
            val page = Hafs.pages[random.nextInt(2, 604)]
            val s = set(page, random.nextInt(240, 900).toFloat(), null, random.nextInt(TextSteps.COUNT))
            val laid = s.flow.laid()
            check(faults(page, laid, s.width, null, s.margin) == null)
            val bad = plant(kind, laid, random) ?: continue
            planted[kind]++
            if (faults(page, bad, s.width, null, s.margin) == null) missed += "kind $kind, page ${page.number}"
        }
        println("planted ${planted.sum()}, missed ${missed.size}")
        assertEquals(emptyList<String>(), missed)
    }

    @Test
    fun `the words of a prostration stay together`() {
        val units = Hafs.pages.flatMap { p -> p.lines.filterIsInstance<MushafLine.Text>().flatMap { MushafDocument.units(it.tokens) } }.filter { ' ' in it }
        println("${units.size} joined: " + units.map { "%.1f".format(Hafs.ems(it)) })
        assertTrue(units.isNotEmpty() && units.maxOf { Hafs.ems(it) } < PageFlow.WIDEST_EMS)
        val widest = Hafs.pages.flatMap { p -> p.lines.filterIsInstance<MushafLine.Text>().flatMap { MushafDocument.units(it.tokens) } }.maxOf { Hafs.ems(it) }
        assertTrue("$widest", widest <= PageFlow.WIDEST_EMS)
    }

    @Test
    fun `no stroke passes its line's end by more than is allowed for`() {
        val over = Hafs.pages.flatMap { p -> p.lines.filterIsInstance<MushafLine.Text>().flatMap { MushafDocument.units(it.tokens) } }.toSet()
            .map { u -> ink(u).let { maxOf(-it.first, it.second - Hafs.ems(u)) } to u }.sortedByDescending { it.first }
        println("furthest usual overhangs " + over.take(4).map { it.first })
        assertTrue(over.first().first <= TextSteps.OVERHANG)
    }

    private companion object {
        /** The reader's margins beside the lines, in dp: the least and the most. */
        const val THIN = 10f
        const val MARGIN = 16f
    }
}
