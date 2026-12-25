package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrdinalsTest {
    @Test
    fun arabicFeminineForKhatmas() {
        assertEquals("الأولى", Ordinals.arabicFeminine(1))
        assertEquals("الثانية", Ordinals.arabicFeminine(2))
        assertEquals("العاشرة", Ordinals.arabicFeminine(10))
        assertEquals("الحادية عشرة", Ordinals.arabicFeminine(11))
        assertEquals("الثانية عشرة", Ordinals.arabicFeminine(12))
        assertEquals("العشرون", Ordinals.arabicFeminine(20))
        assertEquals("الحادية والعشرون", Ordinals.arabicFeminine(21))
        assertEquals("الثلاثون", Ordinals.arabicFeminine(30))
        assertNull(Ordinals.arabicFeminine(31))
    }

    @Test
    fun arabicMasculineForJuz() {
        assertEquals("الأول", Ordinals.arabicMasculine(1))
        assertEquals("الخامس", Ordinals.arabicMasculine(5))
        assertEquals("الحادي عشر", Ordinals.arabicMasculine(11))
        assertEquals("التاسع عشر", Ordinals.arabicMasculine(19))
        assertEquals("الثاني والعشرون", Ordinals.arabicMasculine(22))
        assertEquals("التاسع والعشرون", Ordinals.arabicMasculine(29))
    }

    @Test
    fun englishWordsThenNumbers() {
        assertEquals("second", Ordinals.english(2))
        assertEquals("tenth", Ordinals.english(10))
        assertEquals("11th", Ordinals.english(11))
        assertEquals("12th", Ordinals.english(12))
        assertEquals("13th", Ordinals.english(13))
        assertEquals("21st", Ordinals.english(21))
        assertEquals("22nd", Ordinals.english(22))
        assertEquals("23rd", Ordinals.english(23))
        assertEquals("111th", Ordinals.english(111))
    }

    @Test
    fun englishWordsToThirty() {
        assertEquals("first", Ordinals.englishWord(1))
        assertEquals("eleventh", Ordinals.englishWord(11))
        assertEquals("twelfth", Ordinals.englishWord(12))
        assertEquals("twentieth", Ordinals.englishWord(20))
        assertEquals("twenty-ninth", Ordinals.englishWord(29))
        assertEquals("thirtieth", Ordinals.englishWord(30))
        assertEquals(null, Ordinals.englishWord(31))
    }

    @Test
    fun afterAPrepositionTheTensAreGenitive() {
        assertEquals("الثلاثين", Ordinals.arabicMasculineGenitive(30))
        assertEquals("العشرين", Ordinals.arabicMasculineGenitive(20))
        assertEquals("الخامس والعشرين", Ordinals.arabicMasculineGenitive(25))
        assertEquals("الخامس", Ordinals.arabicMasculineGenitive(5))
    }
}
