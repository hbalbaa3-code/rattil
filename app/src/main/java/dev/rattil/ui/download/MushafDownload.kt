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
import dev.rattil.data.MushafData.UpdateProgress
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
                Spacer(Modifier.height(12.dp))
                // The intro has already made the Khatma and asked the name: nothing to suggest here.
                // Without a network, said so: it goes on by itself once online (tester, build 218).
                Text(
                    stringResource(if (status.offline) R.string.download_offline else R.string.download_keep_open),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status.offline) p.ink else p.muted,
                    modifier = Modifier.testTag("download-line"),
                )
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

/**
 * One quiet line while a large update of the Mushaf comes down (a small one shows nothing). The pages
 * keep being read all the while; there is nothing to press and nothing to wait for.
 */
@Composable
fun MushafUpdateLine(progress: UpdateProgress, modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.mushaf_updating, (progress.done / MB).toInt(), (progress.total / MB).toInt()),
        style = MaterialTheme.typography.bodySmall,
        color = LocalPalette.current.muted,
        modifier = modifier.testTag(TAG_UPDATE),
    )
}

/** Shown in place of the reader until the Mushaf is downloaded; the reader opens by itself after. */
@Composable
fun DownloadScreen(status: Status, onDownload: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.mushaf), onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MushafDownloadPanel(status, onDownload)
        }
    }
}

const val TAG_PANEL = "mushaf-download-panel"
const val TAG_BUTTON = "mushaf-download"
const val TAG_UPDATE = "mushaf-update"
