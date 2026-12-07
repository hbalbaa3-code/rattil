package dev.rattil.ui.intro

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import dev.rattil.R
import dev.rattil.data.LoadedPage
import dev.rattil.data.MushafData
import dev.rattil.data.QuranIndex
import dev.rattil.ui.MushafText
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.SecondaryButton
import dev.rattil.ui.paperGrain
import dev.rattil.ui.reader.MushafCanvas
import dev.rattil.ui.reader.PAGE_MARGIN
import dev.rattil.ui.reader.PAGE_MARGIN_Y
import dev.rattil.ui.reader.overMargins
import dev.rattil.ui.rememberGrain
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette
import dev.rattil.ui.theme.Naskh
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * The very first launch (owner, 7 Dec 2026, "read at once, plan after"): the Mushaf opens on its
 * first page at once, drawn from the pages shipped inside the app while the rest comes down, and
 * a quiet sheet under it asks «أتجعلها ختمة؟». Yes: the introduction's questions. Read now: the
 * reader on page 1, the plan left for later (Home offers it). Nothing is laid over the page.
 */
@Composable
fun FirstPageScreen(
    mushaf: MushafData,
    index: QuranIndex,
    status: MushafData.Status,
    onDownload: () -> Unit,
    onPlan: () -> Unit,
    onRead: () -> Unit,
) {
    val p = LocalPalette.current
    // A phone in neither language: Arabic, the app's own, as the introduction does.
    LaunchedEffect(Unit) {
        val phone = android.content.res.Resources.getSystem().configuration.locales[0]?.language
        if (AppCompatDelegate.getApplicationLocales().isEmpty && phone != "ar" && phone != "en") {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar"))
        }
    }
    // The rest of the Mushaf starts coming down at once; no network yet: tried again quietly.
    LaunchedEffect(Unit) { onDownload() }
    LaunchedEffect(status) {
        if ((status as? MushafData.Status.Failed)?.reason == MushafData.Reason.Network) {
            delay(10_000)
            onDownload()
        }
    }
    val page by produceState<LoadedPage?>(null) {
        value = try {
            mushaf.load(1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
    val grain = if (p.grain) rememberGrain() else null
    val surah = index.surah(1)
    val arabic = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language == "ar"
    Column(
        Modifier
            .fillMaxSize()
            .paperGrain(grain)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("first-page"),
    ) {
        // The page as the reader shows it: its furniture (always Arabic), then the Fatiha.
        val furniture = TextStyle(fontFamily = Naskh, fontSize = 16.sp, lineHeight = 26.sp)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = PAGE_MARGIN + 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(MushafText.surahTitle(surah.ar), style = furniture, color = p.muted)
            Text(MushafText.juzTitle(1), style = furniture, color = p.muted)
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = PAGE_MARGIN, vertical = PAGE_MARGIN_Y),
            contentAlignment = Alignment.Center,
        ) {
            val spoken = stringResource(R.string.a11y_page, 1, if (arabic) surah.ar else surah.en)
            page?.let {
                MushafCanvas(
                    loaded = it,
                    palette = p,
                    surahTitle = { n -> MushafText.surahTitle(index.surah(n).ar) },
                    margin = PAGE_MARGIN,
                    marginY = PAGE_MARGIN_Y,
                    modifier = Modifier
                        .fillMaxSize()
                        .overMargins(PAGE_MARGIN, PAGE_MARGIN_Y)
                        .testTag("first-page-mushaf")
                        .semantics { contentDescription = spoken },
                )
            }
        }
        // The sheet, under the page and never over its words.
        val shape = RoundedCornerShape(topStart = if (p.eink) 0.dp else 16.dp, topEnd = if (p.eink) 0.dp else 16.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (p.eink) Modifier else Modifier.shadow(12.dp, shape))
                .clip(shape)
                .background(p.background)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("first-sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.first_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Naskh),
                color = p.ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.first_body), style = MaterialTheme.typography.bodyLarge, color = p.ink)
            DownloadLine(status)
            PrimaryButton(stringResource(R.string.first_plan), onPlan, Modifier.fillMaxWidth().testTag("first-plan"))
            SecondaryButton(stringResource(R.string.first_read), onRead, Modifier.fillMaxWidth().testTag("first-read"))
        }
    }
}

/** While the rest of the Mushaf comes down: a thin bar and its share, quietly. */
@Composable
private fun DownloadLine(status: MushafData.Status) {
    val p = LocalPalette.current
    val digits = rememberNumberFormat()
    val d = (status as? MushafData.Status.Downloading)?.takeIf { it.total > 0 && it.done > 0 } ?: return
    val share = (d.done * 100 / d.total).toInt().coerceIn(0, 100)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("first-download")) {
        Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.track)) {
            Box(Modifier.fillMaxWidth(share / 100f).fillMaxHeight().background(if (p.eink) p.ink else p.accent))
        }
        Text(
            stringResource(R.string.intro_mushaf_coming, digits(share)),
            style = MaterialTheme.typography.bodySmall,
            color = p.muted,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
