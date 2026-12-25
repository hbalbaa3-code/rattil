package dev.rattil.data

import android.app.DownloadManager
import android.content.Context
import androidx.annotation.VisibleForTesting
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.graphics.Typeface
import android.util.LruCache
import dev.rattil.BuildConfig
import dev.rattil.R
import dev.rattil.ui.uiResources
import dev.rattil.model.AyahSpan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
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
 *
 * A later data version is not downloaded whole again: [MushafUpdater] compares the new release's
 * file manifest with the files here and fetches only what changed, into a folder beside the one
 * being read, which is replaced only once every file in it is verified. The Mushaf already on the
 * phone is read all the while, and until the next start.
 */
class MushafData(private val context: Context) {

    sealed interface Status {
        data object Missing : Status
        /** [offline]: Android holds the download until the phone is online again (tester, build 218). */
        data class Downloading(val done: Long, val total: Long, val offline: Boolean = false) : Status
        data object Installing : Status
        data object Ready : Status
        data class Failed(val reason: Reason) : Status
    }

    enum class Reason { Network, Storage, Corrupt }

    private val version = BuildConfig.MUSHAF_DATA_VERSION
    private val root = File(context.filesDir, "mushaf")

    /** Where this build's data goes: `v<version>`. */
    private val target = File(root, "v$version")

    /**
     * What is read: [target] once whole, else the newest older whole folder, so a Mushaf already
     * here keeps working while a newer one is fetched, and an app update never asks for the
     * download again. Changes only when a first install finishes.
     */
    @Volatile
    private var dir: File = MushafFolders.readable(root, version) ?: target
    private val zipName = "mushaf-v$version.zip"

    /**
     * Installed from Google Play, the Mushaf comes inside the app (owner, 7 Dec 2026): since build
     * 177 in the base module's own assets (`mushaf/vN/…`, stored uncompressed, byte for byte the
     * pinned release), whole on the phone when Play's install ends; in builds 173–176 it was an
     * install-time pack, which Play sent whole with every update. Nothing is downloaded or updated
     * in the app then. The APK on GitHub has no Mushaf and downloads as before. A copy downloaded
     * earlier is left where it is while Play's update size is measured.
     */
    private val pack = "mushaf/v$version"
    val bundled: Boolean = runCatching {
        for (f in listOf("pages/001.json", "pages/604.json", "fonts/p001.ttf", "fonts/p604.ttf", "fonts/bsml.ttf")) {
            context.assets.open("$pack/$f").close()
        }
    }.isSuccess
    private val downloads = context.getSystemService(DownloadManager::class.java)
    private val prefs = context.getSharedPreferences("mushaf-download", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    // A GitHub install downloads the Mushaf here once; a Play install has it in its assets.
    private val state = MutableStateFlow(if (bundled || MushafFolders.isComplete(dir)) Status.Ready else Status.Missing)
    val status: StateFlow<Status> = state.asStateFlow()

    /** How far a large update has come; null otherwise (a small one is silent). */
    class UpdateProgress(val done: Long, val total: Long)

    private val updateState = MutableStateFlow<UpdateProgress?>(null)
    val updating: StateFlow<UpdateProgress?> = updateState.asStateFlow()
    private val updatePrefs = context.getSharedPreferences("mushaf-update", Context.MODE_PRIVATE)
    private var updateJob: Job? = null

    init {
        if (!bundled && state.value != Status.Ready && prefs.contains(KEY_ID)) {
            // A download started earlier, perhaps finished while Rattil was closed: pick it up.
            download()
        }
    }

    /** For the test bot's tour only: shows the download panel in [status] (the files stay). */
    @VisibleForTesting
    fun showForTour(status: Status) {
        state.value = status
    }

    /**
     * Starts the download, or follows the one already running, unless the Mushaf is in.
     * [automatic]: started by the app itself (the intro), not by the reader's tap. Then, on mobile
     * data (a metered network), about 110 MB is not taken unasked (audit of build 205): nothing
     * starts, and Home's panel offers the download with its size and "Wi-Fi is best". A download
     * already under way is always followed. Only the GitHub copy downloads; Play's carries it.
     */
    @Synchronized
    fun download(automatic: Boolean = false) {
        if (bundled || job?.isActive == true || state.value == Status.Ready) return
        if (automatic && prefs.getLong(KEY_ID, -1) < 0 && onMobileData()) {
            state.value = Status.Missing
            return
        }
        state.value = Status.Downloading(0, 0)
        job = scope.launch {
            var tries = 0
            var waited = false
            while (true) {
                refused = false
                val result = try {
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
                // A file that came down damaged is fetched once more, quietly, before the reader
                // hears of it (a bot run met one, build 152); data this build was not made for
                // ([refused]) would only come down the same, so it is told at once.
                if (result == Status.Failed(Reason.Corrupt) && !refused && tries++ < CORRUPT_RETRIES) {
                    forget()
                    state.value = Status.Downloading(0, 0)
                    continue
                }
                // Begun with no network at all: it goes on by itself once the phone is online,
                // once, without waiting for "Try again" (tester, build 218).
                if (result == Status.Failed(Reason.Network) && !waited && !online()) {
                    waited = true
                    state.value = Status.Downloading(0, 0, offline = true)
                    awaitNetwork()
                    state.value = Status.Downloading(0, 0)
                    continue
                }
                state.value = result
                break
            }
        }
    }

    /** The phone has a network that reaches the internet. */
    private fun online(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = connectivity.activeNetwork ?: return false
        val caps = connectivity.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** Waits until the phone is online again. */
    private suspend fun awaitNetwork() {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return
        kotlinx.coroutines.suspendCancellableCoroutine { done ->
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    runCatching { connectivity.unregisterNetworkCallback(this) }
                    if (done.isActive) done.resumeWith(Result.success(Unit))
                }
            }
            done.invokeOnCancellation { runCatching { connectivity.unregisterNetworkCallback(callback) } }
            runCatching { connectivity.registerDefaultNetworkCallback(callback) }.onFailure { if (done.isActive) done.resumeWith(Result.success(Unit)) }
        }
    }

    /** The phone is on a metered network now (mobile data, a hotspot); no network is not one. */
    private fun onMobileData(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = connectivity.activeNetwork ?: return false
        val caps = connectivity.getNetworkCapabilities(network) ?: return false
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    /** The release is not the data this build was made for (its manifest refused). */
    @Volatile
    private var refused = false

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
            if (!MushafInstaller.trusted(manifest, version, BuildConfig.MUSHAF_DATA_SHA256)) {
                refused = true
                return Status.Failed(Reason.Corrupt)
            }
            val external = context.getExternalFilesDir(null) ?: return Status.Failed(Reason.Storage)
            if (external.usableSpace < manifest.size + SPARE_BYTES || root.usableSpace < manifest.unpacked + SPARE_BYTES) {
                return Status.Failed(Reason.Storage)
            }
            File(external, zipName).delete()
            val request = DownloadManager.Request(Uri.parse(BuildConfig.MUSHAF_DATA_URL + zipName))
                .setTitle(context.uiResources().getString(R.string.download_notification))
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
                else -> {
                    // Paused by Android for want of a network: said as such, not as "downloading".
                    val offline = now.status == DownloadManager.STATUS_PAUSED &&
                        (now.reason == DownloadManager.PAUSED_WAITING_FOR_NETWORK || now.reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI ||
                            (now.reason == DownloadManager.PAUSED_WAITING_TO_RETRY && !online()))
                    state.value = Status.Downloading(now.done, now.total.coerceAtLeast(0), offline)
                }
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
                MushafInstaller.install(zip, manifest, target)
        } catch (e: IOException) {
            // Unpacking stopped part way. Its half-written files go either way.
            File(target.parentFile, target.name + ".tmp").deleteRecursively()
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
        dir = target
        // Older data versions are no longer needed.
        MushafFolders.leftovers(root, version).forEach { it.deleteRecursively() }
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
        if (bundled) return@lazy Typeface.createFromAsset(context.assets, "$pack/fonts/bsml.ttf")
        val file = File(dir, "fonts/bsml.ttf")
        // Before the download: the copy shipped with the first pages (the release's own bytes).
        if (file.isFile) Typeface.createFromFile(file) else Typeface.createFromAsset(context.assets, "$START/fonts/bsml.ttf")
    }

    suspend fun load(number: Int): LoadedPage = withContext(Dispatchers.IO) {
        LoadedPage(page(number), font(number), basmala)
    }

    /** The font of one Mushaf page, for drawing a few of its words outside the reader. */
    /** Whether page [number]'s words can be drawn now: downloaded, or shipped inside the app. */
    fun canDraw(number: Int): Boolean = state.value == Status.Ready || number in BUNDLED_PAGES || number in MUSHAF_START_PAGES

    /** Whether page [number] can be read whole now: downloaded, or one of the first pages shipped inside. */
    fun canRead(number: Int): Boolean = state.value == Status.Ready || number in MUSHAF_START_PAGES

    suspend fun typeface(number: Int): Typeface = withContext(Dispatchers.IO) { font(number) }

    /** An ayah's glyph tokens, span by span, each with its page's font (search results). */
    suspend fun ayah(spans: List<AyahSpan>): List<PageWords> = withContext(Dispatchers.IO) {
        spans.map { s ->
            val tokens = (page(s.page).lines.getOrNull(s.line) as? MushafLine.Text)?.tokens.orEmpty()
            PageWords(s.page, font(s.page), tokens.subList(s.first.coerceAtMost(tokens.size), (s.last + 1).coerceAtMost(tokens.size)))
        }
    }

    /** The words of the first line of verses on a page. */
    suspend fun firstLine(number: Int): List<String> = withContext(Dispatchers.IO) {
        page(number).lines.firstNotNullOfOrNull { (it as? MushafLine.Text)?.tokens }.orEmpty()
    }

    private fun page(number: Int): MushafPage = pages[number] ?: run {
        if (bundled) {
            val text = context.assets.open("$pack/pages/${pad(number)}.json").bufferedReader().use { it.readText() }
            return@run MushafPageParser.parse(number, text).also { pages.put(number, it) }
        }
        val file = File(dir, "pages/${pad(number)}.json")
        // The first pages ship whole inside the app, so a new reader reads at once (owner, 7 Dec 2026).
        val text = if (!file.isFile && number in MUSHAF_START_PAGES) {
            context.assets.open("$START/pages/${pad(number)}.json").bufferedReader().use { it.readText() }
        } else {
            file.readText()
        }
        MushafPageParser.parse(number, text).also { pages.put(number, it) }
    }

    private fun font(number: Int): Typeface = fonts[number] ?: run {
        if (bundled) return@run Typeface.createFromAsset(context.assets, "$pack/fonts/p${pad(number)}.ttf")
        val file = File(dir, "fonts/p${pad(number)}.ttf")
        // Pages 574 (the app's name and its verse) and 455 (the letter's verse) also ship inside
        // the app, the files unmodified, so they are drawn from the Mushaf before the download.
        if (!file.isFile && number in BUNDLED_PAGES) {
            Typeface.createFromAsset(context.assets, "fonts/p$number.ttf")
        } else if (!file.isFile && number in MUSHAF_START_PAGES) {
            Typeface.createFromAsset(context.assets, "$START/fonts/p${pad(number)}.ttf")
        } else {
            Typeface.createFromFile(file)
        }
    }.also { fonts.put(number, it) }

    // Not String.format: in Arabic that would write Arabic-Indic digits into the file name.
    private fun pad(number: Int) = number.toString().padStart(3, '0')

    // ---- Updates.

    init {
        // Leftovers of an earlier start go first (an older folder once the newer one is whole),
        // then, if this build pins newer data than the folder being read, the update begins.
        scope.launch {
            // A Play install reads its own assets: no folder is cleaned or updated here.
            if (bundled) return@launch
            if (root.isDirectory) MushafFolders.leftovers(root, version).forEach { it.deleteRecursively() }
            update()
        }
    }

    /**
     * Brings the data up to this build's pin in the background: silent unless it is large. The
     * folder being read is not touched; the updated one is read from the next start.
     */
    @Synchronized
    private fun update() {
        val pin = BuildConfig.MUSHAF_FILES_SHA256
        if (bundled || pin.isEmpty() || state.value != Status.Ready || dir == target || updateJob?.isActive == true) return
        // A release that would not verify is tried a few times (a hotel's sign-in page can stand in
        // for the manifest), then left alone by this build.
        val failedKey = "failed-$pin"
        if (updatePrefs.getInt(failedKey, 0) >= MAX_UPDATE_FAILURES) return
        updateJob = scope.launch {
            var quiet = true
            val source = HttpMushafSource(BuildConfig.MUSHAF_DATA_URL, "mushaf-v$version.files.json", "mushaf-v$version.zip")
            val result = try {
                MushafUpdater(root, version, pin, source, SPARE_BYTES).run(
                    onPlan = { bytes ->
                        quiet = bytes <= QUIET_UPDATE_BYTES
                        if (!quiet) updateState.value = UpdateProgress(0, bytes)
                    },
                    onProgress = { done, total -> if (!quiet) updateState.value = UpdateProgress(done, total) },
                    checkActive = { ensureActive() },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                MushafUpdater.Result.Failed(MushafUpdater.Kind.Network)
            }
            updateState.value = null
            if (result is MushafUpdater.Result.Failed &&
                (result.kind == MushafUpdater.Kind.Refused || result.kind == MushafUpdater.Kind.Corrupt)
            ) {
                updatePrefs.edit().putInt(failedKey, updatePrefs.getInt(failedKey, 0) + 1).apply()
            }
        }
    }

    private companion object {
        /** Times a damaged download is fetched again before it is told. */
        const val CORRUPT_RETRIES = 1
        const val SPARE_BYTES = 50L * 1024 * 1024

        /** An update of up to this much comes down without a word; a larger one shows its quiet line. */
        const val QUIET_UPDATE_BYTES = 15_000_000L
        const val MAX_UPDATE_FAILURES = 3
        val BUNDLED_PAGES = setOf(455, 574)
        const val KEY_ID = "id"
        const val KEY_MANIFEST = "manifest"
    }
}

/** Some words of one page, with its font: the glyphs mean nothing without their page. */
class PageWords(val page: Int, val font: Typeface, val tokens: List<String>)

/**
 * Pages shipped whole inside the app (font and layout, and the basmala's font), the release's own
 * bytes (CI compares them with the pinned zip): the reader opens on them before the download,
 * "read at once, plan after" (owner, 7 Dec 2026).
 */
val MUSHAF_START_PAGES = 1..2

private const val START = "start"
