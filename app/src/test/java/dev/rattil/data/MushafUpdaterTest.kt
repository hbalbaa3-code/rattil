package dev.rattil.data

import dev.rattil.data.MushafUpdater.Kind
import dev.rattil.data.MushafUpdater.Result
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Random
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A data release as the publish workflow makes it: a zip and the manifest that says where each file lies. */
private class Release(val version: Int, val files: LinkedHashMap<String, ByteArray>, stored: Set<String> = emptySet()) {
    val zip: ByteArray
    val entries: List<FileEntry>

    init {
        val out = ByteArrayOutputStream()
        val list = ArrayList<FileEntry>()
        ZipOutputStream(out).use { zos ->
            for ((name, data) in files) {
                val header = out.size()
                val entry = ZipEntry(name).apply { time = 315532800000L }
                if (name in stored) {
                    entry.method = ZipEntry.STORED
                    entry.size = data.size.toLong()
                    entry.compressedSize = data.size.toLong()
                    entry.crc = CRC32().also { it.update(data) }.value
                }
                zos.putNextEntry(entry)
                zos.write(data)
                zos.closeEntry()
                list += FileEntry(name, data.size.toLong(), Hashes.sha256(data), header.toLong(), entry.compressedSize, if (name in stored) 0 else 8)
            }
        }
        zip = out.toByteArray()
        // The data starts after the local header: 30 bytes, the name and the extra field.
        entries = list.map { e ->
            val at = e.offset.toInt()
            val nameLen = (zip[at + 26].toInt() and 0xFF) or ((zip[at + 27].toInt() and 0xFF) shl 8)
            val extraLen = (zip[at + 28].toInt() and 0xFF) or ((zip[at + 29].toInt() and 0xFF) shl 8)
            e.copy(offset = (at + 30 + nameLen + extraLen).toLong())
        }
    }

    val manifest: ByteArray = manifestJson(entries).encodeToByteArray()

    fun manifestJson(list: List<FileEntry>, extra: String = "", format: Int = 1, total: Long = list.sumOf { it.size }) = buildString {
        append("""{"format":$format,"version":$version,"zip":{"name":"mushaf-v$version.zip","size":${zip.size},"sha256":"x"},""")
        append(""""total":$total,$extra"files":[""")
        append(list.joinToString(",") { e ->
            """{"path":"${e.path}","size":${e.size},"sha256":"${e.sha256}","offset":${e.offset},"csize":${e.csize},"method":${e.method},"src":"ab"}"""
        })
        append("]}")
    }

    fun entry(path: String) = entries.first { it.path == path }
}

/** Serves a [Release] from memory, noting every request, and fails or damages on demand. */
private class FakeSource(var release: Release, var manifestBytes: ByteArray = release.manifest) : MushafSource {
    val requests = ArrayList<Pair<Long, Long>>()
    var failFrom = Int.MAX_VALUE
    var rateLimitedOnce: Long? = null
    var damaged = emptySet<String>()
    var damageOnce = emptySet<String>()

    override fun manifest() = manifestBytes

    override fun range(offset: Long, length: Long): ByteArray {
        requests += offset to length
        if (requests.size >= failFrom) throw NetworkError("down")
        rateLimitedOnce?.let {
            rateLimitedOnce = null
            throw RateLimited(it)
        }
        val out = release.zip.copyOfRange(offset.toInt(), (offset + length).toInt())
        for (path in damaged + damageOnce) {
            val e = release.entry(path)
            if (e.offset >= offset && e.offset + e.csize <= offset + length) {
                val at = (e.offset - offset + e.csize / 2).toInt()
                out[at] = (out[at].toInt() xor 0x55).toByte()
            }
        }
        damageOnce = emptySet()
        return out
    }

    fun fetchedBytes() = requests.sumOf { it.second }
}

class MushafUpdaterTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val root get() = File(tmp.root, "mushaf")

    private fun random(seed: Int, size: Int) = ByteArray(size).also { Random(seed.toLong()).nextBytes(it) }
    private fun text(seed: Int, size: Int) = ("page $seed ".repeat(size / 8 + 1)).take(size).encodeToByteArray()

    private fun release(version: Int, vararg files: Pair<String, ByteArray>, stored: Set<String> = emptySet()) =
        Release(version, linkedMapOf(*files), stored)

    /** A folder as the first install leaves it (the zip's own marker included). */
    private fun installed(release: Release) {
        val dir = File(root, "v${release.version}")
        for ((name, data) in release.files) File(dir, name).apply { parentFile!!.mkdirs() }.writeBytes(data)
        File(dir, MushafFolders.MARKER).writeText("""{"version":${release.version}}""")
    }

    private fun updater(source: MushafSource, release: Release, pin: String = Hashes.sha256(release.manifest), sleeps: MutableList<Long> = ArrayList()) =
        MushafUpdater(root, release.version, pin, source, spareBytes = 0, sleeper = { sleeps += it })

    private fun contentsOf(dir: File) = dir.walkTopDown().filter { it.isFile && it.name != MushafFolders.MARKER }
        .associate { it.relativeTo(dir).path.replace(File.separatorChar, '/') to it.readBytes().toList() }

    private val v1 = release(
        1,
        "fonts/p001.ttf" to random(1, 40_000),
        "pages/001.json" to text(1, 3_000),
        "fonts/p002.ttf" to random(2, 40_000),
        "pages/002.json" to text(2, 3_000),
        "fonts/bsml.ttf" to random(3, 9_000),
    )

    @Test
    fun fetchesOnlyWhatChangedAndLeavesTheOldFolderAlone() {
        installed(v1)
        val before = contentsOf(File(root, "v1"))
        val v2 = release(
            2,
            "fonts/p001.ttf" to v1.files.getValue("fonts/p001.ttf"),
            "pages/001.json" to text(99, 3_100), // changed
            "fonts/p002.ttf" to v1.files.getValue("fonts/p002.ttf"),
            "pages/002.json" to v1.files.getValue("pages/002.json"),
            "fonts/bsml.ttf" to v1.files.getValue("fonts/bsml.ttf"),
            "pages/003.json" to text(3, 2_000), // new
        )
        val source = FakeSource(v2)
        val plan = ArrayList<Long>()
        val result = updater(source, v2).run(onPlan = { plan += it })
        assertEquals(Result.Updated, result)
        assertEquals(listOf(v2.entry("pages/001.json").csize + v2.entry("pages/003.json").csize), plan)
        // Two small files came down, not the 130 KB of fonts that did not change.
        assertTrue("fetched ${source.fetchedBytes()}", source.fetchedBytes() < 60_000)
        assertEquals(v2.files.mapValues { it.value.toList() }, contentsOf(File(root, "v2")))
        assertTrue(MushafFolders.isComplete(File(root, "v2")))
        assertEquals(before, contentsOf(File(root, "v1")))
        assertTrue(MushafFolders.isComplete(File(root, "v1")))
        assertFalse(File(root, "v2.upd").exists())
        // The marker is the manifest, the same bytes the pin vouched for.
        assertArrayEquals(v2.manifest, File(root, "v2/${MushafFolders.MARKER}").readBytes())
    }

    @Test
    fun nothingChangedMeansNothingFetched() {
        installed(v1)
        val same = Release(2, LinkedHashMap(v1.files))
        val source = FakeSource(same)
        assertEquals(Result.Updated, updater(source, same).run())
        assertTrue(source.requests.isEmpty())
        assertEquals(v1.files.mapValues { it.value.toList() }, contentsOf(File(root, "v2")))
    }

    @Test
    fun storedFilesComeDownToo() {
        installed(v1)
        val v2 = release(
            2,
            "fonts/p001.ttf" to random(11, 5_000),
            "pages/001.json" to v1.files.getValue("pages/001.json"),
            stored = setOf("fonts/p001.ttf"),
        )
        assertEquals(0, v2.entry("fonts/p001.ttf").method)
        assertEquals(Result.Updated, updater(FakeSource(v2), v2).run())
        assertArrayEquals(v2.files.getValue("fonts/p001.ttf"), File(root, "v2/fonts/p001.ttf").readBytes())
    }

    @Test
    fun aDamagedFileThatMendsOnTheSecondTryIsFine() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(50, 4_000), "fonts/p001.ttf" to v1.files.getValue("fonts/p001.ttf"))
        val source = FakeSource(v2).apply { damageOnce = setOf("pages/001.json") }
        assertEquals(Result.Updated, updater(source, v2).run())
        assertArrayEquals(v2.files.getValue("pages/001.json"), File(root, "v2/pages/001.json").readBytes())
    }

    @Test
    fun aDamagedStoredFileOfTheRightSizeIsCaughtByItsHashAndFetchedAgain() {
        installed(v1)
        // Stored, so a changed byte leaves the size right: only the file's own hash can tell.
        val v2 = release(2, "fonts/p001.ttf" to random(33, 6_000), "pages/001.json" to v1.files.getValue("pages/001.json"), stored = setOf("fonts/p001.ttf"))
        val source = FakeSource(v2).apply { damageOnce = setOf("fonts/p001.ttf") }
        assertEquals(Result.Updated, updater(source, v2).run())
        assertEquals(2, source.requests.size)
        assertArrayEquals(v2.files.getValue("fonts/p001.ttf"), File(root, "v2/fonts/p001.ttf").readBytes())
    }

    @Test
    fun aFileChangedAfterItWasWrittenIsCaughtByTheLastLookBeforeThePromotion() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(90, 4_000), "pages/002.json" to text(91, 4_000))
        var tampered = false
        val result = updater(FakeSource(v2), v2).run(checkActive = {
            val staged = File(root, "v2.upd/pages")
            if (!tampered && File(staged, "001.json").isFile && File(staged, "002.json").isFile) {
                tampered = true
                File(staged, "001.json").writeBytes(ByteArray(4_000) { 7 }) // the same size, other bytes
            }
        })
        assertTrue(tampered)
        assertEquals(Result.Failed(Kind.Corrupt), result)
        assertFalse(File(root, "v2").exists())
        assertFalse(File(root, "v2.upd").exists())
    }

    @Test
    fun aFileThatNeverVerifiesLeavesNoHalfUpdatedMushaf() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(50, 4_000), "pages/002.json" to text(51, 4_000))
        val source = FakeSource(v2).apply { damaged = setOf("pages/002.json") }
        assertEquals(Result.Failed(Kind.Corrupt), updater(source, v2).run())
        assertFalse(File(root, "v2").exists())
        assertFalse(File(root, "v2.upd").exists()) // starts clean next time
        assertTrue(MushafFolders.isComplete(File(root, "v1")))
        assertEquals(File(root, "v1"), MushafFolders.readable(root, 2))
    }

    @Test
    fun aManifestThatIsNotTheOnePinnedIsRefusedBeforeAnythingIsFetched() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(50, 4_000))
        val source = FakeSource(v2)
        assertEquals(Result.Failed(Kind.Refused), updater(source, v2, pin = Hashes.sha256("another".encodeToByteArray())).run())
        assertTrue(source.requests.isEmpty())
        assertFalse(File(root, "v2.upd").exists())
        assertFalse(File(root, "v2").exists())
    }

    @Test
    fun aPinnedManifestWithAnUnsafePathIsStillRefused() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(50, 4_000))
        val evil = v2.manifestJson(v2.entries.map { it.copy(path = "../escape.json") }).encodeToByteArray()
        val source = FakeSource(v2, evil)
        assertEquals(Result.Failed(Kind.Refused), updater(source, v2, pin = Hashes.sha256(evil)).run())
        assertTrue(source.requests.isEmpty())
        assertFalse(File(tmp.root, "escape.json").exists())
    }

    @Test
    fun aManifestOfAnotherVersionIsRefused() {
        installed(v1)
        val v3 = release(3, "pages/001.json" to text(50, 4_000))
        val source = FakeSource(v3)
        // This build wants version 2; the server sends 3's manifest (pinned, but not for this build).
        val u = MushafUpdater(root, 2, Hashes.sha256(v3.manifest), source, spareBytes = 0, sleeper = {})
        assertEquals(Result.Failed(Kind.Refused), u.run())
    }

    @Test
    fun anInterruptedUpdateResumesWithoutFetchingWhatIsDone() {
        // Three changed files, each far from the next, so they are three requests.
        val gap = random(7, 700_000)
        val old = release(
            1,
            "pages/001.json" to text(1, 5_000),
            "fonts/gap1.ttf" to gap,
            "pages/002.json" to text(2, 5_000),
            "fonts/gap2.ttf" to random(8, 700_000),
            "pages/003.json" to text(3, 5_000),
        )
        installed(old)
        val v2 = release(
            2,
            "pages/001.json" to text(11, 5_100),
            "fonts/gap1.ttf" to gap,
            "pages/002.json" to text(12, 5_100),
            "fonts/gap2.ttf" to old.files.getValue("fonts/gap2.ttf"),
            "pages/003.json" to text(13, 5_100),
        )
        val source = FakeSource(v2).apply { failFrom = 2 } // the second request fails, for good
        val sleeps = ArrayList<Long>()
        assertEquals(Result.Failed(Kind.Network), updater(source, v2, sleeps = sleeps).run())
        assertFalse(File(root, "v2").exists())
        assertTrue(File(root, "v2.upd/pages/001.json").isFile) // the first one is kept
        assertTrue(sleeps.isNotEmpty()) // it tried again before giving up

        val healthy = FakeSource(v2)
        assertEquals(Result.Updated, updater(healthy, v2).run())
        assertEquals(2, healthy.requests.size)
        assertTrue("the first file was fetched again", healthy.requests.none { it.first == v2.entry("pages/001.json").offset })
        assertEquals(v2.files.mapValues { it.value.toList() }, contentsOf(File(root, "v2")))
    }

    @Test
    fun aStopAtAnyStepNeverLeavesAWholeLookingFolderAndTheNextRunFinishes() {
        installed(v1)
        val v2 = release(
            2,
            "fonts/p001.ttf" to random(21, 40_000),
            "pages/001.json" to text(21, 3_000),
            "fonts/p002.ttf" to random(22, 40_000),
            "pages/002.json" to v1.files.getValue("pages/002.json"),
            "fonts/bsml.ttf" to v1.files.getValue("fonts/bsml.ttf"),
        )
        // Stop after k checks, for every k until a run gets through.
        var k = 0
        while (true) {
            var seen = 0
            val stop = IllegalStateException("killed")
            try {
                val result = updater(FakeSource(v2), v2).run(checkActive = { if (++seen > k) throw stop })
                assertEquals(Result.Updated, result)
                break
            } catch (e: IllegalStateException) {
                assertFalse("whole after a stop at $k", File(root, "v2").exists())
                assertEquals(File(root, "v1"), MushafFolders.readable(root, 2))
            }
            k++
            assertTrue(k < 200)
        }
        assertEquals(v2.files.mapValues { it.value.toList() }, contentsOf(File(root, "v2")))
        assertTrue(MushafFolders.isComplete(File(root, "v2")))
    }

    @Test
    fun leftoversOfEarlierTriesAreClearedAndWrongFilesFetchedAgain() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(60, 4_000), "pages/002.json" to v1.files.getValue("pages/002.json"))
        File(root, "v2.upd/pages").mkdirs()
        File(root, "v2.upd/pages/001.json").writeBytes(text(61, 4_000)) // looks like it, is not
        File(root, "v2.upd/pages/001.json.part").writeBytes(byteArrayOf(1, 2, 3))
        File(root, "v2.upd/junk.bin").writeBytes(byteArrayOf(9))
        assertEquals(Result.Updated, updater(FakeSource(v2), v2).run())
        assertEquals(v2.files.mapValues { it.value.toList() }, contentsOf(File(root, "v2")))
    }

    @Test
    fun aRateLimitIsWaitedOutAsTheServerAsked() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(70, 4_000))
        val source = FakeSource(v2).apply { rateLimitedOnce = 7 }
        val sleeps = ArrayList<Long>()
        assertEquals(Result.Updated, updater(source, v2, sleeps = sleeps).run())
        assertEquals(listOf(7_000L), sleeps)
        assertEquals(2, source.requests.size)
    }

    @Test
    fun aLongRateLimitIsCapped() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(70, 4_000))
        val source = FakeSource(v2).apply { rateLimitedOnce = 99_999 }
        val sleeps = ArrayList<Long>()
        updater(source, v2, sleeps = sleeps).run()
        assertEquals(listOf(180_000L), sleeps)
    }

    @Test
    fun whenNoRoomTheOldMushafStaysAndNothingIsHalfWritten() {
        installed(v1)
        val v2 = release(2, "pages/001.json" to text(80, 4_000))
        val u = MushafUpdater(root, 2, Hashes.sha256(v2.manifest), FakeSource(v2), spareBytes = Long.MAX_VALUE / 2, sleeper = {})
        assertEquals(Result.Failed(Kind.Storage), u.run())
        assertFalse(File(root, "v2").exists())
        assertTrue(MushafFolders.isComplete(File(root, "v1")))
    }

    @Test
    fun noOlderMushafMeansThisIsAFirstInstall() {
        val v2 = release(2, "pages/001.json" to text(1, 100))
        assertEquals(Result.NoBase, updater(FakeSource(v2), v2).run())
    }

    @Test
    fun aWholeFolderAlreadyThereIsCurrent() {
        installed(v1)
        val source = FakeSource(v1)
        assertEquals(Result.Current, updater(source, v1).run())
        assertTrue(source.requests.isEmpty())
    }

    @Test
    fun neighbouringFilesComeInOneRequestAndFarOnesInTwo() {
        val gap = random(31, 700_000)
        val old = release(1, "pages/001.json" to text(1, 5_000), "fonts/gap.ttf" to gap, "pages/002.json" to text(2, 5_000), "pages/003.json" to text(3, 5_000))
        installed(old)
        val v2 = release(
            2,
            "pages/001.json" to text(41, 5_100),
            "fonts/gap.ttf" to gap,
            "pages/002.json" to text(42, 5_100),
            "pages/003.json" to text(43, 5_100),
        )
        val source = FakeSource(v2)
        assertEquals(Result.Updated, updater(source, v2).run())
        assertEquals(2, source.requests.size) // 001 alone, then 002 and 003 together
    }
}
