package dev.rattil.meaning

/**
 * The meaning of every ayah, read from a `surah|ayah|text` file (the Tanzil Project's txt-2, which
 * is how al-Tafsir al-Muyassar is published there). Lines starting with `#` are the file's notes
 * and are skipped; the text itself is kept exactly as written. Pure, so it is unit-tested.
 */
class MeaningText private constructor(private val texts: Map<Int, String>) {
    /** The meaning of ayah [ayah] of surah [surah], or null when the file has none. */
    fun of(surah: Int, ayah: Int): String? = texts[key(surah, ayah)]

    val size: Int get() = texts.size

    companion object {
        private fun key(surah: Int, ayah: Int) = surah * 1000 + ayah

        fun parse(lines: Sequence<String>): MeaningText {
            val map = HashMap<Int, String>(6300)
            for (raw in lines) {
                val line = raw.trimEnd('\r')
                if (line.isBlank() || line.startsWith("#")) continue
                val parts = line.split('|', limit = 3)
                if (parts.size < 3) continue
                val surah = parts[0].trim().toIntOrNull() ?: continue
                val ayah = parts[1].trim().toIntOrNull() ?: continue
                if (surah !in 1..114 || ayah < 1) continue
                map[key(surah, ayah)] = parts[2].trim()
            }
            return MeaningText(map)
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
