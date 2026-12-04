@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dev.rattil.ui.plan

import dev.rattil.model.isNow
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import dev.rattil.data.QuranIndex
import dev.rattil.data.Surah
import dev.rattil.ui.isArabicUi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.rattil.R
import dev.rattil.ui.HadithView
import dev.rattil.model.Hadith
import dev.rattil.model.Hijri
import dev.rattil.model.Ramadan
import dev.rattil.model.PaceUnit
import dev.rattil.model.Khatma
import dev.rattil.model.PlanMode
import dev.rattil.model.Plans
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.model.basePace
import dev.rattil.model.doneAtStartOf
import dev.rattil.model.nextPage
import dev.rattil.model.inQuarters
import dev.rattil.ui.SplitChoice
import dev.rattil.model.baseQuarters
import dev.rattil.model.quartersPossible
import dev.rattil.model.isComplete
import dev.rattil.model.pausedOn
import dev.rattil.ui.OptionChip
import dev.rattil.ui.Panel
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.SectionLabel
import dev.rattil.ui.TopBar
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette

private val DAY_PRESETS = listOf(7, 15, 30, 60, 90)
private val PACE_PRESETS = listOf(1, 2, 5, 10, 20)
private const val PAGES_PER_JUZ = 20
private const val MAX_DAYS = 730

/**
 * Starts a Khatma, or re-plans the current one. [onSave] gets the mode, the finish day
 * (FinishBy), the daily pages (DailyPortion) and, for a new Khatma, the start page.
 */
@Composable
fun PlanScreen(
    khatma: Khatma?,
    index: QuranIndex,
    day: Long,
    onSave: (mode: PlanMode, targetDay: Long, pace: Int, startPage: Int, unit: PaceUnit, quarters: Boolean) -> Unit,
    onRamadan: (total: Int, startPage: Int, quarters: Boolean) -> Unit,
    onMove: (nextPage: Int) -> Unit,
    onEnd: () -> Unit,
    onBack: () -> Unit,
    hijriShift: Int = 0,
    onHijriShift: (Int) -> Unit = {},
    onPause: (days: Int) -> Unit = {},
    onResume: () -> Unit = {},
) {
    val p = LocalPalette.current
    val formatDay = rememberDayFormat()

    var mode by rememberSaveable { mutableStateOf(khatma?.mode ?: PlanMode.FinishBy) }
    val month = remember(day, hijriShift) { Ramadan.of(day, hijriShift) }
    // Ramadan is offered only during the month (owner: asking about it the rest of the year makes
    // no sense), or while a Ramadan plan is running, so it can still be changed.
    val ramadanOffered = month.isNow(day) || (khatma?.series != null && month != null)
    var ramadan by rememberSaveable { mutableStateOf(khatma?.series != null && ramadanOffered) }
    var total by rememberSaveable { mutableIntStateOf(khatma?.series?.total ?: 1) }
    var unit by rememberSaveable { mutableStateOf(khatma?.paceUnit ?: PaceUnit.Page) }
    var target by rememberSaveable {
        mutableLongStateOf(if (khatma != null && khatma.targetDay >= day) khatma.targetDay else day + 29)
    }
    var pace by rememberSaveable { mutableIntStateOf(khatma?.basePace ?: 20) }
    // Where reading starts (a new Khatma) or goes on from (this one, moved when saved).
    var startPage by rememberSaveable { mutableIntStateOf(khatma?.nextPage ?: 1) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    // In quarters or pages: a new plan reads in quarters; one from before keeps pages until changed.
    var quarters by rememberSaveable { mutableStateOf(khatma?.quarters ?: true) }

    val done = if (khatma != null && startPage == khatma.nextPage) khatma.doneAtStartOf(day) else startPage - 1
    // The plan as it would be saved, to know whether it comes to half a juz' a day or more.
    val preview = when {
        ramadan && month != null -> Ramadan.first(month, total, day, done + 1)
        mode == PlanMode.FinishBy -> Plans.finishBy(day, target, done + 1)
        else -> Plans.dailyPortion(day, pace, done + 1)
    }
    val quartersPossible = preview.quartersPossible

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.plan_title), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The same choice as at the start (a juz', a surah or a page), for a reader who read
            // on in a paper Mushaf or wants to go back.
            WherePanel(index, startPage, editing = khatma != null) { startPage = it }

            Panel {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptionChip(
                        stringResource(R.string.plan_mode_date),
                        !ramadan && mode == PlanMode.FinishBy,
                        {
                            ramadan = false
                            mode = PlanMode.FinishBy
                        },
                    )
                    OptionChip(
                        stringResource(R.string.plan_mode_pace),
                        !ramadan && mode == PlanMode.DailyPortion,
                        {
                            ramadan = false
                            mode = PlanMode.DailyPortion
                        },
                    )
                    if (ramadanOffered) {
                        OptionChip(stringResource(R.string.plan_mode_ramadan), ramadan, { ramadan = true })
                    }
                }
                Text(
                    stringResource(
                        when {
                            ramadan -> R.string.plan_mode_ramadan_hint
                            mode == PlanMode.FinishBy -> R.string.plan_mode_date_hint
                            else -> R.string.plan_mode_pace_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted,
                    modifier = Modifier.padding(top = 10.dp, bottom = 14.dp),
                )

                if (ramadan && month != null) {
                    RamadanChoice(month, total, khatma, day, done, startPage, hijriShift, onHijriShift) { total = it }
                } else if (mode == PlanMode.FinishBy) {
                    val days = (target - day + 1).toInt()
                    Stepper(
                        value = days,
                        range = 1..MAX_DAYS,
                        unit = pluralStringResource(R.plurals.unit_days, days),
                        onChange = { target = day + it - 1 },
                    )
                    Spacer(Modifier.height(14.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DAY_PRESETS.forEach { n ->
                            OptionChip(pluralStringResource(R.plurals.days, n, n), days == n, { target = day + n - 1 })
                        }
                    }
                    TextButton(onClick = { pickDate = true }, modifier = Modifier.padding(top = 4.dp)) {
                        Text(stringResource(R.string.plan_pick_date), color = p.accent)
                    }
                } else {
                    // The pace in pages, quarters, hizbs or juz', as the reader counts.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaceUnit.entries.forEach { u ->
                            OptionChip(stringResource(u.label()), unit == u, {
                                pace = u.pages(u.countOf(pace))
                                unit = u
                            })
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    val count = unit.countOf(pace)
                    Stepper(
                        value = count,
                        range = 1..unit.inMushaf,
                        unit = pluralStringResource(unit.perDay(), count),
                        onChange = { pace = unit.pages(it) },
                    )
                    Spacer(Modifier.height(14.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        unit.presets().forEach { n ->
                            val label = if (unit == PaceUnit.Page && n == PAGES_PER_JUZ) {
                                stringResource(R.string.plan_juz_a_day)
                            } else {
                                pluralStringResource(unit.presetLabel(), n, n)
                            }
                            OptionChip(label, count == n, { pace = unit.pages(n) })
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                val summary = if (ramadan) {
                    null
                } else if (mode == PlanMode.FinishBy) {
                    val perDay = Plans.paceFor(day, target, done)
                    pluralStringResource(R.plurals.pages_a_day, perDay, perDay) + stringResource(R.string.list_separator) +
                        stringResource(R.string.finish_on, formatDay(target))
                } else {
                    val finish = Plans.finishDayFor(day, pace, done)
                    val days = (finish - day + 1).toInt()
                    // In quarters, hizbs or juz', the pages it comes to (the Mushaf's average).
                    (if (unit != PaceUnit.Page) pluralStringResource(R.plurals.pages_a_day, pace, pace) + stringResource(R.string.list_separator) else "") +
                        stringResource(R.string.finish_on, formatDay(finish)) + stringResource(R.string.list_separator) +
                        pluralStringResource(R.plurals.days, days, days)
                }
                if (summary != null) Text(summary, style = MaterialTheme.typography.titleMedium, color = p.ink)
                if (quartersPossible) {
                    Spacer(Modifier.height(16.dp))
                    SplitChoice(quarters, { quarters = it })
                    if (quarters && !ramadan) {
                        val n = preview.baseQuarters
                        Text(
                            pluralStringResource(R.plurals.quarters_a_day, n, n),
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.muted,
                            modifier = Modifier.padding(top = 8.dp).testTag("plan-quarters"),
                        )
                    }
                }
            }

            PrimaryButton(
                stringResource(if (khatma == null) R.string.plan_start else R.string.plan_save),
                onClick = {
                    if (ramadan) {
                        onRamadan(total, startPage, quarters)
                    } else {
                        if (khatma != null && startPage != khatma.nextPage) onMove(startPage)
                        onSave(mode, target, pace, startPage, unit, quarters)
                    }
                },
            )

            // A break for travel, illness or any time away known ahead: reminders rest and the
            // finish date moves on. Not for Ramadan, whose last day is fixed.
            if (khatma != null && khatma.series == null && !khatma.isComplete) {
                Panel(Modifier.testTag("plan-pause")) {
                    SectionLabel(stringResource(R.string.pause_title))
                    if (khatma.pausedOn(day)) {
                        Text(stringResource(R.string.paused_until, formatDay(khatma.pause!!.until)), style = MaterialTheme.typography.bodyMedium, color = p.ink)
                        TextButton(onClick = onResume, modifier = Modifier.testTag("plan-resume")) {
                            Text(stringResource(R.string.pause_resume), color = p.accent)
                        }
                    } else {
                        Text(stringResource(R.string.pause_hint), style = MaterialTheme.typography.bodySmall, color = p.muted)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 10.dp),
                        ) {
                            for (n in listOf(3, 7, 14)) {
                                OptionChip(pluralStringResource(R.plurals.pause_days, n, n), false, { onPause(n) }, modifier = Modifier.testTag("pause-$n"))
                            }
                        }
                    }
                }
            }

            if (khatma != null) {
                TextButton(onClick = { confirmEnd = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.plan_end), color = p.muted)
                }
            }
            // How long a Khatma should take, as the Prophet ﷺ told Abdullah ibn Amr (not under
            // Ramadan, whose nights are a season of their own).
            if (!ramadan) {
                HadithView(Hadith.Pace, p.ink, p.muted, Modifier.fillMaxWidth().padding(top = 16.dp).testTag("plan-hadith"))
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (pickDate) {
        FinishDateDialog(
            day = day,
            initial = target,
            onPick = { target = it },
            onDismiss = { pickDate = false },
            share = { t -> Plans.finishBy(day, t, done + 1).copy(quarters = quarters).dailyShare() },
        )
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text(stringResource(R.string.plan_end_title)) },
            text = { Text(stringResource(R.string.plan_end_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    onEnd()
                }) { Text(stringResource(R.string.plan_end_confirm)) }
            },
            dismissButton = {
                // Not «إلغاء» beside «إلغاء الختمة»: the way back says what it keeps.
                TextButton(onClick = { confirmEnd = false }) { Text(stringResource(R.string.plan_end_keep)) }
            },
        )
    }
}

private enum class Where { Start, Juz, Surah, Page }

/**
 * Where a new Khatma begins. Most people install a Khatma app partway through one, so instead
 * of a bare page number: from the start, or at a juz', a surah, or a page; the plan below then
 * counts only what is left, and a line says exactly where it starts.
 */
@Composable
internal fun WherePanel(index: QuranIndex, startPage: Int, editing: Boolean, titled: Boolean = true, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val arabic = isArabicUi()
    var where by rememberSaveable { mutableStateOf(if (startPage == 1) Where.Start else Where.Page) }
    var pickSurah by remember { mutableStateOf(false) }
    Panel {
        // The intro asks the question in its own words, above the panel.
        if (titled) {
            SectionLabel(stringResource(R.string.plan_where))
            Text(
                stringResource(if (editing) R.string.plan_position_hint else R.string.plan_where_hint),
                style = MaterialTheme.typography.bodySmall,
                color = p.muted,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionChip(stringResource(R.string.plan_from_start), where == Where.Start, {
                where = Where.Start
                onChange(1)
            })
            OptionChip(stringResource(R.string.plan_by_juz), where == Where.Juz, { where = Where.Juz })
            OptionChip(stringResource(R.string.plan_by_surah), where == Where.Surah, {
                where = Where.Surah
                pickSurah = true
            })
            OptionChip(stringResource(R.string.plan_by_page), where == Where.Page, { where = Where.Page })
        }
        when (where) {
            Where.Juz -> FlowRow(
                Modifier.padding(top = 14.dp).testTag("plan-juz"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                index.juz.forEachIndexed { i, first ->
                    JuzChip(digits(i + 1), selected = startPage == first) { onChange(first) }
                }
            }
            Where.Surah -> TextButton(onClick = { pickSurah = true }, modifier = Modifier.padding(top = 6.dp)) {
                val surah = index.surahOfPage(startPage)
                Text(if (arabic) "سورة ${surah.ar}" else surah.en, color = p.accent, style = MaterialTheme.typography.titleMedium)
            }
            Where.Page -> PageField(value = startPage, onChange = onChange, modifier = Modifier.padding(top = 14.dp))
            Where.Start -> Unit
        }
        val surah = index.surahOfPage(startPage)
        Text(
            stringResource(if (editing) R.string.plan_continues_at else R.string.plan_starts_at, digits(index.juzOfPage(startPage)), if (arabic) surah.ar else surah.en, digits(startPage)),
            style = MaterialTheme.typography.titleSmall,
            color = p.ink,
            modifier = Modifier.padding(top = 14.dp).testTag("plan-starts-at"),
        )
    }
    if (pickSurah) {
        SurahDialog(index, onPick = {
            onChange(it.page)
            pickSurah = false
        }, onDismiss = { pickSurah = false })
    }
}

@Composable
private fun JuzChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(if (p.eink) 4.dp else 12.dp))
            .background(if (selected) p.accent else Color.Transparent)
            .border(1.dp, if (selected) p.accent else p.line, RoundedCornerShape(if (p.eink) 4.dp else 12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = if (selected) p.background else p.ink)
    }
}

/** The 114 surahs, to start a Khatma at one. */
@Composable
private fun SurahDialog(index: QuranIndex, onPick: (Surah) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val arabic = isArabicUi()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plan_choose_surah)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp).testTag("plan-surahs")) {
                items(index.surahs) { surah ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(surah) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(digits(surah.n), color = p.muted, modifier = Modifier.width(36.dp))
                        Text(if (arabic) surah.ar else surah.en, color = p.ink, modifier = Modifier.weight(1f))
                        Text(digits(surah.page), color = p.muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** A page number field (1..604) that ignores anything but digits. */
@Composable
private fun PageField(value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, label: String? = null) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            val digits = input.filter { it.isDigit() }.take(3)
            text = digits
            digits.toIntOrNull()?.takeIf { it in 1..TOTAL_PAGES }?.let(onChange)
        },
        label = label?.let { text -> @Composable { Text(text) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

/** − and + around the value in large Naskh numerals, with its unit underneath. */
@Composable
internal fun Stepper(value: Int, range: IntRange, unit: String, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    val number = rememberNumberFormat()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepButton("−", enabled = value > range.first) { onChange((value - 1).coerceIn(range)) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(number(value), style = MaterialTheme.typography.headlineLarge, color = p.ink)
            Text(unit, style = MaterialTheme.typography.bodyMedium, color = p.muted)
        }
        StepButton("+", enabled = value < range.last) { onChange((value + 1).coerceIn(range)) }
    }
}

@Composable
private fun StepButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .size(52.dp)
            .clip(CircleShape)
            .border(1.dp, if (enabled) p.accent else p.line, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MaterialTheme.typography.headlineSmall, color = if (enabled) p.accent else p.line)
    }
}

/** What a plan asks each day: quarters when read in them, else pages (for the calendar). */
internal fun Khatma.dailyShare(): Pair<Int, Boolean> = if (inQuarters) baseQuarters to true else basePace to false

private fun PaceUnit.label() = when (this) {
    PaceUnit.Page -> R.string.unit_pages
    PaceUnit.Quarter -> R.string.unit_quarters
    PaceUnit.Hizb -> R.string.unit_hizbs
    PaceUnit.Juz -> R.string.unit_juz
}

/** The stepper's unit: «صفحات يوميًا», «أرباع يوميًا»… */
private fun PaceUnit.perDay() = when (this) {
    PaceUnit.Page -> R.plurals.unit_pages_a_day
    PaceUnit.Quarter -> R.plurals.unit_quarters_a_day
    PaceUnit.Hizb -> R.plurals.unit_hizbs_a_day
    PaceUnit.Juz -> R.plurals.unit_juz_a_day
}

/** A ready choice in this unit: «ربعان يوميًا», «حزب يوميًا»… */
private fun PaceUnit.presetLabel() = when (this) {
    PaceUnit.Page -> R.plurals.pages_a_day
    PaceUnit.Quarter -> R.plurals.quarters_a_day
    PaceUnit.Hizb -> R.plurals.hizbs_a_day
    PaceUnit.Juz -> R.plurals.juz_a_day
}

private fun PaceUnit.presets() = when (this) {
    PaceUnit.Page -> PACE_PRESETS
    PaceUnit.Quarter -> listOf(1, 2, 4, 8)
    PaceUnit.Hizb -> listOf(1, 2, 3, 4)
    PaceUnit.Juz -> listOf(1, 2, 3, 5)
}

/**
 * How many Khatmas in Ramadan: from one in the month to ten (not one a night). Under the choices,
 * what that asks each day and the month by the Hijri calendar.
 */
@Composable
private fun RamadanChoice(
    month: Ramadan.Month,
    total: Int,
    khatma: Khatma?,
    day: Long,
    done: Int,
    startPage: Int,
    shift: Int,
    onShift: (Int) -> Unit,
    onTotal: (Int) -> Unit,
) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val arabic = isArabicUi()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Ramadan.choices(month).forEach { n ->
            OptionChip(pluralStringResource(R.plurals.ramadan_khatmas, n, digits(n)), total == n, { onTotal(n) })
        }
    }
    Spacer(Modifier.height(16.dp))
    val running = khatma?.series?.takeIf { it.number > 1 }
    val plan = if (running != null) Ramadan.resize(khatma, total, day) else Ramadan.first(month, total, day, startPage)
    val perDay = plan.basePace
    val each = (plan.targetDay - plan.planStart + 1).toInt()
    Text(
        pluralStringResource(R.plurals.pages_a_day, perDay, perDay) + stringResource(R.string.list_separator) +
            // One a night: only a series begun before that choice was taken away (builds 51 to 56).
            if (total >= month.days) stringResource(R.string.ramadan_each_night) else pluralStringResource(R.plurals.ramadan_each, each, digits(each)),
        style = MaterialTheme.typography.titleMedium,
        color = p.ink,
    )
    val hijri: (Long) -> String = { d -> Hijri.format(d, arabic, digits, shift) ?: "" }
    Text(
        if (day >= month.first) {
            stringResource(R.string.ramadan_span_now, hijri(month.last))
        } else {
            stringResource(R.string.ramadan_span, hijri(month.first), hijri(month.last))
        },
        style = MaterialTheme.typography.bodySmall,
        color = p.muted,
        modifier = Modifier.padding(top = 4.dp),
    )
    // Where the moon is sighted a day apart from Umm al-Qura (Egypt, often): the month with it.
    run {
        Spacer(Modifier.height(16.dp))
        val formatDay = rememberDayFormat()
        Text(
            if (day < month.first) stringResource(R.string.ramadan_begins, formatDay(month.first)) else stringResource(R.string.ramadan_ends, formatDay(month.last)),
            style = MaterialTheme.typography.bodyMedium,
            color = p.ink,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(-1 to R.string.ramadan_shift_earlier, 0 to R.string.ramadan_shift_none, 1 to R.string.ramadan_shift_later).forEach { (s, label) ->
                OptionChip(stringResource(label), shift == s, { onShift(s) })
            }
        }
    }
}
