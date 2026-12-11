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

    /**
     * The token under [x], given each token's left x ([xs], from [place]) and width: the one whose
     * box holds it, else the nearest within [reach] (a press between two words, or just past the
     * line's end), else null.
     */
    fun indexAt(xs: FloatArray, widths: FloatArray, x: Float, reach: Float): Int? {
        var best: Int? = null
        var bestDistance = Float.MAX_VALUE
        for (i in xs.indices) {
            val from = xs[i]
            val to = xs[i] + widths[i]
            if (x in from..to) return i
            val distance = if (x < from) from - x else x - to
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        return best?.takeIf { bestDistance <= reach }
    }

    /** Full lines are justified; short ones (end of a surah, the opening pages) are centred. */
    fun shouldJustify(widths: FloatArray, width: Float, gap: Float, openingPage: Boolean): Boolean {
        if (openingPage || widths.size < 2) return false
        return widths.sum() + gap * (widths.size - 1) >= width * FULL_LINE
    }

    private const val FULL_LINE = 0.88f
}
