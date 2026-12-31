package dev.rattil.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.rattil.R
import dev.rattil.model.Hijri
import dev.rattil.ui.FitText
import dev.rattil.ui.LocalHijriShift
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.rememberHijriFormat
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * The finish date, picked on Rattil's own calendar (owner, 3 Dec 2026: the Arabic one better
 * than the English one). The week as it is counted where each language is read: from Saturday
 * in Arabic, from the phone's first day in English; every day name whole, never one letter;
 * the UI language's digits. In Arabic each day carries its Hijri date under it, the month its
 * Hijri span above. The days from today to the one chosen are banded, today ringed, the chosen
 * day gold; under the month, what that date asks: its day and date (and Hijri date), the days
 * it gives and the day's share.
 *
 * [share] the day's share for a finish date: pages a day, or quarters when read in them.
 */
@Composable
internal fun FinishDateDialog(
    day: Long,
    initial: Long,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
    share: ((Long) -> Pair<Int, Boolean>)? = null,
) {
    val p = LocalPalette.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val arabic = locale.language == "ar"
    val today = LocalDate.ofEpochDay(day)
    var chosen by rememberSaveable { mutableLongStateOf(initial.coerceAtLeast(day)) }
    var shownMonth by rememberSaveable { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(chosen)).toString()) }
    val month = YearMonth.parse(shownMonth)
    val number = rememberNumberFormat()
    val dayFormat = rememberDayFormat()
    val hijriFormat = rememberHijriFormat()
    val shift = LocalHijriShift.current
    val monthTitle = remember(locale, month) {
        DateTimeFormatter.ofPattern("LLLL y", locale).withDecimalStyle(DecimalStyle.of(locale)).format(month.atDay(1))
    }
    // From Saturday in Arabic, as the week is counted where it is read; else the phone's own.
    val firstDay = if (arabic) DayOfWeek.SATURDAY else WeekFields.of(locale).firstDayOfWeek
    val names = stringArrayResource(R.array.weekdays_short) // Monday first

    // On a narrow screen (a big display size) the margins give their room to the seven days, so
    // each day stays as wide a target as the screen allows.
    val narrow = LocalConfiguration.current.screenWidthDp < 360
    val margin = if (narrow) 6.dp else 16.dp
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = margin)
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (p.eink) 4.dp else 16.dp))
                .background(p.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (narrow) 4.dp else 16.dp, vertical = 16.dp)
                .testTag("calendar"),
        ) {
            // The month, its Hijri span under it in Arabic, and the way to the months around it.
            Row(verticalAlignment = Alignment.CenterVertically) {
                val canGoBack = month > YearMonth.from(today)
                IconButton(onClick = { shownMonth = month.minusMonths(1).toString() }, enabled = canGoBack, modifier = Modifier.testTag("calendar-previous")) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.calendar_previous),
                        tint = if (canGoBack) p.accent else p.line,
                    )
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        monthTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Naskh),
                        color = p.ink,
                        textAlign = TextAlign.Center,
                    )
                    if (arabic) {
                        hijriSpan(month, shift, number)?.let { span ->
                            Text(
                                span,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = Naskh, fontWeight = FontWeight.Normal),
                                color = p.accent,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                IconButton(onClick = { shownMonth = month.plusMonths(1).toString() }, modifier = Modifier.testTag("calendar-next")) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.calendar_next), tint = p.accent)
                }
            }
            Spacer(Modifier.height(12.dp))

            // The days of the week, whole, Friday in gold.
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val dow = firstDay.plus(i.toLong())
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        FitText(
                            names[dow.value - 1],
                            MaterialTheme.typography.labelMedium.copy(fontWeight = if (dow == DayOfWeek.FRIDAY) FontWeight.Bold else FontWeight.Medium),
                            if (dow == DayOfWeek.FRIDAY) p.accent else p.muted,
                        )
                    }
                }
            }
            HorizontalDivider(color = p.line, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))

            // The month, week by week.
            val lead = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDay.value, 7)
            val cells = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
            val band = p.accent.copy(alpha = if (p.dark) 0.18f else 0.12f)
            // Always six weeks, so the buttons under it keep their place from month to month
            // (tester, build 218: Cancel and OK moved as the months changed).
            val weeks = cells.chunked(7).let { w -> w + List((6 - w.size).coerceAtLeast(0)) { emptyList<LocalDate?>() } }
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    for (i in 0 until 7) {
                        val date = week.getOrNull(i)
                        Box(Modifier.weight(1f).height(52.dp), contentAlignment = Alignment.Center) {
                            if (date != null) DayCell(date, i, month, day, chosen, band, arabic, shift, number, dayFormat) { chosen = it }
                        }
                    }
                }
            }
            CalendarSummary(day, chosen, arabic, dayFormat, hijriFormat, share)
            CalendarButtons(onDismiss) { onPick(chosen) }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    column: Int,
    month: YearMonth,
    day: Long,
    chosen: Long,
    band: androidx.compose.ui.graphics.Color,
    arabic: Boolean,
    shift: Int,
    number: (Int) -> String,
    dayFormat: (Long) -> String,
    onChoose: (Long) -> Unit,
) {
    val p = LocalPalette.current
    val epoch = date.toEpochDay()
    val past = epoch < day
    if (epoch in day..chosen) {
        // The reading days as one band, round at its ends and at the week's edges.
        val start = epoch == day || column == 0 || date.dayOfMonth == 1
        val end = epoch == chosen || column == 6 || date.dayOfMonth == month.lengthOfMonth()
        val r = 21.dp
        Box(
            Modifier
                .fillMaxWidth()
                .height(42.dp)
                .padding(start = if (start) 3.dp else 0.dp, end = if (end) 3.dp else 0.dp)
                .clip(RoundedCornerShape(topStart = if (start) r else 0.dp, bottomStart = if (start) r else 0.dp, topEnd = if (end) r else 0.dp, bottomEnd = if (end) r else 0.dp))
                .background(band),
        )
    }
    val picked = epoch == chosen
    val isToday = epoch == day
    Column(
        Modifier
            .size(46.dp)
            .clip(CircleShape)
            .then(if (picked) Modifier.background(if (p.eink) p.ink else p.hero.gold) else Modifier)
            .then(if (isToday && !picked) Modifier.border(1.5.dp, p.accent, CircleShape) else Modifier)
            .then(if (past) Modifier.alpha(0.35f) else Modifier.clickable { onChoose(epoch) })
            .semantics {
                selected = picked
                contentDescription = dayFormat(epoch)
            }
            .testTag("calendar-day-${date.dayOfMonth}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val ink = when {
            picked -> if (p.eink) p.background else p.hero.card
            date.dayOfWeek == DayOfWeek.FRIDAY -> p.accent
            else -> p.ink
        }
        Text(
            number(date.dayOfMonth),
            style = if (arabic) {
                MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp)
            } else {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp)
            },
            color = ink,
        )
        if (arabic) {
            val h = Hijri.of(epoch, shift)
            if (h != null) {
                // The first of a Hijri month carries the month's name.
                val first = h.day == 1
                val style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = if (first) FontWeight.Bold else FontWeight.Normal)
                val color = if (picked) ink else if (first) p.accent else p.muted
                if (first) {
                    // A month's name steps down to fit its day, never cut (tester, build 218: «رمضان»).
                    FitText(Hijri.arabicMonths[h.month - 1], style, color, Modifier.wrapContentHeight(unbounded = true).padding(horizontal = 1.dp), textAlign = TextAlign.Center, min = 6.sp, wrap = false)
                } else {
                    Text(number(h.day), style = style, color = color, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CalendarSummary(
    day: Long,
    chosen: Long,
    arabic: Boolean,
    dayFormat: (Long) -> String,
    hijriFormat: (Long) -> String,
    share: ((Long) -> Pair<Int, Boolean>)?,
) {
    val p = LocalPalette.current
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (p.eink) 4.dp else 16.dp))
            .background(p.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("calendar-summary"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.calendar_finishes), style = MaterialTheme.typography.bodySmall, color = p.muted)
        Text(
            dayFormat(chosen),
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = Naskh),
            color = p.ink,
            textAlign = TextAlign.Center,
        )
        if (arabic) {
            val hijri = hijriFormat(chosen)
            if (hijri.isNotEmpty()) {
                Text(hijri, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = Naskh, fontWeight = FontWeight.Normal), color = p.accent)
            }
        }
        val days = (chosen - day + 1).toInt()
        val parts = mutableListOf(pluralStringResource(R.plurals.days, days, days))
        share?.invoke(chosen)?.let { (n, quarters) ->
            parts += if (quarters) pluralStringResource(R.plurals.quarters_a_day, n, n) else pluralStringResource(R.plurals.pages_a_day, n, n)
        }
        Text(
            parts.joinToString(stringResource(R.string.list_separator)),
            style = MaterialTheme.typography.bodyMedium,
            color = p.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun CalendarButtons(onDismiss: () -> Unit, onOk: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.cancel), color = p.accent)
        }
        Button(
            onClick = {
                onOk()
                onDismiss()
            },
            shape = RoundedCornerShape(if (p.eink) 4.dp else 14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.background),
            modifier = Modifier.heightIn(min = 48.dp).testTag("calendar-ok"),
        ) { Text(stringResource(R.string.ok)) }
    }
}

/** «جمادى الآخرة – رجب ١٤٤٨ هـ»: the Hijri months a Gregorian month spans, the year once if shared. */
private fun hijriSpan(month: YearMonth, shift: Int, number: (Int) -> String): String? {
    val a = Hijri.of(month.atDay(1).toEpochDay(), shift) ?: return null
    val b = Hijri.of(month.atEndOfMonth().toEpochDay(), shift) ?: return null
    val first = Hijri.arabicMonths[a.month - 1]
    val last = Hijri.arabicMonths[b.month - 1]
    return when {
        a.month == b.month && a.year == b.year -> "$first ${number(a.year)} هـ"
        a.year == b.year -> "$first – $last ${number(b.year)} هـ"
        else -> "$first ${number(a.year)} – $last ${number(b.year)} هـ"
    }
}
