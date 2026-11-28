package dev.rattil.ui.reader

/** Places the words of one Mushaf line. Pure arithmetic, so it is unit-tested. */
object LineLayout {
    /**
     * Left x of each token. Tokens are in reading order and run right to left, so the first
     * token is the rightmost. A justified line spans [left]..[right] exactly, like print; a
     * centred line keeps [gap] between words.
     */
    fun place(widths: FloatArray, left: Float, right: Float, gap: Float, justify: Boolean): FloatArray {
        val n = widths.size
        if (n == 0) return FloatArray(0)
        val natural = widths.sum()
        val space = if (justify && n > 1) (right - left - natural) / (n - 1) else gap
        val total = natural + space * (n - 1)
        var x = if (justify) right else (left + right + total) / 2f
        return FloatArray(n) { i ->
            x -= widths[i]
            val at = x
            x -= space
            at
        }
    }

    /** Full lines are justified; short ones (end of a surah, the opening pages) are centred. */
    fun shouldJustify(widths: FloatArray, width: Float, gap: Float, openingPage: Boolean): Boolean {
        if (openingPage || widths.size < 2) return false
        return widths.sum() + gap * (widths.size - 1) >= width * FULL_LINE
    }

    private const val FULL_LINE = 0.88f
}
