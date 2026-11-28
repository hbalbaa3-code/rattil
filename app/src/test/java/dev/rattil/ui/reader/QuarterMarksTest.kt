package dev.rattil.ui.reader

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuarterMarksTest {
    @Test
    fun everyPrintedQuarterSignIsThere() {
        assertEquals(199, QuarterMarks.count)
        for (page in 1..604) for (line in QuarterMarks.on(page)) assertTrue("page $page line $line", line in 1..15)
    }

    @Test
    fun knownQuarters() {
        assertArrayEquals(intArrayOf(4), QuarterMarks.on(5)) // 2:26, the second quarter of hizb 1
        assertArrayEquals(intArrayOf(1), QuarterMarks.on(22)) // 2:142, the start of juz' 2
        assertArrayEquals(intArrayOf(), QuarterMarks.on(1)) // Al-Fatihah has none
    }
}
