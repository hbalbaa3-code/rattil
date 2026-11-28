package dev.rattil

import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.KeyEvent
import android.view.Window
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

/**
 * How smoothly pages turn: sixteen turns with the volume keys (eight on, eight back) while the
 * window reports how long each frame took. Runs after the journey (the Mushaf is downloaded),
 * outside the Compose test rule so frames come from the real clock, with animations switched
 * on for it. The emulator draws in software, so the numbers are for comparing builds, not a
 * verdict on a phone. Writes `frames.txt` next to the screenshots; never fails the build.
 */
@RunWith(AndroidJUnit4::class)
class SmoothnessTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).close()
    }

    @Test
    fun pageTurns() {
        val context = instrumentation.targetContext
        shell("settings put global animator_duration_scale 1")
        try {
            // A yardstick first: Home scrolled up and down, the simplest motion in the app. The
            // turns only mean something next to it, on an emulator that draws in software.
            val home = ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use { scenario ->
                Thread.sleep(4_000)
                measure(scenario) {
                    repeat(4) {
                        shell("input swipe 540 1900 540 700 400")
                        Thread.sleep(900)
                        shell("input swipe 540 700 540 1900 400")
                        Thread.sleep(900)
                    }
                }
            }
            val intent = Intent(context, MainActivity::class.java)
                .setAction("dev.rattil.action.READ")
                .putExtra(MainActivity.EXTRA_PAGE, 100)
            val turns = ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                Thread.sleep(5_000)
                measure(scenario) {
                    repeat(8) {
                        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_VOLUME_DOWN)
                        Thread.sleep(1_000)
                    }
                    repeat(8) {
                        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_VOLUME_UP)
                        Thread.sleep(1_000)
                    }
                }
            }
            val dir = File(context.getExternalFilesDir(null), "shots").apply { mkdirs() }
            File(dir, "frames.txt").writeText("Page turns (16): ${summary(turns)}. Home scroll, for scale: ${summary(home)}. Emulator, software drawing.")
        } finally {
            shell("settings put global animator_duration_scale 0")
        }
    }

    /** Frame times (ms) reported by the window while [action] runs. */
    private fun measure(scenario: ActivityScenario<MainActivity>, action: () -> Unit): List<Double> {
        val frames = mutableListOf<Long>()
        val thread = HandlerThread("frames").apply { start() }
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 0L) {
                synchronized(frames) { frames += metrics.getMetric(FrameMetrics.TOTAL_DURATION) }
            }
        }
        scenario.onActivity { it.window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper)) }
        action()
        scenario.onActivity { it.window.removeOnFrameMetricsAvailableListener(listener) }
        thread.quitSafely()
        return synchronized(frames) { frames.map { it / 1_000_000.0 }.sorted() }
    }

    private fun summary(ms: List<Double>): String {
        if (ms.isEmpty()) return "no frames"
        fun at(q: Double) = ms[((ms.size - 1) * q).toInt()]
        return String.format(
            Locale.ROOT,
            "%d frames, median %.0f ms, p90 %.0f ms, worst %.0f ms",
            ms.size, at(0.5), at(0.9), ms.last(),
        )
    }
}
