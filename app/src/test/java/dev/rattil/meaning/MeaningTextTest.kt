package dev.rattil.meaning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class MeaningTextTest {
    private fun row(surah: Int, ayah: Int, tafsir: String) = "1\t1\t1\t$surah\tName\tاسم\t1\t1\t$ayah\tآية\tاية\t$tafsir"
    private val head = "id\tjozz\tpage\tsura_no\tsura_name_en\tsura_name_ar\tline_start\tline_end\taya_no\taya_text\taya_text_emlaey\taya_tafseer"
    private fun text(vararg rows: String) = MeaningText.parse(sequenceOf(head, *rows, ""))

    @Test fun readsEveryAyahAsWritten() {
        val text = text(row(1, 1, "[1] أول."), row(1, 2, "[2]  ثانٍ. "))
        assertEquals(2, text.size)
        assertEquals("[2]  ثانٍ. ", text.of(1, 2))
        assertNull(text.of(2, 1))
        assertNull(text.pieces(2, 1))
    }

    @Test fun anAyahComesWithTheWholeOfItsSentence() {
        val text = text(
            row(3, 2, "[2] تام."), row(3, 3, "[3] أوّله،"), row(3, 4, "[4] ووسطه"), row(3, 5, "[5] وآخره."),
            row(3, 6, "[6] غيره؟"), row(4, 1, "[1] سورة أخرى."),
        )
        for (a in 3..5) {
            assertEquals(3..5, text.passage(3, a))
            assertEquals("[3] أوّله، [4] ووسطه [5] وآخره.", text.pieces(3, a)!!.joinToString("") { it.text })
        }
        assertEquals(2..2, text.passage(3, 2))
        assertEquals(6..6, text.passage(3, 6))
    }

    @Test fun aPassageEndsWithItsSurah() {
        val text = text(row(86, 16, "[16] تام."), row(86, 17, "[17] بلا نقطة"), row(87, 1, "[1] سورة أخرى."))
        assertEquals(17..17, text.passage(86, 17))
        assertEquals(1..1, text.passage(87, 1))
    }

    @Test fun quotedAyatAreKnownAndTheirTagNeverShown() {
        val text = text(row(2, 1, "[1] قبل <span class='aya'>ﵡالٓمٓﵠ</span>."), row(1, 7, "<span class='aya'>ﵡآمينﵠ</span>."))
        assertEquals(
            listOf(MeaningPiece("[1] قبل ", false), MeaningPiece("ﵡالٓمٓﵠ", true), MeaningPiece(".", false)),
            text.pieces(2, 1),
        )
        assertEquals(1..1, text.passage(2, 1))
        assertFalse(text.pieces(1, 7)!!.any { it.quran })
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
