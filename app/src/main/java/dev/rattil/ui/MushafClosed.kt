package dev.rattil.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.rattil.R
import dev.rattil.data.MushafData
import dev.rattil.ui.theme.LocalPalette

/**
 * The Mushaf did not pass its checks on this phone (MushafData): it stays closed, and this says why
 * and what to do. The Khatma and everything else stay as they are.
 */
@Composable
fun MushafClosedPanel(status: MushafData.Status, modifier: Modifier = Modifier) {
    val reason = (status as? MushafData.Status.Failed)?.reason ?: return
    val p = LocalPalette.current
    Panel(modifier.testTag(TAG_CLOSED)) {
        Text(stringResource(R.string.closed_title), style = MaterialTheme.typography.titleLarge, color = p.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(if (reason == MushafData.Reason.Files) R.string.closed_files else R.string.closed_drawing),
            style = MaterialTheme.typography.bodyMedium,
            color = p.ink,
        )
    }
}

/** In place of the reader while the Mushaf is closed. */
@Composable
fun MushafClosedScreen(status: MushafData.Status, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.mushaf), onBack)
        MushafClosedPanel(status, Modifier.padding(16.dp))
    }
}

const val TAG_CLOSED = "mushaf-closed"
