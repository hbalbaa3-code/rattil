package dev.rattil.meaning

/** A stretch of the tafsir as it is drawn: the Complex's own words, or an ayah it quotes ([quran]). */
data class MeaningPiece(val text: String, val quran: Boolean)

/**
 * The meaning of every ayah, read from the Complex's own data file (tafseerMouaser_v03.txt, tab
 * separated, its first line the columns' names). The text is kept exactly as written. The Complex
 * numbers it and often carries one sentence over several ayat, so an ayah is shown with the whole
 * passage its sentence belongs to ([passage]). Pure, so it is unit-tested.
 */
class MeaningText private constructor(private val texts: Map<Int, String>) {
    /** The file's text for ayah [ayah] of surah [surah], as written, or null when it has none. */
    fun of(surah: Int, ayah: Int): String? = texts[key(surah, ayah)]

    val size: Int get() = texts.size

    /** The ayat, [ayah] among them, whose texts make whole sentences together. */
    fun passage(surah: Int, ayah: Int): IntRange {
        var first = ayah
        while (runsOn(surah, first - 1)) first--
        var last = ayah
        while (runsOn(surah, last) && of(surah, last + 1) != null) last++
        return first..last
    }

    /** The whole passage of ayah [ayah]: the Complex's words, with only a space between two ayat. */
    fun pieces(surah: Int, ayah: Int): List<MeaningPiece>? {
        if (of(surah, ayah) == null) return null
        return pieces(passage(surah, ayah).joinToString(" ") { of(surah, it)!!.trim() })
    }

    /** Where in its passage, as shown, ayah [ayah]'s own text starts and ends (the end not included). */
    fun place(surah: Int, ayah: Int): Pair<Int, Int> {
        fun shown(a: Int) = of(surah, a).orEmpty().trim().replace(TAG, "").length
        val start = (passage(surah, ayah).first until ayah).sumOf { shown(it) + 1 }
        return start to start + shown(ayah)
    }

    /** Whether the text of this ayah stops before its sentence does. */
    private fun runsOn(surah: Int, ayah: Int): Boolean =
        of(surah, ayah)?.let { !ENDS.containsMatchIn(it.replace(TAG, "")) } ?: false

    companion object {
        private const val COLUMNS = 12
        private const val SURAH = 3
        private const val AYAH = 8
        private const val TAFSIR = 11
        private val TAG = Regex("<[^>]*>")
        private val QUOTE = Regex("<span class='aya'>(.*?)</span>")
        private val ENDS = Regex("""[.!؟][\s"»)\]-]*$""")

        private fun key(surah: Int, ayah: Int) = surah * 1000 + ayah

        fun parse(lines: Sequence<String>): MeaningText {
            val map = HashMap<Int, String>(8400)
            for (line in lines) {
                val parts = line.trimEnd('\r').split('\t')
                if (parts.size != COLUMNS) continue
                val surah = parts[SURAH].toIntOrNull() ?: continue // the columns' names
                val ayah = parts[AYAH].toIntOrNull() ?: continue
                if (surah !in 1..114 || ayah < 1) continue
                map[key(surah, ayah)] = parts[TAFSIR]
            }
            return MeaningText(map)
        }

        /** The file marks an ayah it quotes with a tag, for its font: the tag is read, never shown. */
        internal fun pieces(text: String): List<MeaningPiece> = buildList {
            var at = 0
            for (m in QUOTE.findAll(text)) {
                if (m.range.first > at) add(MeaningPiece(text.substring(at, m.range.first), quran = false))
                // Āmīn (1:7) is tagged too, but is no ayah, and the Quran font lacks its first letter.
                add(MeaningPiece(m.groupValues[1], quran = 'آ' !in m.groupValues[1]))
                at = m.range.last + 1
            }
            if (at < text.length) add(MeaningPiece(text.substring(at), quran = false))
        }
    }
}

/** Steps through the 6,236 ayat in order, across surahs: next and previous from the sheet. */
object AyahOrder {
    /** The number of ayat in each surah, 1..114. */
    fun next(surah: Int, ayah: Int, count: (Int) -> Int): Pair<Int, Int>? = when {
        ayah < count(surah) -> surah to ayah + 1
        surah < 114 -> surah + 1 to 1
        else -> null
    }

    fun previous(surah: Int, ayah: Int, count: (Int) -> Int): Pair<Int, Int>? = when {
        ayah > 1 -> surah to ayah - 1
        surah > 1 -> surah - 1 to count(surah - 1)
        else -> null
    }
}
