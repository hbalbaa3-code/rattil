package dev.rattil

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.rattil.data.HttpMushafSource
import dev.rattil.data.Hashes
import dev.rattil.data.RateLimited
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * The Mushaf updates by reading files out of the release's zip by byte range, so the phone's own
 * HTTP stack must really do it: GitHub answers the download with a redirect to its CDN, which has to
 * keep the Range header and answer 206 with the right bytes. These are entries of the published
 * mushaf-v1.zip (as tools/files_manifest.py lists them), read back and checked against their hashes.
 */
@RunWith(AndroidJUnit4::class)
class RangeFetchTest {
    private val source = HttpMushafSource(
        "https://github.com/hbalbaa3-code/rattil-data/releases/download/mushaf-v1/",
        "mushaf-v1.json",
        "mushaf-v1.zip",
    )

    private class Entry(val offset: Long, val csize: Long, val size: Int, val sha256: String)

    private val page1 = Entry(47011, 172, 453, "91b578c25cac6ef886ddfe53755162f103411b61ec7ad6fbdbb82d8c74dd21be")
    private val page2 = Entry(97323, 206, 488, "84b0b7a3cfedc80fdc6705c8ca6f4ebbbad08e5af7b9037c97edd1ea3745d28c")
    private val basmala = Entry(109933603, 201619, 327564, "e1411241a8aa6758cf53d2f4d58af58226e57240b57502dc8a57473d2b459aea")

    /** GitHub may throttle a burst: wait as it asks, a couple of times. */
    private fun range(offset: Long, length: Long): ByteArray {
        for (attempt in 1..3) {
            try {
                return source.range(offset, length)
            } catch (e: RateLimited) {
                if (attempt == 3) throw e
                Thread.sleep(e.retryAfterSeconds.coerceIn(1, 60) * 1000)
            }
        }
        error("unreachable")
    }

    private fun inflate(raw: ByteArray) =
        InflaterInputStream(ByteArrayInputStream(raw + 0.toByte()), Inflater(true)).readBytes()

    private fun check(e: Entry, raw: ByteArray) {
        assertEquals(e.csize.toInt(), raw.size)
        val data = inflate(raw)
        assertEquals(e.size, data.size)
        assertEquals(e.sha256, Hashes.sha256(data))
    }

    @Test
    fun oneSmallFileComesBackByRange() {
        check(page1, range(page1.offset, page1.csize))
    }

    @Test
    fun aLargerFileComesBackByRange() {
        check(basmala, range(basmala.offset, basmala.csize))
    }

    @Test
    fun twoFilesComeBackInOneRequestAndAreCutApart() {
        val from = page1.offset
        val blob = range(from, page2.offset + page2.csize - from)
        assertTrue(blob.size > 50_000)
        check(page1, blob.copyOfRange(0, page1.csize.toInt()))
        val at = (page2.offset - from).toInt()
        check(page2, blob.copyOfRange(at, at + page2.csize.toInt()))
    }

    @Test
    fun theManifestDownloadsWhole() {
        val text = source.manifest().decodeToString()
        assertTrue(text.contains("0c9691d355c9e3cf0e552688118de5c108f155323185921ab0999e9cdef10d90"))
    }
}
