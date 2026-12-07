package dev.rattil.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Ramadan with the imam: which juz' tonight's Taraweeh reads. */
class ImamTest {
    private val month = Ramadan.of(20_800)!!

    @Test
    fun nightNReadsJuzN() {
        // The eve of the first day is the first night.
        assertEquals(1, Ramadan.imamJuz(month.first - 1))
        assertEquals(2, Ramadan.imamJuz(month.first))
        assertEquals(month.days, Ramadan.imamJuz(month.last - 1))
        // The last day's evening is Eid's eve: no Taraweeh.
        assertNull(Ramadan.imamJuz(month.last))
        assertNull(Ramadan.imamJuz(month.first - 2))
    }

    @Test
    fun aMasjidAheadOrBehindMovesItANight() {
        assertEquals(3, Ramadan.imamJuz(month.first, imamShift = 1))
        assertEquals(1, Ramadan.imamJuz(month.first, imamShift = -1))
        // Never before the first juz' or past the thirtieth.
        assertEquals(1, Ramadan.imamJuz(month.first - 1, imamShift = -1))
        assertEquals(minOf(month.days + 1, 30), Ramadan.imamJuz(month.last - 1, imamShift = 1))
    }
}
