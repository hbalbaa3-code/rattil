package dev.rattil.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What was corrected against the printed Mushaf (25 Dec 2026), so none of it can slip back. */
class PrintedMushafTest {
    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first(File::isDirectory)
    private val index = QuranIndex.parse(File(assets, "quran-index.json").readText())

    private fun drawing(n: Int) = SurahDrawing.parse(n, File(assets, SurahDrawing.file(n)).readText())

    @Test
    fun `the four names are spelt as in the print`() {
        assertEquals(listOf("إبراهيم", "الإنسان", "الانفطار", "الانشقاق"), listOf(14, 76, 82, 84).map { index.surah(it).ar })
    }

    @Test
    fun `every surah has its drawn name, whole`() {
        assertEquals(SurahDrawing.COUNT, File(assets, "surah").listFiles()!!.size)
        for (n in 1..SurahDrawing.COUNT) {
            val d = drawing(n)
            // «سورة» has 14 strokes in every heading; the name stands to its left.
            assertEquals("surah $n", 14, d.suraPath.count { it == 'z' })
            assertTrue("surah $n", d.nameBox.left < d.suraBox.left && d.nameBox.right <= d.suraBox.right)
            assertTrue("surah $n", d.box(true).height in 1_100..1_650)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a name with a stroke missing is refused`() {
        val lines = File(assets, SurahDrawing.file(50)).readText().split('\n').toMutableList()
        lines[3] = lines[3].substringBeforeLast('m')
        SurahDrawing.parse(50, lines.joinToString("\n"))
    }

    @Test
    fun `a name is found as a word of its own, in every line that names a surah`() {
        for (s in index.surahs) {
            for (line in listOf("تبدأ من الجزء ٣، سورة %s، الصفحة ٥٠", "%s: ٥، صفحة ٥٠", "%s، الآية ٥", "ينتهي الوِرد عند سورة %s", "%s", "\u2068%s\u2069, 5 ayat")) {
                val text = line.replace("%s", s.ar)
                val span = SurahSpan.of(text, s.ar)
                assertNotNull("$text (${s.ar})", span)
                val sura = line.contains("سورة %s")
                assertEquals(sura, span!!.withSura)
                assertEquals((if (sura) "سورة " else "") + s.ar, text.substring(span.start, span.end))
                assertEquals(line.indexOf(if (sura) "سورة" else "%s"), span.start)
            }
            assertNull(SurahSpan.of(s.en, s.ar))
        }
        assertNull(SurahSpan.of("صفحة ٥٠", "ص"))
    }

    @Test
    fun `the glyphs placed by the print are on the pages named, once each`() {
        val moved = PrintPlaces.all
        assertEquals(21, moved.size)
        assertEquals(moved.size, moved.toSet().size)
        for ((page, glyph) in moved) {
            assertTrue(page in 1..604 && glyph.code in 0xFC00..0xFEFF)
        }
        // Only the sign after its word moves; every other glyph stays where the font has it.
        assertEquals(0, PrintPlaces.signShift(3, "\uFC57"))
        assertFalse(PrintPlaces.signShift(14, "\uFC56\uFC57") == 0)
    }
}
