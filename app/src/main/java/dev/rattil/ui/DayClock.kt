package dev.rattil.ui

import androidx.compose.runtime.Composable
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.rattil.model.Cities
import dev.rattil.model.City
import dev.rattil.model.DayTimes
import dev.rattil.model.PrayerTimes
import dev.rattil.model.ReadingDay
import dev.rattil.model.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Where the day stands: today's prayer times for the city and the minute it is now, both on
 * the city's own clock when one is chosen (someone in Cairo may follow London), else the phone's.
 * [date] and [minute] are the calendar's (the sky, the prayer of the hour, the reminders' alarms);
 * [day] and [dayMinute] are the reading day's, which ends at Fajr, not midnight (model/ReadingDay.kt).
 */
class DayClock(
    val city: City,
    val times: DayTimes,
    val minute: Int,
    val zone: ZoneId,
    val date: LocalDate,
    /** The minute the reading day begins (ReadingDay.start). */
    val start: Int = times.fajr,
) {
    /** The reading day (epoch days): after midnight and before Fajr, still the day before. */
    val day: Long get() = ReadingDay.day(date.toEpochDay(), minute, start)

    /** The minute on the reading day: before Fajr it runs on past 24:00, for the sittings. */
    val dayMinute: Int get() = ReadingDay.minute(minute, start)
}

/** The one clock of the screens (RattilRoot provides it), so each screen does not keep its own. */
val LocalDayClock = androidx.compose.runtime.compositionLocalOf<DayClock?> { null }

/** The shared clock if there is one (it follows the same city), else one of this screen's own. */
@Composable
fun currentDayClock(settings: Settings): DayClock = LocalDayClock.current ?: rememberDayClock(settings)

/**
 * Recomputes [DayClock] every minute, so the sky and the sittings follow the day: on the system's
 * own minute tick, a change of time or zone, and each time the screen comes back. No waiting loop
 * of its own (build 176: a coroutine that slept a minute at a time never let a test's clock rest,
 * and a tick from the system is on the minute anyway).
 */
@Composable
fun rememberDayClock(settings: Settings): DayClock {
    var now by remember { mutableStateOf(Instant.now()) }
    val context = LocalContext.current.applicationContext
    DisposableEffect(context) {
        val tick = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                now = Instant.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        // System broadcasts reach a receiver that is not exported.
        ContextCompat.registerReceiver(context, tick, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        now = Instant.now()
        onDispose { context.unregisterReceiver(tick) }
    }
    // No ticks while the phone sleeps: catch up as soon as the screen is back.
    LifecycleStartEffect(Unit) {
        now = Instant.now()
        onStopOrDispose { }
    }
    val minute = now.epochSecond / 60
    return remember(settings, minute) { dayClockAt(settings.city, now, settings = settings) }
}

/**
 * The [DayClock] for a moment, outside Compose (the widgets and reminders use it). [settings]
 * place the reading day's start (a sitting set before Fajr); without them it begins at Fajr.
 */
fun dayClockAt(cityId: String?, at: Instant = Instant.now(), phone: ZoneId = ZoneId.systemDefault(), settings: Settings? = null): DayClock {
    val city = Cities.resolve(cityId, phone.id)
    val zone = Cities.zoneOf(cityId, phone)
    val now = at.atZone(zone)
    val times = PrayerTimes.forDay(now.toLocalDate(), city.latitude, city.longitude, zone)
    return DayClock(city, times, now.hour * 60 + now.minute, zone, now.toLocalDate(), ReadingDay.start(times, settings))
}
