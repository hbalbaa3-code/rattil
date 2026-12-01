package dev.rattil.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.text.NumberFormat
import java.util.Locale

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Today on the chosen city's clock ([cityId]; the phone's when none), as the prayer times are. */
fun today(cityId: String? = null): Long =
    dev.rattil.model.Cities.dayOf(cityId, java.time.Instant.now(), java.time.ZoneId.systemDefault())

/** Formats epoch days in the UI language, with its digits ("الخميس ١٧ ديسمبر"). */
@Composable
fun rememberDayFormat(): (Long) -> String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return remember(locale) {
        val style = DecimalStyle.of(locale)
        val thisYear = DateTimeFormatter.ofPattern("EEEE d MMMM", locale).withDecimalStyle(style)
        val otherYear = DateTimeFormatter.ofPattern("d MMMM yyyy", locale).withDecimalStyle(style)
        val year = LocalDate.now().year
        val format: (Long) -> String = { day ->
            val date = LocalDate.ofEpochDay(day)
            (if (date.year == year) thisYear else otherYear).format(date)
        }
        format
    }
}

/** A time of day (minutes after midnight) as the phone writes times ("٩:١٥ م"). */
@Composable
fun rememberMinuteFormat(): (Int) -> String {
    val context = androidx.compose.ui.platform.LocalContext.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return remember(locale) {
        val format = android.text.format.DateFormat.getTimeFormat(context)
        val f: (Int) -> String = { m ->
            format.format(
                java.util.Date(LocalDate.now().atTime(m / 60, m % 60).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
            )
        }
        f
    }
}

/** Days the reader's Hijri month begins after Umm al-Qura's (Settings.hijriShift). */
val LocalHijriShift = androidx.compose.runtime.compositionLocalOf { 0 }

/** The Hijri date of an epoch day in the UI language ("١٣ جمادى الآخرة ١٤٤٨ هـ"), or "". */
@Composable
fun rememberHijriFormat(): (Long) -> String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val digits = rememberNumberFormat()
    val shift = LocalHijriShift.current
    return remember(locale, shift) {
        val arabic = locale.language == "ar"
        val format: (Long) -> String = { day -> dev.rattil.model.Hijri.format(day, arabic, digits, shift) ?: "" }
        format
    }
}

/** The Hijri ends of a span, the year once when they share it (see [dev.rattil.model.Hijri.range]). */
@Composable
fun rememberHijriRange(): (Long, Long) -> Pair<String, String>? {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val digits = rememberNumberFormat()
    val shift = LocalHijriShift.current
    return remember(locale, shift) {
        val arabic = locale.language == "ar"
        val range: (Long, Long) -> Pair<String, String>? = { a, b -> dev.rattil.model.Hijri.range(a, b, arabic, digits, shift) }
        range
    }
}

/** Formats whole numbers with the UI language's digits. */
@Composable
fun rememberNumberFormat(): (Int) -> String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return remember(locale) {
        val format = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
        val formatNumber: (Int) -> String = { format.format(it.toLong()) }
        formatNumber
    }
}

/** Mushaf furniture (page numbers, juz' and surah titles) is always in Arabic. */
object MushafText {
    fun digits(number: Int): String = number.toString().map { '٠' + (it - '0') }.joinToString("")
    fun surahTitle(name: String): String = "سورة $name"
    fun juzTitle(juz: Int): String = "الجزء ${digits(juz)}"
}

/** The string resource naming a prayer. */
fun dev.rattil.model.Prayer.nameRes(): Int = when (this) {
    dev.rattil.model.Prayer.Fajr -> dev.rattil.R.string.prayer_fajr
    dev.rattil.model.Prayer.Dhuhr -> dev.rattil.R.string.prayer_dhuhr
    dev.rattil.model.Prayer.Asr -> dev.rattil.R.string.prayer_asr
    dev.rattil.model.Prayer.Maghrib -> dev.rattil.R.string.prayer_maghrib
    dev.rattil.model.Prayer.Isha -> dev.rattil.R.string.prayer_isha
}

/** A sitting's slot as the reader sees it: the prayer's name («العشاء»), or the time («٩:٠٠ م»). */
@Composable
fun slotName(slot: dev.rattil.model.Slot): String = when (slot) {
    is dev.rattil.model.Slot.After -> androidx.compose.ui.res.stringResource(slot.prayer.nameRes())
    is dev.rattil.model.Slot.At -> rememberMinuteFormat()(slot.minute)
}

/** [slotName] outside Compose (notifications, widgets). */
fun slotName(context: android.content.Context, slot: dev.rattil.model.Slot): String = when (slot) {
    is dev.rattil.model.Slot.After -> context.getString(slot.prayer.nameRes())
    is dev.rattil.model.Slot.At -> android.text.format.DateFormat.getTimeFormat(context).format(
        java.util.Date(LocalDate.now().atTime(slot.minute / 60, slot.minute % 60).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
    )
}
