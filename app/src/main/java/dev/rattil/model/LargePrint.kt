package dev.rattil.model

/**
 * Larger words for a reader who needs them (audit, 11 Dec 2026: large print is what older
 * readers ask Khatma apps for most): the reader's controls and Settings hold the size of the
 * Mushaf's words (TextSteps), and the phone on its side shows one large page, but a reader has to
 * know. Home says so once to a reader who keeps enlarging pages with two fingers, or whose phone
 * is set to large text, and who has done neither yet. Pure, tested in LargePrintTest.
 */
object LargePrint {
    /** Pages enlarged with two fingers before larger words are offered. */
    const val ZOOMS = 3

    /** The phone's text size from which larger words are offered (Android's "large" and up). */
    const val FONT_SCALE = 1.3f

    /**
     * Whether Home says it: not once the reader has chosen a larger size or read on the phone's
     * side ([known]) or answered ([answered]); after [zooms] pages enlarged, or at [fontScale].
     */
    fun offer(zooms: Int, fontScale: Float, known: Boolean, answered: Boolean): Boolean =
        !known && !answered && (zooms >= ZOOMS || fontScale >= FONT_SCALE)
}
