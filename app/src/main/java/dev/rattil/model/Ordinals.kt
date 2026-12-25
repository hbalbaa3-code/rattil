package dev.rattil.model

/**
 * Ordinal words for the letter and the moments: «الختمة الثالثة», «الجزء الخامس», "your third
 * Khatma". Arabic agrees with its noun: feminine for ختمة, masculine for جزء. Beyond thirty
 * there is no word form here; callers fall back to the number.
 */
object Ordinals {
    private val unitsM = listOf("الحادي", "الثاني", "الثالث", "الرابع", "الخامس", "السادس", "السابع", "الثامن", "التاسع")
    private val unitsF = listOf("الحادية", "الثانية", "الثالثة", "الرابعة", "الخامسة", "السادسة", "السابعة", "الثامنة", "التاسعة")

    /** «الأول» … «الثلاثون», or null past thirty. */
    fun arabicMasculine(n: Int): String? = arabic(n, feminine = false)

    /** «الأولى» … «الثلاثون», or null past thirty. */
    fun arabicFeminine(n: Int): String? = arabic(n, feminine = true)

    /**
     * The masculine word after a preposition, «في الجزء الثلاثين»: the tens in the genitive (tester,
     * build 218: TalkBack said «في الجزء الثلاثون»).
     */
    fun arabicMasculineGenitive(n: Int): String? = arabicMasculine(n)?.replace("العشرون", "العشرين")?.replace("الثلاثون", "الثلاثين")

    private fun arabic(n: Int, feminine: Boolean): String? {
        val units = if (feminine) unitsF else unitsM
        return when (n) {
            1 -> if (feminine) "الأولى" else "الأول"
            in 2..9 -> units[n - 1]
            10 -> if (feminine) "العاشرة" else "العاشر"
            in 11..19 -> units[n - 11] + if (feminine) " عشرة" else " عشر"
            20 -> "العشرون"
            in 21..29 -> units[n - 21] + " والعشرون"
            30 -> "الثلاثون"
            else -> null
        }
    }

    private val englishWords = listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth")

    private val englishTeens = listOf("eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth", "seventeenth", "eighteenth", "nineteenth")

    /** "first" … "thirtieth" in words, or null past thirty (for the juz' on Home). */
    fun englishWord(n: Int): String? = when (n) {
        in 1..10 -> englishWords[n - 1]
        in 11..19 -> englishTeens[n - 11]
        20 -> "twentieth"
        in 21..29 -> "twenty-" + englishWords[n - 21]
        30 -> "thirtieth"
        else -> null
    }

    /** "first" … "tenth", then "11th", "21st", "22nd", "23rd", "112th". */
    fun english(n: Int): String {
        if (n in 1..10) return englishWords[n - 1]
        val suffix = when {
            n % 100 in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }
}
