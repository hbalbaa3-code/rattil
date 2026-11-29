package dev.rattil.ui.reader

/**
 * Today's count in the reader's bar, in the longest form that fits the room left beside the
 * buttons: «وِرد اليوم: ٤ من ١١» on up to two lines, else «٤ من ١١», else the shortest. A form
 * fits when no word has to be split across lines; the last form is used whatever happens, so the
 * bar never wraps a word letter by letter. Pure, tested (BarCounterTest).
 */
object BarCounter {
    /** The first of [forms] (longest first) that [fits], else the last. */
    fun pick(forms: List<String>, fits: (String) -> Boolean): String = forms.firstOrNull(fits) ?: forms.last()

    /**
     * Whether [text] fits [lines] lines of [width]: every word whole on one line ([wordWidth])
     * and the whole of it in no more than [lines] lines ([linesUsed]).
     */
    fun fits(text: String, width: Float, lines: Int, wordWidth: (String) -> Float, linesUsed: (String) -> Int): Boolean =
        text.split(' ').filter { it.isNotEmpty() }.all { wordWidth(it) <= width } && linesUsed(text) <= lines
}
