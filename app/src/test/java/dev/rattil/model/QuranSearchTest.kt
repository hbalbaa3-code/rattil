package dev.rattil.model

import dev.rattil.data.Hafs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class QuranSearchTest {
    private val assets = listOf("src/main/assets", "app/src/main/assets").map(::File).first { it.exists() }
    private val search by lazy { QuranSearch.load(File(assets, "search/quran-simple-clean.txt").readLines().asSequence()) }
    private val index by lazy { Hafs.ayat }

    private fun refs(text: String) = search.search(text).map { "${it.surah}:${it.ayah}" }

    @Test
    fun plainSpellingFindsTheMushafsWords() {
        assertTrue("2:3" in refs("الصلاة"))
        assertTrue("2:3" in refs("الصَّلَاةَ")) // typed with tashkeel
        assertEquals(listOf("2:255"), refs("الحي القيوم لا تأخذه"))
        assertEquals("112:1", refs("قل هو الله احد").first()) // the phrase itself first
    }

    @Test
    fun hamzaAndTaMarbutaFormsAreOne() {
        assertTrue("2:255" in refs("لا اله الا هو الحي"))
        assertTrue("2:3" in refs("الصلاه"))
    }

    @Test
    fun theBasmalaIsMatchedOnlyWhereTheMushafCountsIt() {
        assertTrue("1:1" in refs("بسم الله الرحمن الرحيم"))
        assertTrue("2:1" !in refs("بسم الله الرحمن الرحيم"))
        assertEquals(listOf("27:30"), refs("بسم الله الرحمن الرحيم").filter { it != "1:1" })
    }

    @Test
    fun aReferenceGoesStraightToTheAyah() {
        assertEquals(listOf("2:255"), refs("٢:٢٥٥"))
        assertEquals(listOf("2:255"), refs("2 255"))
        assertEquals(emptyList<String>(), refs("2:300"))
        assertEquals(QuranSearch.Query.TooShort, QuranSearch.parse("ا"))
    }

    @Test
    fun everyAyahIsInTheMushafIndex() {
        assertEquals(6236, index.size)
        assertEquals(42, index.page(2, 255))
        assertEquals(AyahSpan(1, 1, 0, 3), index.of(1, 1).single())
        assertEquals(604, index.page(114, 6))
        assertTrue(search.search("الصلاة").all { index.page(it.surah, it.ayah) != null })
    }

    @Test
    fun eachPageKnowsItsAyat() {
        assertEquals((1 to 1) to (1 to 7), index.range(1))
        assertEquals((2 to 1) to (2 to 5), index.range(2))
        assertEquals((112 to 1) to (114 to 6), index.range(604))
    }

    @Test
    fun aWordOnThePageLeadsBackToItsAyah() {
        // Ayat al-Kursi, and the ayah before it, on page 42.
        val kursi = index.of(2, 255)
        assertTrue(kursi.size in 4..7 && kursi.all { it.page == 42 })
        for (s in kursi) for (t in s.first..s.last) assertEquals(2 to 255, index.at(42, s.line, t))
        val before = index.of(2, 254).last()
        assertEquals(2 to 254, index.at(42, before.line, before.last))
        assertEquals(1 to 1, index.at(1, 1, 0))
        assertEquals(null, index.at(42, 99, 0))
        // Every piece of every ayah leads back to it.
        for (s in 1..114) {
            var a = 1
            while (true) {
                val pieces = index.of(s, a)
                if (pieces.isEmpty()) break
                for (piece in pieces) assertEquals(s to a, index.at(piece.page, piece.line, piece.first))
                a++
            }
        }
    }

    @Test
    fun aLetterAloneFindsItWhereItStandsAsAWord() {
        // Tester, build 218: «ق» found nothing, though the index lists Surah Qaf.
        assertEquals("50:1", refs("ق").first())
        assertEquals("38:1", refs("ص").first())
        assertTrue(refs("ق").size < 20)
    }
}
