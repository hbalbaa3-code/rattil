package dev.rattil.ui.reader

/**
 * Where a quarter of a hizb begins: the lines that carry the rub' al-hizb sign (۞) in the
 * Madinah Mushaf, page to line numbers (1-based, as printed). Generated from the same QPC V2
 * layout as the Mushaf data (zonetecde/mushaf-layout). Quarters that open a surah carry no
 * sign in print, so they have none here either: 199 marks.
 */
object QuarterMarks {
    private val lines: Map<Int, IntArray> = mapOf(
        5 to intArrayOf(4), 7 to intArrayOf(9), 9 to intArrayOf(5), 11 to intArrayOf(11), 14 to
        intArrayOf(10), 17 to intArrayOf(1), 19 to intArrayOf(8), 22 to intArrayOf(1), 24 to
        intArrayOf(6), 27 to intArrayOf(1), 29 to intArrayOf(11), 32 to intArrayOf(1), 34 to
        intArrayOf(12), 37 to intArrayOf(9), 39 to intArrayOf(9), 42 to intArrayOf(1), 44 to
        intArrayOf(10), 46 to intArrayOf(5), 49 to intArrayOf(1), 51 to intArrayOf(12), 54 to
        intArrayOf(6), 56 to intArrayOf(13), 59 to intArrayOf(8), 62 to intArrayOf(2), 64 to
        intArrayOf(10), 67 to intArrayOf(1), 69 to intArrayOf(12), 72 to intArrayOf(10), 74 to
        intArrayOf(12), 79 to intArrayOf(1), 82 to intArrayOf(1), 84 to intArrayOf(9), 87 to
        intArrayOf(10), 89 to intArrayOf(13), 92 to intArrayOf(2), 94 to intArrayOf(10), 97 to
        intArrayOf(1), 100 to intArrayOf(1), 102 to intArrayOf(1), 104 to intArrayOf(1), 109 to
        intArrayOf(5), 112 to intArrayOf(6), 114 to intArrayOf(7), 117 to intArrayOf(1), 119 to
        intArrayOf(5), 121 to intArrayOf(9), 124 to intArrayOf(3), 126 to intArrayOf(1), 129 to
        intArrayOf(7), 132 to intArrayOf(1), 134 to intArrayOf(12), 137 to intArrayOf(1), 140 to
        intArrayOf(1), 142 to intArrayOf(1), 144 to intArrayOf(5), 146 to intArrayOf(9), 148 to
        intArrayOf(10), 154 to intArrayOf(1), 156 to intArrayOf(7), 158 to intArrayOf(11), 162
        to intArrayOf(1), 164 to intArrayOf(13), 167 to intArrayOf(8), 170 to intArrayOf(1), 173
        to intArrayOf(1), 175 to intArrayOf(3), 179 to intArrayOf(9), 182 to intArrayOf(1), 184
        to intArrayOf(14), 189 to intArrayOf(11), 192 to intArrayOf(4), 194 to intArrayOf(11),
        196 to intArrayOf(9), 199 to intArrayOf(7), 201 to intArrayOf(13), 204 to
        intArrayOf(11), 206 to intArrayOf(13), 209 to intArrayOf(7), 212 to intArrayOf(1), 214
        to intArrayOf(14), 217 to intArrayOf(1), 219 to intArrayOf(2), 222 to intArrayOf(1), 224
        to intArrayOf(7), 226 to intArrayOf(6), 228 to intArrayOf(11), 231 to intArrayOf(3), 233
        to intArrayOf(14), 236 to intArrayOf(5), 238 to intArrayOf(14), 242 to intArrayOf(1),
        244 to intArrayOf(11), 247 to intArrayOf(10), 249 to intArrayOf(12), 252 to
        intArrayOf(1), 254 to intArrayOf(1), 256 to intArrayOf(12), 259 to intArrayOf(6), 264 to
        intArrayOf(14), 270 to intArrayOf(6), 272 to intArrayOf(11), 275 to intArrayOf(3), 277
        to intArrayOf(5), 280 to intArrayOf(1), 284 to intArrayOf(8), 287 to intArrayOf(1), 289
        to intArrayOf(6), 292 to intArrayOf(5), 295 to intArrayOf(3), 297 to intArrayOf(11), 299
        to intArrayOf(11), 302 to intArrayOf(1), 304 to intArrayOf(2), 306 to intArrayOf(11),
        309 to intArrayOf(8), 315 to intArrayOf(4), 317 to intArrayOf(8), 319 to intArrayOf(12),
        324 to intArrayOf(6), 326 to intArrayOf(9), 329 to intArrayOf(2), 334 to intArrayOf(8),
        336 to intArrayOf(14), 339 to intArrayOf(7), 344 to intArrayOf(10), 347 to
        intArrayOf(1), 352 to intArrayOf(1), 354 to intArrayOf(9), 356 to intArrayOf(14), 362 to
        intArrayOf(1), 364 to intArrayOf(11), 369 to intArrayOf(11), 371 to intArrayOf(15), 374
        to intArrayOf(13), 379 to intArrayOf(6), 382 to intArrayOf(1), 384 to intArrayOf(5), 386
        to intArrayOf(12), 389 to intArrayOf(1), 392 to intArrayOf(1), 394 to intArrayOf(10),
        399 to intArrayOf(6), 402 to intArrayOf(1), 407 to intArrayOf(13), 410 to intArrayOf(4),
        413 to intArrayOf(5), 415 to intArrayOf(14), 420 to intArrayOf(4), 422 to intArrayOf(1),
        425 to intArrayOf(1), 426 to intArrayOf(11), 429 to intArrayOf(5), 431 to intArrayOf(3),
        433 to intArrayOf(11), 436 to intArrayOf(10), 439 to intArrayOf(6), 442 to
        intArrayOf(1), 444 to intArrayOf(4), 446 to intArrayOf(14), 449 to intArrayOf(3), 451 to
        intArrayOf(10), 454 to intArrayOf(4), 456 to intArrayOf(8), 459 to intArrayOf(8), 462 to
        intArrayOf(1), 464 to intArrayOf(9), 469 to intArrayOf(6), 472 to intArrayOf(1), 474 to
        intArrayOf(13), 477 to intArrayOf(10), 479 to intArrayOf(7), 482 to intArrayOf(1), 484
        to intArrayOf(4), 486 to intArrayOf(9), 488 to intArrayOf(13), 491 to intArrayOf(3), 493
        to intArrayOf(11), 496 to intArrayOf(14), 499 to intArrayOf(13), 505 to intArrayOf(1),
        507 to intArrayOf(13), 510 to intArrayOf(6), 513 to intArrayOf(6), 517 to intArrayOf(6),
        519 to intArrayOf(9), 522 to intArrayOf(1), 524 to intArrayOf(9), 526 to intArrayOf(14),
        529 to intArrayOf(2), 536 to intArrayOf(14), 539 to intArrayOf(10), 544 to
        intArrayOf(5), 547 to intArrayOf(3), 550 to intArrayOf(2), 554 to intArrayOf(13), 569 to
        intArrayOf(4), 575 to intArrayOf(1), 579 to intArrayOf(10), 600 to intArrayOf(2),
    )

    /** The line numbers on [page] where a quarter begins. */
    fun on(page: Int): IntArray = lines[page] ?: IntArray(0)

    val count: Int get() = lines.values.sumOf { it.size }
}
