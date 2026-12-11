package dev.rattil

import android.app.Instrumentation
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Recomposer
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * [wait] (a waitForIdle), given up after [seconds] with what the app was still doing, instead of
 * the bot hanging until the run's time limit (the journey's language switches on Android 15,
 * 11 Dec: 45 minutes with Home settled on screen and no word of why).
 */
fun settle(instrumentation: Instrumentation, after: String, seconds: Long = 60, wait: () -> Unit) {
    val done = CountDownLatch(1)
    var error: Throwable? = null
    Thread {
        try { wait() } catch (t: Throwable) { error = t } finally { done.countDown() }
    }.apply { isDaemon = true; start() }
    if (done.await(seconds, TimeUnit.SECONDS)) {
        error?.let { throw it }
        return
    }
    throw AssertionError("the app never settled $after ($seconds s): ${busy(instrumentation)}")
}

/** What keeps Compose from settling: recompositions still counting up, and every screen alive. */
private fun busy(instrumentation: Instrumentation): String {
    fun counts() = Recomposer.runningRecomposers.value.map { it.changeCount }
    val before = counts()
    Thread.sleep(2_000)
    val infos = Recomposer.runningRecomposers.value.toList()
    val recomposers = infos.mapIndexed { i, info ->
        val state = runBlocking { withTimeoutOrNull(1_000) { info.state.first() } }
        val moved = info.changeCount - (before.getOrNull(i) ?: info.changeCount)
        "$state, $moved recompositions in 2 s"
    }
    val screens = mutableListOf<String>()
    val listed = CountDownLatch(1)
    Handler(Looper.getMainLooper()).post {
        val monitor = ActivityLifecycleMonitorRegistry.getInstance()
        for (stage in Stage.values()) for (a in monitor.getActivitiesInStage(stage)) {
            val views = composeViews(a.window.decorView)
            val pending = views.joinToString("/") { v ->
                val m = runCatching { v.javaClass.getMethod("getHasPendingMeasureOrLayout").invoke(v) }.getOrElse { "?" }
                "attached=${v.isAttachedToWindow} shown=${v.isShown} layoutPending=$m"
            }
            screens += "${a.javaClass.simpleName}@${Integer.toHexString(System.identityHashCode(a))} $stage [$pending]"
        }
        listed.countDown()
    }
    val screensRead = listed.await(5, TimeUnit.SECONDS)
    return "Compose: ${infos.size} recomposer(s) [${recomposers.joinToString("; ")}]; " +
        "screens: " + (if (screensRead) screens.joinToString(", ").ifEmpty { "none" } else "the main thread did not answer in 5 s")
}

private fun composeViews(v: android.view.View): List<android.view.View> =
    if (v.javaClass.name == "androidx.compose.ui.platform.AndroidComposeView") listOf(v)
    else if (v is android.view.ViewGroup) (0 until v.childCount).flatMap { composeViews(v.getChildAt(it)) }
    else emptyList()
