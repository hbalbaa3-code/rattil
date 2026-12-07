package dev.rattil.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.int
import java.io.File
import java.security.MessageDigest

/** The release manifest is not one this build understands, or does not hold together. */
class BadManifest(message: String) : Exception(message)

/** One file of a data release: what it must hash to, and where its bytes sit in the release's zip. */
data class FileEntry(
    val path: String,
    val size: Long,
    val sha256: String,
    /** Where the file's (compressed) bytes start in the zip, and how many there are. */
    val offset: Long,
    val csize: Long,
    /** 0 stored, 8 deflated. */
    val method: Int,
)

/**
 * `mushaf-vN.files.json`: every file of a data release with its SHA-256 and its place in the zip.
 * The app updates by comparing it with the files it has and reading only the changed ones out of
 * the zip by byte range. Its own SHA-256 is pinned in the build, so it is trusted only as that.
 * Anything unexpected, in any field, refuses the whole manifest.
 */
class FilesManifest(
    val version: Int,
    val zipName: String,
    val zipSize: Long,
    val files: List<FileEntry>,
) {
    val total: Long get() = files.sumOf { it.size }

    companion object {
        /** The only format this build reads. A newer one is left alone, the data in use kept. */
        const val FORMAT = 1
        private const val MAX_FILES = 5_000
        private const val MAX_FILE_BYTES = 64L * 1024 * 1024
        private val SAFE_PATH = Regex("(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\\.[A-Za-z0-9]+")
        private val ZIP_NAME = Regex("mushaf-v[0-9]+\\.zip")
        private val HEX64 = Regex("[0-9a-f]{64}")

        fun parse(bytes: ByteArray): FilesManifest = try {
            read(Json.parseToJsonElement(bytes.decodeToString()).jsonObject)
        } catch (e: BadManifest) {
            throw e
        } catch (e: Exception) {
            // A missing key, a wrong type, broken JSON: all the same to the reader.
            throw BadManifest("unreadable manifest: ${e.javaClass.simpleName}")
        }

        private fun read(o: JsonObject): FilesManifest {
            if (o.getValue("format").jsonPrimitive.int != FORMAT) throw BadManifest("format")
            val version = o.getValue("version").jsonPrimitive.int
            val zip = o.getValue("zip").jsonObject
            val zipName = zip.getValue("name").jsonPrimitive.content
            val zipSize = zip.getValue("size").jsonPrimitive.long
            if (!ZIP_NAME.matches(zipName) || zipSize <= 0) throw BadManifest("zip")
            val list = o.getValue("files").jsonArray
            if (list.isEmpty() || list.size > MAX_FILES) throw BadManifest("files")
            val seen = HashSet<String>()
            val files = list.map { element ->
                val f = element.jsonObject
                val entry = FileEntry(
                    path = f.getValue("path").jsonPrimitive.content,
                    size = f.getValue("size").jsonPrimitive.long,
                    sha256 = f.getValue("sha256").jsonPrimitive.content,
                    offset = f.getValue("offset").jsonPrimitive.long,
                    csize = f.getValue("csize").jsonPrimitive.long,
                    method = f.getValue("method").jsonPrimitive.int,
                )
                if (!SAFE_PATH.matches(entry.path) || entry.path == MushafFolders.MARKER || !seen.add(entry.path)) {
                    throw BadManifest("path ${entry.path}")
                }
                if (entry.size !in 0..MAX_FILE_BYTES || entry.csize < 0 || entry.offset < 0) throw BadManifest("size of ${entry.path}")
                if (entry.offset + entry.csize > zipSize) throw BadManifest("${entry.path} lies outside the zip")
                if (entry.method != 0 && entry.method != 8) throw BadManifest("method of ${entry.path}")
                if (entry.method == 0 && entry.csize != entry.size) throw BadManifest("stored size of ${entry.path}")
                if (!HEX64.matches(entry.sha256)) throw BadManifest("hash of ${entry.path}")
                entry
            }
            if (o.getValue("total").jsonPrimitive.long != files.sumOf { it.size }) throw BadManifest("total")
            return FilesManifest(version, zipName, zipSize, files)
        }
    }
}

/** SHA-256 in hex. By hand, not "%02x".format: in Arabic that would write Arabic-Indic digits. */
object Hashes {
    private const val HEX = "0123456789abcdef"

    fun sha256(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return hex(digest.digest())
    }

    private fun hex(digest: ByteArray) = buildString {
        for (b in digest) {
            append(HEX[(b.toInt() shr 4) and 0xF])
            append(HEX[b.toInt() and 0xF])
        }
    }
}
