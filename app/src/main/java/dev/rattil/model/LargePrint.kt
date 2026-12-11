package dev.rattil.model

/**
 * Larger words for a reader who needs them (audit, 11 Dec 2026: large print is what older
 * readers ask Khatma apps for most): the phone on its side already shows one large page across
 * the screen, read downwards, but a reader has to know it is there. Home says so once to a
 * reader who keeps enlarging pages with two fingers, or whose phone is set to large text, and
 * who has not yet turned the phone. Pure, tested in LargePrintTest.
 */
object LargePrint {
    /** Pages enlarged with two fingers before the large page is offered. */
    const val ZOOMS = 3

    /** The phone's text size from which the large page is offered (Android's "large" and up). */
    const val FONT_SCALE = 1.3f

    /**
     * Whether Home offers the large page: not once the reader has read on the phone's side
     * ([sideways]) or answered ([answered]); after [zooms] pages enlarged, or at [fontScale].
     */
    fun offer(zooms: Int, fontScale: Float, sideways: Boolean, answered: Boolean): Boolean =
        !sideways && !answered && (zooms >= ZOOMS || fontScale >= FONT_SCALE)
}
