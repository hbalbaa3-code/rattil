package dev.rattil.ui.index

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rattil.R
import dev.rattil.data.QuranIndex
import dev.rattil.data.Surah
import dev.rattil.data.SurahSearch
import dev.rattil.ui.OptionChip
import dev.rattil.ui.TopBar
import dev.rattil.ui.rememberNumberFormat
import dev.rattil.ui.theme.LocalPalette

@Composable
fun IndexScreen(index: QuranIndex, currentPage: Int, onOpen: (page: Int) -> Unit, onBack: () -> Unit) {
    var juzTab by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val arabic = LocalConfiguration.current.locales[0]?.language == "ar"
    val currentSurah = index.surahOfPage(currentPage).n
    val currentJuz = index.juzOfPage(currentPage)

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.index), onBack)
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OptionChip(stringResource(R.string.tab_surahs), !juzTab, { juzTab = false }, Modifier.weight(1f))
            OptionChip(stringResource(R.string.tab_juz), juzTab, { juzTab = true }, Modifier.weight(1f))
        }

        if (!juzTab) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.search_surah)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        val surahs = remember(query) { SurahSearch.filter(index.surahs, query) }
        LazyColumn(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            if (juzTab) {
                items(index.juz.size) { i ->
                    val juz = i + 1
                    val page = index.juz[i]
                    val surah = index.surahOfPage(page)
                    IndexRow(
                        number = juz,
                        title = stringResource(R.string.juz_n, juz),
                        subtitle = if (arabic) surah.ar else surah.en,
                        page = page,
                        current = juz == currentJuz,
                        onClick = { onOpen(page) },
                    )
                }
            } else {
                items(surahs, key = Surah::n) { surah ->
                    IndexRow(
                        number = surah.n,
                        title = if (arabic) surah.ar else surah.en,
                        // Isolated (FSI…PDI) so the other script's name does not pull the count across.
                        subtitle = "\u2068" + (if (arabic) surah.en else surah.ar) + "\u2069" + stringResource(R.string.list_separator) +
                            pluralStringResource(R.plurals.verses, surah.ayat, surah.ayat),
                        page = surah.page,
                        current = surah.n == currentSurah,
                        onClick = { onOpen(surah.page) },
                    )
                }
            }
        }
    }
}

@Composable
private fun IndexRow(number: Int, title: String, subtitle: String, page: Int, current: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val formatNumber = rememberNumberFormat()
    Column(Modifier.clickable(onClick = onClick)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .then(
                        if (current) Modifier.background(p.accent, CircleShape)
                        else Modifier.border(1.dp, p.line, CircleShape),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    formatNumber(number),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (current) p.background else p.muted,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 32.sp), color = p.ink)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.muted)
            }
            Text(formatNumber(page), style = MaterialTheme.typography.labelLarge, color = p.muted)
            Box(Modifier.width(4.dp))
        }
        HorizontalDivider(color = p.line.copy(alpha = if (p.eink) 1f else 0.6f), modifier = Modifier.padding(horizontal = 20.dp))
    }
}
