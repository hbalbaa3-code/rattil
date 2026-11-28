package dev.rattil

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.data.MushafData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The Play install: the app built from the bundle with its `mushaf` install-time asset pack
 * (bundletool's universal APK), on a cleared phone. The Mushaf must be there at once, read
 * from the pack, with nothing downloaded, and its pages must draw.
 */
@RunWith(AndroidJUnit4::class)
class BundledTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun theMushafComesWithTheApp() {
        val app = compose.activity.application as RattilApp
        val mushaf = app.container.mushaf
        assertTrue("the pack is in the app's assets", mushaf.bundled)
        assertEquals(MushafData.Status.Ready, mushaf.status.value)
        runBlocking { app.container.store.update { it.copy(settings = it.settings.copy(introSeen = true)) } }
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        for (page in listOf(1, 50, 604)) {
            compose.runOnUiThread { vm.openReader(page) }
            compose.waitUntil(30_000) { compose.onAllNodesWithTag("mushaf-page-$page").fetchSemanticsNodes().isNotEmpty() }
            compose.waitForIdle()
            Thread.sleep(800)
            val shot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: continue
            val dir = File(compose.activity.getExternalFilesDir(null), "shots/bundled").apply { mkdirs() }
            File(dir, "page-$page.jpg").outputStream().use { shot.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            compose.runOnUiThread { vm.back() }
        }
        assertTrue("nothing was downloaded", !File(compose.activity.filesDir, "mushaf").exists())
    }
}
