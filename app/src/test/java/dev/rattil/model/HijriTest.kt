package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class HijriTest {
    private fun day(iso: String) = LocalDate.parse(iso).toEpochDay()

    @Test
    fun followsUmmAlQura() {
        // Published Umm al-Qura dates: the new year 1447, Ramadan, Eid al-Fitr and Eid al-Adha.
        assertEquals(Hijri.Date(1447, 1, 1), Hijri.of(day("2025-06-26")))
        assertEquals(Hijri.Date(1447, 9, 1), Hijri.of(day("2026-02-18")))
        assertEquals(Hijri.Date(1447, 10, 1), Hijri.of(day("2026-03-20")))
        assertEquals(Hijri.Date(1447, 12, 10), Hijri.of(day("2026-05-27")))
    }

    @Test
    fun writesTheMonthByName() {
        val arabicDigits: (Int) -> String = { n -> n.toString().map { '٠' + (it - '0') }.joinToString("") }
        assertEquals("١٣ جمادى الآخرة ١٤٤٨ هـ", Hijri.format(day("2026-11-23"), arabic = true, digits = arabicDigits))
        assertEquals("13 Jumada al-Akhirah 1448 AH", Hijri.format(day("2026-11-23"), arabic = false, digits = { it.toString() }))
    }

    @Test
    fun noneOutsideTheCalendar() {
        assertNull(Hijri.of(day("1700-01-01")))
    }

    @Test
    fun aMonthBegunADayLaterHere() {
        // Umm al-Qura's 1 Ramadan 1447 is still Sha'ban where Ramadan begins a day later (every
        // date moves by the day: Umm al-Qura's 29 Sha'ban is shown again).
        assertEquals(Hijri.Date(1447, 8, 29), Hijri.of(day("2026-02-18"), shift = 1))
        assertEquals(Hijri.Date(1447, 9, 1), Hijri.of(day("2026-02-19"), shift = 1))
    }

    @Test
    fun aSpanNamesTheYearOnceWhenBothEndsShareIt() {
        val digits: (Int) -> String = { it.toString() }
        // 1 to 30 Ramadan 1447, then a span across the new year 1448.
        val (a, b) = Hijri.range(day("2026-02-18"), day("2026-03-19"), arabic = false, digits = digits)!!
        assertEquals("1\u00A0Ramadan", a)
        assertTrue(b.endsWith("\u00A01447\u00A0AH"))
        val (c, d) = Hijri.range(day("2026-05-27"), day("2026-07-01"), arabic = true, digits = digits)!!
        assertTrue("$c", c.contains("1447"))
        assertTrue("$d", d.contains("1448") && d.endsWith("هـ"))
        assertFalse(c.contains(' ') || d.contains(' '))
    }

}
