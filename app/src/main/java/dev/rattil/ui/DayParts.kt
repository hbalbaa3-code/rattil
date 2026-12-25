@file:OptIn(ExperimentalLayoutApi::class)

package dev.rattil.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.rattil.R
import dev.rattil.model.DayPortion
import dev.rattil.model.Prayer
import dev.rattil.model.ReadingMode
import dev.rattil.model.Settings
import dev.rattil.model.Sitting
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh

/** «كيف تقرأ وِردك؟»: after the prayers, once a day, or at times of the reader's own. */
@Composable
fun ReadingModeChips(mode: ReadingMode, onMode: (ReadingMode) -> Unit, @Suppress("UNUSED_PARAMETER") centered: Boolean = false) {
    // Three ways of the same thing: one segmented frame (design rules §5), its words wrapping whole
    // when a third is too narrow, never a loose chip alone on a second line (A56, 7 Dec 2026).
    val modes = listOf(ReadingMode.Prayers, ReadingMode.Once, ReadingMode.Times)
    Segmented(
        labels = listOf(stringResource(R.string.mode_prayers), stringResource(R.string.mode_once), stringResource(R.string.mode_times)),
        selected = modes.indexOf(mode),
        onSelect = { onMode(modes[it]) },
        tags = listOf("mode-prayers", "mode-once", "mode-times"),
    )
}

/** «أرباعًا أم صفحات؟»: offered when the plan comes to half a juz' a day or more. */
@Composable
fun SplitChoice(quarters: Boolean, onQuarters: (Boolean) -> Unit, centered: Boolean = false) {
    val p = LocalPalette.current
    Text(
        stringResource(R.string.split_question),
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh),
        color = p.ink,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
    Segmented(
        labels = listOf(stringResource(R.string.split_quarters), stringResource(R.string.split_pages)),
        selected = if (quarters) 0 else 1,
        onSelect = { onQuarters(it == 0) },
        tags = listOf("split-quarters", "split-pages"),
    )
    // What a quarter is, for a reader of the English (tester, build 218); the Arabic reader knows the rub'.
    if (!isArabicUi()) {
        Text(
            stringResource(R.string.split_quarters_hint),
            style = MaterialTheme.typography.bodySmall,
            color = p.muted,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

/** The five prayers to read after, one to five, each name whole. */
@Composable
fun PrayerChips(chosen: List<Prayer>, onToggle: (Prayer) -> Unit, @Suppress("UNUSED_PARAMETER") centered: Boolean = false) {
    // The five in one row while their names fit whole; at large text three and two, the two
    // centred, all at one size (bot, 7 Dec 2026: «العشاء» alone on a line at 200 %).
    ChipGrid(Prayer.entries, label = { stringResource(it.nameRes()) }, oneRow = true) { prayer, label ->
        OptionChip(label, prayer in chosen, { onToggle(prayer) })
    }
}

/**
 * Today's portion as the reader will read it: a row per sitting (the prayer's name or the time,
 * and its pages), or the whole portion in one line. At set times each time is tapped to change
 * it (the phone's own clock dialog), × takes it away, and «وقت آخر» adds one, up to five.
 */
@Composable
fun DaySplit(
    portion: DayPortion?,
    sittings: List<Sitting>?,
    times: List<Int>? = null,
    onTimes: ((List<Int>) -> Unit)? = null,
    /** After prayers: the prayers chosen, so a free one still has its row. */
    slots: List<dev.rattil.model.Slot>? = null,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val format = rememberMinuteFormat()
    fun pick(start: Int, onPick: (Int) -> Unit) = pickTime(context, p.dark, start, onPick)
    Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().testTag("intro-split")) {
        if (times != null && onTimes != null) {
            // Set times: each one, with its share of today when the portion can be shared.
            times.forEachIndexed { i, minute ->
                if (i > 0) HorizontalDivider(color = p.line)
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        format(minute),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh),
                        color = p.accent,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { pick(minute) { m -> onTimes((times - minute + m).distinct().sorted()) } }
                            .padding(vertical = 12.dp)
                            .testTag("time-$i"),
                    )
                    Spacer(Modifier.weight(1f))
                    val s = sittings?.getOrNull(i)
                    Text(
                        if (s != null) shareSize(s.pages, s.quarters) else if (sittings != null) "—" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.muted,
                    )
                    if (times.size > 1) {
                        IconButton(onClick = { onTimes(times - minute) }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.times_remove, format(minute)), tint = p.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (times.size < Settings.MAX_TIMES) {
                TextButton(
                    onClick = { pick(((times.lastOrNull() ?: (18 * 60)) + 3 * 60) % (24 * 60)) { m -> onTimes((times + m).distinct().sorted()) } },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("time-add"),
                ) { Text(stringResource(R.string.times_add), color = p.accent) }
            }
            if (sittings == null && portion != null && !portion.waiting) {
                Text(
                    shareSize(portion.goal, portion.quarters),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        } else if (sittings != null) {
            // Every chosen slot: one left free that day (fewer quarters than sittings) shows «—».
            val rows = slots ?: sittings.map { it.slot }
            rows.forEachIndexed { i, slot ->
                val s = sittings.firstOrNull { it.slot == slot }
                if (i > 0) HorizontalDivider(color = p.line)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(slotName(slot), style = MaterialTheme.typography.titleMedium.copy(fontFamily = Naskh), color = if (s != null) p.ink else p.muted)
                    Spacer(Modifier.weight(1f))
                    Text(if (s != null) shareSize(s.pages, s.quarters) else "—", style = MaterialTheme.typography.bodyMedium, color = p.muted)
                }
            }
        } else if (portion != null && !portion.waiting) {
            Text(
                shareSize(portion.goal, portion.quarters),
                style = MaterialTheme.typography.titleMedium,
                color = p.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}


/**
 * Android's own clock for picking a time, under a whole theme of its own, light or dark with the
 * look (build 177: given the app's AppCompat window theme, the picker's overlay could not find one
 * of its attributes and closed Rattil, found by the release check's random taps).
 */
internal fun pickTime(context: android.content.Context, dark: Boolean, start: Int, onPick: (Int) -> Unit) {
    android.app.TimePickerDialog(
        context,
        if (dark) dev.rattil.R.style.Rattil_TimePicker_Dark else dev.rattil.R.style.Rattil_TimePicker_Light,
        { _, h, m -> onPick(h * 60 + m) },
        start / 60,
        start % 60,
        android.text.format.DateFormat.is24HourFormat(context),
    ).show()
}
