package dev.rattil.widget

import dev.rattil.ui.aboutTime
import dev.rattil.ui.uiResources
import dev.rattil.model.slotNow
import dev.rattil.ui.shareSize
import dev.rattil.ui.readOfCount
import dev.rattil.model.count
import dev.rattil.ui.slotName
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.toArgb
import dev.rattil.R
import dev.rattil.RattilApp
import dev.rattil.data.MushafData
import androidx.core.content.res.ResourcesCompat
import dev.rattil.model.Pace
import dev.rattil.model.Prayer
import dev.rattil.model.Sitting
import dev.rattil.model.skyAt
import dev.rattil.model.sunAt
import dev.rattil.model.windowAt
import dev.rattil.model.nextPage
import dev.rattil.model.resumeSurah
import dev.rattil.model.Ribbon
import dev.rattil.data.RibbonNote
import dev.rattil.model.nextShare
import dev.rattil.model.portion
import dev.rattil.model.pausedOn
import dev.rattil.model.prayerAt
import dev.rattil.model.sittings
import dev.rattil.ui.GlyphFit
import dev.rattil.ui.GlyphRun
import dev.rattil.ui.QuranLines
import dev.rattil.ui.SurahName
import dev.rattil.data.Surah
import dev.rattil.ui.dayClockAt
import dev.rattil.ui.nameRes
import dev.rattil.ui.theme.Hero
import dev.rattil.ui.theme.paletteOf
import kotlinx.coroutines.flow.first

/** Everything a widget shows, worked out from the app's state the same way the home screen does. */
class WidgetModel(
    val hero: Hero,
    val kind: Kind,
    /** Gold line: the sitting, "Today's portion is done", or "Begin a Khatma". */
    val title: String,
    /** Beside or under the title: the surah, or a short line. */
    val subtitle: String,
    /** "1 of 4 read". */
    val detail: String,
    /** "1 / 4", for the small widget. */
    val count: String,
    val progress: Float,
    /** Mushaf words: where the next sitting begins, or the seal's verse. */
    val words: Bitmap?,
    val thread: Bitmap?,
    /** The small widget: the sky of the moment, and its face laid over it. */
    val skyBack: Bitmap,
    val skyFront: Bitmap,
    /** The page a tap opens; null opens the app's home. */
    val openPage: Int?,
    /** Written right to left: Rattil's own language, whatever the phone's (owner, 14 Dec 2026). */
    val rtl: Boolean = false,
    /** [detail] without the minutes, for a card too narrow at the phone's text size. */
    val detailShort: String = detail,
    /** [subtitle] as the Mushaf draws it, when it is a surah's Arabic name. */
    val surah: Bitmap? = null,
) {
    enum class Kind { Start, Reading, Done }

    companion object {
        /**
         * [text] kept in its own order on a phone that runs the other way (tester, build 218: "PM
         * sitting · 3 quarters 2:00" on an Arabic phone): isolated in Rattil's direction.
         */
        fun inOrder(text: String, rtl: Boolean): String = if (text.isEmpty()) text else (if (rtl) "\u2067" else "\u2066") + text + "\u2069"

        private const val WIDTH_DP = 300

        suspend fun load(context: Context): WidgetModel {
            val container = (context.applicationContext as RattilApp).container
            val state = container.store.state.first()
            val res = context.uiResources()
            // The UI's own digits (bot, build 174: «1 من 3» in Latin in an Arabic widget).
            val digits = { n: Int -> java.text.NumberFormat.getIntegerInstance(res.configuration.locales[0]).format(n.toLong()) }
            val density = res.displayMetrics.density
            // Words drawn into pictures follow the phone's text size, as the widget's own text does.
            val metrics = res.displayMetrics
            val sp = { v: Float -> android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, v, metrics) }
            val arabic = res.configuration.locales[0]?.language == "ar"
            val clock = dayClockAt(state.settings.city, settings = state.settings)
            val now = clock.times.prayerAt(clock.minute)
            val palette = paletteOf(state.settings.look.at(now))
            val hero = palette.hero
            val phase = clock.times.skyAt(clock.minute)
            val sun = clock.times.sunAt(clock.minute)
            // The sun only while it is up, as on Home: before sunrise and after Maghrib, the crescent.
            val sunUp = clock.minute >= clock.times.sunrise && clock.minute < clock.times.maghrib
            val amiri = runCatching { ResourcesCompat.getFont(context, R.font.amiri_bold) }.getOrNull()
            val back = WidgetArt.skyBack(palette, phase, sun, density)
            fun front(title: String, line: String, sittings: List<Sitting>?, progress: Float, separator: String = "", surah: Surah? = null) =
                WidgetArt.skyFront(
                    palette, phase, sun, title, line, sittings, sittings?.slotNow(now, clock.dayMinute), progress, amiri, arabic, density, sp, separator, sunUp,
                    surah?.let { it.ar to SurahName.of(context.assets, it.n) },
                    window = clock.times.windowAt(clock.minute),
                )

            val khatma = state.khatma
                ?: return WidgetModel(
                    hero, Kind.Start, res.getString(R.string.start_title), res.getString(R.string.tagline),
                    "", "", 0f, null, null, back,
                    front(res.getString(R.string.start_title), res.getString(R.string.tagline), null, 0f), null, rtl = arabic,
                )

            // The page a tap opens and the card names: the ribbon's, if there is one (model/Ribbon.kt).
            val stop = Ribbon.leading(RibbonNote.read(context), khatma)
            val opens = stop?.page ?: khatma.nextPage

            // The reading day: until Fajr, still the day before (model/ReadingDay.kt).
            val day = clock.day
            val portion = khatma.portion(day)
            val sittings = state.settings.sittingsOf(portion)
            val ready = container.mushaf.status.value == MushafData.Status.Ready
            val thread = sittings?.let { list ->
                WidgetArt.thread(list, list.slotNow(now, clock.dayMinute), list.map { slotName(context, it.slot) }, hero, density, sp, WIDTH_DP, rtl = arabic)
            }

            if (khatma.pausedOn(day)) {
                // A break the reader asked for: nothing asked of today. It says until when, and
                // where reading goes on, with the Khatma's bar (tester 218 #53: nearly empty).
                val title = res.getString(R.string.khatma_title)
                val locale = res.configuration.locales[0]
                val until = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", locale)
                    .withDecimalStyle(java.time.format.DecimalStyle.of(locale))
                    .format(java.time.LocalDate.ofEpochDay(khatma.pause!!.until))
                val line = res.getString(R.string.paused_until, until)
                val goesOn = res.getString(R.string.widget_paused_goes_on, digits(opens))
                val progress = (khatma.pagesDone.toFloat() / dev.rattil.model.TOTAL_PAGES).coerceIn(0f, 1f)
                return WidgetModel(
                    hero, Kind.Start, title, line, goesOn, "", progress, null, null, back,
                    front(title, line, null, progress), opens, rtl = arabic,
                )
            }

            if (portion.waiting) {
                // A Khatma of a series not yet begun (Ramadan's, or the next of a span): when it begins.
                val until = (khatma.planStart - day).toInt()
                val series = khatma.series
                val title = when {
                    series == null || (!series.span && series.total == 1) -> res.getString(R.string.ramadan_one)
                    series.span -> res.getString(R.string.span_of, digits(series.number), digits(series.total))
                    else -> res.getString(R.string.ramadan_of, digits(series.number), digits(series.total))
                }
                val line = if (until == 1) res.getString(R.string.waiting_tomorrow_short) else res.getQuantityString(R.plurals.waiting_in, until, until)
                return WidgetModel(
                    hero, Kind.Start, title, line, "", "", 0f, null, null, back,
                    front(title, line, null, 0f), opens, rtl = arabic,
                )
            }

            if (portion.done) {
                val pages = res.getQuantityString(R.plurals.pages_in_portion, portion.goal, portion.goal)
                val seal = if (ready) runCatching {
                    GlyphRun(container.mushaf.typeface(), hero.ink.toArgb())
                        .bitmap(container.mushaf.words(QuranLines.seal), px(WIDTH_DP, density), px(44, density), 28 * density, GlyphFit.Scale)
                }.getOrNull() else {
                    null
                }
                val subtitle = if (sittings != null) {
                    res.getString(R.string.seal_sittings, res.getStringArray(R.array.sittings_count)[(sittings.size - 1).coerceIn(0, 4)], pages)
                } else {
                    res.getString(R.string.khatma_done_body)
                }
                return WidgetModel(
                    hero, Kind.Done, res.getString(R.string.today_done), subtitle,
                    "", res.getString(R.string.widget_count, portion.goal, portion.goal), 1f,
                    seal, thread, back, front(res.getString(R.string.today_done), subtitle, sittings, 1f), opens, rtl = arabic,
                )
            }

            val share = sittings?.nextShare(now, clock.dayMinute)
            val read = share?.sitting?.read ?: portion.read
            val goal = share?.sitting?.pages ?: portion.goal
            // The same unit as Home's card (quarters when read in them); the bar goes by pages.
            val count = share?.sitting?.count ?: portion.count
            // The sitting by name: its size is in the line under the bar, said once (tester, build
            // 218: the wide widget said the number of quarters twice), as on Home's card.
            val title = if (share != null) {
                res.getString(R.string.widget_sitting, slotName(context, share.nameAfter))
            } else {
                res.getString(R.string.today_title)
            }
            // Where reading goes on, as Home's card names it (tester, build 218).
            val resumes = (if (stop != null) stop.surahIn(khatma) else khatma.resumeSurah)?.let(container.index::surah) ?: container.index.surahOfPage(opens)
            val surah = if (arabic) resumes.ar else resumes.en
            val words = if (ready) runCatching {
                GlyphRun(container.mushaf.typeface(), hero.ink.toArgb())
                    // Room above and below for the ayah's marks (tester, build 218: their tops were cut).
                    .bitmap(container.mushaf.firstLine(opens), px(WIDTH_DP, density), px(52, density), 26 * density, GlyphFit.Truncate)
            }.getOrNull() else {
                null
            }
            // As Home's card says it: how far, and how long is left in this reader's own minutes
            // (polish, 13 Dec 2026: the widget said only how far).
            val minutes = Pace.minutes(goal - read, state.secondsPerPage)
            val detail = res.readOfCount(count) +
                if (minutes > 0) res.getString(R.string.list_separator) + res.aboutTime(minutes) else ""
            val small = if (share != null) {
                front(
                    res.getString(R.string.widget_sitting, slotName(context, share.nameAfter)),
                    res.shareSize(goal, share.sitting.quarters) + res.getString(R.string.list_separator) + surah,
                    sittings,
                    read / goal.toFloat(),
                    res.getString(R.string.list_separator),
                    resumes.takeIf { arabic },
                )
            } else {
                front(res.getString(R.string.today_title), res.readOfCount(count), null, read / goal.toFloat())
            }
            return WidgetModel(
                hero, Kind.Reading, title, surah, detail,
                res.getString(R.string.widget_count, read, goal),
                read / goal.toFloat(), words, thread, back, small,
                opens, rtl = arabic, detailShort = res.readOfCount(count),
                surah = if (arabic) SurahName.of(context.assets, resumes.n).bitmap(sp(TEXT_SP), hero.muted.toArgb()) else null,
            )
        }

        private fun px(dp: Int, density: Float) = (dp * density).toInt()
    }
}
