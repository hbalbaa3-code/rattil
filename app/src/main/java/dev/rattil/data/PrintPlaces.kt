package dev.rattil.data

/**
 * Where the page fonts place a word otherwise than the printed Mushaf, and by how much, measured
 * stroke by stroke on the King Fahd Complex's own print files (25 Dec 2026, owner's request: every
 * page as printed). The fonts are shipped as the Complex made them; only the place where the app
 * draws these glyphs follows the print. In font units, 2,500 to an em.
 *
 * - After «بِهِۦ», in twenty places, the font draws the stop sign over the word's end; in print it
 *   stands over its ه, further right. The sign is a glyph of its own with no width, so moving it
 *   moves nothing else.
 * - Page 250, line 8 (13:10): the font gives «وَمَنْ» less width than its strokes take, and it ran
 *   into «بِهِۦ» before it.
 */
object PrintPlaces {
    /** A sign's page and glyph, and how far right of the font's place the print has it. */
    private val SIGNS: Map<Pair<Int, Char>, Int> = mapOf(
        (14 to '\uFC57') to 450,
        (36 to '\uFCBB') to 662,
        (49 to '\uFCD0') to 867,
        (66 to '\uFC83') to 843,
        (87 to '\uFCBD') to 483,
        (88 to '\uFC59') to 1031,
        (139 to '\uFC86') to 667,
        (147 to '\uFCA6') to 977,
        (175 to '\uFC74') to 770,
        (214 to '\uFCC1') to 1135,
        (215 to '\uFC4B') to 775,
        (223 to '\uFC9B') to 1162,
        (273 to '\uFC71') to 1053,
        (281 to '\uFCB6') to 902,
        (402 to '\uFC67') to 786,
        (402 to '\uFC6D') to 975,
        (471 to '\uFC4E') to 752,
        (505 to '\uFC86') to 725,
        (572 to '\uFC54') to 823,
        (572 to '\uFCD0') to 996,
    )

    /** A word's page and glyph, and the width the print gives it beyond the font's. */
    private val WIDER: Map<Pair<Int, Char>, Int> = mapOf((250 to '\uFC89') to 825)

    const val UNITS_PER_EM = 2_500f

    /** How far right of the font's place [token]'s last glyph, its stop sign, belongs; 0 for almost every word. */
    fun signShift(page: Int, token: String): Int =
        if (token.length < 2) 0 else SIGNS[page to token.last()] ?: 0

    /** The width to add to [token]'s own; 0 for every word but one. */
    fun extraWidth(page: Int, token: String): Int =
        if (token.length != 1) 0 else WIDER[page to token[0]] ?: 0

    /** Every word placed here, for the tests: page and glyph. */
    internal val all: Set<Pair<Int, Char>> get() = SIGNS.keys + WIDER.keys
}