package dev.rattil

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.data.MushafData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * All 604 pages as a phone draws them (PageEdges): no stroke or quarter star at the edge of
 * the page's layer. Run after the journey, on the Mushaf it downloaded, apart from it.
 */
@RunWith(AndroidJUnit4::class)
class PageEdgesTest {
    @Test
    fun noStrokeIsCut() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as RattilApp
        val mushaf = app.container.mushaf
        if (mushaf.status.value != MushafData.Status.Ready) {
            mushaf.download()
            withTimeout(15 * 60_000L) { mushaf.status.first { it == MushafData.Status.Ready || it is MushafData.Status.Failed } }
        }
        assertEquals(MushafData.Status.Ready, mushaf.status.value)
        val cut = PageEdges.cut(app, File(app.getExternalFilesDir(null), "shots"))
        assertTrue("strokes cut at the page's edge (edges.txt): ${cut.take(8)}", cut.isEmpty())
    }
}
