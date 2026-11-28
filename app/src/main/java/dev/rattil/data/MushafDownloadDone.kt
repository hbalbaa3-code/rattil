package dev.rattil.data

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.rattil.RattilApp
import dev.rattil.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The Mushaf finished downloading, perhaps with Rattil closed: check and unpack it now, so
 * the pages are ready the next time it opens, and let the widgets show the words.
 */
class MushafDownloadDone : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val mushaf = (context.applicationContext as RattilApp).container.mushaf
        // Only our own download: nothing else starts or resumes one from here.
        if (!mushaf.owns(intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1))) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                mushaf.download() // follows the finished download into install
                // Well inside the time Android gives a background receiver.
                if (withTimeoutOrNull(50_000) { mushaf.settle() } == MushafData.Status.Ready) {
                    Widgets.refresh(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
