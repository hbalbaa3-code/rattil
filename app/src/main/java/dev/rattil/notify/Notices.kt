package dev.rattil.notify

import android.app.NotificationManager
import android.content.Context
import android.content.res.Resources
import dev.rattil.RattilApp
import dev.rattil.ui.uiResources
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Rattil's notifications speak Rattil's own language, never the phone's (owner, 14 Dec 2026: "not
 * only the widgets but the notifications too"). Each one is written from [uiResources] when it is
 * posted and carries the language it was written in ([KEY_LANGUAGE]). After a switch of language,
 * [relabel] renames the channels Android's settings list for Rattil and says again, in the new
 * language and without a sound, any of Rattil's notifications still showing (its time kept).
 */
object Notices {
    /** The language a notification was written in, kept in its extras. */
    internal const val KEY_LANGUAGE = "dev.rattil.language"

    private val lock = Mutex()

    /** The language [res] writes in, as kept in a notification. */
    internal fun languageOf(res: Resources): String = res.configuration.locales[0]?.toLanguageTag().orEmpty()

    /**
     * After a switch of language (and on each start, for a switch made in the phone's settings):
     * the channels Rattil has made renamed, and its notifications still showing said again in
     * Rattil's language. Asks the system for the language, so never on the main thread.
     */
    suspend fun relabel(context: Context) = lock.withLock {
        val app = context.applicationContext
        val manager = app.getSystemService(NotificationManager::class.java) ?: return@withLock
        val res = app.uiResources()
        // Only channels that already exist: a reader who never turned reminders on sees none.
        SittingReminders.channel(manager, res, onlyIfMade = true)
        AwayReminder.channel(manager, res, onlyIfMade = true)
        if (!SittingReminders.allowed(app)) return@withLock
        val language = languageOf(res)
        val showing = runCatching { manager.activeNotifications }.getOrNull().orEmpty()
            .filter { it.notification.extras.getString(KEY_LANGUAGE) != language }
        if (showing.isEmpty()) return@withLock
        val state = (app as RattilApp).container.store.state.first()
        for (shown in showing) {
            when (shown.id) {
                SittingReminders.NOTIFICATION -> SittingReminders.sayAgain(app, state, shown)
                AwayReminder.NOTIFICATION -> AwayReminder.sayAgain(app, state, shown)
            }
        }
    }
}
