package dev.rattil.model

/**
 * How much of each juz' is read, from 0 to 1, when pages 1..[pagesDone] are done.
 * [juzStarts] holds the first page of each juz' (30 entries). Juz' are counted by whole
 * pages: a juz' runs from its first page to its last ([juzLastPage]).
 */
fun juzFractions(juzStarts: List<Int>, pagesDone: Int, totalPages: Int = TOTAL_PAGES): FloatArray =
    FloatArray(juzStarts.size) { i ->
        val first = juzStarts[i]
        val last = juzLastPage(juzStarts, i, totalPages)
        ((pagesDone - first + 1).toFloat() / (last - first + 1)).coerceIn(0f, 1f)
    }

/** The juz' (1..30) that [page] belongs to. */
fun juzOf(juzStarts: List<Int>, page: Int): Int = juzStarts.indexOfLast { it <= page }.coerceAtLeast(0) + 1

/**
 * Pages of the Madinah Mushaf where a juz' begins partway down (3:93, 5:82, 9:93, 46:1), so the
 * juz' before it ends on that same page, not on the page before. Checked against the layout data
 * in MilestonesTest.
 */
val SHARED_JUZ_PAGES = setOf(62, 121, 201, 502)

/** The last page of juz' index [i] (0-based): the page its last ayah is on. */
fun juzLastPage(juzStarts: List<Int>, i: Int, totalPages: Int = TOTAL_PAGES): Int {
    if (i + 1 >= juzStarts.size) return totalPages
    val next = juzStarts[i + 1]
    return if (next in SHARED_JUZ_PAGES) next else next - 1
}
