package dev.rattil.model

/**
 * The 240 quarters of a hizb (أرباع) in the Madinah Mushaf: where each begins, by page and line
 * (1-based, as printed) and by its first ayah. From quran-meta's Hafs list (MIT), placed on the
 * QPC V2 layout of the Mushaf data; the 199 that carry the ۞ sign match the reader's quarter
 * marks line for line (QuartersTest), and the 41 that open a surah begin at its header (or at
 * the top of the page when the header ends the page before).
 */
object Quarters {
    const val COUNT = 240

    /** A quarter a reading day at the least, below which the day is read in pages (owner: half a juz'). */
    const val MIN_A_DAY = 4

    private val pages = intArrayOf(
        1, 5, 7, 9, 11, 14, 17, 19, 22, 24, 27, 29, 32, 34, 37, 39, 42, 44, 46, 49, 51, 54, 56,
        59, 62, 64, 67, 69, 72, 74, 77, 79, 82, 84, 87, 89, 92, 94, 97, 100, 102, 104, 106, 109,
        112, 114, 117, 119, 121, 124, 126, 129, 132, 134, 137, 140, 142, 144, 146, 148, 151,
        154, 156, 158, 162, 164, 167, 170, 173, 175, 177, 179, 182, 184, 187, 189, 192, 194,
        196, 199, 201, 204, 206, 209, 212, 214, 217, 219, 222, 224, 226, 228, 231, 233, 236,
        238, 242, 244, 247, 249, 252, 254, 256, 259, 262, 264, 267, 270, 272, 275, 277, 280,
        282, 284, 287, 289, 292, 295, 297, 299, 302, 304, 306, 309, 312, 315, 317, 319, 322,
        324, 326, 329, 332, 334, 336, 339, 342, 344, 347, 350, 352, 354, 356, 359, 362, 364,
        367, 369, 371, 374, 377, 379, 382, 384, 386, 389, 392, 394, 396, 399, 402, 404, 407,
        410, 413, 415, 418, 420, 422, 425, 426, 429, 431, 433, 436, 439, 442, 444, 446, 449,
        451, 454, 456, 459, 462, 464, 467, 469, 472, 474, 477, 479, 482, 484, 486, 488, 491,
        493, 496, 499, 502, 505, 507, 510, 513, 515, 517, 519, 522, 524, 526, 529, 531, 534,
        536, 539, 542, 544, 547, 550, 553, 554, 558, 560, 562, 564, 566, 569, 572, 575, 577,
        579, 582, 585, 587, 589, 591, 594, 596, 600,
    )

    private val lines = intArrayOf(
        1, 4, 9, 5, 11, 10, 1, 8, 1, 6, 1, 11, 1, 12, 9, 9, 1, 10, 5, 1, 12, 6, 13, 8, 2, 10, 1,
        12, 10, 12, 1, 1, 1, 9, 10, 13, 2, 10, 1, 1, 1, 1, 6, 5, 6, 7, 1, 5, 9, 3, 1, 7, 1, 12,
        1, 1, 1, 5, 9, 10, 1, 1, 7, 11, 1, 13, 8, 1, 1, 3, 1, 9, 1, 14, 1, 11, 4, 11, 9, 7, 13,
        11, 13, 7, 1, 14, 1, 2, 1, 7, 6, 11, 3, 14, 5, 14, 1, 11, 10, 12, 1, 1, 12, 6, 1, 14, 7,
        6, 11, 3, 5, 1, 1, 8, 1, 6, 5, 3, 11, 11, 1, 2, 11, 8, 5, 4, 8, 12, 1, 6, 9, 2, 1, 8,
        14, 7, 1, 10, 1, 1, 1, 9, 14, 11, 1, 11, 1, 11, 15, 13, 1, 6, 1, 5, 12, 1, 1, 10, 8, 6,
        1, 10, 13, 4, 5, 14, 1, 4, 1, 1, 11, 5, 3, 11, 10, 6, 1, 4, 14, 3, 10, 4, 8, 8, 1, 9, 3,
        6, 1, 13, 10, 7, 1, 4, 9, 13, 3, 11, 14, 13, 7, 1, 13, 6, 6, 7, 6, 9, 1, 9, 14, 2, 5, 7,
        14, 10, 1, 5, 3, 2, 1, 13, 1, 1, 1, 6, 10, 4, 1, 1, 6, 10, 1, 1, 1, 3, 10, 6, 13, 2,
    )

    private val surahs = intArrayOf(
        1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 3, 3, 3, 3, 3, 3, 3, 3,
        3, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 5, 5, 5, 5, 5, 5, 5, 5, 5, 6, 6, 6, 6, 6, 6, 6,
        6, 6, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 8, 8, 8, 8, 9, 9, 9, 9, 9, 9, 9, 9, 9, 10, 10, 10,
        10, 10, 11, 11, 11, 11, 11, 11, 12, 12, 12, 12, 12, 13, 13, 13, 14, 14, 15, 15, 16, 16,
        16, 16, 16, 16, 17, 17, 17, 17, 17, 18, 18, 18, 18, 18, 19, 19, 20, 20, 20, 20, 21, 21,
        21, 21, 22, 22, 22, 22, 23, 23, 23, 24, 24, 24, 24, 25, 25, 25, 26, 26, 26, 26, 27, 27,
        27, 27, 28, 28, 28, 28, 29, 29, 29, 30, 30, 30, 31, 32, 33, 33, 33, 33, 33, 34, 34, 34,
        35, 35, 36, 36, 37, 37, 37, 38, 38, 39, 39, 39, 40, 40, 40, 40, 41, 41, 41, 42, 42, 42,
        43, 43, 44, 45, 46, 46, 47, 47, 48, 49, 49, 50, 51, 52, 53, 54, 55, 56, 56, 57, 58, 58,
        59, 60, 62, 63, 65, 66, 67, 68, 69, 70, 72, 73, 75, 76, 78, 80, 82, 84, 87, 90, 94, 100,
    )

    private val ayat = intArrayOf(
        1, 26, 44, 60, 75, 92, 106, 124, 142, 158, 177, 189, 203, 219, 233, 243, 253, 263, 272,
        283, 15, 33, 52, 75, 93, 113, 133, 153, 171, 186, 1, 12, 24, 36, 58, 74, 88, 100, 114,
        135, 148, 163, 1, 12, 27, 41, 51, 67, 82, 97, 109, 13, 36, 59, 74, 95, 111, 127, 141,
        151, 1, 31, 47, 65, 88, 117, 142, 156, 171, 189, 1, 22, 41, 61, 1, 19, 34, 46, 60, 75,
        93, 111, 122, 11, 26, 53, 71, 90, 6, 24, 41, 61, 84, 108, 7, 30, 53, 77, 101, 5, 19, 35,
        10, 28, 1, 50, 1, 30, 51, 75, 90, 111, 1, 23, 50, 70, 99, 17, 32, 51, 75, 99, 22, 59, 1,
        55, 83, 111, 1, 29, 51, 83, 1, 19, 38, 60, 1, 36, 75, 1, 21, 35, 53, 1, 21, 53, 1, 52,
        111, 181, 1, 27, 56, 82, 12, 29, 51, 76, 1, 26, 46, 1, 31, 54, 22, 11, 1, 18, 31, 51,
        60, 10, 24, 46, 15, 41, 28, 60, 22, 83, 145, 21, 52, 8, 32, 53, 1, 21, 41, 66, 9, 25,
        47, 13, 27, 51, 24, 57, 17, 12, 1, 21, 10, 33, 18, 1, 14, 27, 31, 24, 26, 9, 1, 1, 75,
        16, 1, 14, 11, 7, 1, 4, 1, 1, 1, 1, 1, 19, 1, 20, 1, 19, 1, 1, 1, 1, 1, 1, 1, 9,
    )

    /** The page quarter [q] (1..240) begins on. */
    fun startPage(q: Int): Int = pages[q.coerceIn(1, COUNT) - 1]

    /** The line of [startPage] it begins on, 1 being the top. */
    fun startLine(q: Int): Int = lines[q.coerceIn(1, COUNT) - 1]

    /** Its first ayah, (surah, ayah). */
    fun firstAyah(q: Int): Pair<Int, Int> = (q.coerceIn(1, COUNT) - 1).let { surahs[it] to ayat[it] }

    /**
     * The quarter that begins on [page] at [line] (1-based, as printed), if one does: where the
     * reader's margin star stands. A star opens quarter q and closes q - 1.
     */
    fun at(page: Int, line: Int): Int? {
        val q = pages.indexOfFirst { it == page }.takeIf { it >= 0 } ?: return null
        var k = q
        while (k < COUNT && pages[k] == page) {
            if (lines[k] == line) return k + 1
            k++
        }
        return null
    }

    /** Whether quarter [q] begins partway down its page, after the end of the one before. */
    fun beginsMidPage(q: Int): Boolean = startLine(q) > 1

    /**
     * The last page with words of quarter [q]: the page the next one begins on, or the page
     * before it when the next begins at the top. Quarter 240 ends the Mushaf.
     */
    fun endPage(q: Int): Int = when {
        q <= 0 -> 0
        q >= COUNT -> TOTAL_PAGES
        beginsMidPage(q + 1) -> startPage(q + 1)
        else -> startPage(q + 1) - 1
    }

    /** Quarters wholly read when pages 1..[pagesDone] are: those that end on or before it. */
    fun doneBy(pagesDone: Int): Int {
        var lo = 0
        var hi = COUNT
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (endPage(mid) <= pagesDone) lo = mid else hi = mid - 1
        }
        return lo
    }

    /** The quarter whose end is on [page] partway down it (the next one begins below), if any. */
    fun endingMidPage(page: Int): Int? {
        val q = doneBy(page)
        return q.takeIf { it in 1 until COUNT && endPage(it) == page && beginsMidPage(it + 1) }
    }
}
