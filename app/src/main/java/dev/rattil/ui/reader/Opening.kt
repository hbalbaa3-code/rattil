package dev.rattil.ui.reader

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color

/**
 * Where Home's card showed the words the next page begins with, so that opening the reader
 * carries those same words into their line on the page instead of cutting to a new screen.
 * Home writes it as it lays the card out and clears it as it leaves (after the reader, composed
 * in the same frame, has taken it); the reader takes it once, for that page only.
 */
class Opening {
    private var page = 0
    private var words: Rect? = null
    private var card: Rect? = null
    private var textSize = 0f
    private var ink = Color.Unspecified
    private var cardColor = Color.Unspecified

    fun words(page: Int, bounds: Rect, textSize: Float, ink: Color) {
        this.page = page
        words = bounds
        this.textSize = textSize
        this.ink = ink
    }

    fun card(bounds: Rect, color: Color) {
        card = bounds
        cardColor = color
    }

    /** Home has left the screen: nothing of it is there to carry any more. */
    fun clear() {
        words = null
        card = null
    }

    /** The recorded start for [page], once; null if Home did not show that page's words. */
    fun take(page: Int): Carry? {
        val from = words?.takeIf { this.page == page && it.height > 0f && it.width > 0f } ?: return null
        words = null
        return Carry(from, textSize, ink, card, cardColor)
    }

    class Carry(val words: Rect, val textSize: Float, val ink: Color, val card: Rect?, val cardColor: Color)
}

val LocalOpening = staticCompositionLocalOf { Opening() }
