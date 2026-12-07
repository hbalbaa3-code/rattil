package dev.rattil.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/** Which folder of `files/mushaf` is read, and which are leftovers. Plain JVM code, unit-tested. */
object MushafFolders {
    /** A folder is a whole Mushaf only once this file is in it: written last, before the folder is moved into place. */
    const val MARKER = "manifest.json"

    private val VERSION_DIR = Regex("v([0-9]+)")
    private val STAGING_DIR = Regex("v([0-9]+)\\.(upd|tmp)")

    fun isComplete(dir: File) = File(dir, MARKER).isFile

    private fun versionOf(dir: File): Int? = VERSION_DIR.matchEntire(dir.name)?.groupValues?.get(1)?.toIntOrNull()

    /**
     * The data to read: [target]'s own folder when it is whole, else the newest whole one below
     * it, so the Mushaf already on the phone keeps working while a newer one is fetched. A folder
     * of a higher version (a build that was installed over by an older one) is never read.
     */
    fun readable(root: File, target: Int): File? =
        root.listFiles { f -> f.isDirectory && isComplete(f) }
            ?.mapNotNull { dir -> versionOf(dir)?.takeIf { it <= target }?.let { it to dir } }
            ?.maxByOrNull { it.first }?.second

    /** Older folders once [target] is whole, and staging folders of any other version. Higher versions stay. */
    fun leftovers(root: File, target: Int): List<File> {
        val whole = isComplete(File(root, "v$target"))
        return root.listFiles().orEmpty().filter { f ->
            if (!f.isDirectory) return@filter false
            val staging = STAGING_DIR.matchEntire(f.name)
            when {
                staging != null -> staging.groupValues[1].toInt() != target || whole
                else -> whole && (versionOf(f)?.let { it < target } ?: false)
            }
        }
    }
}

/** Where an update reads from: the release's small manifest, and byte ranges of its zip. */
interface MushafSource {
    fun manifest(): ByteArray

    /** Exactly [length] bytes of the release's zip from [offset]; anything else is an [IOException]. */
    fun range(offset: Long, length: Long): ByteArray
}

/** The network failed, or the server would not serve: worth trying again later. */
open class NetworkError(message: String, cause: Throwable? = null) : IOException(message, cause)

/** GitHub answers a burst of requests with 429 or 503 and how long to wait. */
class RateLimited(val retryAfterSeconds: Long) : NetworkError("rate limited, retry after $retryAfterSeconds s")

/** The phone has no room for the update. */
class StorageFull : IOException("no room for the update")

/**
 * Brings the Mushaf on the phone up to the version this build pins, fetching only what differs.
 *
 *  1. Fetch the release's file manifest; it must hash to [pinnedManifestSha] (the build's pin).
 *  2. Hash the files already here, against the manifest: each is kept, or must be fetched.
 *  3. Fetch the changed files as byte ranges out of the new zip (neighbours in one request, to
 *     stay clear of GitHub's rate limit), inflate, check every file's size and SHA-256.
 *  4. Everything goes into `vN.upd` beside the old folder: kept files are hard-linked (copied
 *     where links are refused), fetched ones are written, synced and renamed in one by one.
 *  5. The whole folder is hashed once more, the marker is written last, and the folder is
 *     renamed to `vN`.
 *
 * The folder being read is never touched. A stop at any moment leaves `vN.upd` with the files
 * already verified, and the next run picks up from them; a file that will not verify wipes it
 * and starts clean. Nothing becomes `vN` unless every file in it was checked.
 */
class MushafUpdater(
    private val root: File,
    private val target: Int,
    private val pinnedManifestSha: String,
    private val source: MushafSource,
    private val spareBytes: Long = 50L * 1024 * 1024,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) {
    sealed interface Result {
        /** `vN` is whole now (the next start reads it). */
        data object Updated : Result

        /** `vN` was already whole. */
        data object Current : Result

        /** There is no older Mushaf to build on: a first install, not an update. */
        data object NoBase : Result

        data class Failed(val kind: Kind) : Result
    }

    /** [Refused] and [Corrupt] will not mend by trying again with the same build. */
    enum class Kind { Network, Storage, Refused, Corrupt }

    private class Mismatch(message: String) : Exception(message)

    fun run(
        /** Network bytes the update needs; called once the plan is made. */
        onPlan: (fetchBytes: Long) -> Unit = {},
        onProgress: (done: Long, total: Long) -> Unit = { _, _ -> },
        /** Throws to stop (a cancelled coroutine); called between steps. */
        checkActive: () -> Unit = {},
    ): Result {
        val dir = File(root, "v$target")
        if (MushafFolders.isComplete(dir)) return Result.Current
        val base = MushafFolders.readable(root, target - 1) ?: return Result.NoBase
        val staging = File(root, "v$target.upd")
        return try {
            work(dir, base, staging, onPlan, onProgress, checkActive)
        } catch (e: StorageFull) {
            Result.Failed(Kind.Storage)
        } catch (e: NetworkError) {
            Result.Failed(Kind.Network)
        } catch (e: BadManifest) {
            Result.Failed(Kind.Refused)
        } catch (e: Mismatch) {
            staging.deleteRecursively()
            Result.Failed(Kind.Corrupt)
        } catch (e: IOException) {
            // The phone's own files failed: full, or busy. Nothing says the data is bad.
            Result.Failed(if (e.message?.contains("ENOSPC") == true || root.usableSpace < spareBytes) Kind.Storage else Kind.Network)
        }
    }

    private fun work(
        dir: File,
        base: File,
        staging: File,
        onPlan: (Long) -> Unit,
        onProgress: (Long, Long) -> Unit,
        checkActive: () -> Unit,
    ): Result {
        val bytes = withRetry(checkActive) { source.manifest() }
        if (!Hashes.sha256(bytes).equals(pinnedManifestSha, ignoreCase = true)) return Result.Failed(Kind.Refused)
        val manifest = FilesManifest.parse(bytes)
        if (manifest.version != target) return Result.Failed(Kind.Refused)

        staging.mkdirs()
        prune(staging, manifest)

        // What each file needs, by what is actually in the folders: nothing recorded is trusted.
        val kept = ArrayList<FileEntry>()
        val reuse = ArrayList<FileEntry>()
        val fetch = ArrayList<FileEntry>()
        for (entry in manifest.files) {
            checkActive()
            when {
                matches(File(staging, entry.path), entry) -> kept += entry
                matches(File(base, entry.path), entry) -> reuse += entry
                else -> fetch += entry
            }
        }
        val fetchBytes = fetch.sumOf { it.csize }
        if (root.usableSpace < fetch.sumOf { it.size } + spareBytes) throw StorageFull()
        onPlan(fetchBytes)

        for (entry in reuse) {
            checkActive()
            materialize(File(base, entry.path), File(staging, entry.path))
        }

        var done = 0L
        onProgress(0, fetchBytes)
        for ((n, group) in groups(fetch).withIndex()) {
            checkActive()
            if (n > 0) sleeper(PACE_MILLIS) // a steady trickle, not a burst
            val first = group.first().offset
            val last = group.last().offset + group.last().csize
            val blob = withRetry(checkActive) { source.range(first, last - first) }
            for (entry in group) {
                val from = (entry.offset - first).toInt()
                val data = verified(entry, blob.copyOfRange(from, from + entry.csize.toInt()))
                    ?: verified(entry, withRetry(checkActive) { source.range(entry.offset, entry.csize) })
                    ?: throw Mismatch("${entry.path} did not verify twice")
                put(File(staging, entry.path), data)
                done += entry.csize
                onProgress(done, fetchBytes)
            }
        }

        // The last look: every file of the new folder, hashed where it lies, and nothing else in it.
        for (entry in manifest.files) {
            checkActive()
            if (!matches(File(staging, entry.path), entry)) throw Mismatch("${entry.path} is not as the manifest says")
        }
        prune(staging, manifest)
        put(File(staging, MushafFolders.MARKER), bytes)

        // Whatever is at `vN` is not whole (a whole one returned at the start): it goes.
        dir.deleteRecursively()
        if (!staging.renameTo(dir)) throw IOException("could not move the update into place")
        return Result.Updated
    }

    /** Whether [file] is exactly [entry]: its size, then its SHA-256. */
    private fun matches(file: File, entry: FileEntry) =
        file.isFile && file.length() == entry.size && Hashes.sha256(file).equals(entry.sha256, ignoreCase = true)

    /** Drops halves of earlier tries, and anything in [staging] the manifest does not list. */
    private fun prune(staging: File, manifest: FilesManifest) {
        val listed = manifest.files.mapTo(HashSet()) { it.path }
        val base = staging.canonicalPath + File.separator
        staging.walkBottomUp().forEach { f ->
            if (f == staging) return@forEach
            val relative = f.canonicalPath.removePrefix(base).replace(File.separatorChar, '/')
            when {
                f.isDirectory -> if (f.list().isNullOrEmpty()) f.delete()
                relative !in listed -> f.delete()
            }
        }
    }

    /** Neighbouring files in one request: gaps up to [MAX_GAP], a request no longer than [MAX_SPAN]. */
    private fun groups(files: List<FileEntry>): List<List<FileEntry>> {
        val out = ArrayList<List<FileEntry>>()
        var cur = ArrayList<FileEntry>()
        for (f in files.sortedBy { it.offset }) {
            val fits = cur.isNotEmpty() &&
                f.offset - (cur.last().offset + cur.last().csize) <= MAX_GAP &&
                f.offset + f.csize - cur.first().offset <= MAX_SPAN
            if (!fits && cur.isNotEmpty()) {
                out += cur
                cur = ArrayList()
            }
            cur += f
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    /** The file's bytes if [raw] inflates to exactly [entry], else null. */
    private fun verified(entry: FileEntry, raw: ByteArray): ByteArray? {
        if (raw.size.toLong() != entry.csize) return null
        val data = if (entry.method == 0) raw else inflate(raw, entry.size.toInt()) ?: return null
        return data.takeIf { it.size.toLong() == entry.size && Hashes.sha256(it).equals(entry.sha256, ignoreCase = true) }
    }

    private fun inflate(raw: ByteArray, size: Int): ByteArray? {
        try {
            // One spare byte after the stream: some zlib builds want it for a raw (nowrap) stream.
            val input = InflaterInputStream(ByteArrayInputStream(raw + 0.toByte()), Inflater(true))
            val out = ByteArrayOutputStream(size)
            val buffer = ByteArray(1 shl 14)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > size) return null // never inflate past what the manifest promised
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        } catch (e: IOException) {
            return null
        }
    }

    /** Written to a half, synced, then renamed over the name: a file is whole or not there. */
    private fun put(file: File, data: ByteArray) {
        file.parentFile?.mkdirs()
        val part = File(file.path + ".part")
        FileOutputStream(part).use {
            it.write(data)
            it.fd.sync()
        }
        file.delete()
        if (!part.renameTo(file)) throw IOException("could not write ${file.name}")
    }

    /** [from] into the new folder: a hard link (no room needed), else a copy made the same careful way. */
    private fun materialize(from: File, to: File) {
        to.parentFile?.mkdirs()
        to.delete()
        try {
            Files.createLink(to.toPath(), from.toPath())
            return
        } catch (e: Exception) {
            // No links here (the file system, or the app's sandbox): copy.
        }
        if (root.usableSpace < from.length() + spareBytes) throw StorageFull()
        val part = File(to.path + ".part")
        from.inputStream().use { input ->
            FileOutputStream(part).use {
                input.copyTo(it)
                it.fd.sync()
            }
        }
        if (!part.renameTo(to)) throw IOException("could not copy ${from.name}")
    }

    /** A few tries for a failing request: GitHub's own wait when it throttles, else short, growing pauses. */
    private fun <T> withRetry(checkActive: () -> Unit, block: () -> T): T {
        var pause = 2_000L
        for (attempt in 1..TRIES) {
            checkActive()
            try {
                return block()
            } catch (e: RateLimited) {
                if (attempt == TRIES) throw e
                sleeper(e.retryAfterSeconds.coerceIn(1, MAX_WAIT_SECONDS) * 1_000)
            } catch (e: NetworkError) {
                if (attempt == TRIES) throw e
                sleeper(pause)
                pause *= 2
            }
        }
        throw NetworkError("unreachable")
    }

    companion object {
        /** The same two numbers as tools/files_manifest.py. */
        const val MAX_GAP = 512L * 1024
        const val MAX_SPAN = 16L * 1024 * 1024
        private const val PACE_MILLIS = 500L
        private const val TRIES = 4
        private const val MAX_WAIT_SECONDS = 180L
    }
}

/** The release on GitHub: the manifest as a plain download, the zip by byte range. */
class HttpMushafSource(
    private val base: String,
    private val manifestName: String,
    private val zipName: String,
) : MushafSource {

    override fun manifest(): ByteArray {
        val c = open(base + manifestName, null)
        try {
            check(c)
            if (c.responseCode != 200) throw NetworkError("HTTP ${c.responseCode} for the manifest")
            return c.inputStream.use { stream ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(1 shl 14)
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    if (out.size() + read > MAX_MANIFEST) throw NetworkError("the manifest is too large")
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } catch (e: NetworkError) {
            throw e
        } catch (e: IOException) {
            throw NetworkError("manifest: ${e.message}", e)
        } finally {
            c.disconnect()
        }
    }

    override fun range(offset: Long, length: Long): ByteArray {
        require(length in 1..Int.MAX_VALUE)
        val c = open(base + zipName, "bytes=$offset-${offset + length - 1}")
        try {
            check(c)
            // A server that ignores the range answers 200 with the whole 110 MB: never read that.
            if (c.responseCode != 206) throw NetworkError("HTTP ${c.responseCode} for a range")
            val got = c.getHeaderField("Content-Range").orEmpty()
            val match = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)").matchEntire(got)
                ?: throw NetworkError("no Content-Range")
            val (start, end) = match.groupValues[1].toLong() to match.groupValues[2].toLong()
            if (start != offset || end != offset + length - 1) throw NetworkError("the wrong range came back")
            val data = ByteArray(length.toInt())
            DataInputStream(c.inputStream).use { it.readFully(data) }
            return data
        } catch (e: NetworkError) {
            throw e
        } catch (e: IOException) {
            throw NetworkError("range: ${e.message}", e)
        } finally {
            c.disconnect()
        }
    }

    private fun open(url: String, range: String?): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20_000
        c.readTimeout = 60_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("Accept-Encoding", "identity")
        if (range != null) c.setRequestProperty("Range", range)
        return c
    }

    private fun check(c: HttpURLConnection) {
        val code = c.responseCode
        if (code == 429 || code == 503 || code == 502) {
            throw RateLimited(c.getHeaderField("Retry-After")?.trim()?.toLongOrNull() ?: 30L)
        }
    }

    private companion object {
        const val MAX_MANIFEST = 4 * 1024 * 1024
    }
}
