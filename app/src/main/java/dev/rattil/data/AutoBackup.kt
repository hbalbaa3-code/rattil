package dev.rattil.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.rattil.RattilApp
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * The weekly copy: the same backup file as Settings → Backup makes, written once a week into a
 * folder the reader chose (Android's folder picker grants Rattil that folder and nothing else).
 * Only its own copies are ever removed, the oldest first, so a few weeks are always kept; a
 * backup the reader saved by hand in the same folder is never touched.
 */
object AutoBackup {
    private const val WORK = "auto-backup"
    private const val NOW = "auto-backup-now"
    private const val PREFIX = "rattil-auto-"
    private const val KEEP = 4
    const val LAST = "lastAutoBackup"

    /** The weekly work for [folder], or none. [now]: a first copy straight away. */
    fun schedule(context: Context, folder: String?, now: Boolean = false) {
        val work = WorkManager.getInstance(context)
        if (folder == null) {
            work.cancelUniqueWork(WORK)
            return
        }
        work.enqueueUniquePeriodicWork(
            WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<Worker>(7, TimeUnit.DAYS).build(),
        )
        if (now) work.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<Worker>().build())
    }

    /** The file name of the copy made on [day]: rattil-auto-2026-11-30.json (ISO digits). */
    fun name(day: LocalDate): String = "$PREFIX$day.json"

    /** Which of [names] are this feature's own copies to remove, keeping the newest [keep]. */
    fun stale(names: List<String>, keep: Int = KEEP): List<String> =
        names.filter { Regex("""${Regex.escape(PREFIX)}\d{4}-\d{2}-\d{2}\.json""").matches(it) }
            .sortedDescending()
            .drop(keep)

    /** What a folder's name is to the reader: its last part ("Documents/Rattil" → "Rattil"). */
    fun folderName(folder: String): String = runCatching {
        DocumentsContract.getTreeDocumentId(Uri.parse(folder)).substringAfter(':').trimEnd('/').substringAfterLast('/')
            .ifEmpty { DocumentsContract.getTreeDocumentId(Uri.parse(folder)).substringBefore(':') }
    }.getOrDefault(folder)

    /** Writes this week's copy into [folder] and removes the oldest ones. False if it could not. */
    suspend fun copy(context: Context, folder: String): Boolean = runCatching {
        val state = (context.applicationContext as RattilApp).container.store.state.first()
        val text = KhatmaFile.write(state)
        val tree = Uri.parse(folder)
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val existing = mutableMapOf<String, Uri>()
        resolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { c ->
            while (c.moveToNext()) existing[c.getString(1)] = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
        }
        val name = name(LocalDate.now())
        val target = existing[name]
            ?: DocumentsContract.createDocument(resolver, parent, "application/json", name)
            ?: error("could not create $name")
        resolver.openOutputStream(target, "wt")!!.use { it.write(text.encodeToByteArray()) }
        for (old in stale(existing.keys.toList() + name)) {
            existing[old]?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
        }
        context.getSharedPreferences("session", Context.MODE_PRIVATE).edit().putLong(LAST, System.currentTimeMillis()).apply()
        true
    }.getOrDefault(false)

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val folder = (applicationContext as RattilApp).container.store.state.first().settings.autoBackupFolder
                ?: return Result.success()
            // A folder that went away (or a card taken out) is tried again later, not forever.
            return if (copy(applicationContext, folder) || runAttemptCount >= 2) Result.success() else Result.retry()
        }
    }
}
