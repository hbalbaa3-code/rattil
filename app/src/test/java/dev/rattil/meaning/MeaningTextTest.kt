package dev.rattil.meaning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeaningTextTest {
    private val file = """
        1|1|سورة الفاتحة سميت هذه السورة بالفاتحة؛ لأنه يفتتح بها القرآن العظيم.
        1|2|الثناء على الله بصفاته التي كلُّها أوصاف كمال.
        114|6|من شياطين الجن والإنس.

        #  Tafsir al-Muyassar
        #  a note | with a bar
        bad line
        x|1|not a surah
    """.trimIndent()

    @Test fun readsEveryAyahAndSkipsNotes() {
        val text = MeaningText.parse(file.lineSequence())
        assertEquals(3, text.size)
        assertEquals("الثناء على الله بصفاته التي كلُّها أوصاف كمال.", text.of(1, 2))
        assertEquals("من شياطين الجن والإنس.", text.of(114, 6))
        assertNull(text.of(2, 1))
    }

    @Test fun keepsBarsInsideTheText() {
        val text = MeaningText.parse(sequenceOf("2|255|أ | ب"))
        assertEquals("أ | ب", text.of(2, 255))
    }

    @Test fun stepsAcrossSurahs() {
        val ayat = mapOf(1 to 7, 2 to 286, 113 to 5, 114 to 6)
        val count: (Int) -> Int = { ayat[it] ?: 1 }
        assertEquals(1 to 2, AyahOrder.next(1, 1, count))
        assertEquals(2 to 1, AyahOrder.next(1, 7, count))
        assertNull(AyahOrder.next(114, 6, count))
        assertEquals(1 to 7, AyahOrder.previous(2, 1, count))
        assertEquals(2 to 285, AyahOrder.previous(2, 286, count))
        assertNull(AyahOrder.previous(1, 1, count))
    }
}
