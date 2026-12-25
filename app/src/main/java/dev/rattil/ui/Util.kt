package dev.rattil.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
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

/**
 * The UI locale with the UI language's own digits: Arabic-Indic in Arabic, 0–9 in English, in
 * references too, whatever the phone's number setting (owner, 1 Dec 2026: his Samsung, set to
 * 0–9, mixed «110» with «١١٠» on one screen).
 */
fun Locale.withUiDigits(): Locale = runCatching {
    Locale.Builder().setLocale(this).setUnicodeLocaleKeyword("nu", if (language == "ar") "arab" else "latn").build()
}.getOrDefault(this)

fun android.content.res.Configuration.withUiDigits(): android.content.res.Configuration =
    android.content.res.Configuration(this).also { c ->
        val list = locales
        c.setLocales(android.os.LocaleList(*Array(list.size()) { list[it].withUiDigits() }))
    }

/**
 * The language chosen in Rattil, kept by Rattil itself. Android 13 and later give the whole app
 * its own language; Android 12 and older only give it to Rattil's screens, so a reminder or a
 * widget made in the background came out in the phone's language (owner's Note 9, Android 10,
 * 3 Dec 2026). [MainActivity] writes it down each time it opens, so the background reads it.
 */
object UiLanguage {
    private const val PREFS = "ui-language"
    private const val KEY = "tags"

    fun keep(context: Context, tags: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY, null) != tags) prefs.edit().putString(KEY, tags).apply()
    }

    /** The phone's own language tapped in the introduction: named in Settings while the phone keeps it. */
    fun notePicked(context: Context, language: String) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(PICKED, language).apply()

    /** [notePicked]'s language, while Rattil follows the phone and the phone's language is still it. */
    fun picked(context: Context): String? {
        if (!androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().isEmpty) return null
        val language = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PICKED, null) ?: return null
        val phone = android.os.LocaleList.getDefault()
        return language.takeIf { phone.size() > 0 && phone[0].language == it }
    }

    private const val PICKED = "picked"

    fun kept(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)?.takeIf { it.isNotBlank() }

    /**
     * Rattil's own language from now on ([tags] empty: the phone's), and the home-screen widgets
     * redrawn in it at once (owner, 14 Dec 2026: they stayed in the language they were last drawn
     * in until something else changed), its notifications too: the channels Android's settings
     * list renamed, any still showing said again ([dev.rattil.notify.Notices]). The activity is
     * recreated by the switch; the redraw runs in the app's own scope, a moment later, away from that.
     */
    fun choose(context: Context, tags: String) {
        keep(context, tags)
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.forLanguageTags(tags))
        val app = context.applicationContext as dev.rattil.RattilApp
        app.container.scope.launch {
            kotlinx.coroutines.delay(1_000)
            runCatching { dev.rattil.widget.Widgets.refresh(app) }
            runCatching { dev.rattil.notify.Notices.relabel(app) }
        }
    }
}

/**
 * Rattil's own languages, read where they are kept rather than from this context's resources:
 * on Android 13 and later the system's own record of the app's choice (else the phone's
 * languages), which the application's resources may lag behind for as long as the process
 * lives (owner, 14 Dec 2026: the widgets kept the phone's language); on 12 and older, what
 * [UiLanguage] kept (null: the phone's, as these resources already are).
 */
private fun Context.uiLocales(): android.os.LocaleList? =
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        runCatching {
            val manager = getSystemService(android.app.LocaleManager::class.java)
            manager?.applicationLocales?.takeIf { !it.isEmpty } ?: manager?.systemLocales?.takeIf { !it.isEmpty }
        }.getOrNull()
    } else {
        UiLanguage.kept(this)?.let { android.os.LocaleList.forLanguageTags(it) }
    }

/**
 * A context in Rattil's own language and its digits, for notifications and widgets. Never on
 * the main thread while a language switch recreates the activity (it asks the system).
 */
fun Context.uiContext(): Context {
    val config = android.content.res.Configuration(resources.configuration)
    uiLocales()?.let { config.setLocales(it) }
    return createConfigurationContext(config.withUiDigits())
}

/** Resources in Rattil's own language and its digits, for notifications and widgets. */
fun Context.uiResources(): android.content.res.Resources = uiContext().resources

/** A share's size: its quarters when read in them, else its pages. */
@Composable
fun shareSize(pages: Int, quarters: Int): String =
    if (quarters > 0) androidx.compose.ui.res.pluralStringResource(dev.rattil.R.plurals.quarters_count, quarters, quarters)
    else androidx.compose.ui.res.pluralStringResource(dev.rattil.R.plurals.pages_in_portion, pages, pages)

/** [shareSize] outside Compose (notifications, widgets). */
fun android.content.res.Resources.shareSize(pages: Int, quarters: Int): String =
    if (quarters > 0) getQuantityString(dev.rattil.R.plurals.quarters_count, quarters, quarters)
    else getQuantityString(dev.rattil.R.plurals.pages_in_portion, pages, pages)

/**
 * How much of a share is read, in its own unit: «قرأت ١ من ٣ أرباع», "1 of 7 pages read". Before
 * any is read, only what the share is («ربعان», «صفحة واحدة»): «قرأت ٠ من…» read badly (owner,
 * 7 Dec 2026).
 */
@Composable
fun readOfCount(c: dev.rattil.model.Count): String = when {
    c.read == 0 && c.quarters -> androidx.compose.ui.res.pluralStringResource(dev.rattil.R.plurals.quarters_count, c.goal, c.goal)
    c.read == 0 -> androidx.compose.ui.res.pluralStringResource(dev.rattil.R.plurals.pages_in_portion, c.goal, c.goal)
    else -> androidx.compose.ui.res.pluralStringResource(
        if (c.quarters) dev.rattil.R.plurals.today_read_quarters else dev.rattil.R.plurals.today_read_pages,
        c.goal, c.read, c.goal,
    )
}

/** [readOfCount] outside Compose (widgets). */
fun android.content.res.Resources.readOfCount(c: dev.rattil.model.Count): String = when {
    c.read == 0 -> shareSize(c.goal, if (c.quarters) c.goal else 0)
    else -> getQuantityString(if (c.quarters) dev.rattil.R.plurals.today_read_quarters else dev.rattil.R.plurals.today_read_pages, c.goal, c.read, c.goal)
}

/** Everything inside formats numbers, dates and times with the UI language's digits. */
@Composable
fun UiDigits(content: @Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalContext.current
    val configuration = LocalConfiguration.current
    val fixed = remember(configuration) { configuration.withUiDigits() }
    val context = remember(base, fixed) {
        val resources = base.createConfigurationContext(fixed).resources
        object : ContextWrapper(base) {
            override fun getResources(): android.content.res.Resources = resources
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalConfiguration provides fixed,
        androidx.compose.ui.platform.LocalContext provides context,
        content = content,
    )
}

/**
 * Today's reading day on the chosen city's clock (the phone's when none), as the prayer times
 * are: until Fajr, still the day before (model/ReadingDay.kt, audit R206-02).
 */
fun today(settings: dev.rattil.model.Settings? = null): Long = dayClockAt(settings?.city, settings = settings).day

/** Formats epoch days in the UI language, with its digits ("الخميس ١٧ ديسمبر"). */
@Composable
fun rememberDayFormat(): (Long) -> String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    return remember(locale) {
        val style = DecimalStyle.of(locale)
        val thisYear = DateTimeFormatter.ofPattern("EEEE d MMMM", locale).withDecimalStyle(style)
        // Another year's date keeps its weekday too (owner, 3 Dec 2026: «يوم ١ يناير ٢٠٢٧» lacked «الجمعة»).
        val otherYear = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale).withDecimalStyle(style)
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
    /** «سُورَةُ» as the Complex's headings vowel it, then the name ([dev.rattil.data.SurahNames]). */
    fun surahTitle(name: String): String = "سُورَةُ $name"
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
    is dev.rattil.model.Slot.After -> context.uiResources().getString(slot.prayer.nameRes())
    is dev.rattil.model.Slot.At -> android.text.format.DateFormat.getTimeFormat(context.uiContext()).format(
        java.util.Date(LocalDate.now().atTime(slot.minute / 60, slot.minute % 60).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
    )
}

/**
 * About how long [minutes] of reading take, in this reader's own minutes: under an hour in
 * minutes, an hour or more in hours and minutes, to the five minutes (tester, build 218:
 * "about 104 minutes").
 */
fun android.content.res.Resources.aboutTime(minutes: Int): String {
    if (minutes < 60) return getQuantityString(dev.rattil.R.plurals.minutes_about, minutes, minutes)
    val total = (minutes + 2) / 5 * 5
    val h = total / 60
    val m = total % 60
    return if (m == 0) {
        getQuantityString(dev.rattil.R.plurals.hours_about, h, h)
    } else {
        getString(dev.rattil.R.string.time_about, getQuantityString(dev.rattil.R.plurals.hours, h, h), getQuantityString(dev.rattil.R.plurals.minutes, m, m))
    }
}
