package dev.rattil.model

/**
 * How much of each juz' is read, from 0 to 1, when pages 1..[pagesDone] are done.
 * [juzStarts] holds the first page of each juz' (30 entries). Juz' are counted by whole
 * pages: a juz' runs from its first page to the page before the next juz' starts.
 */
fun juzFractions(juzStarts: List<Int>, pagesDone: Int, totalPages: Int = TOTAL_PAGES): FloatArray =
    FloatArray(juzStarts.size) { i ->
        val first = juzStarts[i]
        val last = if (i + 1 < juzStarts.size) juzStarts[i + 1] - 1 else totalPages
        ((pagesDone - first + 1).toFloat() / (last - first + 1)).coerceIn(0f, 1f)
    }

/** The juz' (1..30) that [page] belongs to. */
fun juzOf(juzStarts: List<Int>, page: Int): Int = juzStarts.indexOfLast { it <= page }.coerceAtLeast(0) + 1
