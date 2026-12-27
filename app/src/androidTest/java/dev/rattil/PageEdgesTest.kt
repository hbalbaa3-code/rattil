package dev.rattil

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** All 604 pages as a phone draws them (PageEdges): no stroke at the edge of the page's layer. */
@RunWith(AndroidJUnit4::class)
class PageEdgesTest {
    @Test
    fun noStrokeIsCut() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as RattilApp
        val cut = PageEdges.cut(app, File(app.getExternalFilesDir(null), "shots"))
        assertTrue("strokes cut at the page's edge (edges.txt): ${cut.take(8)}", cut.isEmpty())
    }
}
