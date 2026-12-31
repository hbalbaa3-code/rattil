package dev.rattil.ui

import dev.rattil.model.Moment

/**
 * A few words of the Quran, named by their place: words [first]..[last] of an ayah (from 1), taken
 * from the Complex's document when they are drawn ([dev.rattil.data.MushafData.words]), never typed here.
 * The last word of an ayah carries its number.
 */
class QuranLine(val surah: Int, val surahAr: String, val surahEn: String, val ayah: Int, private val first: Int, private val last: Int) {
    /** This line's words out of its ayah's. */
    fun of(ayah: List<String>): List<String> = ayah.subList(first - 1, last)
}

/** The app's wordmark and its handful of lines, chosen by the moment of the day. */
object QuranLines {
    /** Al-Muzzammil 73:4, word 4: the app's name, from the Mushaf. */
    val wordmark = QuranLine(73, "المزمل", "Al-Muzzammil", 4, 4, 4)

    /** Al-Isra 17:78, words 10 to 14 and the ayah's end: the recitation at dawn. */
    private val fajr = QuranLine(17, "الإسراء", "Al-Isra", 78, 10, 14)

    /** Al-Muzzammil 73:20, words 26 to 30: "so read of the Quran what is easy". */
    private val day = QuranLine(73, "المزمل", "Al-Muzzammil", 20, 26, 30)

    /** Al-Isra 17:78, words 1 to 7: the prayer from the sun's decline to the night's dark. */
    private val dusk = QuranLine(17, "الإسراء", "Al-Isra", 78, 1, 7)

    /** Al-Muzzammil 73:6, the whole ayah: the rising by night. */
    private val night = QuranLine(73, "المزمل", "Al-Muzzammil", 6, 1, 8)

    /** Al-Muzzammil 73:4, words 4 to 6 and the ayah's end: the day's seal. */
    val seal = QuranLine(73, "المزمل", "Al-Muzzammil", 4, 4, 6)

    /** Al-Qamar 54:17, the whole ayah: each finished juz'. */
    val easy = QuranLine(54, "القمر", "Al-Qamar", 17, 1, 7)

    /** Sad 38:29, words 1 to 6: the letter that seals a Khatma. */
    val blessed = QuranLine(38, "ص", "Sad", 29, 1, 6)

    /** Every one, for the test that holds each to the document. */
    internal val all = listOf(wordmark, fajr, day, dusk, night, seal, easy, blessed)

    fun forMoment(moment: Moment): QuranLine = when (moment) {
        Moment.Fajr -> fajr
        Moment.Day -> day
        Moment.Dusk -> dusk
        Moment.Night -> night
    }
}