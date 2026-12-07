package dev.rattil.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FilesManifestTest {
    private val sha = "a".repeat(64)

    private fun json(
        format: Int = 1,
        version: Int = 2,
        zipName: String = "mushaf-v2.zip",
        zipSize: Long = 1_000,
        total: Long = 15,
        files: String = file("fonts/p001.ttf", 10, 0, 100, 8) + "," + file("pages/001.json", 5, 200, 5, 0),
        extra: String = "",
    ) = """{"format":$format,"version":$version,$extra"zip":{"name":"$zipName","size":$zipSize,"sha256":"$sha"},"total":$total,"files":[$files]}"""

    private fun file(path: String, size: Long, offset: Long, csize: Long, method: Int, hash: String = sha) =
        """{"path":"$path","size":$size,"sha256":"$hash","offset":$offset,"csize":$csize,"method":$method,"src":"x"}"""

    private fun refused(text: String, why: String) {
        try {
            FilesManifest.parse(text.encodeToByteArray())
            fail("accepted: $why")
        } catch (e: BadManifest) {
            // refused, as it should be
        }
    }

    @Test
    fun readsAGoodManifestAndIgnoresWhatItDoesNotKnow() {
        val m = FilesManifest.parse(json(extra = """"index":{"size":1,"sha256":"$sha"},"future":[1,2],""").encodeToByteArray())
        assertEquals(2, m.version)
        assertEquals("mushaf-v2.zip", m.zipName)
        assertEquals(2, m.files.size)
        assertEquals(15L, m.total)
        assertEquals(FileEntry("pages/001.json", 5, sha, 200, 5, 0), m.files[1])
    }

    @Test
    fun refusesWhatItDoesNotUnderstand() {
        refused(json(format = 2), "a newer format")
        refused("not json at all", "garbage")
        refused("""{"format":1}""", "missing keys")
        refused("[]", "wrong shape")
        refused(json(zipName = "evil.zip"), "another zip name")
        refused(json(zipSize = 0), "empty zip")
        refused(json(files = ""), "no files")
        refused(json(total = 99), "wrong total")
        refused(json(files = file("../x.ttf", 10, 0, 10, 0), total = 10), "parent path")
        refused(json(files = file("/abs.ttf", 10, 0, 10, 0), total = 10), "absolute path")
        refused(json(files = file("fonts/a b.ttf", 10, 0, 10, 0), total = 10), "space in a name")
        refused(json(files = file("fonts\\p.ttf", 10, 0, 10, 0), total = 10), "backslash")
        refused(json(files = file("manifest.json", 10, 0, 10, 0), total = 10), "the marker's own name")
        refused(json(files = file("noextension", 10, 0, 10, 0), total = 10), "no extension")
        refused(json(files = file("fonts/p.ttf", 10, 0, 10, 0) + "," + file("fonts/p.ttf", 10, 20, 10, 0), total = 20), "the same path twice")
        refused(json(files = file("fonts/p.ttf", 10, 995, 10, 0), total = 10), "bytes past the end of the zip")
        refused(json(files = file("fonts/p.ttf", 10, 0, 10, 5), total = 10), "an unknown method")
        refused(json(files = file("fonts/p.ttf", 10, 0, 9, 0), total = 10), "a stored file whose sizes differ")
        refused(json(files = file("fonts/p.ttf", 10, 0, 10, 0, hash = "A".repeat(64)), total = 10), "an upper-case hash")
        refused(json(files = file("fonts/p.ttf", 10, 0, 10, 0, hash = "ab"), total = 10), "a short hash")
        refused(json(files = file("fonts/p.ttf", -1, 0, 10, 8), total = -1), "a negative size")
        refused(json(files = file("fonts/p.ttf", 10, -5, 10, 8), total = 10), "a negative offset")
        refused(json(files = file("fonts/p.ttf", 999_999_999, 0, 10, 8), total = 999_999_999), "an absurd size")
    }
}

class MushafFoldersTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun dir(name: String, whole: Boolean = true) = File(tmp.root, name).also {
        it.mkdirs()
        if (whole) File(it, MushafFolders.MARKER).writeText("{}")
    }

    @Test
    fun readsTheTargetWhenWholeElseTheNewestOlderOne() {
        dir("v1")
        dir("v2")
        assertEquals("v2", MushafFolders.readable(tmp.root, 3)?.name)
        dir("v3")
        assertEquals("v3", MushafFolders.readable(tmp.root, 3)?.name)
    }

    @Test
    fun neverReadsAHigherVersionOrAnIncompleteFolder() {
        dir("v4")
        dir("v2", whole = false)
        assertNull(MushafFolders.readable(tmp.root, 3))
        dir("v1")
        assertEquals("v1", MushafFolders.readable(tmp.root, 3)?.name)
    }

    @Test
    fun staysEmptyHandedWithNoFolders() {
        assertNull(MushafFolders.readable(File(tmp.root, "missing"), 1))
        assertNull(MushafFolders.readable(tmp.root, 1))
    }

    @Test
    fun theOldMushafIsKeptUntilTheTargetIsWhole() {
        dir("v1")
        dir("v2", whole = false)
        File(tmp.root, "v2.upd").mkdirs()
        assertTrue(MushafFolders.leftovers(tmp.root, 2).isEmpty())
    }

    @Test
    fun onceTheTargetIsWholeOlderOnesAndStagingGo_butHigherOnesStay() {
        dir("v1")
        dir("v2")
        dir("v5")
        File(tmp.root, "v2.upd").mkdirs()
        File(tmp.root, "v3.upd").mkdirs()
        File(tmp.root, "notes").mkdirs()
        File(tmp.root, "v2.tmp").mkdirs()
        val gone = MushafFolders.leftovers(tmp.root, 2).map { it.name }.sorted()
        assertEquals(listOf("v1", "v2.tmp", "v2.upd", "v3.upd"), gone)
    }

    @Test
    fun aStagingFolderOfAnotherVersionGoesEvenBeforeTheTargetIsWhole() {
        dir("v1")
        File(tmp.root, "v2.upd").mkdirs()
        File(tmp.root, "v3.upd").mkdirs()
        assertEquals(listOf("v3.upd"), MushafFolders.leftovers(tmp.root, 2).map { it.name })
    }
}
