package dev.rattil.ui.home

import dev.rattil.ui.isolated
import dev.rattil.ui.slotName
import dev.rattil.ui.LocalDayClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.rattil.R
import dev.rattil.model.AppState
import dev.rattil.model.Ordinals
import dev.rattil.model.Welcome
import dev.rattil.model.portion
import dev.rattil.model.nextShare
import dev.rattil.model.sittings
import dev.rattil.ui.nameRes
import dev.rattil.ui.isArabicUi
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.rememberDayFormat

/**
 * A coming back to Home: after a while away, or from the reader with [reading] done; [id]
 * tells one apart from the next.
 */
data class Arrival(val id: Long, val lastDay: Long?, val reading: ReadingNote? = null)

/** What a reading session came to: [pages] of the Khatma in [minutes]. */
data class ReadingNote(val pages: Int, val minutes: Int)

/**
 * Back from the reader: «تقبّل الله», and what was read with what is left, e.g. «٦ صفحات في ١٢
 * دقيقة · بقيت جلسة العشاء», or that today's portion is done.
 */
@Composable
fun readingWords(state: AppState, day: Long, note: ReadingNote, now: dev.rattil.model.Prayer): Pair<String, String?> {
    val pages = pluralStringResource(R.plurals.pages_in_portion, note.pages, note.pages)
    val read = if (note.minutes >= 1) {
        stringResource(R.string.after_reading_in, pages, pluralStringResource(R.plurals.minutes, note.minutes, note.minutes))
    } else {
        pages
    }
    val khatma = state.khatma
    val portion = khatma?.portion(day)
    val sittings = state.settings.sittingsOf(portion)
    val left = when {
        portion == null || portion.waiting -> null
        portion.done -> stringResource(R.string.after_reading_day_done)
        // Partway through a sitting, it is the rest of it that is left, not the next one (tester, build 218).
        sittings != null -> sittings.nextShare(now, LocalDayClock.current?.dayMinute ?: 0)?.let {
            stringResource(if (it.sitting.read > 0) R.string.after_reading_sitting_rest else R.string.after_reading_sitting_left, slotName(it.nameAfter))
        }
        else -> stringResource(R.string.after_reading_pages_left, pluralStringResource(R.plurals.pages_in_portion, portion.goal - portion.read, portion.goal - portion.read))
    }
    return stringResource(R.string.after_reading) to (if (left != null) read + stringResource(R.string.list_separator) + left else read)
}

/** «السلام عليكم يا عبد الله», and the one line under it (null with no Khatma running). */
@Composable
fun welcomeWords(state: AppState, day: Long, lastDay: Long?): Pair<String, String?> {
    val digits = rememberNumberFormat()
    val formatDay = rememberDayFormat()
    val name = state.settings.readerName.trim()
    val hello = if (name.isNotEmpty()) stringResource(R.string.welcome_hello_named, name.isolated()) else stringResource(R.string.welcome_hello)
    val khatma = state.khatma
    val portion = khatma?.portion(day)
    val sittings = state.settings.sittingsOf(portion)
    val line = when (val l = Welcome.line(khatma, portion, sittings, day, lastDay)) {
        Welcome.Line.None -> null
        is Welcome.Line.Waiting -> if (l.days == 1) {
            stringResource(R.string.welcome_waiting_tomorrow)
        } else {
            pluralStringResource(R.plurals.welcome_waiting, l.days, digits(l.days))
        }
        is Welcome.Line.Paused -> stringResource(R.string.paused_until, formatDay(l.until))
        Welcome.Line.DayDone -> stringResource(R.string.welcome_day_done)
        is Welcome.Line.Back -> when (l.spread) {
            null -> stringResource(R.string.welcome_back, digits(l.page))
            true -> stringResource(R.string.welcome_back_spread, digits(l.page))
            false -> stringResource(R.string.welcome_back_moves, digits(l.page))
        } + (if (l.days >= Welcome.LONG_DAYS && l.spread != null) stringResource(R.string.welcome_back_plan) else "")
        is Welcome.Line.Streak -> {
            val word = if (isArabicUi()) Ordinals.arabicMasculine(l.day) else Ordinals.english(l.day)
            if (word != null) stringResource(R.string.welcome_streak, word) else stringResource(R.string.welcome_streak_n, digits(l.day))
        }
        is Welcome.Line.Left -> {
            val pages = pluralStringResource(R.plurals.pages_in_portion, l.pages, l.pages)
            if (l.sittings != null && l.sittings > 0) {
                stringResource(R.string.welcome_left, pluralStringResource(R.plurals.welcome_sittings, l.sittings, digits(l.sittings)), pages)
            } else {
                stringResource(R.string.welcome_left_pages, pages)
            }
        }
    }
    return hello to line
}
