package dev.rattil.data

/** Matches surahs by number, Arabic name (diacritics and hamza forms ignored) or English name. */
object SurahSearch {
    fun filter(surahs: List<Surah>, query: String): List<Surah> {
        val q = query.trim()
        if (q.isEmpty()) return surahs
        q.toIntOrNull()?.let { number -> return surahs.filter { it.n == number } }
        val arabic = normalizeArabic(q)
        val latin = normalizeLatin(q)
        return surahs.filter { s ->
            (arabic.isNotEmpty() && normalizeArabic(s.ar).contains(arabic)) ||
                (latin.isNotEmpty() && normalizeLatin(s.en).contains(latin))
        }
    }

    fun normalizeArabic(text: String): String = buildString {
        for (c in text) {
            when (c) {
                in 'ً'..'ٟ', 'ٰ', in 'ۖ'..'ۭ', 'ـ' -> Unit
                'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                'ة' -> append('ه')
                'ى' -> append('ي')
                in 'ء'..'ي' -> append(c)
                else -> Unit
            }
        }
    }

    fun normalizeLatin(text: String): String = text.lowercase().filter { it in 'a'..'z' }
}
