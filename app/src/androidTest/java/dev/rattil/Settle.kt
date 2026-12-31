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
    val waiting = Thread {
        try { wait() } catch (t: Throwable) { error = t } finally { done.countDown() }
    }.apply { isDaemon = true; start() }
    if (done.await(FREE_AFTER, TimeUnit.SECONDS)) {
        error?.let { throw it }
        return
    }
    // Android 15: a screen the language switch closed can stay on Compose test's list of
    // resumed screens with a layout it will never do, being off the window, and the wait never
    // ends while the live screen is settled and drawn (bot, 11 Dec: in every version of Home,
    // the old one too). That closed screen is laid out once, where nobody sees it.
    note(instrumentation, "$after: still waiting at ${waiting.stackTrace.take(30).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }}")
    val freed = freeClosedScreens()
    note(instrumentation, "$after: ${freed.ifEmpty { listOf("nothing closed to free") }}")
    if (done.await(seconds - FREE_AFTER, TimeUnit.SECONDS)) {
        error?.let { throw it }
        return
    }
    throw AssertionError("the app never settled $after ($seconds s; freed: $freed): ${busy(instrumentation)}")
}

/**
 * Makes [change] (a language switch) and waits until Android has closed the screen and opened it
 * again. Asked too early, Compose's test library picks the old screen, still on its window, to tell it
 * when a frame is done; closed in between, that screen never does, and waitForIdle never ends (found
 * 31 Dec 2026 on Android 15; it had cut off one journey in four). A change that opens nothing
 * again (the language it already had) goes on after [seconds].
 */
fun reopening(instrumentation: Instrumentation, seconds: Long = 5, change: () -> Unit) {
    fun resumed(): Int? {
        var id: Int? = null
        instrumentation.runOnMainSync {
            id = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).firstOrNull()?.let(System::identityHashCode)
        }
        return id
    }
    val before = resumed()
    instrumentation.runOnMainSync(change)
    val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds)
    while (System.nanoTime() < end) {
        val now = resumed()
        if (now != null && now != before) return
        Thread.sleep(50)
    }
}

private const val FREE_AFTER = 20L

/** Lays out, once, any closed screen's Compose view still waiting for a layout. */
private fun freeClosedScreens(): List<String> {
    val freed = mutableListOf<String>()
    val listed = CountDownLatch(1)
    Handler(Looper.getMainLooper()).post {
        try {
            val monitor = ActivityLifecycleMonitorRegistry.getInstance()
            for (stage in listOf(Stage.DESTROYED, Stage.STOPPED)) for (a in monitor.getActivitiesInStage(stage)) {
                for (v in composeViews(a.window.decorView)) {
                    if (v.isAttachedToWindow) continue
                    val pending = runCatching { v.javaClass.getMethod("getHasPendingMeasureOrLayout").invoke(v) == true }.getOrDefault(false)
                    if (!pending) continue
                    val done = runCatching { v.javaClass.getMethod("measureAndLayoutForTest").invoke(v) }
                    val after = runCatching { v.javaClass.getMethod("getHasPendingMeasureOrLayout").invoke(v) }.getOrNull()
                    freed += "${a.javaClass.simpleName} $stage: " + done.fold({ "laid out, still pending=$after" }, { "could not lay out ($it)" })
                }
            }
        } finally { listed.countDown() }
    }
    if (!listed.await(5, TimeUnit.SECONDS)) freed += "the main thread did not answer in 5 s"
    freed += forgetDetachedRoots()
    return freed
}

/**
 * Takes off Compose test's list of resumed screens any screen no longer on a window. The list
 * is kept by the test library and reached by reflection; when that fails, says what it found.
 */
private fun forgetDetachedRoots(): String = runCatching {
    val callback = androidx.compose.ui.platform.ViewRootForTest.onViewCreatedCallback
        ?: return "no Compose test list to clean"
    fun registryIn(o: Any, depth: Int): Any? {
        if (o.javaClass.name.endsWith("ComposeRootRegistry")) return o
        if (depth == 0) return null
        // Every field up the class line: the callback is a function reference to the registry,
        // whose receiver is kept by Kotlin's CallableReference, a superclass (bot, 11 Dec: "no
        // Compose test list" every time a closed screen stayed listed).
        val all = generateSequence(o.javaClass as Class<*>?) { it.superclass }.flatMap { it.declaredFields.asSequence() }
        for (f in all) {
            if (java.lang.reflect.Modifier.isStatic(f.modifiers)) continue
            if (runCatching { f.isAccessible = true }.isFailure) continue
            val v = runCatching { f.get(o) }.getOrNull() ?: continue
            registryIn(v, depth - 1)?.let { return it }
        }
        return null
    }
    val registry = registryIn(callback, 2) ?: return "no Compose test list in ${callback.javaClass.name}"
    val fields = registry.javaClass.declaredFields.onEach { it.isAccessible = true }
    val roots = fields.firstOrNull { it.name.contains("resumedRoots") }?.get(registry) as? MutableSet<*>
        ?: return "no list of resumed screens among ${fields.map { it.name }}"
    val lock = fields.firstOrNull { it.name == "lock" }?.get(registry) ?: registry
    val gone = synchronized(lock) {
        val stale = roots.filter { r -> (r as? androidx.compose.ui.platform.ViewRootForTest)?.view?.isAttachedToWindow == false }
        @Suppress("UNCHECKED_CAST") (roots as MutableSet<Any?>).removeAll(stale.toSet())
        stale.size
    }
    "took $gone closed screen(s) off Compose test's list of ${roots.size + gone}"
}.getOrElse { "could not clean Compose test's list ($it)" }

/** One line in settle.txt beside the screenshots, so a run shows when a closed screen was freed. */
private fun note(instrumentation: Instrumentation, line: String) {
    runCatching {
        val dir = java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }
        java.io.File(dir, "settle.txt").appendText(line + "\n")
    }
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
    // What the main thread is at, and what is queued on it: Espresso waits for that queue to empty.
    val main = Looper.getMainLooper()
    val stack = main.thread.stackTrace.take(25).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
    val queue = mutableListOf<String>()
    runCatching { main.dump({ queue += it.trim() }, "") }
    note(instrumentation, "main thread: $stack")
    note(instrumentation, "queued on it: ${queue.take(60).joinToString(" | ")}")
    return "Compose: ${infos.size} recomposer(s) [${recomposers.joinToString("; ")}]; " +
        "screens: " + (if (screensRead) screens.joinToString(", ").ifEmpty { "none" } else "the main thread did not answer in 5 s")
}

private fun composeViews(v: android.view.View): List<android.view.View> =
    if (v.javaClass.name == "androidx.compose.ui.platform.AndroidComposeView") listOf(v)
    else if (v is android.view.ViewGroup) (0 until v.childCount).flatMap { composeViews(v.getChildAt(it)) }
    else emptyList()
