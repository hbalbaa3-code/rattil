package dev.rattil.ui.settings

import androidx.compose.material3.LocalTextStyle
import dev.rattil.ui.ReaderTyping
import dev.rattil.ui.isolated
import dev.rattil.ui.FitText
import dev.rattil.ui.DaySplit
import dev.rattil.ui.PrayerChips
import dev.rattil.ui.ReadingModeChips
import dev.rattil.model.ReadingMode
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.rattil.BuildConfig
import dev.rattil.R
import dev.rattil.model.Prayer
import dev.rattil.model.Hadith
import dev.rattil.ui.HadithView
import dev.rattil.ui.InviteActions
import dev.rattil.ui.UiLanguage
import dev.rattil.data.MushafData
import dev.rattil.model.Cities
import dev.rattil.model.AppIcon
import dev.rattil.model.Look
import dev.rattil.model.Settings
import dev.rattil.ui.OptionChip
import dev.rattil.ui.nameRes
import dev.rattil.ui.rememberDayFormat
import dev.rattil.ui.Segmented
import dev.rattil.ui.TopBar
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.paletteOf
import java.time.ZoneId
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.content.Intent
import android.os.PowerManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import dev.rattil.data.KhatmaFile
import java.time.LocalDate

@Composable
fun SettingsScreen(
    /** Which page: null is the first page, with a row for each of the others. */
    part: SettingsPart? = null,
    onPart: (SettingsPart) -> Unit = {},
    settings: Settings,
    /** Installed from Google Play: a few words can be written there. */
    playInstall: Boolean = false,
    onTextStep: (Int) -> Unit = {},
    onMushafView: (dev.rattil.model.MushafView) -> Unit = {},
    onLook: (Look) -> Unit,
    onVolumeKeys: (Boolean) -> Unit,
    onReadingMode: (ReadingMode) -> Unit,
    onSittingTimes: (List<Int>) -> Unit,
    onSittingPrayer: (Prayer) -> Unit,
    onReminderMinute: (Int?) -> Unit,
    onCity: (String?) -> Unit,
    onPageSound: (Boolean) -> Unit,
    onReminders: (Boolean) -> Unit,
    onIcon: (AppIcon) -> Unit,
    onIconFramed: (Boolean) -> Unit,
    onReaderName: (String) -> Unit,
    onImam: (Boolean) -> Unit = {},
    onImamShift: (Int) -> Unit = {},
    /** During Ramadan (and on its eve): the imam's card can be turned on. */
    imamSeason: Boolean = false,
    onExport: (Uri, (Boolean) -> Unit) -> Unit,
    onCheckRestore: (Uri, (dev.rattil.RestorePreview?, Int?) -> Unit) -> Unit,
    onRestore: (dev.rattil.RestorePreview, (Int) -> Unit) -> Unit,
    onLicences: () -> Unit,
    onBack: () -> Unit,
    lastBackup: Long? = null,
) {
    val p = LocalPalette.current
    // The name's keyboard goes when it is done with, and never follows the reader out of here.
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    Column(Modifier.fillMaxSize().imePadding()) {
        // One short first page, each row opening a calm page of its own (owner, 19 Dec 2026: the
        // single long page "looks too busy and defies the whole cohesiveness of the app"). Every
        // control and note is the one the long page had, in the same order; nothing added or removed.
        TopBar(stringResource(part?.title() ?: R.string.settings), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag(part?.let { "settings-page-${it.name.lowercase()}" } ?: "settings-first"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (part) {
                null -> FirstPage(settings, lastBackup, playInstall, onPart)
                SettingsPart.Day -> {
                    Spacer(Modifier.height(8.dp))
                    // How the day's portion is read: after the prayers, once a day, or at set times.
                    Column {
                        Text(stringResource(R.string.reading_mode_question), style = MaterialTheme.typography.bodyLarge, color = p.ink)
                        Spacer(Modifier.height(8.dp))
                        ReadingModeChips(settings.mode, onReadingMode)
                        Spacer(Modifier.height(12.dp))
                        if (settings.mode == ReadingMode.Times) {
                            DaySplit(portion = null, sittings = null, times = settings.clockTimes, onTimes = onSittingTimes)
                            Spacer(Modifier.height(8.dp))
                        }
                        if (settings.mode == ReadingMode.Prayers) {
                            // Which prayers: one to five, in the order of the day.
                            Text(stringResource(R.string.settings_sittings_after), style = MaterialTheme.typography.bodyLarge, color = p.ink)
                            Spacer(Modifier.height(8.dp))
                            // Each name at its own width, whole: a row that runs out of room wraps.
                            // The chosen chips say how many sittings; no count under them (polish, 13 Dec 2026).
                            PrayerChips(settings.sittingsAfter, onSittingPrayer)
                            Spacer(Modifier.height(8.dp))
                        }
                        HorizontalDivider(Modifier.padding(top = 8.dp, bottom = 8.dp), thickness = 1.dp, color = p.line)
                        CityRow(settings.city, onCity)
                        // Once a day, one reminder, its time right under its switch (tester, build 218).
                        val once = settings.mode == ReadingMode.Once
                        RemindersRow(settings.reminders, onReminders, once) {
                            if (settings.reminders && once) ReminderTimeRow(settings.reminderMinute, onReminderMinute)
                        }
                    }
                }
                SettingsPart.Reading -> Column {
                    // The printed page or the flowing words (owner, 27 Dec 2026: both, the reader's choice).
                    Text(stringResource(R.string.mushaf_view), style = MaterialTheme.typography.bodyLarge, color = p.ink, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
                    dev.rattil.ui.MushafViewChoice(settings.mushafView, onMushafView)
                    Text(
                        stringResource(if (settings.mushafView == dev.rattil.model.MushafView.Printed) R.string.mushaf_view_printed_hint else R.string.mushaf_view_flowing_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = p.muted,
                        modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                    )
                    // The size of the words is the flowing text's: the printed page is the print's own.
                    if (settings.mushafView == dev.rattil.model.MushafView.Flowing) {
                        Text(stringResource(R.string.text_size), style = MaterialTheme.typography.bodyLarge, color = p.ink, modifier = Modifier.padding(top = 8.dp))
                        dev.rattil.ui.TextSizeRow(settings.textStep, onTextStep)
                        Text(
                            stringResource(R.string.text_size_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = p.muted,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    // Ramadan with the imam (owner, 7 Dec 2026): offered only in the month, as Ramadan is.
                    if (imamSeason) {
                        ToggleRow(stringResource(R.string.settings_imam), settings.imam, onImam)
                        Text(
                            stringResource(R.string.settings_imam_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = p.muted,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        if (settings.imam) {
                            Text(
                                stringResource(R.string.settings_imam_masjid),
                                style = MaterialTheme.typography.bodyLarge,
                                color = p.ink,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Segmented(
                                listOf(stringResource(R.string.imam_behind), stringResource(R.string.imam_on_time), stringResource(R.string.imam_ahead)),
                                settings.imamShift.coerceIn(-1, 1) + 1,
                                { onImamShift(it - 1) },
                                Modifier.padding(bottom = 8.dp).testTag("settings-imam-shift"),
                            )
                        }
                    }
                    ToggleRow(stringResource(R.string.settings_volume_keys), settings.volumeKeys, onVolumeKeys)
                    ToggleRow(stringResource(R.string.settings_page_sound), settings.pageSound, onPageSound)
                }
                SettingsPart.Look -> {
                    Section(stringResource(R.string.settings_look)) {
                        ChoiceRows(Look.choices) { look, modifier ->
                            LookSwatch(look, selected = look == settings.look, onClick = { onLook(look) }, modifier = modifier)
                        }
                        if (settings.look == Look.Auto) {
                            Text(
                                stringResource(R.string.look_auto_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.muted,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                        // How to dim the page belongs with the page's look (design audit, 7 Dec 2026). No dimmer on E-Ink.
                        if (!p.eink) {
                            Text(
                                stringResource(R.string.settings_dim_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = p.muted,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                    Section(stringResource(R.string.settings_icon), last = true) {
                        ChoiceRows(AppIcon.choices) { icon, modifier ->
                            IconChoice(icon, framed = settings.iconFramedNow, selected = icon == settings.icon.current, onClick = { onIcon(icon) }, modifier = modifier)
                        }
                        Spacer(Modifier.height(8.dp))
                        ToggleRow(stringResource(R.string.settings_icon_frame), settings.iconFramedNow, onIconFramed)
                        Text(
                            stringResource(R.string.settings_icon_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.muted,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                SettingsPart.You -> {
                    Section(stringResource(R.string.settings_name)) {
                        var name by rememberSaveable { mutableStateOf(settings.readerName) }
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it.take(40)
                                onReaderName(name)
                            },
                            singleLine = true,
                            // A name written in either language reads in its own direction.
                            textStyle = LocalTextStyle.current.copy(textDirection = ReaderTyping),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                keyboard?.hide()
                                focus.clearFocus()
                            }),
                            placeholder = { Text(stringResource(R.string.settings_name_placeholder), color = p.muted) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = p.ink,
                                unfocusedTextColor = p.ink,
                                focusedBorderColor = p.accent,
                                unfocusedBorderColor = p.line,
                                cursorColor = p.accent,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("reader-name"),
                        )
                        Text(
                            stringResource(R.string.settings_name_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.muted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Section(stringResource(R.string.settings_language), last = true) {
                        LanguagePicker()
                    }
                }
                SettingsPart.Backup -> BackupPanel(onExport, onCheckRestore, onRestore, lastBackup)
                SettingsPart.About -> {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text(
                            stringResource(R.string.about_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.muted,
                        )
                        Text(
                            versionLine(),
                            style = MaterialTheme.typography.bodySmall,
                            color = p.muted,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        // A word to the maker: the email app opens with the version written in. Nothing
                        // is sent unless the reader sends it.
                        val context = LocalContext.current
                        val subject = stringResource(R.string.feedback_subject, BuildConfig.VERSION_NAME)
                        ActionRow(stringResource(R.string.feedback)) {
                            val about = "${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}"
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                                        .putExtra(Intent.EXTRA_EMAIL, arrayOf(context.getString(R.string.feedback_email)))
                                        .putExtra(Intent.EXTRA_SUBJECT, subject)
                                        .putExtra(Intent.EXTRA_TEXT, "\n\n— $about"),
                                )
                            }
                        }
                        ActionRow(stringResource(R.string.licences_title), onLicences)
                    }
                    // The hadith for sharing and the Google Play row are on the first page, with the
                    // share (owner, 22 Dec 2026: they had been left here, away from it).
                }
            }
        }
    }
}

/** The pages behind the first page's rows. */
enum class SettingsPart { Day, Reading, Look, You, Backup, About }

private fun SettingsPart.title(): Int = when (this) {
    SettingsPart.Day -> R.string.settings_day
    SettingsPart.Reading -> R.string.settings_reading
    SettingsPart.Look -> R.string.settings_page_look
    SettingsPart.You -> R.string.settings_page_you
    SettingsPart.Backup -> R.string.settings_backup
    SettingsPart.About -> R.string.about_title
}

/** «رتّل ١.٠.٢٠٧» in Arabic, the name isolated so English reads it first (design audit, 7 Dec 2026). */
@Composable
private fun versionLine(): String {
    val version = if (dev.rattil.ui.isArabicUi()) BuildConfig.VERSION_NAME.map { if (it in '0'..'9') '\u0660' + (it - '0') else it }.joinToString("") else BuildConfig.VERSION_NAME
    return "\u2068${stringResource(R.string.app_name)}\u2069 $version"
}

/**
 * The first page: the hadith the name comes from, then one row for each page with what it is set
 * to now. Then for someone you love: the share, a few words on Google Play (the Play copy only),
 * and the hadith they are for; last, About.
 */
@Composable
private fun FirstPage(settings: Settings, lastBackup: Long?, playCopy: Boolean, onPart: (SettingsPart) -> Unit) {
    val p = LocalPalette.current
    // The first thing seen (owner, 14 Dec 2026): where the name comes from, «اقرأ، وارتق،
    // ورتّل» (Abu Dawud 1464), at full length, with a rule under it.
    HadithView(Hadith.Ascend, p.ink, p.muted, Modifier.fillMaxWidth().padding(top = 16.dp).testTag("settings-hadith"))
    HorizontalDivider(Modifier.padding(top = 16.dp), thickness = 1.dp, color = p.line)
    Column {
        PageRow(stringResource(R.string.settings_day), daySummary(settings), "settings-row-day") { onPart(SettingsPart.Day) }
        PageRow(stringResource(R.string.settings_reading), readingSummary(settings), "settings-row-reading") { onPart(SettingsPart.Reading) }
        PageRow(
            stringResource(R.string.settings_page_look),
            stringResource(R.string.settings_look_summary, stringResource(settings.look.label()), stringResource(settings.icon.current.label())),
            "settings-row-look",
            trailing = { LookThumbs(settings) },
        ) { onPart(SettingsPart.Look) }
        PageRow(stringResource(R.string.settings_page_you), youSummary(settings), "settings-row-you") { onPart(SettingsPart.You) }
        PageRow(
            stringResource(R.string.settings_backup),
            lastBackup?.let { stamp ->
                val dayFormat = rememberDayFormat()
                stringResource(R.string.backup_last, dayFormat(java.time.Instant.ofEpochMilli(stamp).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()))
            } ?: stringResource(R.string.settings_backup_summary),
            "settings-row-backup",
        ) { onPart(SettingsPart.Backup) }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), thickness = 1.dp, color = p.line)
        val context = LocalContext.current
        val message = stringResource(R.string.invite_message)
        val shareTitle = stringResource(R.string.invite_settings_share)
        IconRow(shareTitle, Icons.Filled.Share, "settings-share") { InviteActions.share(context, message, shareTitle) }
        // Google Play, easy to find (owner, 22 Dec 2026), right under the share; only where Play
        // installed Rattil. Never stars, never Play's in-app review sheet (InviteActions.rate).
        if (playCopy) {
            IconRow(stringResource(R.string.invite_settings_rate), Icons.Filled.Edit, "settings-rate") { InviteActions.rate(context) }
        }
        // For someone you love, Muslim 1893 (owner, 18 Dec 2026), under the share it is for (owner,
        // 22 Dec 2026: it had ended up on About, beside the rate row).
        HadithView(Hadith.Guide, p.ink, p.muted, Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("invite-hadith"))
        HorizontalDivider(Modifier.padding(vertical = 8.dp), thickness = 1.dp, color = p.line)
        PageRow(stringResource(R.string.about_title), versionLine(), "settings-row-about") { onPart(SettingsPart.About) }
    }
}

/** «بعد الظهر والعصر والمغرب والعشاء · القاهرة»: how the day is read, and where. */
@Composable
private fun daySummary(settings: Settings): String {
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    val zone = remember { ZoneId.systemDefault().id }
    val city = Cities.resolve(settings.city, zone).let { if (arabic) it.ar else it.en }
    val how = when (settings.mode) {
        ReadingMode.Prayers -> {
            val chosen = settings.sittingsAfter
            if (chosen.size == Prayer.entries.size) {
                stringResource(R.string.settings_day_all_prayers)
            } else {
                stringResource(R.string.settings_day_after, listed(chosen.map { stringResource(it.nameRes()) }))
            }
        }
        ReadingMode.Once -> stringResource(R.string.mode_once)
        ReadingMode.Times -> stringResource(R.string.mode_times)
    }
    return stringResource(R.string.settings_summary_two, how, city)
}

/** Names joined as each language joins them: «الظهر والعصر», "Dhuhr, Asr and Isha". */
@Composable
private fun listed(names: List<String>): String {
    if (names.size <= 1) return names.firstOrNull().orEmpty()
    var joined = names.first()
    for (i in 1 until names.size - 1) joined = stringResource(R.string.list_join, joined, names[i])
    return stringResource(R.string.list_join_last, joined, names.last())
}

@Composable
private fun readingSummary(settings: Settings): String = stringResource(
    when {
        settings.volumeKeys && settings.pageSound -> R.string.settings_reading_keys_sound
        settings.volumeKeys -> R.string.settings_reading_keys
        settings.pageSound -> R.string.settings_reading_sound
        else -> R.string.settings_reading_plain
    },
)

/** «حسين · العربية»: the name for the letter, if any, and the app's language. */
@Composable
private fun youSummary(settings: Settings): String {
    val context = LocalContext.current
    val tag = remember { AppCompatDelegate.getApplicationLocales().toLanguageTags().ifEmpty { UiLanguage.picked(context) ?: "" }.substringBefore('-') }
    val language = stringResource(
        when (tag) {
            "ar" -> R.string.lang_ar
            "en" -> R.string.lang_en
            else -> R.string.lang_system
        },
    )
    val name = settings.readerName.trim()
    return if (name.isEmpty()) language else stringResource(R.string.settings_summary_two, name.isolated(), language)
}

/** A row that opens a page: its name, what it is set to now, and a chevron. */
@Composable
private fun PageRow(title: String, summary: String?, tag: String, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = p.ink)
            if (summary != null) {
                Spacer(Modifier.height(2.dp))
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = p.muted)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.size(12.dp))
            trailing()
            Spacer(Modifier.size(4.dp))
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.muted)
    }
}

/**
 * A row that does something at once, said in words with its icon at the end: the share (owner,
 * 19 Dec 2026: a share button you can see; one tap opens the phone's share sheet) and Google Play.
 */
@Composable
private fun IconRow(title: String, icon: ImageVector, tag: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = p.ink, modifier = Modifier.weight(1f))
        Spacer(Modifier.size(12.dp))
        Icon(icon, contentDescription = null, tint = p.accent, modifier = Modifier.size(22.dp))
    }
}

/** The page's look and the seal, small, beside the Look row: what it is set to, at a glance. */
@Composable
private fun LookThumbs(settings: Settings) {
    val p = LocalPalette.current
    val swatch = paletteOf(settings.look)
    val shape = RoundedCornerShape(if (p.eink) 2.dp else 6.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(28.dp)
                .clip(shape)
                .background(swatch.background)
                .then(if (settings.look == Look.Auto) Modifier.drawBehind { drawAutoHalf() } else Modifier)
                .border(1.dp, p.line, shape),
        )
        Image(
            painterResource(settings.icon.preview(settings.iconFramedNow)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = if (p.eink) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
            modifier = Modifier.size(28.dp).clip(shape),
        )
    }
}

/**
 * The sitting reminders. Turning them on asks for the notification permission first (Android
 * 13+); if it is refused, they stay off and the row says where to allow it.
 */
@Composable
private fun RemindersRow(on: Boolean, onReminders: (Boolean) -> Unit, once: Boolean = false, under: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        onReminders(granted)
    }
    val context = LocalContext.current
    // Notifications switched off for Rattil in the phone's settings: the reminders cannot come.
    // Looked at again whenever the page comes back and whenever the switch moves (tester, build
    // 218: allowed in the phone's settings, the page still said they could not arrive).
    var shown by remember { mutableStateOf(dev.rattil.notify.SittingReminders.allowed(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        shown = dev.rattil.notify.SittingReminders.allowed(context)
        if (shown) refused = false
        onPauseOrDispose { }
    }
    androidx.compose.runtime.LaunchedEffect(on) {
        shown = dev.rattil.notify.SittingReminders.allowed(context)
        if (shown) refused = false
    }
    val notices = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        shown = dev.rattil.notify.SittingReminders.allowed(context)
        if (shown) refused = false
    }
    fun openNotices() = runCatching {
        notices.launch(
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
    Spacer(Modifier.height(4.dp))
    // Once a day there is one reminder, not one for each sitting (tester, build 218).
    ToggleRow(stringResource(if (once) R.string.settings_reminders_once else R.string.settings_reminders), on) { wanted ->
        val needsAsking = wanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else onReminders(wanted)
    }
    under()
    if (refused && !shown) {
        Text(stringResource(R.string.settings_reminders_refused), style = MaterialTheme.typography.bodyMedium, color = p.muted)
        // The way to the phone's own switch, as when they are off there (tester, build 218).
        ActionRow(stringResource(R.string.settings_reminders_blocked_open)) { openNotices() }
    }

    if (on && !shown) {
        Text(
            stringResource(R.string.settings_reminders_blocked),
            style = MaterialTheme.typography.bodyMedium,
            color = p.muted,
            modifier = Modifier.padding(top = 8.dp).testTag("reminders-blocked"),
        )
        ActionRow(stringResource(R.string.settings_reminders_blocked_open)) { openNotices() }
    }

    // One UI puts apps it thinks idle to sleep, and their reminders with them. While the
    // reminders are on and Rattil is still held back, say so and open its page (Battery is
    // there). Checked again on coming back. No permission: only the phone's own settings.
    val power = remember { context.getSystemService(PowerManager::class.java) }
    fun unrestricted() = power?.isIgnoringBatteryOptimizations(context.packageName) == true
    var free by remember { mutableStateOf(unrestricted()) }
    val battery = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { free = unrestricted() }
    if (on && !free) {
        Text(
            stringResource(R.string.settings_reminders_battery),
            style = MaterialTheme.typography.bodyMedium,
            color = p.muted,
            modifier = Modifier.padding(top = 8.dp),
        )
        ActionRow(stringResource(R.string.settings_reminders_battery_open)) {
            runCatching {
                battery.launch(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            }
        }
    }
}

/** Save everything to a file the user keeps, or bring it back from one. */
@Composable
private fun BackupPanel(
    onExport: (Uri, (Boolean) -> Unit) -> Unit,
    onCheckRestore: (Uri, (dev.rattil.RestorePreview?, Int?) -> Unit) -> Unit,
    onRestore: (dev.rattil.RestorePreview, (Int) -> Unit) -> Unit,
    lastBackup: Long?,
) {
    val p = LocalPalette.current
    var message by remember { mutableStateOf<Int?>(null) }
    // A copy read and checked, waiting for the reader's choice (tester, build 218: the restore
    // erased a sealed Khatma with no word of it). Saving this phone's copy first comes back here.
    var pending by remember { mutableStateOf<dev.rattil.RestorePreview?>(null) }
    var savingFirst by remember { mutableStateOf<dev.rattil.RestorePreview?>(null) }
    var savedFirst by remember { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val waiting = savingFirst
        savingFirst = null
        if (uri != null) {
            onExport(uri) { ok ->
                message = if (ok) R.string.backup_saved else R.string.backup_failed
                if (waiting != null) {
                    savedFirst = ok
                    pending = waiting
                }
            }
        } else if (waiting != null) {
            pending = waiting
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            savedFirst = false
            onCheckRestore(uri) { preview, error ->
                if (preview != null) pending = preview else message = error
            }
        }
    }

    // Its own page now (owner, 19 Dec 2026): the page's title names it, so no heading here.
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(stringResource(R.string.settings_backup_hint), style = MaterialTheme.typography.bodyMedium, color = p.muted)
        if (lastBackup != null) {
            val dayFormat = rememberDayFormat()
            val day = java.time.Instant.ofEpochMilli(lastBackup).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
            Text(
                stringResource(R.string.backup_last, dayFormat(day)),
                style = MaterialTheme.typography.bodyMedium,
                color = p.muted,
                modifier = Modifier.padding(top = 4.dp).testTag("backup-last"),
            )
        }
        ActionRow(stringResource(R.string.backup_export)) { save.launch(KhatmaFile.name(LocalDate.now())) }
        ActionRow(stringResource(R.string.backup_import)) { open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
        message?.let {
            Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = p.accent, modifier = Modifier.padding(top = 8.dp))
        }
    }

    pending?.let { preview ->
        RestoreDialog(
            preview = preview,
            savedFirst = savedFirst,
            onSaveFirst = {
                pending = null
                savingFirst = preview
                save.launch(KhatmaFile.name(LocalDate.now()))
            },
            onRestore = {
                pending = null
                onRestore(preview) { result -> message = result }
            },
            onCancel = { pending = null },
        )
    }
}

/**
 * What restoring the copy would do, said before it is done: the day it was saved, and what on this
 * phone it does not hold (sealed Khatmas and their letters, the place, days read), with this
 * phone's own copy offered first (tester, build 218).
 */
@Composable
internal fun RestoreDialog(
    preview: dev.rattil.RestorePreview,
    savedFirst: Boolean,
    onSaveFirst: () -> Unit,
    onRestore: () -> Unit,
    onCancel: () -> Unit,
) {
    val p = LocalPalette.current
    val loss = preview.loss
    val dayFormat = rememberDayFormat()
    val resources = androidx.compose.ui.platform.LocalContext.current.resources
    val lines = buildList {
        add(preview.savedOn?.let { stringResource(R.string.restore_saved_on, dayFormat(it)) } ?: stringResource(R.string.restore_saved_unknown))
        if (loss.none) {
            add(stringResource(R.string.restore_nothing_lost))
        } else {
            add(stringResource(R.string.restore_replaces))
            if (loss.lostKhatmas > 0) add(resources.getQuantityString(R.plurals.restore_lost_khatmas, loss.lostKhatmas, loss.lostKhatmas))
            if (loss.placeDiffers) {
                val here = loss.herePage
                val copy = loss.copyPage
                add(
                    when {
                        here != null && copy != null -> stringResource(R.string.restore_place, copy, here)
                        here != null -> stringResource(R.string.restore_place_gone, here)
                        else -> stringResource(R.string.restore_place_new, copy ?: 1)
                    },
                )
            }
            if (loss.lostDays > 0) add(resources.getQuantityString(R.plurals.restore_lost_days, loss.lostDays, loss.lostDays))
        }
        if (savedFirst) add(stringResource(R.string.restore_saved_first))
    }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.backup_confirm_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("restore-dialog")) {
                lines.forEachIndexed { i, line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = if (i == 0) 0.dp else 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onRestore, modifier = Modifier.testTag("restore-confirm")) { Text(stringResource(R.string.backup_confirm)) }
        },
        dismissButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (!loss.none && !savedFirst) {
                    TextButton(onClick = onSaveFirst, modifier = Modifier.testTag("restore-save-first")) { Text(stringResource(R.string.restore_save_first)) }
                }
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
            }
        },
        containerColor = p.surface,
        titleContentColor = p.ink,
        textContentColor = p.ink,
    )
}

/** A group of settings: its name, its rows, and a thin rule under it (none after the last). */
@Composable
private fun Section(title: String, last: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        // Clear titles (polish, 13 Dec 2026: small grey ones read as hints): the ink, a size up,
        // headings for TalkBack, and room under them before the first row.
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = p.ink,
            modifier = Modifier.padding(bottom = 12.dp).semantics { heading() },
        )
        content()
        if (!last) HorizontalDivider(Modifier.padding(top = 24.dp), thickness = 1.dp, color = p.line)
    }
}

/** A row that does something when tapped, with a chevron. */
@Composable
private fun ActionRow(label: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = p.ink, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.muted)
    }
}

/**
 * Pictures with a word under each, side by side; with the phone's text made larger (over
 * 115 %), three to a row, so the words keep whole instead of breaking mid-word.
 */
@Composable
private fun <T> ChoiceRows(items: List<T>, item: @Composable (T, Modifier) -> Unit) {
    val perRow = if (LocalDensity.current.fontScale > 1.15f) 3 else items.size
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { item(it, Modifier.weight(1f)) }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LookSwatch(look: Look, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val swatch = paletteOf(look)
    val shape = RoundedCornerShape(if (p.eink) 4.dp else 12.dp)
    Column(modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.8f)
                .clip(shape)
                .background(swatch.background)
                .then(if (look == Look.Auto) Modifier.drawBehind { drawAutoHalf() } else Modifier)
                .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.line, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text("رتّل", color = if (look == Look.Auto) AutoInk else swatch.ink, style = MaterialTheme.typography.titleLarge)
        }
        Text(
            stringResource(look.label()),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) p.ink else p.muted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** One of the seals, as it will sit on the home screen. On E-Ink, in greys like everything else. */
@Composable
private fun IconChoice(icon: AppIcon, framed: Boolean, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(if (p.eink) 4.dp else 12.dp)
    val name = stringResource(icon.label())
    Column(
        modifier
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag("icon-${icon.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .border(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.line, shape)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(icon.preview(framed)),
                contentDescription = null, // the name is written under it
                contentScale = if (framed) ContentScale.Crop else ContentScale.Fit,
                colorFilter = if (p.eink) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (framed) Modifier.clip(RoundedCornerShape(if (p.eink) 2.dp else 9.dp)) else Modifier),
            )
        }
        FitText(
            name,
            MaterialTheme.typography.labelMedium,
            if (selected) p.ink else p.muted,
            modifier = Modifier.padding(top = 6.dp),
            textAlign = TextAlign.Center,
        )
    }
}

// Auto's swatch: Paper above, Night below, split on the diagonal; the name in a middle grey.
private val AutoInk = Color(0xFF8A847A)

fun DrawScope.drawAutoHalf() {
    val night = paletteOf(Look.Night).background
    drawPath(
        Path().apply {
            moveTo(size.width, 0f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        },
        night,
    )
}

fun Look.label(): Int = when (this) {
    Look.Paper -> R.string.look_paper
    Look.Sepia -> R.string.look_sepia
    Look.Night, Look.Amoled -> R.string.look_night
    Look.EInk -> R.string.look_eink
    Look.Auto -> R.string.look_auto
}

/** System / Arabic / English, through AppCompat's per-app language (it restarts the activity). */
@Composable
private fun LanguagePicker() {
    val context = LocalContext.current
    var current by remember { mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags().ifEmpty { UiLanguage.picked(context) ?: "" }) }
    val options = listOf(
        "" to stringResource(R.string.lang_system),
        "ar" to stringResource(R.string.lang_ar),
        "en" to stringResource(R.string.lang_en),
    )
    Segmented(
        labels = options.map { it.second },
        selected = options.indexOfFirst { current.substringBefore('-') == it.first }.coerceAtLeast(0),
        onSelect = { i ->
            val tag = options[i].first
            current = tag
            UiLanguage.choose(context, tag)
        },
    )
}

/** The city prayer times are worked out for; by default the phone's time zone's. */
@Composable
private fun CityRow(chosen: String?, onCity: (String?) -> Unit) {
    val p = LocalPalette.current
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    val zone = remember { ZoneId.systemDefault().id }
    var picking by remember { mutableStateOf(false) }
    val city = Cities.resolve(chosen, zone)
    val name = if (arabic) city.ar else city.en
    // A row like the others (rules §5): its name, its value under it, and a chevron to say it opens.
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button) { picking = true }
            .padding(vertical = 8.dp)
            .testTag("settings-city"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_city), style = MaterialTheme.typography.bodyLarge, color = p.ink)
            Text(
                if (chosen == null) stringResource(R.string.settings_city_auto, name) else name,
                style = MaterialTheme.typography.bodyMedium,
                color = p.muted,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = p.muted)
    }
    if (picking) CityPicker(chosen, onCity) { picking = false }
}

/** The list of cities, the phone's own first; also opened from Home's question. */
@Composable
internal fun CityPicker(chosen: String?, onCity: (String?) -> Unit, onDismiss: () -> Unit) {
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    val zone = remember { ZoneId.systemDefault().id }
    val auto = Cities.defaultFor(zone)
    val p = LocalPalette.current
    // A search above the list (tester 218 #50), by any word of the name, in either language.
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(query) { Cities.matching(query) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_city)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.city_search_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    shape = RoundedCornerShape(if (p.eink) 4.dp else 12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = p.ink,
                        unfocusedTextColor = p.ink,
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.line,
                        cursorColor = p.accent,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("city-search"),
                )
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                if (query.isBlank()) item {
                    CityChoice(stringResource(R.string.settings_city_auto, if (arabic) auto.ar else auto.en), chosen == null) {
                        onCity(null)
                        onDismiss()
                    }
                }
                if (found.isEmpty()) item {
                    Text(
                        stringResource(R.string.city_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.muted,
                        modifier = Modifier.padding(vertical = 12.dp).testTag("city-none"),
                    )
                }
                items(found, key = { it.id }) { c ->
                    CityChoice(if (arabic) c.ar else c.en, c.id == chosen) {
                        onCity(c.id)
                        onDismiss()
                    }
                }
            }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun CityChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        color = if (selected) p.accent else p.ink,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 12.dp),
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            // One switch for TalkBack: the label with its on or off, not the words and then a
            // nameless switch as two stops (accessibility review, 11 Dec 2026).
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = p.ink, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            // The row takes the tap; the switch only shows it.
            onCheckedChange = null,
            // On is a filled track with a tick in the thumb, off an empty one: told apart at a
            // glance in both directions (design audit: "page sound" read as a third state).
            thumbContent = if (checked) {
                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize), tint = p.accent) }
            } else {
                null
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.background,
                checkedTrackColor = p.accent,
                checkedBorderColor = p.accent,
                uncheckedThumbColor = p.muted,
                uncheckedTrackColor = p.background,
                // Off reads as a switch, not a faint smudge: the bars' track colour (about 1.8:1).
                uncheckedBorderColor = p.track,
            ),
        )
    }
}

/**
 * Without sittings, when the one daily reminder comes: after Asr unless a time is chosen.
 * The phone's own time picker, in its 12 or 24 hour clock.
 */
@Composable
private fun ReminderTimeRow(minute: Int?, onMinute: (Int?) -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val time = minute?.let {
        android.text.format.DateFormat.getTimeFormat(context).format(
            java.util.Date(java.time.LocalDate.now().atTime(it / 60, it % 60).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()),
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable {
                dev.rattil.ui.pickTime(context, p.dark, minute ?: (21 * 60), onMinute)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.settings_reminder_time), style = MaterialTheme.typography.bodyLarge, color = p.ink, modifier = Modifier.weight(1f))
        Text(time ?: stringResource(R.string.settings_reminder_after_asr), style = MaterialTheme.typography.bodyMedium, color = p.accent)
    }
    if (minute != null) {
        TextButton(onClick = { onMinute(null) }) {
            Text(stringResource(R.string.settings_reminder_reset), color = p.muted)
        }
    }
}
