package dev.rattil.model

/**
 * What a share of the day counts in, the same unit everywhere it is shown (owner, 7 Dec 2026,
 * after the outside audits: never quarters above and pages below). Read in quarters: whole
 * quarters read of those the share holds; in pages: pages read of its pages. The pace stays in
 * pages; quarters are only how a day is split (build 158).
 */
data class Count(val read: Int, val goal: Int, val quarters: Boolean)

/** Of the [count] quarters from [first], how many are wholly read when pages 1..[pagesDone] are. */
fun Quarters.readOf(first: Int, count: Int, pagesDone: Int): Int =
    if (count <= 0) 0 else (doneBy(pagesDone) - (first - 1)).coerceIn(0, count)

/** A sitting's count: it ends where its last quarter ends, so its quarters end at [Sitting.lastPage]. */
val Sitting.count: Count
    get() = if (quarters > 0) {
        val first = Quarters.doneBy(lastPage) - quarters + 1
        Count(Quarters.readOf(first, quarters, firstPage + read - 1), quarters, quarters = true)
    } else {
        Count(read, pages, quarters = false)
    }

/** The day's count: its quarters from [DayPortion.firstQuarter] when read in them, else its pages. */
val DayPortion.count: Count
    get() = if (quarters > 0) {
        Count(Quarters.readOf(firstQuarter, quarters, firstPage + read - 1), quarters, quarters = true)
    } else {
        Count(read, goal, quarters = false)
    }
