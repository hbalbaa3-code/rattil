package dev.rattil.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class QuranDataTest {
    // Unit tests run with the module folder as working directory.
    private val index = QuranIndex.parse(File("src/main/assets/quran-index.json").readText())

    @Test
    fun indexCoversTheWholeMushaf() {
        assertEquals(604, index.pages)
        assertEquals(114, index.surahs.size)
        assertEquals(30, index.juz.size)
        assertEquals(604, index.pageSurah.size)
        assertEquals(6236, index.surahs.sumOf { it.ayat })
    }

    @Test
    fun surahNamesSpeltOneWay() {
        assertEquals("Al-Anbiya", index.surah(21).en)
        assertEquals("Ash-Shura", index.surah(42).en)
        assertEquals("Al-Mujadilah", index.surah(58).en)
        assertEquals("Ad-Duha", index.surah(93).en)
        // The bundled file itself is the release's, unchanged (CI compares it byte for byte).
        assertTrue(File("src/main/assets/quran-index.json").readText().contains("Al-Anbya"))
    }

    @Test
    fun knownPages() {
        assertEquals(2, index.surah(2).page)
        assertEquals(77, index.surah(4).page)
        assertEquals(604, index.surah(114).page)
        assertEquals("البَقَرةِ", index.surah(2).ar)
        assertEquals(1, index.juzOfPage(1))
        assertEquals(1, index.juzOfPage(21))
        assertEquals(2, index.juzOfPage(22))
        assertEquals(30, index.juzOfPage(604))
        assertEquals(1, index.surahOfPage(1).n)
        assertEquals(112, index.surahOfPage(604).n)
    }

    @Test
    fun surahSearch() {
        assertEquals(listOf(18), SurahSearch.filter(index.surahs, "الكهف").map { it.n })
        assertEquals(listOf(18), SurahSearch.filter(index.surahs, "18").map { it.n })
        assertTrue(SurahSearch.filter(index.surahs, "baqara").any { it.n == 2 })
        // Hamza and alef forms are folded: "ال عمران" finds آل عمران.
        assertTrue(SurahSearch.filter(index.surahs, "ال عمران").any { it.n == 3 })
        // The Complex's vowels and hamzas are ignored too: either spelling finds إبراهيم.
        assertEquals(listOf(14), SurahSearch.filter(index.surahs, "ابراهيم").map { it.n })
        assertEquals(listOf(84), SurahSearch.filter(index.surahs, "الإنشقاق").map { it.n })
        assertEquals(114, SurahSearch.filter(index.surahs, " ").size)
    }

    @Test
    fun parsesPackPages() {
        val page = MushafPageParser.parse(
            2,
            """{"lines":[{"t":"h","s":2},{"t":"b","g":"ﭑﭒﭓ"},{"t":"x","g":["ﱁ","ﱂ ﱃ"],"v":"2:1-2:2"}]}""",
        )
        assertEquals(3, page.lines.size)
        assertEquals(MushafLine.SurahHeader(2), page.lines[0])
        assertEquals(MushafLine.Basmala("ﭑﭒﭓ"), page.lines[1])
        assertEquals(MushafLine.Text(listOf("ﱁ", "ﱂ ﱃ"), "2:1-2:2"), page.lines[2])
    }
}
