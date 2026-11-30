package dev.rattil.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MushafInstallerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun zip(vararg entries: Pair<String, String>): File {
        val file = tmp.newFile()
        ZipOutputStream(file.outputStream()).use { out ->
            for ((name, text) in entries) {
                out.putNextEntry(ZipEntry(name))
                out.write(text.toByteArray())
                out.closeEntry()
            }
        }
        return file
    }

    private fun manifest(files: Int) = DataManifest(version = 1, size = 0, sha256 = "", unpacked = 0, files = files)

    @Test
    fun installsAllFilesIntoPlace() {
        val z = zip("fonts/p001.ttf" to "font", "pages/001.json" to "{}", "manifest.json" to "{}")
        val target = File(tmp.root, "mushaf/v1")
        target.parentFile!!.mkdirs()
        assertTrue(MushafInstaller.install(z, manifest(3), target))
        assertEquals("font", File(target, "fonts/p001.ttf").readText())
        assertTrue(File(target, "manifest.json").isFile)
        assertFalse(File(target.parentFile, "v1.tmp").exists())
    }

    @Test
    fun rejectsAnArchiveWithMissingFiles() {
        val z = zip("fonts/p001.ttf" to "font", "manifest.json" to "{}")
        val target = File(tmp.root, "v1")
        assertFalse(MushafInstaller.install(z, manifest(3), target))
        assertFalse(target.exists())
    }

    @Test
    fun rejectsAnArchiveWithoutItsManifest() {
        val z = zip("a" to "1", "b" to "2")
        assertFalse(MushafInstaller.install(z, manifest(2), File(tmp.root, "v1")))
    }

    @Test(expected = IOException::class)
    fun refusesEntriesOutsideTheFolder() {
        val z = zip("../evil.txt" to "x", "manifest.json" to "{}")
        MushafInstaller.install(z, manifest(2), File(tmp.root, "v1"))
    }

    @Test
    fun sha256OfAKnownString() {
        val f = tmp.newFile().apply { writeText("abc") }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", MushafInstaller.sha256(f))
    }

    @Test
    fun parsesTheReleaseManifest() {
        val m = DataManifest.parse("""{"version":1,"size":10,"sha256":"ab","unpacked":20,"files":1210,"extra":true}""")
        assertEquals(1210, m.files)
        assertEquals(10L, m.size)
    }

    @Test
    fun onlyThePinnedDataIsTrusted() {
        val pinned = "0c9691d355c9e3cf0e552688118de5c108f155323185921ab0999e9cdef10d90"
        val good = DataManifest(version = 1, size = 1, sha256 = pinned, unpacked = 1, files = 1)
        assertTrue(MushafInstaller.trusted(good, 1, pinned))
        assertTrue(MushafInstaller.trusted(good.copy(sha256 = pinned.uppercase()), 1, pinned))
        // A replaced release carries its own, matching hash: not trusted all the same.
        assertFalse(MushafInstaller.trusted(good.copy(sha256 = "ab".repeat(32)), 1, pinned))
        assertFalse(MushafInstaller.trusted(good.copy(version = 2), 1, pinned))
    }

    @Test
    fun theBuildPinsTheHashOfThePublishedData() {
        // Unit tests run in the module folder; gradle.properties is one level up.
        val props = java.io.File("../gradle.properties").readLines()
        val sha = props.first { it.startsWith("rattil.mushafSha256=") }.substringAfter('=').trim()
        assertTrue(Regex("[0-9a-f]{64}").matches(sha))
    }
}
