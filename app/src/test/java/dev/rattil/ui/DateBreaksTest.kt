package dev.rattil.ui

import dev.rattil.ui.intro.yearWithMonth
import dev.rattil.ui.khatma.breakable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Where a date may wrap (design audit, 7 Dec 2026): the record's narrow column split a whole date
 * inside its year ("144 / 8 AH"), and the intro left «٢٠٢٧» alone on a line.
 */
class DateBreaksTest {
    private val nb = ' '

    @Test
    fun aRecordDateWrapsBetweenItsPartsNeverInsideANumber() {
        // As Hijri.range gives it: whole, every space unbreakable.
        val hijri = "27${nb}Jumada${nb}al-Akhirah${nb}1448${nb}AH".breakable()
        assertEquals("27${nb}Jumada al-Akhirah 1448${nb}AH", hijri)
        assertEquals("٢٧${nb}جمادى الآخرة ١٤٤٨${nb}هـ", "٢٧${nb}جمادى${nb}الآخرة${nb}١٤٤٨${nb}هـ".breakable())
        assertEquals("Monday 7${nb}December", "Monday 7 December".breakable())
        assertEquals("الاثنين ٧${nb}ديسمبر", "الاثنين ٧ ديسمبر".breakable())
    }

    @Test
    fun aDateTooWideBreaksBetweenItsPartsThenAtAnySpace() {
        val span = "Thursday${nb}31${nb}December${nb}2026${nb}· 41${nb}days"
        assertEquals(
            listOf(span, "Thursday 31${nb}December 2026${nb}· 41${nb}days", "Thursday 31 December 2026${nb}· 41 days"),
            dateBreaks(span),
        )
        val arabic = "الخميس${nb}٣١${nb}ديسمبر${nb}٢٠٢٦، ٤١${nb}يومًا"
        assertEquals(
            listOf(arabic, "الخميس ٣١${nb}ديسمبر ٢٠٢٦، ٤١${nb}يومًا", "الخميس ٣١ ديسمبر ٢٠٢٦، ٤١ يومًا"),
            dateBreaks(arabic),
        )
        // Nothing tied: one way only.
        assertEquals(listOf("20 pages a day"), dateBreaks("20 pages a day"))
    }

    @Test
    fun anAnswersYearStaysWithItsMonth() {
        assertEquals("Tuesday 5 January${nb}2027", "Tuesday 5 January 2027".yearWithMonth())
        assertEquals("الثلاثاء ٥ يناير${nb}٢٠٢٧", "الثلاثاء ٥ يناير ٢٠٢٧".yearWithMonth())
        // No year: nothing to keep together.
        assertFalse("Tuesday 5 January".yearWithMonth().contains(nb))
    }
}
