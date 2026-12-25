package dev.rattil.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.rattil.RattilApp
import dev.rattil.ui.dayClockAt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * The widgets redrawn at the moments they change by themselves (tester, build 218): the reading
 * day's start (Fajr, or the reader's earlier time), sunrise and Maghrib (the sun and the crescent),
 * and Isha (the night's sky, and the night look). Android's own half-hourly redraw came up to
 * thirty minutes late. One inexact alarm at a time, allowed while the phone dozes, no permission;
 * each redraw arms the next. Also after the phone starts (a widget was left on its loading card
 * until Rattil was opened) and when the phone's language changes.
 */
object WidgetTicks {
    private const val CODE = 7_301

    /** A minute past each moment, so the clock has turned when the widget is drawn. */
    private const val PAST_MS = 60_000L

    /** After the phone starts: a first redraw now, and one more once the phone has settled. */
    private const val AFTER_BOOT_MS = 45_000L

    suspend fun arm(context: Context) {
        val state = (context.applicationContext as RattilApp).container.store.state.first()
        val now = Instant.now()
        val at = next(state.settings, now) ?: return
        set(context, at)
    }

    /** The next moment after [now] the widgets change, in epoch millis. */
    internal fun next(settings: dev.rattil.model.Settings, now: Instant): Long? {
        for (days in 0L..1L) {
            val clock = dayClockAt(settings.city, now.plusSeconds(days * 86_400L), settings = settings)
            val t = clock.times
            val moments = listOf(clock.start, t.sunrise, t.maghrib, t.isha).distinct().sorted()
            for (minute in moments) {
                val at = clock.date.atStartOfDay(clock.zone).plusMinutes(minute.toLong()).toInstant().toEpochMilli() + PAST_MS
                if (at > now.toEpochMilli()) return at
            }
        }
        return null
    }

    private fun set(context: Context, at: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            CODE,
            Intent(context, Tick::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending) }
    }

    private fun redraw(context: Context, rearm: Boolean, then: () -> Unit) {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                runCatching { Widgets.refresh(context.applicationContext) }
                if (rearm) runCatching { arm(context.applicationContext) }
            } finally {
                then()
            }
        }
    }

    /** One of the moments: redraw, and arm the next. */
    class Tick : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pending = goAsync()
            redraw(context, rearm = true) { pending.finish() }
        }
    }

    /** The phone started, Rattil was updated, or the phone's language changed. */
    class Wake : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pending = goAsync()
            redraw(context, rearm = true) {
                // Right after a start Glance's sessions may not be ready yet: once more, a little later.
                if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
                    set(context.applicationContext, System.currentTimeMillis() + AFTER_BOOT_MS)
                }
                pending.finish()
            }
        }
    }
}
