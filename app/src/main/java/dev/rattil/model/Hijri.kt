package dev.rattil.model

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/**
 * The Hijri date of a day, by the Umm al-Qura calendar that ships with the phone (java.time's
 * HijrahChronology): no network, no library. Written on the letter that seals a Khatma and in
 * the record, beside the Gregorian date. Outside the calendar's range (AH 1300 to 1600) there
 * is none.
 */
object Hijri {
    data class Date(val year: Int, val month: Int, val day: Int)

    /** [shift]: the reader's month begins this many days after Umm al-Qura's (see Ramadan.of). */
    fun of(epochDay: Long, shift: Int = 0): Date? = runCatching {
        val h = HijrahDate.from(LocalDate.ofEpochDay(epochDay - shift))
        Date(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
    }.getOrNull()

    val arabicMonths = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
        "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
    )

    val englishMonths = listOf(
        "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Akhir", "Jumada al-Ula", "Jumada al-Akhirah",
        "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah",
    )

    /** «١٣ جمادى الآخرة ١٤٤٨ هـ» or "13 Jumada al-Akhirah 1448 AH", with [digits] for the numbers. */
    fun format(epochDay: Long, arabic: Boolean, digits: (Int) -> String, shift: Int = 0): String? {
        val d = of(epochDay, shift) ?: return null
        val month = (if (arabic) arabicMonths else englishMonths)[d.month - 1]
        return "${digits(d.day)} $month ${digits(d.year)} " + if (arabic) "هـ" else "AH"
    }
}
