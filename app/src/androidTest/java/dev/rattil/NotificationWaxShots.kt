package dev.rattil

import android.app.NotificationManager
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.rattil.model.AppIcon
import dev.rattil.model.Khatma
import dev.rattil.model.PlanMode
import dev.rattil.notify.AwayReminder
import dev.rattil.notify.Notices
import dev.rattil.notify.SittingReminders
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/**
 * Rattil's reminders in the notification shade in every wax (owner, 2 Jan 2027: the icon there
 * follows the wax chosen in Settings): the sitting reminder and the word after days away, each
 * in the five waxes, photographed opened out. ci/ui-test.sh runs it twice, in light and in dark
 * mode (`-e look light|dark`), after the tour in English and Arabic and on the oldest Android.
 * It also checks that a reminder still showing takes a new wax at once ([Notices.relabel]).
 * Pictures in shots/waxes, named `<prefix>-<look>-<wax>-<reminder>.jpg`.
 */
@RunWith(AndroidJUnit4::class)
class NotificationWaxShots {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as RattilApp
    private val look = InstrumentationRegistry.getArguments().getString("look") ?: "light"
    private val prefix = InstrumentationRegistry.getArguments().getString("prefix") ?: "en"
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val today = LocalDate.now().toEpochDay()

    private fun khatma() = Khatma(
        mode = PlanMode.FinishBy,
        planStart = today,
        planStartDone = 40,
        targetDay = today + 29,
        pace = 0,
        pagesDone = 40,
        startedOn = today - 3,
    )

    @Test
    fun everyWax() {
        shell("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        for (icon in AppIcon.choices) {
            val state = runBlocking {
                app.container.store.update { it.copy(khatma = khatma(), settings = it.settings.copy(icon = icon)) }
                app.container.store.state.first()
            }
            manager.cancelAll()
            SittingReminders.remind(app, state)
            shade("${icon.name.lowercase()}-sitting")
            val shown = manager.activeNotifications.firstOrNull { it.id == SittingReminders.NOTIFICATION }
            if (shown != null) {
                assertEquals(app.getColor(Notices.colorOf(icon)), shown.notification.color)
                assertEquals(icon.name, shown.notification.extras.getString(Notices.KEY_WAX))
            }
            manager.cancelAll()
            AwayReminder.showForTour(app, state, 3)
            shade("${icon.name.lowercase()}-away")
            val away = manager.activeNotifications.first { it.id == AwayReminder.NOTIFICATION }
            assertEquals(app.getColor(Notices.colorOf(icon)), away.notification.color)
        }
        // A new wax while a word is showing: it is said again in the new colour at once.
        manager.cancelAll()
        val before = runBlocking {
            app.container.store.update { it.copy(settings = it.settings.copy(icon = AppIcon.Emerald)) }
            app.container.store.state.first()
        }
        AwayReminder.showForTour(app, before, 3)
        Thread.sleep(500)
        runBlocking {
            app.container.store.update { it.copy(settings = it.settings.copy(icon = AppIcon.Oxblood)) }
            Notices.relabel(app)
        }
        Thread.sleep(500)
        val again = manager.activeNotifications.first { it.id == AwayReminder.NOTIFICATION }
        assertEquals(app.getColor(Notices.colorOf(AppIcon.Oxblood)), again.notification.color)
        manager.cancelAll()
        runBlocking { app.container.store.update { it.copy(settings = it.settings.copy(icon = AppIcon.Emerald)) } }
    }

    private fun shade(name: String) {
        Thread.sleep(800)
        shell("cmd statusbar expand-notifications")
        Thread.sleep(1_500)
        instrumentation.uiAutomation.takeScreenshot()?.let { save(name, it) }
        shell("cmd statusbar collapse")
        Thread.sleep(500)
    }

    private fun save(name: String, bitmap: Bitmap) {
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "shots/waxes").apply { mkdirs() }
        File(dir, "$prefix-$look-$name.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    }

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).close()
    }
}
