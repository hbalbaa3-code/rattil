@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dev.rattil.ui.plan

import androidx.activity.compose.BackHandler
import androidx.compose.material3.LocalTextStyle
import dev.rattil.ui.ReaderTyping
import dev.rattil.model.isNow
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.withStyle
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.ui.HadithView
import dev.rattil.model.Hadith
import dev.rattil.model.Hijri
import dev.rattil.model.Ramadan
import dev.rattil.model.RamadanAhead
import dev.rattil.model.Spans
import dev.rattil.model.Khatma
import dev.rattil.model.PlanMode
import dev.rattil.model.Plans
import dev.rattil.model.TOTAL_PAGES
import dev.rattil.model.portion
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
import dev.rattil.ui.ChipGrid
import dev.rattil.ui.intro.yearWithMonth
import dev.rattil.ui.intro.wholeDate
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import dev.rattil.ui.Segmented
import dev.rattil.ui.SurahText
import dev.rattil.ui.chosenTint
import dev.rattil.ui.linkDecoration
import dev.rattil.ui.Panel
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.SectionLabel
import dev.rattil.ui.TopBar
import dev.rattil.ui.DateText
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette

private val DAY_PRESETS = listOf(7, 15, 30, 60, 90)
private val PACE_PRESETS = listOf(1, 2, 5, 10, 20)
private const val PAGES_PER_JUZ = 20
private const val MAX_DAYS = 730

/**
 * Starts a Khatma, or re-plans the current one. [onSave] gets the mode, the finish day
 * (FinishBy), the daily pages (DailyPortion), for a new Khatma the start page, and by a date
 * how many Khatmas share the days (model/Spans.kt).
 */
@Composable
fun PlanScreen(
    khatma: Khatma?,
    index: QuranIndex,
    day: Long,
    onSave: (mode: PlanMode, targetDay: Long, pace: Int, startPage: Int, quarters: Boolean, intention: String, total: Int) -> Unit,
    onRamadan: (total: Int, startPage: Int, quarters: Boolean, intention: String) -> Unit,
    onMove: (nextPage: Int) -> Unit,
    onEnd: () -> Unit,
    onBack: () -> Unit,
    hijriShift: Int = 0,
    onHijriShift: (Int) -> Unit = {},
    onPause: (days: Int) -> Unit = {},
    onResume: () -> Unit = {},
    /** A Ramadan plan set ahead while this Khatma goes on (Ramadan.settle), and taking it back. */
    ramadanAhead: RamadanAhead? = null,
    onRamadanCancel: () -> Unit = {},
) {
    val p = LocalPalette.current
    val formatDay = rememberDayFormat()

    var mode by rememberSaveable { mutableStateOf(khatma?.mode ?: PlanMode.FinishBy) }
    val month = remember(day, hijriShift) { Ramadan.of(day, hijriShift) }
    // Two or more Khatmas by the reader's own date (Spans) are not Ramadan's.
    val span = Spans.of(khatma)
    val ramadanSeries = khatma?.series?.takeIf { !it.span }
    // From the middle of Sha'ban (audit, 11 Dec 2026), a Khatma under way goes on and Ramadan's
    // plan waits for its first day, carrying on whatever is not sealed by then (owner: "It goes
    // on, Ramadan's waits").
    val aheadMonth = remember(day, hijriShift) { Ramadan.ahead(day, hijriShift) }
    val goesOn = (aheadMonth != null || ramadanAhead != null) && khatma != null && !khatma.isComplete && ramadanSeries == null
    // Ramadan is offered during the month (owner: asking about it the rest of the year makes no
    // sense), from the middle of Sha'ban, or while a Ramadan plan is running, so it can still be changed.
    val ramadanOffered = month.isNow(day) || aheadMonth != null || (ramadanSeries != null && month != null) || (goesOn && month != null)
    var ramadan by rememberSaveable { mutableStateOf((ramadanSeries != null || (ramadanAhead != null && goesOn)) && ramadanOffered) }
    var total by rememberSaveable { mutableIntStateOf(ramadanSeries?.total ?: ramadanAhead?.total ?: 1) }
    // By a date: how many Khatmas share the days, and the last one's day (a span's, not this one's).
    var count by rememberSaveable { mutableIntStateOf(span?.total ?: 1) }
    var otherCount by rememberSaveable { mutableStateOf((span?.total ?: 1) > Spans.PRESETS.last()) }
    var target by rememberSaveable {
        mutableLongStateOf(
            when {
                span != null && span.endDay >= day -> span.endDay
                khatma != null && khatma.targetDay >= day -> khatma.targetDay
                else -> day + 29
            },
        )
    }
    var pace by rememberSaveable { mutableIntStateOf(khatma?.basePace ?: 20) }
    // Where reading starts (a new Khatma) or goes on from (this one, moved when saved).
    var startPage by rememberSaveable { mutableIntStateOf(khatma?.nextPage ?: 1) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    // In quarters or pages: a new plan reads in quarters; one from before keeps pages until changed.
    var quarters by rememberSaveable { mutableStateOf(ramadanAhead?.takeIf { goesOn }?.quarters ?: khatma?.quarters ?: true) }
    var intention by rememberSaveable { mutableStateOf(khatma?.intention ?: "") }

    // Leaving with changes not saved asks first, by the top bar's arrow and by the phone's Back
    // alike (tester 218 #48); untouched, it leaves at once.
    val asWritten = listOf(mode.name, ramadan, total, count, otherCount, target, pace, startPage, quarters, intention.trim()).joinToString("|")
    val opened = rememberSaveable { asWritten }
    var confirmLeave by remember { mutableStateOf(false) }
    val leave: () -> Unit = { if (asWritten != opened) confirmLeave = true else onBack() }
    BackHandler(enabled = asWritten != opened) { confirmLeave = true }

    val done = if (khatma != null && startPage == khatma.nextPage) khatma.doneAtStartOf(day) else startPage - 1
    // The plan as it would be saved, to know whether it comes to half a juz' a day or more.
    val days = (target - day + 1).toInt()
    val spanNumber = span?.number ?: 1
    val spanRange = Spans.range(days, spanNumber)
    val spanChoices = Spans.choices(days, spanNumber)
    val spanOthers = Spans.others(days, spanNumber)
    // A number of the reader's own, above the presets (owner, 11 Dec 2026): open when chosen, or
    // when the span already holds more (4, 5 or 10 from before), or none of the presets is left.
    val spanOther = !spanOthers.isEmpty() && (otherCount || spanChoices.isEmpty())
    val khatmas = if (spanOther) count.coerceIn(spanOthers) else count.coerceIn(spanRange)
    val preview = when {
        // Set ahead, the Khatma under way carries on into it: what a whole Khatma of it asks.
        ramadan && month != null && goesOn -> Ramadan.first(month, total, day)
        ramadan && month != null -> Ramadan.first(month, total, day, done + 1)
        mode == PlanMode.FinishBy && (khatmas > 1 || span != null) ->
            if (span != null) Spans.edit(khatma, target, khatmas, day, startPage) else Spans.first(day, target, khatmas, done + 1)
        mode == PlanMode.FinishBy -> Plans.finishBy(day, target, done + 1)
        else -> Plans.dailyPortion(day, pace, done + 1)
    }
    val quartersPossible = preview.quartersPossible

    // The keyboard takes room from the page, so the intention being written stays above it (tester, build 218).
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(stringResource(R.string.plan_title), leave)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The answer first (design audit P2): what the plan asks each day and when it ends,
            // big, changing as the choices below change.
            if (!ramadan) {
                val quarterLine = if (quartersPossible && quarters) preview.baseQuarters else null
                if (mode == PlanMode.FinishBy) {
                    // As the plan will be saved: a few pages left never spread over the month (tester,
                    // build 218: four pages left read "1 page a day", finishing a month on).
                    val perDay = preview.basePace
                    // Two Khatmas or more by the date (audit round 2: the answer says how many and
                    // when this one ends, so nobody works out what the pages a day are for).
                    val series = preview.series?.takeIf { it.span && it.total > 1 }
                    PlanAnswer(
                        pluralStringResource(R.plurals.pages_a_day, perDay, perDay),
                        if (series == null) {
                            stringResource(R.string.finish_on, formatDay(preview.targetDay).wholeDate())
                        } else {
                            val digits = rememberNumberFormat()
                            stringResource(
                                R.string.span_answer,
                                pluralStringResource(R.plurals.ramadan_khatmas, series.total, digits(series.total)),
                                formatDay(target).yearWithMonth(),
                            )
                        },
                        quarterLine,
                        ends = series?.let {
                            stringResource(
                                if (span == null) R.string.span_first_ends else R.string.span_this_ends,
                                formatDay(preview.targetDay).yearWithMonth(),
                            )
                        },
                    )
                } else {
                    // The day Home will name: read in quarters, a pace of pages is a whole number of
                    // quarters a day (tester, build 218: the plan said 21 January, Home 22 January).
                    val finish = preview.copy(quarters = quarters).portion(day).finishDay
                    val days = (finish - day + 1).toInt()
                    PlanAnswer(
                        stringResource(R.string.finish_on, formatDay(finish).wholeDate()),
                        pluralStringResource(R.plurals.days, days, days),
                        quarterLine,
                    )
                }
            }

            // The same choice as at the start (a juz', a surah or a page), for a reader who read
            // on in a paper Mushaf or wants to go back.
            // Not for Ramadan's plan set ahead: it begins where the Khatma under way has reached.
            if (!(ramadan && goesOn)) {
                WherePanel(index, startPage, editing = khatma != null, flat = true) { startPage = it }
                HorizontalDivider(color = p.line)
            }

            // One surface under the answer (design audit, 7 Dec 2026): sections, not a stack of cards.
            Column(Modifier.fillMaxWidth()) {
                val modes = buildList {
                    add(stringResource(R.string.plan_mode_date))
                    add(stringResource(R.string.plan_mode_pace))
                    if (ramadanOffered) add(stringResource(R.string.plan_mode_ramadan))
                }
                Segmented(
                    labels = modes,
                    selected = when {
                        ramadan -> 2
                        mode == PlanMode.FinishBy -> 0
                        else -> 1
                    },
                    onSelect = { i ->
                        ramadan = i == 2
                        if (i == 0) mode = PlanMode.FinishBy
                        if (i == 1) mode = PlanMode.DailyPortion
                    },
                )
                // What happens to missed days says something only to a Khatma already under way;
                // a new plan has missed nothing (design audit, 7 Dec 2026). Ramadan's line always.
                val spanning = !ramadan && mode == PlanMode.FinishBy && khatmas > 1
                if (ramadan || khatma != null || spanning) {
                    Text(
                        stringResource(
                            when {
                                ramadan && goesOn -> R.string.plan_ramadan_ahead_hint
                                ramadan -> R.string.plan_mode_ramadan_hint
                                spanning -> R.string.plan_span_hint
                                mode == PlanMode.FinishBy -> R.string.plan_mode_date_hint
                                else -> R.string.plan_mode_pace_hint
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.muted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))

                if (ramadan && month != null) {
                    RamadanChoice(month, total, khatma, day, done, if (goesOn) 1 else startPage, hijriShift, onHijriShift) { total = it }
                    if (goesOn && ramadanAhead != null) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            stringResource(R.string.ramadan_ahead_set, formatDay(month.first)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.ink,
                            modifier = Modifier.testTag("plan-ramadan-ahead"),
                        )
                        TextButton(onClick = onRamadanCancel, modifier = Modifier.testTag("plan-ramadan-cancel")) {
                            Text(stringResource(R.string.ramadan_ahead_cancel), color = p.accent)
                        }
                    }
                } else if (mode == PlanMode.FinishBy) {
                    Stepper(
                        value = days,
                        range = 1..MAX_DAYS,
                        unit = pluralStringResource(R.plurals.unit_days, days),
                        onChange = { target = day + it - 1 },
                    )
                    Spacer(Modifier.height(16.dp))
                    ChipGrid(DAY_PRESETS, label = { n -> pluralStringResource(R.plurals.days, n, n) }) { n, label ->
                        OptionChip(label, days == n, { target = day + n - 1 })
                    }
                    TextButton(onClick = { pickDate = true }, modifier = Modifier.padding(top = 4.dp)) {
                        Text(stringResource(R.string.plan_pick_date), color = p.accent, textDecoration = linkDecoration())
                    }
                    // Two Khatmas this month, or more, by the same date (owner, 11 Dec 2026).
                    if (spanRange.last > spanRange.first) {
                        Spacer(Modifier.height(16.dp))
                        SpanChoice(
                            choices = spanChoices,
                            others = spanOthers,
                            khatmas = khatmas,
                            other = spanOther,
                            plan = preview,
                            onCount = { otherCount = false; count = it },
                            onOther = { otherCount = true; count = khatmas.coerceIn(spanOthers) },
                            onOtherCount = { count = it },
                        )
                    }
                } else {
                    // The pace in pages (owner: quarters are how a day is split, not a pace).
                    Stepper(
                        value = pace,
                        range = 1..TOTAL_PAGES,
                        unit = pluralStringResource(R.plurals.unit_pages_a_day, pace),
                        onChange = { pace = it },
                    )
                    Spacer(Modifier.height(16.dp))
                    ChipGrid(PACE_PRESETS, label = { n -> if (n == PAGES_PER_JUZ) stringResource(R.string.plan_juz_a_day) else pluralStringResource(R.plurals.pages_a_day, n, n) }) { n, label ->
                        OptionChip(label, pace == n, { pace = n })
                    }
                }

                if (quartersPossible) {
                    Spacer(Modifier.height(24.dp))
                    SplitChoice(quarters, { quarters = it })
                }
            }

            HorizontalDivider(color = p.line)
            IntentionField(intention) { intention = it }

            PrimaryButton(
                stringResource(if (khatma == null) R.string.plan_start else R.string.plan_save),
                onClick = {
                    if (ramadan) {
                        onRamadan(total, startPage, quarters, intention)
                    } else {
                        if (khatma != null && startPage != khatma.nextPage) onMove(startPage)
                        onSave(mode, target, pace, startPage, quarters, intention, khatmas)
                    }
                },
            )

            // A break for travel, illness or any time away known ahead: reminders rest and the
            // finish date moves on. Not for Ramadan, whose last day is fixed.
            if (khatma != null && khatma.series == null && !khatma.isComplete) {
                HorizontalDivider(color = p.line, modifier = Modifier.padding(top = 8.dp))
                Column(Modifier.fillMaxWidth().testTag("plan-pause")) {
                    SectionLabel(stringResource(R.string.pause_title))
                    if (khatma.pausedOn(day)) {
                        Text(stringResource(R.string.paused_until, formatDay(khatma.pause!!.until)), style = MaterialTheme.typography.bodyMedium, color = p.ink)
                        TextButton(onClick = onResume, modifier = Modifier.testTag("plan-resume")) {
                            Text(stringResource(R.string.pause_resume), color = p.accent)
                        }
                    } else {
                        Text(stringResource(R.string.pause_hint), style = MaterialTheme.typography.bodyMedium, color = p.muted)
                        Spacer(Modifier.height(12.dp))
                        ChipGrid(listOf(3, 7, 14), label = { n -> pluralStringResource(R.plurals.pause_days, n, n) }) { n, label ->
                            OptionChip(label, false, { onPause(n) }, modifier = Modifier.testTag("pause-$n"))
                        }
                    }
                }
            }

            if (khatma != null) {
                TextButton(onClick = { confirmEnd = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.plan_end), color = p.muted)
                }
            }
            // A pace faster than a Khatma in seven days gets one gentle word beside the hadith that
            // gives seven, never a block (owner, 25 Dec 2026, on the tester's finding 19).
            if (!ramadan && preview.basePace > SEVEN_DAY_PACE) {
                Text(
                    stringResource(R.string.plan_faster_than_seven),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.muted,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp).testTag("plan-faster"),
                )
            }
            // How long a Khatma should take, as the Prophet ﷺ told Abdullah ibn Amr; under
            // Ramadan, whose nights are a season of their own, take on only what you can bear
            // (al-Bukhari 1970) in its place.
            HadithView(
                if (ramadan) Hadith.Bearable else Hadith.Pace,
                p.ink,
                p.muted,
                Modifier.fillMaxWidth().padding(top = 16.dp).testTag("plan-hadith"),
            )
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
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(R.string.plan_leave_title)) },
            text = { Text(stringResource(R.string.plan_leave_body)) },
            confirmButton = {
                Button(
                    onClick = { confirmLeave = false },
                    shape = RoundedCornerShape(if (p.eink) 4.dp else 14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.background),
                    modifier = Modifier.testTag("plan-leave-keep"),
                ) { Text(stringResource(R.string.plan_leave_keep)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    onBack()
                }, modifier = Modifier.testTag("plan-leave-go")) { Text(stringResource(R.string.plan_leave_go), color = p.muted) }
            },
        )
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text(stringResource(R.string.plan_end_title)) },
            text = { Text(stringResource(R.string.plan_end_body)) },
            // The way back leads, filled; ending, which cannot be undone, is the quiet one
            // (design audit, 7 Dec 2026). Not «إلغاء» beside «إلغاء الختمة»: it says what it keeps.
            confirmButton = {
                Button(
                    onClick = { confirmEnd = false },
                    shape = RoundedCornerShape(if (p.eink) 4.dp else 14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.background),
                ) { Text(stringResource(R.string.plan_end_keep)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    onEnd()
                }) { Text(stringResource(R.string.plan_end_confirm), color = p.muted) }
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
internal fun WherePanel(index: QuranIndex, startPage: Int, editing: Boolean, titled: Boolean = true, flat: Boolean = false, onChange: (Int) -> Unit) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val arabic = isArabicUi()
    var where by rememberSaveable { mutableStateOf(if (startPage == 1) Where.Start else Where.Page) }
    var pickSurah by remember { mutableStateOf(false) }
    // Editing a plan, where reading goes on is one row that opens when tapped (design audit P2);
    // a new plan, and the intro, show the choice at once.
    var open by rememberSaveable { mutableStateOf(!editing || !titled) }
    if (!open) {
        val surah = index.surahOfPage(startPage)
        Group(flat, Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { open = true }.testTag("plan-where-closed")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionLabel(stringResource(R.string.plan_where))
                    SurahText(
                        stringResource(R.string.plan_continues_at, digits(index.juzOfPage(startPage)), if (arabic) surah.ar else surah.en, digits(startPage)),
                        surah,
                        style = MaterialTheme.typography.bodyLarge,
                        color = p.ink,
                        modifier = Modifier.testTag("plan-starts-at"),
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.muted)
            }
        }
        return
    }
    Group(flat) {
        // The intro asks the question in its own words, above the panel.
        if (titled) {
            SectionLabel(stringResource(R.string.plan_where))
            Text(
                stringResource(if (editing) R.string.plan_position_hint else R.string.plan_where_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = p.muted,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        ChipGrid(
            listOf(Where.Start, Where.Juz, Where.Surah, Where.Page),
            label = { w ->
                stringResource(
                    when (w) {
                        Where.Start -> R.string.plan_from_start
                        Where.Juz -> R.string.plan_by_juz
                        Where.Surah -> R.string.plan_by_surah
                        Where.Page -> R.string.plan_by_page
                    },
                )
            },
            perRow = 2,
        ) { w, label ->
            OptionChip(label, where == w, {
                where = w
                if (w == Where.Start) onChange(1)
                if (w == Where.Surah) pickSurah = true
            })
        }
        when (where) {
            // Centred, the last row too (tester 218 #65: off-centre in the introduction).
            Where.Juz -> FlowRow(
                Modifier.fillMaxWidth().padding(top = 16.dp).testTag("plan-juz"),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                index.juz.forEachIndexed { i, first ->
                    JuzChip(digits(i + 1), selected = startPage == first) { onChange(first) }
                }
            }
            Where.Surah -> TextButton(onClick = { pickSurah = true }, modifier = Modifier.padding(top = 6.dp)) {
                val surah = index.surahOfPage(startPage)
                SurahText(if (arabic) "سورة ${surah.ar}" else surah.en, surah, color = p.accent, style = MaterialTheme.typography.titleMedium)
            }
            Where.Page -> PageField(value = startPage, onChange = onChange, modifier = Modifier.padding(top = 16.dp), label = stringResource(R.string.plan_by_page))
            Where.Start -> Unit
        }
        val surah = index.surahOfPage(startPage)
        SurahText(
            stringResource(if (editing) R.string.plan_continues_at else R.string.plan_starts_at, digits(index.juzOfPage(startPage)), if (arabic) surah.ar else surah.en, digits(startPage)),
            surah,
            style = MaterialTheme.typography.titleSmall,
            color = p.ink,
            modifier = Modifier.padding(top = 16.dp).testTag("plan-starts-at"),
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
            .background(if (selected) chosenTint() else Color.Transparent)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) p.accent else p.line, RoundedCornerShape(if (p.eink) 4.dp else 12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = p.ink)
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
                        SurahText(if (arabic) surah.ar else surah.en, surah, color = p.ink, modifier = Modifier.weight(1f))
                        Text(digits(surah.page), color = p.muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * A page number field (1..604) that takes digits of either kind and shows them in the UI's own:
 * Arabic-Indic in Arabic (rules: digits follow the UI language), with its name, in the app's
 * 12-corner field (rules §5: never a bare box).
 */
@Composable
private fun PageField(value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, label: String? = null) {
    val p = LocalPalette.current
    val arabic = isArabicUi()
    var text by remember(value) { mutableStateOf(value.toString()) }
    // A page past the last one isn't taken quietly as the one before it (tester 218 #56): the field
    // says how many pages there are, and the plan keeps the last page that was valid.
    val outside = text.toIntOrNull()?.let { it !in 1..TOTAL_PAGES } ?: false
    val digitsOf = rememberNumberFormat()
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            val digits = input.mapNotNull { c -> Character.digit(c, 10).takeIf { it >= 0 }?.let { '0' + it } }.joinToString("").take(3)
            text = digits
            digits.toIntOrNull()?.takeIf { it in 1..TOTAL_PAGES }?.let(onChange)
        },
        label = label?.let { name -> @Composable { Text(name) } },
        isError = outside,
        supportingText = if (outside) {
            @Composable { Text(stringResource(R.string.page_out_of_range, digitsOf(TOTAL_PAGES)), modifier = Modifier.testTag("plan-page-range")) }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(if (p.eink) 4.dp else 12.dp),
        visualTransformation = if (arabic) ArabicDigits else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = p.ink,
            unfocusedTextColor = p.ink,
            focusedBorderColor = p.accent,
            unfocusedBorderColor = p.line,
            focusedLabelColor = p.accent,
            unfocusedLabelColor = p.muted,
            cursorColor = p.accent,
        ),
        modifier = modifier.fillMaxWidth().testTag("plan-page-field"),
    )
}

/** 0–9 shown as ٠–٩, one for one, so the cursor keeps its place. */
private object ArabicDigits : VisualTransformation {
    override fun filter(text: AnnotatedString) =
        TransformedText(AnnotatedString(text.text.map { if (it in '0'..'9') '\u0660' + (it - '0') else it }.joinToString("")), OffsetMapping.Identity)
}

/**
 * The Khatma's intention, in the reader's words (owner, 7 Dec 2026): optional like the name, and
 * it says so beside its title and under the field. It comes back written in the sealed letter.
 */
@Composable
private fun IntentionField(value: String, onChange: (String) -> Unit) {
    val p = LocalPalette.current
    // The keyboard goes with the screen, never following the reader out of it.
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    Column(Modifier.fillMaxWidth().testTag("plan-intention"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // "Optional" sits with the title, in the same line of text, so it wraps with it at large
        // sizes instead of being squeezed out beside it (owner: it must be seen to be optional).
        val title = stringResource(R.string.plan_intention_title)
        val optional = stringResource(R.string.optional)
        val small = MaterialTheme.typography.bodyMedium
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append(title)
                append("  ")
                withStyle(androidx.compose.ui.text.SpanStyle(fontSize = small.fontSize, fontFamily = small.fontFamily, fontWeight = small.fontWeight, color = p.muted)) {
                    append("(")
                    append(optional)
                    append(")")
                }
            },
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 34.sp),
            color = p.ink,
            modifier = Modifier.semantics { heading() },
        )
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.take(dev.rattil.model.StateRepair.MAX_INTENTION)) },
            // Written in either language, the intention reads in its own direction.
            textStyle = LocalTextStyle.current.copy(textDirection = ReaderTyping),
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(if (p.eink) 4.dp else 12.dp),
            placeholder = { Text(stringResource(R.string.plan_intention_placeholder), color = p.muted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = p.ink,
                unfocusedTextColor = p.ink,
                focusedBorderColor = p.accent,
                unfocusedBorderColor = p.line,
                cursorColor = p.accent,
            ),
            modifier = Modifier.fillMaxWidth().testTag("plan-intention-field"),
        )
        Text(stringResource(R.string.plan_intention_hint), style = MaterialTheme.typography.bodySmall, color = p.muted)
    }
}

/** A group of the plan: a quiet panel, or flat under the screen's answer. */
@Composable
private fun Group(flat: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    if (flat) Column(modifier.fillMaxWidth(), content = content) else Panel(modifier, content = content)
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

/** The plan's answer at the top: the big line, the line under it, and how today is split. */
@Composable
private fun PlanAnswer(big: String, small: String, quarters: Int?, ends: String? = null) {
    val p = LocalPalette.current
    Panel(Modifier.testTag("plan-answer")) {
        // The answer in the Figure style (rules §1: 34 sp Naskh), the way the record shows its numbers.
        DateText(big, style = MaterialTheme.typography.headlineLarge, color = p.ink)
        DateText(small, style = MaterialTheme.typography.bodyLarge, color = p.ink, modifier = Modifier.padding(top = 4.dp))
        // Of several Khatmas by a date: the day the one being planned ends.
        if (ends != null) {
            DateText(
                ends,
                style = MaterialTheme.typography.bodyMedium,
                color = p.muted,
                modifier = Modifier.padding(top = 4.dp).testTag("plan-span-ends"),
            )
        }
        // Read in quarters, they are how today is split, not a second pace beside the pages
        // (owner, 7 Dec 2026, after the outside audits): «وِرد اليوم: ٨ أرباع».
        if (quarters != null) {
            Text(
                stringResource(R.string.plan_today_split, pluralStringResource(R.plurals.quarters_count, quarters, quarters)),
                style = MaterialTheme.typography.bodyMedium,
                color = p.muted,
                modifier = Modifier.padding(top = 4.dp).testTag("plan-quarters"),
            )
        }
    }
}

/**
 * How many Khatmas by the date chosen (Spans): one, as always, or two or three sharing the days,
 * or a number of the reader's own, set with − and + (owner, 11 Dec 2026: three presets and your
 * own number are truer to how people read than every count up to ten). Each Khatma has its own
 * days, the last on that date; under the choices, how long each one has.
 */
@Composable
private fun SpanChoice(
    choices: List<Int>,
    others: IntRange,
    khatmas: Int,
    other: Boolean,
    plan: Khatma,
    onCount: (Int) -> Unit,
    onOther: () -> Unit,
    onOtherCount: (Int) -> Unit,
) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    Text(stringResource(R.string.plan_span_count), style = MaterialTheme.typography.bodyMedium, color = p.ink)
    Spacer(Modifier.height(8.dp))
    // The presets, then «عدد آخر» when the days allow more: four cells, one row when they fit,
    // else two and two (none alone on a line).
    // A later Khatma of a span already past three (the fourth of five) has no preset left: the
    // counter alone, no lone chip.
    val items = if (choices.isEmpty()) emptyList() else choices + if (others.isEmpty()) emptyList() else listOf(OTHER_COUNT)
    val otherLabel = stringResource(R.string.plan_span_other)
    if (items.isNotEmpty()) ChipGrid(
        items,
        label = { n -> if (n == OTHER_COUNT) otherLabel else pluralStringResource(R.plurals.ramadan_khatmas, n, digits(n)) },
        modifier = Modifier.testTag("plan-span"),
        perRow = if (items.size == 4) 2 else 3,
        oneRow = true,
    ) { n, label ->
        if (n == OTHER_COUNT) {
            OptionChip(label, other, onOther, modifier = Modifier.testTag("span-other"))
        } else {
            OptionChip(label, !other && khatmas == n, { onCount(n) }, modifier = Modifier.testTag("span-$n"))
        }
    }
    if (other) {
        if (items.isNotEmpty()) Spacer(Modifier.height(16.dp))
        Box(Modifier.testTag("span-stepper")) {
            Stepper(
                value = khatmas,
                range = others,
                unit = pluralStringResource(R.plurals.unit_khatmas, khatmas),
                onChange = onOtherCount,
            )
        }
    }
    if (khatmas > 1) {
        val all = ((plan.series?.endDay ?: plan.targetDay) - plan.planStart + 1).toInt()
        Text(
            eachIn(all, khatmas, digits),
            style = MaterialTheme.typography.bodyMedium,
            color = p.muted,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/**
 * How long each of [khatmas] Khatmas has in [days]: one number when they share the days evenly,
 * else the shortest and the longest (tester, build 218: two in seven days read "each in 3 days").
 */
@Composable
private fun eachIn(days: Int, khatmas: Int, digits: (Int) -> String): String {
    val short = days / khatmas.coerceAtLeast(1)
    val long = (days + khatmas - 1) / khatmas.coerceAtLeast(1)
    return if (short == long || short < 1) {
        pluralStringResource(R.plurals.ramadan_each, long, digits(long))
    } else {
        pluralStringResource(R.plurals.ramadan_each_range, long, digits(short), digits(long))
    }
}

/** The «عدد آخر» chip among the counts. */
private const val OTHER_COUNT = -1

/** What a plan asks each day: quarters when read in them, else pages (for the calendar). */
internal fun Khatma.dailyShare(): Pair<Int, Boolean> = if (inQuarters) baseQuarters to true else basePace to false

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
    val running = khatma?.series?.takeIf { !it.span && it.number > 1 }
    val plan = if (running != null) Ramadan.resize(khatma, total, day) else Ramadan.first(month, total, day, startPage)
    val perDay = plan.basePace
    val left = plan.series?.let { it.total - it.number + 1 } ?: total
    Text(
        pluralStringResource(R.plurals.pages_a_day, perDay, perDay) + stringResource(R.string.list_separator) +
            // One a night: only a series begun before that choice was taken away (builds 51 to 56).
            if (total >= month.days) stringResource(R.string.ramadan_each_night) else eachIn(((plan.series?.endDay ?: plan.targetDay) - plan.planStart + 1).toInt(), left, digits),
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
        // What the three choices are (tester, build 218: "A day earlier / Umm al-Qura / A day later" unexplained).
        Text(stringResource(R.string.ramadan_shift_hint), style = MaterialTheme.typography.bodyMedium, color = p.muted, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(-1 to R.string.ramadan_shift_earlier, 0 to R.string.ramadan_shift_none, 1 to R.string.ramadan_shift_later).forEach { (s, label) ->
                OptionChip(stringResource(label), shift == s, { onShift(s) })
            }
        }
    }
}

/** Pages a day of a Khatma in seven days: a plan faster than this gets its gentle word. */
private const val SEVEN_DAY_PACE = (TOTAL_PAGES + 6) / 7
