package dev.rattil.ui.settings

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.rattil.R
import dev.rattil.meaning.Meaning
import dev.rattil.ui.TopBar
import dev.rattil.ui.theme.LocalPalette

/** One credit: what it is, whose it is, under which terms; some with their full licence text. */
private class Credit(val title: Int, val body: Int, val licenceFile: String? = null)

private val credits = listOf(
    Credit(R.string.credit_fonts_title, R.string.credit_fonts_body),
    Credit(R.string.credit_layout_title, R.string.credit_layout_body, "licences/ISC.txt"),
    Credit(R.string.credit_search_title, R.string.credit_search_body, "licences/Tanzil.txt"),
    Credit(R.string.credit_quarters_title, R.string.credit_quarters_body, "licences/MIT-quran-meta.txt"),
    Credit(R.string.credit_hadith_title, R.string.credit_hadith_body),
    Credit(R.string.credit_amiri_title, R.string.credit_amiri_body, "licences/OFL-1.1.txt"),
    Credit(R.string.credit_icon_title, R.string.credit_icon_body),
    Credit(R.string.credit_libraries_title, R.string.credit_libraries_body, "licences/Apache-2.0.txt"),
)

/** Everything Rattil is made with, credited, with the terms it is used under. */
@Composable
fun LicencesScreen(onBack: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().testTag("licences")) {
        TopBar(stringResource(R.string.licences_title), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // The ayah meaning's credit, only in builds that carry it (see meaning/README.md).
            val context = LocalContext.current
            val shown = remember {
                if (Meaning.enabled(context.assets)) credits.take(1) + Credit(R.string.credit_meaning_title, R.string.credit_meaning_body) + credits.drop(1) else credits
            }
            shown.forEach { credit ->
                CreditItem(credit)
                HorizontalDivider(color = p.line)
            }
        }
    }
}

@Composable
private fun CreditItem(credit: Credit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (credit.licenceFile != null) Modifier.clickable { open = !open } else Modifier)
            .padding(vertical = 16.dp),
    ) {
        Text(stringResource(credit.title), style = MaterialTheme.typography.titleMedium, color = p.ink)
        Text(stringResource(credit.body), style = MaterialTheme.typography.bodySmall, color = p.muted, modifier = Modifier.padding(top = 4.dp))
        if (credit.licenceFile != null) {
            Text(
                stringResource(if (open) R.string.licence_hide else R.string.licence_show),
                style = MaterialTheme.typography.labelLarge,
                color = p.accent,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (open) {
                val text = remember(credit.licenceFile) {
                    runCatching { context.assets.open(credit.licenceFile).bufferedReader().readText() }.getOrDefault("")
                }
                // Quoted as written (in English): in its own direction in the Arabic app too, its
                // brackets, full stops and numbers where they belong (owner, build 216). Left to
                // right throughout: its rules and numbered lines, which have no letter to go by,
                // went to the right in the Arabic app (tester 218 #64).
                Text(text, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Left), color = p.ink, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("licence-text"))
            }
        }
    }
}
