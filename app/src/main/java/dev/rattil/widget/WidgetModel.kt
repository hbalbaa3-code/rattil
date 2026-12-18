package dev.rattil.widget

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
import dev.rattil.model.nextPage
import dev.rattil.model.nextShare
import dev.rattil.model.portion
import dev.rattil.model.pausedOn
import dev.rattil.model.prayerAt
import dev.rattil.model.sittings
import dev.rattil.ui.GlyphFit
import dev.rattil.ui.GlyphRun
import dev.rattil.ui.QuranLines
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
) {
    enum class Kind { Start, Reading, Done }

    companion object {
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
            val amiri = runCatching { ResourcesCompat.getFont(context, R.font.amiri_bold) }.getOrNull()
            val back = WidgetArt.skyBack(palette, phase, sun, density)
            fun front(title: String, line: String, sittings: List<Sitting>?, progress: Float, separator: String = "") =
                WidgetArt.skyFront(palette, phase, sun, title, line, sittings, sittings?.slotNow(now, clock.dayMinute), progress, amiri, arabic, density, sp, separator)

            val khatma = state.khatma
                ?: return WidgetModel(
                    hero, Kind.Start, res.getString(R.string.start_title), res.getString(R.string.tagline),
                    "", "", 0f, null, null, back,
                    front(res.getString(R.string.start_title), res.getString(R.string.tagline), null, 0f), null, rtl = arabic,
                )

            // The reading day: until Fajr, still the day before (model/ReadingDay.kt).
            val day = clock.day
            val portion = khatma.portion(day)
            val sittings = state.settings.sittingsOf(portion)
            val ready = container.mushaf.status.value == MushafData.Status.Ready
            val thread = sittings?.let { list ->
                WidgetArt.thread(list, list.slotNow(now, clock.dayMinute), list.map { slotName(context, it.slot) }, hero, density, sp, WIDTH_DP, rtl = arabic)
            }

            if (khatma.pausedOn(day)) {
                // A break the reader asked for: nothing asked of today.
                val title = res.getString(R.string.khatma_title)
                val line = res.getString(R.string.paused_short)
                return WidgetModel(
                    hero, Kind.Start, title, line, "", "", 0f, null, null, back,
                    front(title, line, null, 0f), khatma.nextPage, rtl = arabic,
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
                    front(title, line, null, 0f), khatma.nextPage, rtl = arabic,
                )
            }

            if (portion.done) {
                val pages = res.getQuantityString(R.plurals.pages_in_portion, portion.goal, portion.goal)
                val seal = if (ready) runCatching {
                    GlyphRun(container.mushaf.typeface(QuranLines.seal.page), hero.ink.toArgb())
                        .bitmap(QuranLines.seal.glyphs, px(WIDTH_DP, density), px(44, density), 28 * density, GlyphFit.Scale)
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
                    seal, thread, back, front(res.getString(R.string.today_done), subtitle, sittings, 1f), khatma.nextPage, rtl = arabic,
                )
            }

            val share = sittings?.nextShare(now, clock.dayMinute)
            val read = share?.sitting?.read ?: portion.read
            val goal = share?.sitting?.pages ?: portion.goal
            val first = share?.sitting?.firstPage ?: portion.firstPage
            // The same unit as Home's card (quarters when read in them); the bar goes by pages.
            val count = share?.sitting?.count ?: portion.count
            val title = if (share != null) {
                res.getString(
                    R.string.sitting_label,
                    slotName(context, share.nameAfter),
                    res.shareSize(goal, share.sitting.quarters),
                )
            } else {
                res.getString(R.string.today_title)
            }
            val surah = container.index.surahOfPage(first).let { if (arabic) it.ar else it.en }
            val words = if (ready) runCatching {
                GlyphRun(container.mushaf.typeface(khatma.nextPage), hero.ink.toArgb())
                    .bitmap(container.mushaf.firstLine(khatma.nextPage), px(WIDTH_DP, density), px(44, density), 26 * density, GlyphFit.Truncate)
            }.getOrNull() else {
                null
            }
            // As Home's card says it: how far, and how long is left in this reader's own minutes
            // (polish, 13 Dec 2026: the widget said only how far).
            val minutes = Pace.minutes(goal - read, state.secondsPerPage)
            val detail = res.readOfCount(count) +
                if (minutes > 0) res.getString(R.string.list_separator) + res.getQuantityString(R.plurals.minutes_about, minutes, minutes) else ""
            val small = if (share != null) {
                front(
                    res.getString(R.string.widget_sitting, slotName(context, share.nameAfter)),
                    res.shareSize(goal, share.sitting.quarters) + res.getString(R.string.list_separator) + surah,
                    sittings,
                    read / goal.toFloat(),
                    res.getString(R.string.list_separator),
                )
            } else {
                front(res.getString(R.string.today_title), res.readOfCount(count), null, read / goal.toFloat())
            }
            return WidgetModel(
                hero, Kind.Reading, title, surah, detail,
                res.getString(R.string.widget_count, read, goal),
                read / goal.toFloat(), words, thread, back, small,
                khatma.nextPage, rtl = arabic,
            )
        }

        private fun px(dp: Int, density: Float) = (dp * density).toInt()
    }
}
