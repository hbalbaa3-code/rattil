package dev.rattil.data

/**
 * A surah's name as the printed Madinah Mushaf draws it over the surah: «سُورَةُ» and the name,
 * each as SVG path data (relative, even-odd), with the box of its ink. From `assets/surah/NNN.txt`
 * (tools/build_surah_names.py: the Complex's own curves, taken from its print files, not redrawn).
 * Zero is the heading's right edge, and across, the foot of «سورة».
 */
class SurahDrawing(val number: Int, val suraBox: Box, val nameBox: Box, val suraPath: String, val namePath: String) {
    class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width get() = right - left
        val height get() = bottom - top

        fun with(o: Box) = Box(minOf(left, o.left), minOf(top, o.top), maxOf(right, o.right), maxOf(bottom, o.bottom))
    }

    /** The ink of the name, or of the whole heading, «سورة» too. */
    fun box(withSura: Boolean): Box = if (withSura) suraBox.with(nameBox) else nameBox

    companion object {
        const val COUNT = 114

        /** A text's em, in the drawing's units: the letters as tall beside typed words as they read. */
        const val EM = 900f

        /** Where the letters stand: an alef's foot. Tails and lower marks go below it. */
        const val BASELINE = -180f

        fun file(number: Int) = "surah/" + number.toString().padStart(3, '0') + ".txt"

        fun parse(number: Int, text: String): SurahDrawing {
            val lines = text.trimEnd('\n').split('\n')
            fun box(line: String) = line.split(' ').map(String::toInt).let { (l, t, r, b) -> Box(l, t, r, b) }
            val (sura, name) = lines[4].split(' ').map(String::toInt)
            // Every outline there: a stroke lost from a surah's name is never drawn as if whole.
            require(lines[2].count { it == 'z' } == sura && lines[3].count { it == 'z' } == name) { "surah $number: outlines missing" }
            return SurahDrawing(number, box(lines[0]), box(lines[1]), lines[2], lines[3])
        }
    }
}

/** Where a surah's typed name stands in a line: [start] until [end], «سورة» before it included. */
class SurahSpan(val start: Int, val end: Int, val withSura: Boolean) {
    companion object {
        private const val SURA = "سورة "

        /** The first place [name] stands in [text] as a word of its own («ص», not the ص of «صفحة»); null: nowhere. */
        fun of(text: String, name: String): SurahSpan? {
            fun Char.joins() = isLetter() || category == CharCategory.NON_SPACING_MARK
            var at = text.indexOf(name)
            while (at >= 0) {
                val end = at + name.length
                if ((at == 0 || !text[at - 1].joins()) && (end == text.length || !text[end].joins())) {
                    val sura = text.startsWith(SURA, at - SURA.length) && (at == SURA.length || !text[at - SURA.length - 1].joins())
                    return SurahSpan(if (sura) at - SURA.length else at, end, sura)
                }
                at = text.indexOf(name, at + 1)
            }
            return null
        }
    }
}
