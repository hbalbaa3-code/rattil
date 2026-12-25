package dev.rattil.model

/**
 * Searching the Quran by what the reader types. Matching uses Tanzil's plain-spelling text
 * (assets/search, Simple Clean, kept unchanged as its licence asks), so «الصلاة» finds the
 * Mushaf's «ٱلصَّلَوٰةَ»; results are shown from the Mushaf itself (assets/ayat.txt says where
 * each ayah's glyphs are), never as typed text. Pure, so the matching is tested.
 */
class QuranSearch(private val verses: List<Verse>) {
    /** An ayah and its text made plain for matching ([plain]). */
    class Verse(val surah: Int, val ayah: Int, val plain: String)

    sealed interface Query {
        data object TooShort : Query

        /** «٢:٢٥٥», «2 255»: straight to an ayah. */
        data class Reference(val surah: Int, val ayah: Int) : Query

        data class Words(val words: List<String>) : Query

        /** One letter alone, such as «ق» or «ص»: the ayat where it stands as a word of its own. */
        data class Letter(val letter: String) : Query
    }

    data class Result(val surah: Int, val ayah: Int)

    /** Every ayah holding all the words of [text] (the phrase itself first, then the Mushaf's order), or the one it names. */
    fun search(text: String): List<Result> = when (val q = parse(text)) {
        Query.TooShort -> emptyList()
        // Tester, build 218: «ق» found nothing, though the index lists Surah Qaf.
        is Query.Letter -> verses.filter { v -> v.plain.split(' ').any { it == q.letter } }.map { Result(it.surah, it.ayah) }
        is Query.Reference -> verses.firstOrNull { it.surah == q.surah && it.ayah == q.ayah }?.let { listOf(Result(it.surah, it.ayah)) } ?: emptyList()
        is Query.Words -> {
            // The words as typed, one after another, come first; then every ayah holding them all.
            val phrase = q.words.joinToString(" ")
            val found = verses.filter { v -> q.words.all { it in v.plain } }
            val (exact, rest) = found.partition { phrase in it.plain }
            (exact + rest).map { Result(it.surah, it.ayah) }
        }
    }

    companion object {
        private val reference = Regex("""^\s*(\d{1,3})\s*[:：.\-/ ]\s*(\d{1,3})\s*$""")

        fun parse(text: String): Query {
            val digits = westernDigits(text)
            reference.matchEntire(digits)?.let { m ->
                val s = m.groupValues[1].toInt()
                val a = m.groupValues[2].toInt()
                if (s in 1..114 && a >= 1) return Query.Reference(s, a)
            }
            val words = plain(text).split(' ').filter { it.isNotEmpty() }
            // The surahs that open with a single letter: ص, ق and ن stand as words of their own.
            if (words.size == 1 && words[0].length == 1 && words[0][0] in "صقن") return Query.Letter(words[0])
            return if (words.sumOf { it.length } < 2) Query.TooShort else Query.Words(words)
        }

        /** Tanzil's text, read: `surah|ayah|text` lines, the licence's `#` lines skipped. */
        fun load(lines: Sequence<String>): QuranSearch {
            val verses = lines.mapNotNull { line ->
                if (line.isBlank() || line.startsWith("#")) return@mapNotNull null
                val parts = line.split('|', limit = 3)
                if (parts.size < 3) return@mapNotNull null
                val s = parts[0].toInt()
                val a = parts[1].toInt()
                var text = plain(parts[2])
                // Tanzil writes the basmala at the head of each surah's first ayah; in the
                // Mushaf it stands apart (only al-Fatiha counts it), so it is not matched there.
                if (a == 1 && s != 1 && s != 9 && text.startsWith(BASMALA)) text = text.removePrefix(BASMALA).trim()
                Verse(s, a, text)
            }.toList()
            return QuranSearch(verses)
        }

        private val BASMALA = plain("بسم الله الرحمن الرحيم")

        private fun westernDigits(text: String) = buildString {
            for (c in text) append(if (c in '٠'..'٩') '0' + (c - '٠') else if (c in '۰'..'۹') '0' + (c - '۰') else c)
        }

        /**
         * Text made plain for matching: no tashkeel, Quranic marks or tatweel; every alef as ا
         * (the dagger alef too), ى and ئ as ي, ؤ as و, ة as ه, the lone hamza dropped, one space.
         */
        fun plain(text: String): String {
            val out = StringBuilder(text.length)
            for (c in text) {
                when {
                    c in 'ً'..'ٟ' || c in 'ۖ'..'ۭ' || c == 'ـ' || c == 'ؐ' ||
                        c in 'ؑ'..'ؚ' || c == 'ء' -> {}
                    c == 'ٰ' || c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ' -> out.append('ا')
                    c == 'ى' || c == 'ئ' -> out.append('ي')
                    c == 'ؤ' -> out.append('و')
                    c == 'ة' -> out.append('ه')
                    c.isWhitespace() -> if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
                    else -> out.append(c)
                }
            }
            return out.toString().trim()
        }
    }
}

/** Where an ayah is in the Mushaf: on [page], line [line] of its layout, glyph tokens [first]..[last]. */
data class AyahSpan(val page: Int, val line: Int, val first: Int, val last: Int)

/** assets/ayat.txt read: `surah|ayah|page:line:first-last;…` (tools/build_ayat_index.py). */
class AyahIndex(private val spans: Map<Long, List<AyahSpan>>) {
    fun of(surah: Int, ayah: Int): List<AyahSpan> = spans[key(surah, ayah)].orEmpty()

    /** The page an ayah begins on. */
    fun page(surah: Int, ayah: Int): Int? = of(surah, ayah).firstOrNull()?.page

    val size: Int get() = spans.size

    /** The first and last ayah on each page (surah to ayah, as surah * 1000 + ayah). */
    private val pages: Map<Int, Pair<Long, Long>> by lazy {
        val firsts = HashMap<Int, Long>()
        val lasts = HashMap<Int, Long>()
        for ((k, list) in spans) for (s in list) {
            firsts[s.page] = minOf(firsts[s.page] ?: Long.MAX_VALUE, k)
            lasts[s.page] = maxOf(lasts[s.page] ?: Long.MIN_VALUE, k)
        }
        firsts.mapValues { (p, f) -> f to lasts.getValue(p) }
    }

    /** Every ayah's piece on each page: (surah * 1000 + ayah, span), for [at]. */
    private val onPage: Map<Int, List<Pair<Long, AyahSpan>>> by lazy {
        val map = HashMap<Int, MutableList<Pair<Long, AyahSpan>>>()
        for ((k, list) in spans) for (s in list) map.getOrPut(s.page) { ArrayList() }.add(k to s)
        map
    }

    /** The ayah (surah to ayah) whose words include token [token] of line [line] on [page]. */
    fun at(page: Int, line: Int, token: Int): Pair<Int, Int>? =
        onPage[page]?.firstOrNull { (_, s) -> s.line == line && token in s.first..s.last }?.let { (k, _) ->
            (k / 1000).toInt() to (k % 1000).toInt()
        }

    /** The ayat [page] holds: the first and the last (surah to ayah), or null. */
    fun range(page: Int): Pair<Pair<Int, Int>, Pair<Int, Int>>? = pages[page]?.let { (f, l) ->
        ((f / 1000).toInt() to (f % 1000).toInt()) to ((l / 1000).toInt() to (l % 1000).toInt())
    }

    companion object {
        private fun key(s: Int, a: Int) = s * 1000L + a

        fun load(lines: Sequence<String>): AyahIndex {
            val map = HashMap<Long, List<AyahSpan>>(6300)
            for (line in lines) {
                if (line.isBlank()) continue
                val (s, a, rest) = line.split('|', limit = 3)
                map[key(s.toInt(), a.toInt())] = rest.split(';').map { part ->
                    val (p, l, range) = part.split(':')
                    val (x, y) = range.split('-')
                    AyahSpan(p.toInt(), l.toInt(), x.toInt(), y.toInt())
                }
            }
            return AyahIndex(map)
        }
    }
}
