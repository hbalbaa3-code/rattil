package dev.rattil

import android.os.Handler
import android.os.Looper
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.ComposeTestRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import org.junit.rules.ExternalResource

/**
 * Keeps the app's effects on the main thread under test, as on a phone. Compose's test rule goes on
 * with an effect on whatever thread woke it: after a page loaded, a worker's, beside the main
 * thread's own layout ("performMeasureAndLayout called during measure layout", Android 15, 31 Dec 2026).
 * With [dispatcher] given to the rule they wait in its queue instead, and this runs the queue on
 * the main thread: at every look whether the app is idle, and a few times a frame in between.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainEffects(val dispatcher: TestDispatcher = StandardTestDispatcher()) {
    private val main = Handler(Looper.getMainLooper())

    private val atEveryLook = object : IdlingResource {
        override val isIdleNow: Boolean
            get() {
                if (Looper.myLooper() == Looper.getMainLooper()) dispatcher.scheduler.runCurrent()
                return true
            }
    }

    private val between = object : Runnable {
        override fun run() {
            dispatcher.scheduler.runCurrent()
            main.postDelayed(this, 20)
        }
    }

    /** Inside the compose rule (a higher order), so it stops before the app does. */
    fun rule(compose: ComposeTestRule) = object : ExternalResource() {
        override fun before() {
            compose.registerIdlingResource(atEveryLook)
            main.post(between)
        }

        override fun after() {
            main.removeCallbacks(between)
            compose.unregisterIdlingResource(atEveryLook)
        }
    }
}