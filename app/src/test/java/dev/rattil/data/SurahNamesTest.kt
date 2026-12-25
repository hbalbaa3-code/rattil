package dev.rattil.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.ByteBuffer
import java.io.File

class SurahNamesTest {
    // Unit tests run with the module folder as working directory.
    // The bundled file's own names, as rattil-data published them.
    private val indexNames = Json.parseToJsonElement(File("src/main/assets/quran-index.json").readText())
        .jsonObject.getValue("surahs").jsonArray.map { it.jsonObject.getValue("ar").jsonPrimitive.content }

    /** The letters alone: no vowel, shadda, sukun, madda or dagger alef. */
    private fun letters(name: String) = name.filterNot { it in '\u064B'..'\u0653' || it == '\u0670' }

    @Test
    fun everySurahHasItsName() {
        assertEquals(114, SurahNames.ARABIC.size)
        assertEquals(114, SurahNames.ARABIC.toSet().size)
        assertTrue(SurahNames.ARABIC.all { it.isNotBlank() && it.trim() == it })
    }

    @Test
    fun sameLettersAsTheIndexButTheFourTheComplexSpellsOtherwise() {
        // The layout dataset's spellings that the Complex's headings do not have (Mushaf check, 25 Dec 2026).
        val complex = mapOf(14 to "إبراهيم", 76 to "الإنسان", 82 to "الانفطار", 84 to "الانشقاق")
        for (n in 1..114) {
            val ours = letters(SurahNames.ARABIC[n - 1])
            assertEquals("surah $n", complex[n] ?: indexNames[n - 1], ours)
        }
    }

    @Test
    fun theIndexReadsTheComplexNames() {
        val index = QuranIndex.parse(File("src/main/assets/quran-index.json").readText())
        assertEquals(SurahNames.ARABIC, index.surahs.map { it.ar })
        assertEquals("إِبرَاهِيمَ", index.surah(14).ar)
        assertEquals("يسٓ", index.surah(36).ar)
    }

    @Test
    fun glyphsFollowTheFont() {
        assertEquals('\u005D', SurahNames.glyph(1))
        assertEquals('\u007F', SurahNames.glyph(35))
        assertEquals('\u00A1', SurahNames.glyph(36))
        assertEquals('\u00AC', SurahNames.glyph(47))
        assertEquals('\u00AE', SurahNames.glyph(48))
        assertEquals('\u00B6', SurahNames.glyph(56))
        assertEquals('\u00B8', SurahNames.glyph(57))
        assertEquals('\u00F1', SurahNames.glyph(114))
        assertEquals(114, (1..114).map { SurahNames.glyph(it) }.toSet().size)
    }

    @Test
    fun theBasmalaFontDrawsEveryHeading() {
        // The copy shipped with the first pages, the release's own bytes; Android reads its 3.1 cmap.
        val cmap = windowsCmap(File("src/main/assets/start/fonts/bsml.ttf").readBytes())
        for (n in 1..114) assertTrue("surah $n", cmap(SurahNames.glyph(n).code) != 0)
        assertTrue(cmap(SurahNames.FRAME.code) != 0)
        assertTrue(cmap(SurahNames.SURA.code) != 0)
    }

    /** The glyph index a TrueType font's (3,1) format 4 cmap gives a character; 0 for none. */
    private fun windowsCmap(font: ByteArray): (Int) -> Int {
        val b = ByteBuffer.wrap(font)
        fun u16(at: Int) = b.getShort(at).toInt() and 0xFFFF
        val tables = u16(4)
        val cmap = (0 until tables).map { 12 + 16 * it }.first { String(font, it, 4) == "cmap" }.let { b.getInt(it + 8) }
        val sub = (0 until u16(cmap + 2)).map { cmap + 4 + 8 * it }
            .first { u16(it) == 3 && u16(it + 2) == 1 }.let { cmap + b.getInt(it + 4) }
        check(u16(sub) == 4)
        val segs = u16(sub + 6) / 2
        val ends = sub + 14
        val starts = ends + 2 * segs + 2
        val deltas = starts + 2 * segs
        val ranges = deltas + 2 * segs
        return { c ->
            val i = (0 until segs).first { u16(ends + 2 * it) >= c }
            val start = u16(starts + 2 * i)
            if (c < start) 0 else {
                val delta = u16(deltas + 2 * i)
                val range = u16(ranges + 2 * i)
                if (range == 0) (c + delta) and 0xFFFF
                else u16(ranges + 2 * i + range + 2 * (c - start)).let { g -> if (g == 0) 0 else (g + delta) and 0xFFFF }
            }
        }
    }
}
