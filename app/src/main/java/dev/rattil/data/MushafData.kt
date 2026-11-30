package dev.rattil.data

import android.app.DownloadManager
import android.content.Context
import androidx.annotation.VisibleForTesting
import android.net.Uri
import android.graphics.Typeface
import android.util.LruCache
import dev.rattil.BuildConfig
import dev.rattil.R
import dev.rattil.model.AyahSpan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.URL

/** A page with the fonts it is drawn in. */
class LoadedPage(val page: MushafPage, val font: Typeface, val basmala: Typeface)

/**
 * The Mushaf: 604 QPC V2 page fonts and page layouts, downloaded once from the public
 * rattil-data release into the app's own storage (files/mushaf/vN), like a game's data.
 *
 * Android's own download service fetches it, so it goes on with Rattil closed and resumes by
 * itself after a lost connection, with the system's progress notification; it needs no
 * permission. Once it is in, the archive is checked against the release's SHA-256 and
 * unpacked all-or-nothing, so a half-finished download can never be read as a Mushaf. That
 * happens when the download completes ([MushafDownloadDone]) or the next time Rattil opens.
 */
class MushafData(private val context: Context) {

    sealed interface Status {
        data object Missing : Status
        data class Downloading(val done: Long, val total: Long) : Status
        data object Installing : Status
        data object Ready : Status
        data class Failed(val reason: Reason) : Status
    }

    enum class Reason { Network, Storage, Corrupt }

    private val version = BuildConfig.MUSHAF_DATA_VERSION
    private val root = File(context.filesDir, "mushaf")
    private val dir = File(root, "v$version")
    private val zipName = "mushaf-v$version.zip"
    private val downloads = context.getSystemService(DownloadManager::class.java)
    private val prefs = context.getSharedPreferences("mushaf-download", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    /**
     * Installed from Google Play, the Mushaf comes with the app: the `mushaf` install-time asset
     * pack, read straight from the app's assets (`mushaf/vN/…`), with nothing to download. The
     * APK on GitHub has no pack and downloads it as before.
     */
    private val pack = "mushaf/v$version"
    val bundled: Boolean = runCatching { context.assets.open("$pack/pages/001.json").close() }.isSuccess

    private val state = MutableStateFlow(if (bundled || File(dir, MushafInstaller.MARKER).isFile) Status.Ready else Status.Missing)
    val status: StateFlow<Status> = state.asStateFlow()

    init {
        if (bundled) {
            // A copy downloaded by a GitHub build is no longer needed.
            scope.launch { if (root.exists()) root.deleteRecursively() }
        } else if (state.value != Status.Ready && prefs.contains(KEY_ID)) {
            // A download started earlier, perhaps finished while Rattil was closed: pick it up.
            download()
        }
    }

    /** For the test bot's tour only: shows the download panel in [status] (the files stay). */
    @VisibleForTesting
    fun showForTour(status: Status) {
        state.value = status
    }

    /** Starts the download, or follows the one already running, unless the Mushaf is in. */
    @Synchronized
    fun download() {
        if (bundled || job?.isActive == true || state.value == Status.Ready) return
        state.value = Status.Downloading(0, 0)
        job = scope.launch {
            state.value = try {
                fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                Status.Failed(Reason.Network)
            } catch (_: Exception) {
                // A malformed manifest or archive: start over on retry.
                forget()
                Status.Failed(Reason.Corrupt)
            }
        }
    }

    /** Whether [id] is the download Rattil started (the completion broadcast says which one finished). */
    fun owns(id: Long): Boolean = id >= 0 && prefs.getLong(KEY_ID, -1) == id

    /** Waits until the download is over (in, or failed), for the download-complete receiver. */
    suspend fun settle(): Status {
        job?.join()
        return state.value
    }

    private suspend fun fetch(): Status {
        root.mkdirs()
        File(root, "$zipName.part").delete() // from versions that downloaded it themselves
        var id = prefs.getLong(KEY_ID, -1)
        if (id >= 0 && query(id).let { it == null || it.status == DownloadManager.STATUS_FAILED }) {
            forget()
            id = -1
        }
        if (id < 0) {
            // The intro starts this at the first launch, often before the phone's network is up:
            // a few tries, further apart, before it is called a network failure.
            var text: String? = null
            for (wait in longArrayOf(3_000, 6_000, 12_000, 0)) {
                try {
                    text = URL(BuildConfig.MUSHAF_DATA_URL + "mushaf-v$version.json").openConnection().run {
                        connectTimeout = 20_000
                        readTimeout = 30_000
                        getInputStream().use { it.readBytes().decodeToString() }
                    }
                    break
                } catch (e: IOException) {
                    if (wait == 0L) throw e
                    delay(wait)
                }
            }
            text!!
            val manifest = DataManifest.parse(text)
            // Not the data this build was made for: never download it.
            if (!MushafInstaller.trusted(manifest, version, BuildConfig.MUSHAF_DATA_SHA256)) return Status.Failed(Reason.Corrupt)
            val external = context.getExternalFilesDir(null) ?: return Status.Failed(Reason.Storage)
            if (external.usableSpace < manifest.size + SPARE_BYTES || root.usableSpace < manifest.unpacked + SPARE_BYTES) {
                return Status.Failed(Reason.Storage)
            }
            File(external, zipName).delete()
            val request = DownloadManager.Request(Uri.parse(BuildConfig.MUSHAF_DATA_URL + zipName))
                .setTitle(context.getString(R.string.download_notification))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(context, null, zipName)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
            id = downloads.enqueue(request)
            prefs.edit().putLong(KEY_ID, id).putString(KEY_MANIFEST, text).apply()
        }

        while (true) {
            val now = query(id) ?: run {
                // Cancelled from the notification.
                forget()
                return Status.Failed(Reason.Network)
            }
            when (now.status) {
                DownloadManager.STATUS_SUCCESSFUL -> return install(id)
                DownloadManager.STATUS_FAILED -> {
                    forget()
                    return Status.Failed(
                        if (now.reason == DownloadManager.ERROR_INSUFFICIENT_SPACE) Reason.Storage else Reason.Network,
                    )
                }
                else -> state.value = Status.Downloading(now.done, now.total.coerceAtLeast(0))
            }
            delay(700)
        }
    }

    private fun install(id: Long): Status {
        state.value = Status.Installing
        val manifest = DataManifest.parse(prefs.getString(KEY_MANIFEST, null) ?: throw IOException("no manifest"))
        // Where DownloadManager actually wrote it: when a halted first try left a file behind, a
        // retry writes "mushaf-vN-1.zip" beside it (seen on a fresh phone in the bot, build 103).
        val written = downloads.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)) else null
        }?.let { Uri.parse(it).path }?.let(::File)?.takeIf { it.isFile }
        val zip = written ?: File(context.getExternalFilesDir(null), zipName)
        // Leftovers of earlier tries are never read; they go with this one.
        context.getExternalFilesDir(null)?.listFiles { f -> f.name.startsWith("mushaf-v") && f.name.endsWith(".zip") && f != zip }
            ?.forEach { it.delete() }
        val ok = try {
            zip.length() == manifest.size &&
                MushafInstaller.trusted(manifest, version, BuildConfig.MUSHAF_DATA_SHA256) &&
                MushafInstaller.sha256(zip) == BuildConfig.MUSHAF_DATA_SHA256 &&
                MushafInstaller.install(zip, manifest, dir)
        } catch (e: IOException) {
            // Unpacking stopped part way. Its half-written files go either way.
            File(dir.parentFile, dir.name + ".tmp").deleteRecursively()
            val full = e.message?.contains("ENOSPC") == true || root.usableSpace < manifest.unpacked + SPARE_BYTES
            // Anything else may pass (the phone was busy): the zip stays for the next try, which
            // is told as before.
            if (!full) throw e
            // A full phone: say so, not "check the connection", and start clean next time.
            zip.delete()
            downloads.remove(id)
            prefs.edit().clear().apply()
            return Status.Failed(Reason.Storage)
        }
        zip.delete()
        downloads.remove(id)
        prefs.edit().clear().apply()
        if (!ok) return Status.Failed(Reason.Corrupt)
        // Older data versions are no longer needed.
        root.listFiles()?.filter { it.isDirectory && it != dir }?.forEach { it.deleteRecursively() }
        return Status.Ready
    }

    private class Progress(val status: Int, val reason: Int, val done: Long, val total: Long)

    private fun query(id: Long): Progress? =
        downloads.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (!c.moveToFirst()) return@use null
            Progress(
                status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)),
                done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
            )
        }

    private fun forget() {
        val id = prefs.getLong(KEY_ID, -1)
        if (id >= 0) downloads.remove(id)
        prefs.edit().clear().apply()
    }

    // ---- Reading pages (only once Ready).

    private val pages = LruCache<Int, MushafPage>(24)
    private val fonts = LruCache<Int, Typeface>(12)
    private val basmala: Typeface by lazy {
        if (bundled) Typeface.createFromAsset(context.assets, "$pack/fonts/bsml.ttf") else Typeface.createFromFile(File(dir, "fonts/bsml.ttf"))
    }

    suspend fun load(number: Int): LoadedPage = withContext(Dispatchers.IO) {
        LoadedPage(page(number), font(number), basmala)
    }

    /** The font of one Mushaf page, for drawing a few of its words outside the reader. */
    suspend fun typeface(number: Int): Typeface = withContext(Dispatchers.IO) { font(number) }

    /** An ayah's glyph tokens, span by span, each with its page's font (search results). */
    suspend fun ayah(spans: List<AyahSpan>): List<Pair<Typeface, List<String>>> = withContext(Dispatchers.IO) {
        spans.map { s ->
            val tokens = (page(s.page).lines.getOrNull(s.line) as? MushafLine.Text)?.tokens.orEmpty()
            font(s.page) to tokens.subList(s.first.coerceAtMost(tokens.size), (s.last + 1).coerceAtMost(tokens.size))
        }
    }

    /** The words of the first line of verses on a page. */
    suspend fun firstLine(number: Int): List<String> = withContext(Dispatchers.IO) {
        page(number).lines.firstNotNullOfOrNull { (it as? MushafLine.Text)?.tokens }.orEmpty()
    }

    private fun page(number: Int): MushafPage = pages[number] ?: run {
        val text = if (bundled) {
            context.assets.open("$pack/pages/${pad(number)}.json").use { it.readBytes().decodeToString() }
        } else {
            File(dir, "pages/${pad(number)}.json").readText()
        }
        MushafPageParser.parse(number, text).also { pages.put(number, it) }
    }

    private fun font(number: Int): Typeface = fonts[number] ?: run {
        if (bundled) return@run Typeface.createFromAsset(context.assets, "$pack/fonts/p${pad(number)}.ttf")
        val file = File(dir, "fonts/p${pad(number)}.ttf")
        // Page 574 (the app's name and its verse) also ships inside the app, unmodified, so
        // the name and the introduction are drawn from the Mushaf before the download.
        if (!file.isFile && number == BUNDLED_PAGE) {
            Typeface.createFromAsset(context.assets, "fonts/p574.ttf")
        } else {
            Typeface.createFromFile(file)
        }
    }.also { fonts.put(number, it) }

    // Not String.format: in Arabic that would write Arabic-Indic digits into the file name.
    private fun pad(number: Int) = number.toString().padStart(3, '0')

    private companion object {
        const val SPARE_BYTES = 50L * 1024 * 1024
        const val BUNDLED_PAGE = 574
        const val KEY_ID = "id"
        const val KEY_MANIFEST = "manifest"
    }
}
