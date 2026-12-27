package dev.rattil.data

import dev.rattil.ui.QuranLines
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The Mushaf the app shows is the Complex's document: every character, in its order, on its page. */
class MushafDocumentTest {
    private val pages = Hafs.pages

    @Test
    fun `the two files are the Complex's, byte for byte`() {
        assertEquals(707_890, Hafs.docx.size)
        assertEquals(301_356, Hafs.font.size)
        assertEquals(MushafDocument.TEXT_SHA256, MushafDocument.sha256(Hafs.docx))
        assertEquals(MushafDocument.FONT_SHA256, MushafDocument.sha256(Hafs.font))
    }

    @Test
    fun `the whole Mushaf is there`() {
        assertEquals(604, pages.size)
        assertEquals(6236, Hafs.ayat.size)
        assertEquals((1..114).toList(), pages.flatMap { p -> p.lines.filterIsInstance<MushafLine.SurahHeader>().map { it.surah } })
        // Every surah but al-Fatiha (whose basmala is its first ayah) and at-Tawbah (which has none).
        assertEquals(112, pages.sumOf { p -> p.lines.count { it is MushafLine.Basmala } })
        val words = pages.flatMap { p -> p.lines.filterIsInstance<MushafLine.Text>().flatMap { it.tokens } }
        assertEquals(199, words.count { MushafDocument.QUARTER in it })
        assertEquals(15, words.count { '\u06E9' in it })
        assertEquals(6236, words.count { MushafDocument.AYAH_END in it })
        val counts = Hafs.index.surahs.map { it.ayat }
        for (s in 1..114) {
            assertTrue("$s", Hafs.ayat.of(s, counts[s - 1]).isNotEmpty())
            assertTrue("$s", Hafs.ayat.of(s, counts[s - 1] + 1).isEmpty())
        }
    }

    /** The document's text got at another way: the whole file at once, by a pattern, not by the app's reader. */
    private fun otherReading(): List<List<String>> {
        val xml = ZipInputStream(ByteArrayInputStream(Hafs.docx)).use { zip ->
            generateSequence { zip.nextEntry }.first { it.name == "word/document.xml" }
            zip.readBytes().toString(Charsets.UTF_8)
        }
        val text = StringBuilder()
        for (m in Regex("<w:t(?: [^>]*)?>([^<]*)</w:t>|(<w:br [^>]*w:type=\"page\"[^>]*/>)|<w:br(?: [^>]*)?/>|</w:p>").findAll(xml)) {
            when {
                m.groups[1] != null -> text.append(m.groupValues[1])
                m.groups[2] != null -> text.append("\n\u000C")
                else -> text.append('\n')
            }
        }
        return text.split('\u000C').map { page -> page.split('\n').map { it.trim(' ') }.filter { it.isNotEmpty() } }
    }

    private fun written(line: MushafLine): String? = when (line) {
        is MushafLine.SurahHeader -> null
        is MushafLine.Basmala -> line.text
        is MushafLine.Text -> line.tokens.joinToString(" ")
    }

    @Test
    fun `every page, line and character is as the document has it`() {
        val other = otherReading()
        assertEquals(other.size, pages.size)
        pages.forEachIndexed { p, page ->
            assertEquals("page ${p + 1}", other[p].size, page.lines.size)
            page.lines.forEachIndexed { l, line ->
                val text = written(line)
                if (text == null) assertTrue(other[p][l].startsWith("سُورَةُ ")) else assertEquals("page ${p + 1}, line ${l + 1}", other[p][l], text)
            }
        }
    }

    @Test
    fun `a word keeps its number and its sign`() {
        for (page in pages) for (line in page.lines) if (line is MushafLine.Text) for (w in line.tokens) {
            assertFalse(w.startsWith(MushafDocument.AYAH_END) || w.startsWith(MushafDocument.TIE) || w.endsWith(MushafDocument.QUARTER) || w.endsWith(MushafDocument.TIE))
            assertTrue(w.all { it == MushafDocument.TIE || !it.isWhitespace() })
        }
    }

    @Test
    fun `a changed file is refused, wherever the change is`() {
        val random = Random(604)
        repeat(300) {
            val bad = Hafs.docx.copyOf()
            val at = random.nextInt(bad.size)
            bad[at] = (bad[at].toInt() xor (1 shl random.nextInt(8))).toByte()
            refused("byte $at") { MushafDocument.open(bad) }
        }
        refused("cut short") { MushafDocument.open(Hafs.docx.copyOf(Hafs.docx.size - 1)) }
        refused("empty") { MushafDocument.open(ByteArray(0)) }
    }

    @Test
    fun `a text with an ayah, a surah or a page out of its place is refused`() {
        val random = Random(114)
        val lines = Hafs.lines
        fun reads(changed: List<List<String>>) = MushafDocument.index(MushafDocument.pages(changed))
        reads(lines)
        refused("a page missing") { reads(lines - listOf(lines[300])) }
        refused("a page twice") { reads(lines.take(300) + listOf(lines[299]) + lines.drop(301)) }
        repeat(300) {
            val p = random.nextInt(2, 600)
            val page = lines[p]
            val l = page.indices.filter { MushafDocument.AYAH_END in page[it] }.random(random)
            val line = page[l]
            val at = line.indexOf(MushafDocument.AYAH_END) + 1
            val wrong = when (it % 3) {
                0 -> line.replaceRange(at, at + 1, if (line[at] == '٣') "٤" else "٣")
                1 -> line.removeRange(at - 1, line.length)
                else -> null
            }
            val changed = page.toMutableList().apply { if (wrong == null) removeAt(l) else set(l, wrong) }
            refused("page ${p + 1}, line ${l + 1}, kind ${it % 3}") { reads(lines.toMutableList().apply { set(p, changed) }) }
        }
    }

    private fun refused(what: String, open: () -> Unit) {
        try {
            open()
        } catch (_: IOException) {
            return
        }
        fail("not refused: $what")
    }

    @Test
    fun `the app's own lines are the words they are named for`() {
        // Word for word against the plain text (Tanzil): the letters, whatever their marks.
        val plain = java.io.File(Hafs.assets, "search/quran-simple-clean.txt").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .associate { line -> line.split('|', limit = 3).let { (it[0].toInt() to it[1].toInt()) to it[2].split(' ').filter { w -> w.any(Char::isLetter) } } }
        val said = QuranLines.all.map { line -> line.of(Hafs.words(line.surah, line.ayah)).map { Hafs.bare(it) } }
        for ((i, line) in QuranLines.all.withIndex()) {
            val whole = Hafs.words(line.surah, line.ayah)
            assertEquals("${line.surah}:${line.ayah}", plain.getValue(line.surah to line.ayah).size, whole.size)
            // The same words of the ayah, by the letters both spellings share.
            val words = line.of(plain.getValue(line.surah to line.ayah))
            println("${line.surah}:${line.ayah} ${said[i].joinToString(" ")} = ${words.joinToString(" ")}")
            words.zip(said[i]).forEach { (a, b) -> assertEquals(skeleton(a), skeleton(b)) }
        }
        assertEquals(listOf(1, 5, 5, 7, 8, 3, 7, 6), said.map { it.size })
    }

    private fun skeleton(word: String) = word.filter { it !in "\u0640لاأإآءئؤوىية" }

    @Test
    fun `every word has its measure, and no measure passes for another's`() {
        val shapes = Hafs.shapes
        assertEquals(25_037, shapes.size)
        var tallest = 0
        var deepest = 0
        for (page in pages) for (line in page.lines) {
            val words = when (line) {
                is MushafLine.Text -> line.tokens
                is MushafLine.Basmala -> listOf(line.text)
                else -> emptyList()
            }
            for (w in words) {
                val s = shapes.of(w)!!
                assertTrue(w, s.advance > 0 && s.top > 0 && s.right > s.left)
                // As a phone gives it: whole pixels, rounded outwards, y down.
                val box = listOf(Math.floorDiv(s.left, 8), Math.floorDiv(-s.top, 8), -Math.floorDiv(-s.right, 8), -Math.floorDiv(s.bottom, 8))
                fun same(advance: Int, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
                    WordShapes.same(s, advance / 8f, box[0] + l, box[1] + t, box[2] + r, box[3] + b)
                assertTrue(w, same(s.advance))
                assertFalse(same(s.advance + 10))
                assertFalse(same(s.advance, l = 5) || same(s.advance, t = 5) || same(s.advance, r = 5) || same(s.advance, b = 5))
                assertFalse(same(s.advance, l = -5) || same(s.advance, t = -5) || same(s.advance, r = -5) || same(s.advance, b = -5))
                tallest = maxOf(tallest, s.top)
                deepest = maxOf(deepest, -s.bottom)
            }
        }
        // The room the reader leaves for a line's marks (MushafPen).
        assertTrue("$tallest", tallest <= dev.rattil.ui.MushafPen.HIGHEST * WordShapes.UNITS_PER_EM)
        assertTrue("$deepest", deepest <= dev.rattil.ui.MushafPen.LOWEST * WordShapes.UNITS_PER_EM)
        println("tallest $tallest, deepest $deepest of 2048")
        assertTrue(dev.rattil.ui.MushafPen.HIGHEST + dev.rattil.ui.MushafPen.LOWEST <= dev.rattil.ui.reader.PageFlow.MIN_PITCH)
        assertNotEquals(0, tallest)
    }
}
