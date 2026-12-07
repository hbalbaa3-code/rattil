package dev.rattil.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/** What the data release says about its zip (mushaf-vN.json). */
@Serializable
data class DataManifest(val version: Int, val size: Long, val sha256: String, val unpacked: Long, val files: Int) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun parse(text: String): DataManifest = json.decodeFromString(serializer(), text)
    }
}

/** Checks and unpacks a downloaded Mushaf zip. Plain JVM code, unit-tested. */
object MushafInstaller {
    const val MARKER = MushafFolders.MARKER
    private const val HEX = "0123456789abcdef"

    /**
     * Whether a release's [manifest] describes exactly the data this build was made for: its
     * version, and the SHA-256 pinned in the build ([pinned], from gradle.properties). The
     * manifest comes from the same place as the zip, so its own hash alone proves nothing.
     */
    fun trusted(manifest: DataManifest, version: Int, pinned: String): Boolean =
        manifest.version == version && manifest.sha256.equals(pinned, ignoreCase = true)

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        // By hand, not "%02x".format: in Arabic that would write Arabic-Indic digits.
        return buildString {
            for (b in digest.digest()) {
                append(HEX[(b.toInt() shr 4) and 0xF])
                append(HEX[b.toInt() and 0xF])
            }
        }
    }

    /**
     * Unpacks [zip] into [target] all-or-nothing: files go to a temporary folder first, which
     * replaces [target] only once every file is out and the count matches. Returns false if
     * the archive is not what [manifest] promised.
     */
    fun install(zip: File, manifest: DataManifest, target: File): Boolean {
        val staging = File(target.parentFile, target.name + ".tmp")
        staging.deleteRecursively()
        staging.mkdirs()
        val root = staging.canonicalPath + File.separator
        var count = 0
        ZipInputStream(zip.inputStream().buffered()).use { zin ->
            while (true) {
                val entry = zin.nextEntry ?: break
                val out = File(staging, entry.name)
                // Refuse entries that would land outside the folder ("zip slip").
                if (!out.canonicalPath.startsWith(root)) throw IOException("bad entry ${entry.name}")
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zin.copyTo(it) }
                    count++
                }
            }
        }
        if (count != manifest.files || !File(staging, MARKER).isFile) {
            staging.deleteRecursively()
            return false
        }
        target.deleteRecursively()
        if (!staging.renameTo(target)) throw IOException("could not move data into place")
        return true
    }
}
