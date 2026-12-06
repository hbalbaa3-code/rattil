package dev.rattil.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first

/**
 * What is left of the weekly folder copy (builds 133 to 157), retired in build 158: Android's own
 * backup carries the Khatma to the cloud and to a new phone (owner: nobody copies files by hand).
 * On a phone that had it on, its weekly work is cancelled, the folder's grant given back and the
 * folder forgotten. The copies already in the folder stay; they are the reader's files.
 */
object AutoBackup {
    private const val WORK = "auto-backup"
    private const val NOW = "auto-backup-now"

    suspend fun retire(context: Context, store: AppStore) {
        val folder = store.state.first().settings.autoBackupFolder ?: return
        WorkManager.getInstance(context).run {
            cancelUniqueWork(WORK)
            cancelUniqueWork(NOW)
        }
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(folder), flags) }
        store.update { it.copy(settings = it.settings.copy(autoBackupFolder = null)) }
    }
}
