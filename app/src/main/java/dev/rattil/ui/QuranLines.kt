package dev.rattil.ui

import dev.rattil.model.Moment

/**
 * A few words of the Quran as glyphs of one page's QPC font, taken from the Mushaf data
 * (word by word, by their location in tools/build_mushaf.py's dataset), never retyped.
 */
class QuranLine(val page: Int, val glyphs: List<String>, val surah: Int, val surahAr: String, val surahEn: String, val ayah: Int)

/** The app's wordmark and its handful of lines, chosen by the moment of the day. */
object QuranLines {
    /** وَرَتِّلِ (Al-Muzzammil 73:4, word 4): the app's name, from the Mushaf. */
    val wordmark = QuranLine(574, listOf("ﱒ"), 73, "المزمل", "Al-Muzzammil", 4)

    /** إِنَّ قُرْءَانَ ٱلْفَجْرِ كَانَ مَشْهُودًا (Al-Isra 17:78, words 10–14 and the verse's end). */
    private val fajr = QuranLine(290, glyphs(0xFC67, 0xFC6C), 17, "الإسراء", "Al-Isra", 78)

    /** فَٱقْرَءُوا۟ مَا تَيَسَّرَ مِنَ ٱلْقُرْءَانِ ۚ (Al-Muzzammil 73:20, words 26–30; the last word
     *  carries its pause mark in the same glyph run). */
    private val day = QuranLine(
        575,
        glyphs(0xFC5E, 0xFC61) + (glyph(0xFC62) + glyph(0xFC63)),
        73, "المزمل",
        "Al-Muzzammil",
        20,
    )

    /** أَقِمِ ٱلصَّلَوٰةَ لِدُلُوكِ ٱلشَّمْسِ إِلَىٰ غَسَقِ ٱلَّيْلِ (Al-Isra 17:78, words 1–7). */
    private val dusk = QuranLine(290, glyphs(0xFC5D, 0xFC63), 17, "الإسراء", "Al-Isra", 78)

    /** إِنَّ نَاشِئَةَ ٱلَّيْلِ هِىَ أَشَدُّ وَطْـًٔا وَأَقْوَمُ قِيلًا (Al-Muzzammil 73:6). */
    private val night = QuranLine(574, glyphs(0xFC5C, 0xFC64), 73, "المزمل", "Al-Muzzammil", 6)

    /** وَرَتِّلِ ٱلْقُرْءَانَ تَرْتِيلًا (Al-Muzzammil 73:4, words 4–6): the day's seal. */
    val seal = QuranLine(574, glyphs(0xFC52, 0xFC55), 73, "المزمل", "Al-Muzzammil", 4)

    /** وَلَقَدْ يَسَّرْنَا ٱلْقُرْءَانَ لِلذِّكْرِ فَهَلْ مِن مُّدَّكِرٍ (Al-Qamar 54:17, the whole verse
     *  and its end): each finished juz'. */
    val easy = QuranLine(529, glyphs(0xFC8E, 0xFC95), 54, "القمر", "Al-Qamar", 17)

    /** كِتَـٰبٌ أَنزَلْنَـٰهُ إِلَيْكَ مُبَـٰرَكٌ لِّيَدَّبَّرُوٓا۟ ءَايَـٰتِهِۦ (Sad 38:29, words 1–6): the
     *  letter that seals a Khatma. */
    val blessed = QuranLine(455, glyphs(0xFC62, 0xFC67), 38, "ص", "Sad", 29)

    fun forMoment(moment: Moment): QuranLine = when (moment) {
        Moment.Fajr -> fajr
        Moment.Day -> day
        Moment.Dusk -> dusk
        Moment.Night -> night
    }

    private fun glyph(codePoint: Int) = String(Character.toChars(codePoint))

    private fun glyphs(first: Int, last: Int) = (first..last).map(::glyph)
}
