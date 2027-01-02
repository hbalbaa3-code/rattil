package dev.rattil.notify

import android.app.NotificationManager
import android.content.Context
import android.content.res.Resources
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import dev.rattil.R
import dev.rattil.RattilApp
import dev.rattil.model.AppIcon
import dev.rattil.model.AppState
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
 *
 * Each also takes the colour of the wax chosen for the icon in Settings ([color]; owner, 2 Jan
 * 2027: "should follow the chosen icon color") and carries it ([KEY_WAX]); after a new wax,
 * [relabel] says again, the same way, any still showing in the old one.
 */
object Notices {
    /** The language a notification was written in, kept in its extras. */
    internal const val KEY_LANGUAGE = "dev.rattil.language"

    /** The wax a notification was coloured with, kept in its extras. */
    internal const val KEY_WAX = "dev.rattil.wax"

    private val lock = Mutex()

    /** The colour resource of [icon]'s wax (the retired frameless test reads as emerald). */
    @ColorRes
    internal fun colorOf(icon: AppIcon): Int = when (icon.current) {
        AppIcon.Emerald, AppIcon.EmeraldPlain -> R.color.notification_emerald
        AppIcon.Oxblood -> R.color.notification_oxblood
        AppIcon.Sapphire -> R.color.notification_sapphire
        AppIcon.Gold -> R.color.notification_gold
        AppIcon.Pearl -> R.color.notification_pearl
    }

    /** The colour a notification takes now: the wax of the icon [state] chose. */
    internal fun color(context: Context, state: AppState): Int = ContextCompat.getColor(context, colorOf(state.settings.icon))

    /** The name of the wax kept in a notification written from [state]. */
    internal fun waxOf(state: AppState): String = state.settings.icon.current.name

    /** The language [res] writes in, as kept in a notification. */
    internal fun languageOf(res: Resources): String = res.configuration.locales[0]?.toLanguageTag().orEmpty()

    /**
     * After a switch of language (and on each start, for a switch made in the phone's settings):
     * the channels Rattil has made renamed, and its notifications still showing said again in
     * Rattil's language. After a new wax for the icon, those still showing in another wax are
     * said again in the new one. Asks the system for the language, so never on the main thread.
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
        val state = (app as RattilApp).container.store.state.first()
        val wax = waxOf(state)
        val showing = runCatching { manager.activeNotifications }.getOrNull().orEmpty()
            .filter { it.notification.extras.getString(KEY_LANGUAGE) != language || it.notification.extras.getString(KEY_WAX) != wax }
        if (showing.isEmpty()) return@withLock
        for (shown in showing) {
            when (shown.id) {
                SittingReminders.NOTIFICATION -> SittingReminders.sayAgain(app, state, shown)
                AwayReminder.NOTIFICATION -> AwayReminder.sayAgain(app, state, shown)
            }
        }
    }
}
