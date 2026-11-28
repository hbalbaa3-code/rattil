package dev.rattil.ui.download

import androidx.compose.foundation.layout.Arrangement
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
import dev.rattil.data.MushafData.Reason
import dev.rattil.data.MushafData.Status
import dev.rattil.ui.InkBar
import dev.rattil.ui.Panel
import dev.rattil.ui.PrimaryButton
import dev.rattil.ui.TopBar
import dev.rattil.ui.theme.LocalPalette

private const val MB = 1_000_000L

/** The one-time Mushaf download: offer, progress, unpacking, or what went wrong. */
@Composable
fun MushafDownloadPanel(status: Status, onDownload: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Panel(modifier.testTag(TAG_PANEL)) {
        Text(stringResource(R.string.download_title), style = MaterialTheme.typography.titleLarge, color = p.ink)
        Spacer(Modifier.height(6.dp))
        when (status) {
            Status.Missing, Status.Ready -> {
                Text(stringResource(R.string.download_body), style = MaterialTheme.typography.bodyMedium, color = p.muted)
                Spacer(Modifier.height(16.dp))
                PrimaryButton(stringResource(R.string.download_button), onDownload, Modifier.testTag(TAG_BUTTON))
            }
            is Status.Downloading -> {
                val known = status.total > 0
                Text(
                    if (known) {
                        stringResource(R.string.download_progress, (status.done / MB).toInt(), (status.total / MB).toInt())
                    } else {
                        stringResource(R.string.download_connecting)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = p.ink,
                )
                Spacer(Modifier.height(12.dp))
                InkBar(if (known) status.done / status.total.toFloat() else 0f)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.download_keep_open), style = MaterialTheme.typography.bodySmall, color = p.muted)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.download_meanwhile), style = MaterialTheme.typography.bodySmall, color = p.muted)
            }
            Status.Installing -> {
                Text(stringResource(R.string.download_installing), style = MaterialTheme.typography.titleMedium, color = p.ink)
                Spacer(Modifier.height(12.dp))
                InkBar(1f)
            }
            is Status.Failed -> {
                Text(
                    stringResource(
                        when (status.reason) {
                            Reason.Network -> R.string.download_failed_network
                            Reason.Storage -> R.string.download_failed_storage
                            Reason.Corrupt -> R.string.download_failed_corrupt
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.ink,
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(stringResource(R.string.download_retry), onDownload, Modifier.testTag(TAG_BUTTON))
            }
        }
    }
}

/** Shown in place of the reader until the Mushaf is downloaded; the reader opens by itself after. */
@Composable
fun DownloadScreen(status: Status, onDownload: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.mushaf), onBack)
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MushafDownloadPanel(status, onDownload)
        }
    }
}

const val TAG_PANEL = "mushaf-download-panel"
const val TAG_BUTTON = "mushaf-download"
