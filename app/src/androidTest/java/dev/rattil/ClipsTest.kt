package dev.rattil

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.data.MushafData
import dev.rattil.model.AppState
import dev.rattil.model.Khatma
import dev.rattil.model.PlanMode
import dev.rattil.model.markRead
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Short screen recordings for the studio's TikTok (tiktok-clips branch only; never part of the
 * test bot). Each clip drives the real app at a person's pace, with the clock moving as it would,
 * and records the screen with screenrecord from its first frame to its last. The language is set
 * by the workflow before the app opens.
 */
@RunWith(AndroidJUnit4::class)
class ClipsTest {
    private val effects = MainEffects()
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @get:Rule(order = 0)
    val compose = createAndroidComposeRule<MainActivity>(effects.dispatcher)
    @get:Rule(order = 2)
    val effectsOnMain = effects.rule(compose)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app get() = compose.activity.application as RattilApp
    private val vm get() = ViewModelProvider(compose.activity)[MainViewModel::class.java]
    private val today = LocalDate.now().toEpochDay()
    private val clip = InstrumentationRegistry.getArguments().getString("clip") ?: "clip"
    private var recorder: android.os.ParcelFileDescriptor? = null

    /** The first launch: the introduction, a month of thirty days, then Home with today's portion. */
    @Test
    fun plan() {
        val lang = compose.activity.resources.configuration.locales[0]?.language ?: "en"
        waitFor(30_000) { has("intro-lang-$lang") || has("intro-lang-en") }
        record()
        live(4_500)
        tap("intro-next"); waitFor(30_000) { has("first-page-mushaf") }; live(2_500)
        tap("first-plan"); waitFor { has("intro-name") }; live(1_800)
        tap("intro-later"); live(1_800)
        tap("intro-next"); live(3_200)
        tap("intro-next"); waitFor { has("intro-split") }; live(2_600)
        tap("intro-next"); waitFor { has("intro-remind") }; live(1_600)
        tap("remind-later"); waitFor { has("intro-letter") }; live(5_500)
        tap("intro-begin"); waitFor(30_000) { readShown() }; live(4_500)
        stop()
    }

    /** Home's thirty beads, the page that ends the second juz', its card, and the bead filled. */
    @Test
    fun bead() {
        begin(fresh())
        record()
        live(3_500)
        readButton().performClick()
        waitFor(30_000) { has("mushaf-page-41") }
        live(Math.max(2_500L, dev.rattil.model.Pace.MIN_TURN_MILLIS + 600))
        compose.onNodeWithTag("mushaf-page-41").performTouchInput { click(Offset(width * 0.1f, height / 2f)) }
        waitFor(20_000) { has("closing-card") }
        live(4_500)
        compose.onNodeWithText(compose.activity.getString(R.string.moment_continue)).performClick()
        waitFor { !has("closing-card") }
        live(800)
        if (!has("reader-home")) compose.onNodeWithTag("reader-page-42").performTouchInput { click(center) }
        waitFor { has("reader-home") }
        live(600)
        tap("reader-home")
        waitFor { readShown() }
        live(4_000)
        stop()
    }

    /** An ayah held on the page: al-Tafsir al-Muyassar's meaning of it. */
    @Test
    fun meaning() {
        check(dev.rattil.BuildConfig.MEANING) { "this build has no meanings" }
        begin(fresh())
        record()
        live(2_000)
        readButton().performClick()
        waitFor(30_000) { has("mushaf-page-41") }
        live(2_500)
        compose.onNodeWithTag("reader-page-41").performTouchInput { longClick(center) }
        waitFor { has("meaning-sheet") }
        live(7_000)
        tap("meaning-close")
        waitFor { !has("meaning-sheet") }
        live(1_500)
        stop()
    }

    /** Three days missed: Home asks, the days are shared out over the rest of the plan. */
    @Test
    fun missed() {
        fun readOn(k: Khatma, pages: Int, day: Long): Khatma {
            var x = k
            repeat(pages) { x = x.markRead(x.pagesDone + 1, day) }
            return x
        }
        val missed = readOn(dev.rattil.model.Plans.finishBy(today - 4, today + 25, 41), 21, today - 4)
        begin(missed)
        waitFor { has("gap-notice") }
        compose.onNodeWithTag("gap-notice").performScrollTo()
        record()
        live(5_000)
        compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("gap-notice")))[0].performClick()
        live(4_500)
        stop()
    }

    // ---- helpers

    private fun fresh() = Khatma(
        mode = PlanMode.FinishBy,
        planStart = today,
        planStartDone = 40,
        targetDay = today + 29,
        pace = 0,
        pagesDone = 40,
        startedOn = today - 3,
    )

    /** Past the introduction, the Mushaf ready, [khatma] as the reader's own, on Home. */
    private fun begin(khatma: Khatma) {
        runBlocking { app.container.store.update { AppState(settings = it.settings.copy(introSeen = true), khatma = khatma) } }
        compose.runOnUiThread {
            app.container.mushaf.showForTour(MushafData.Status.Ready)
            vm.dropRibbon()
            vm.home()
        }
        compose.waitForIdle()
        waitFor(30_000) { readShown() }
        live(1_000)
    }

    /** The screen recorded from now until [stop]. */
    private fun record() {
        instrumentation.uiAutomation.executeShellCommand("rm -f /sdcard/$clip.mp4").close()
        recorder = instrumentation.uiAutomation.executeShellCommand("screenrecord --bit-rate 12000000 --time-limit 170 /sdcard/$clip.mp4")
        Thread.sleep(1_200)
    }

    private fun stop() {
        instrumentation.uiAutomation.executeShellCommand("pkill -INT screenrecord").close()
        Thread.sleep(3_000)
        recorder?.close()
    }

    /** Time goes by as on a phone: the app's clock moves a frame at a time while the screen is drawn. */
    private fun live(ms: Long) {
        var t = 0L
        while (t < ms) {
            compose.mainClock.advanceTimeBy(16)
            Thread.sleep(12)
            t += 16
        }
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performClick()
    }

    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun shown(id: Int) = compose.onAllNodesWithText(compose.activity.getString(id)).fetchSemanticsNodes().isNotEmpty()
    private fun readShown() = shown(R.string.continue_reading) || shown(R.string.start_reading)
    private fun readButton() =
        if (shown(R.string.continue_reading)) compose.onNodeWithText(compose.activity.getString(R.string.continue_reading))
        else compose.onNodeWithText(compose.activity.getString(R.string.start_reading))
    private fun waitFor(timeout: Long = 15_000, condition: () -> Boolean) = compose.waitUntil(timeout, condition)
}
