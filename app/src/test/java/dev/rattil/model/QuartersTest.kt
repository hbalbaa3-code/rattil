package dev.rattil.model

import dev.rattil.data.Hafs
import dev.rattil.data.MushafDocument
import dev.rattil.data.MushafLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuartersTest {
    @Test
    fun theQuartersOfTheMushaf() {
        assertEquals(240, Quarters.COUNT)
        var previous = 0
        for (q in 1..Quarters.COUNT) {
            assertTrue("quarter $q begins before the one before it", Quarters.startPage(q) >= previous)
            previous = Quarters.startPage(q)
            assertTrue(Quarters.startLine(q) in 1..15)
        }
        assertEquals(1, Quarters.startPage(1))
        assertEquals(5 to 4, Quarters.startPage(2) to Quarters.startLine(2)) // 2:26
        assertEquals(2 to 26, Quarters.firstAyah(2))
        assertEquals(22 to 1, Quarters.startPage(9) to Quarters.startLine(9)) // 2:142, juz' 2
        assertEquals(2 to 142, Quarters.firstAyah(9))
    }

    /** The quarters whose first word carries the sign (۞) in the Complex's document, page by page. */
    private fun signs(page: Int) = Hafs.pages[page - 1].lines.flatMapIndexed { l, line ->
        (line as? MushafLine.Text)?.tokens.orEmpty().mapIndexedNotNull { t, w -> if (w.startsWith(MushafDocument.QUARTER)) Hafs.ayat.at(page, l, t) else null }
    }

    @Test
    fun everySignOfTheDocumentIsWhereAQuarterBegins() {
        var all = 0
        for (page in 1..TOTAL_PAGES) {
            val signs = signs(page)
            assertEquals("page $page", signs, Quarters.signsOn(page).map { Quarters.firstAyah(it) })
            // The sign is on the ayah's first word.
            for ((s, a) in signs) assertTrue(Hafs.words(s, a).first().startsWith(MushafDocument.QUARTER))
            all += signs.size
        }
        // The quarters that open a surah carry no sign.
        assertEquals(199, all)
        assertEquals(41, (1..Quarters.COUNT).count { Quarters.firstAyah(it).second == 1 })
    }

    @Test
    fun aQuarterBeginsPartwayDownWhereWordsStandBeforeItOnThePage() {
        for (q in 1..Quarters.COUNT) {
            val (s, a) = Quarters.firstAyah(q)
            val start = Hafs.ayat.of(s, a).first()
            assertEquals("quarter $q", start.page, Quarters.startPage(q))
            val before = Hafs.pages[start.page - 1].lines.take(start.line).any { it is MushafLine.Text } || start.first > 0
            assertEquals("quarter $q, $s:$a", before, Quarters.beginsMidPage(q))
        }
        assertEquals(listOf(2), Quarters.signsOn(5))
        assertEquals(listOf(9), Quarters.signsOn(22))
        assertEquals(emptyList<Int>(), Quarters.signsOn(3))
        // Read to the end of page 46, the 18th quarter is read and the 19th's star (page 46) closes it.
        assertEquals(listOf(19), Quarters.signsOn(46))
        assertTrue(Quarters.doneBy(46) >= 18)
        assertFalse(Quarters.doneBy(45) >= 18)
    }

    @Test
    fun whereEachQuarterEnds() {
        var last = 0
        for (q in 1..Quarters.COUNT) {
            val end = Quarters.endPage(q)
            assertTrue("quarter $q ends on page $end, not after page $last", end > last)
            assertEquals(q, Quarters.doneBy(end))
            last = end
        }
        assertEquals(TOTAL_PAGES, Quarters.endPage(Quarters.COUNT))
        assertEquals(5, Quarters.endPage(1)) // the second begins partway down page 5
        assertEquals(21, Quarters.endPage(8)) // the ninth opens page 22
        assertEquals(0, Quarters.doneBy(0))
        assertEquals(0, Quarters.doneBy(4))
        assertEquals(1, Quarters.endingMidPage(5))
        assertNull(Quarters.endingMidPage(21))
    }

    private val day = 20_000L

    @Test
    fun aMonthIsEightQuartersADayEachSittingEndingWhereAQuarterEnds() {
        val k = Plans.finishBy(day, day + 29).copy(quarters = true)
        assertEquals(8, k.baseQuarters)
        assertTrue(k.inQuarters)
        val portion = k.portion(day)
        assertEquals(8, portion.quarters)
        assertEquals(1, portion.firstQuarter)
        assertEquals(Quarters.endPage(8), portion.lastPage)
        assertEquals(portion.lastPage, portion.goal)
        val sittings = portion.sittings()!!
        assertEquals(listOf(2, 2, 2, 1, 1), sittings.map { it.quarters })
        assertEquals(listOf(2, 4, 6, 7, 8).map { Quarters.endPage(it) }, sittings.map { it.lastPage })
        assertEquals(portion.goal, sittings.sumOf { it.pages })
        assertEquals(1, sittings.first().firstPage)
    }

    @Test
    fun withFewerQuartersThanSittingsTheLastAreFree() {
        val k = Plans.finishBy(day, day + 59).copy(quarters = true)
        assertEquals(4, k.baseQuarters)
        val all = k.portion(day).sittings()!!
        assertEquals(listOf(Prayer.Fajr, Prayer.Dhuhr, Prayer.Asr, Prayer.Maghrib), all.map { it.prayer })
        assertEquals(listOf(1, 1, 1, 1), all.map { it.quarters })
        // Without Maghrib, the four go to the prayers chosen, Isha among them.
        val chosen = k.portion(day).sittings(listOf(Prayer.Fajr, Prayer.Dhuhr, Prayer.Asr, Prayer.Isha))!!
        assertEquals(listOf(Prayer.Fajr, Prayer.Dhuhr, Prayer.Asr, Prayer.Isha), chosen.map { it.prayer })
        assertEquals(splitQuarters(3, 5).toList(), listOf(1, 1, 1, 0, 0))
        assertEquals(splitQuarters(7, 5).toList(), listOf(2, 2, 1, 1, 1))
    }

    @Test
    fun belowHalfAJuzADayTheDayIsReadInPages() {
        val k = Plans.finishBy(day, day + 119).copy(quarters = true)
        assertEquals(2, k.baseQuarters)
        assertFalse(k.inQuarters)
        assertEquals(0, k.portion(day).quarters)
        // And pages when the reader chose them.
        val pages = Plans.finishBy(day, day + 29).copy(quarters = false)
        assertFalse(pages.inQuarters)
        assertEquals(0, pages.portion(day).quarters)
        assertEquals(21, pages.portion(day).goal)
    }

    @Test
    fun aDailyPaceInPagesComesToItsNearestQuarters() {
        val k = Plans.dailyPortion(day, 20).copy(quarters = true)
        assertEquals(8, k.baseQuarters)
        assertEquals(Quarters.endPage(8), k.portion(day).lastPage)
        assertEquals(day + 29, k.portion(day).finishDay)
    }

    @Test
    fun aMissedDayIsSharedOutInQuarters() {
        // A plan made again on a Khatma begun earlier: its first day left unread is missed (the
        // day a Khatma itself begins, left unread, is not: HabitsTest).
        val k = Plans.finishBy(day, day + 29).copy(quarters = true, startedOn = day - 10)
        val next = k.portion(day + 1)
        assertEquals(9, next.quarters) // 240 over the 29 days left
        assertTrue(next.catchUp)
        val gap = Gaps.question(k, day + 1)!!
        assertEquals(9, gap.spreadQuarters)
        assertEquals(1, gap.spreadMore) // 9 against the 8 a day had the missed day been added on
        assertEquals(8, Gaps.extend(k, gap, day + 1).portion(day + 1).quarters)
    }

    @Test
    fun readingOnStartsWhereAQuarterBeginsPartwayDownThePage() {
        val k = Plans.finishBy(day, day + 29).copy(quarters = true).moveTo(6, day) // pages 1..5 read
        assertEquals(1, Quarters.doneBy(5))
        assertEquals(2 to 26, k.resumeAyah())
        // The next portion starts with the second quarter, from page 6 by the count.
        assertEquals(2, k.portion(day + 1).firstQuarter)
        // A quarter that opens its page: nothing to go back for.
        assertNull(k.moveTo(22, day).resumeAyah())
        // In pages, never.
        assertNull(k.copy(quarters = false).resumeAyah())
    }

    @Test
    fun theNextRamadanKhatmaKeepsTheChoice() {
        val sealed = Plans.finishBy(day, day + 9).copy(series = Series(3, 1, day + 29), quarters = true)
        assertTrue(Ramadan.next(sealed, day + 9)!!.quarters)
    }
}
