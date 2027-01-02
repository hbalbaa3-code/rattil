package dev.rattil.notify

import dev.rattil.ui.aboutTime
import dev.rattil.ui.uiResources
import dev.rattil.model.behind
import dev.rattil.ui.shareSize
import dev.rattil.ui.slotName
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import androidx.annotation.VisibleForTesting
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.rattil.MainActivity
import dev.rattil.R
import dev.rattil.RattilApp
import dev.rattil.model.AppState
import dev.rattil.model.Hadith
import dev.rattil.model.Pace
import dev.rattil.model.Reminders
import dev.rattil.model.nextPage
import dev.rattil.model.resumePage
import dev.rattil.model.resumeSurah
import dev.rattil.model.Ribbon
import dev.rattil.data.RibbonNote
import dev.rattil.model.nextShare
import dev.rattil.model.portion
import dev.rattil.model.prayerAt
import dev.rattil.model.sittings
import dev.rattil.ui.chain
import dev.rattil.ui.dayClockAt
import dev.rattil.ui.nameRes
import dev.rattil.ui.quoted
import dev.rattil.ui.source
import dev.rattil.ui.text
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import androidx.work.workDataOf

/**
 * The sitting reminders: one quiet notification a little after each prayer whose sitting is
 * still unread (or once after Asr without sittings). Only one is ever scheduled, the next; each
 * one schedules the one after it.
 *
 * Two ways bring it (audit, 11 Dec 2026: WorkManager alone came late on Samsung): an alarm that
 * may ring while the phone dozes ([Ring], no permission needed; far off, it rings closer first,
 * [Reminders.nextRing]), and WorkManager [Reminders.HELD_MINUTES] later, which also outlasts a
 * restart of the phone. Whichever comes first reminds ([claim]); the other only sets up the next.
 * A reminder that came held back is noted by day, and after two such days in a week Home and
 * Settings say how to let Rattil's reminders through ([heldOften]).
 */
object SittingReminders {
    private const val WORK = "sitting-reminder"
    private const val LATER = "sitting-later"
    private val LATER_DELAY: Duration = Duration.ofHours(1)
    private const val CHANNEL = "sittings"
    internal const val NOTIFICATION = 1
    private const val KEY_HADITH = "dev.rattil.hadith"
    private const val KEY_DAY = "dev.rattil.day"
    private const val KEY_UNTIL = "dev.rattil.until"

    /**
     * The reminder showing goes once what it asked for is read, or its reading day is over
     * (tester, build 218: read from Rattil's own icon, the reminder stayed, even into the next days).
     */
    suspend fun clearRead(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val shown = runCatching { manager.activeNotifications.firstOrNull { it.id == NOTIFICATION } }.getOrNull() ?: return
        val state = (context.applicationContext as RattilApp).container.store.state.first()
        val clock = dayClockAt(state.settings.city, settings = state.settings)
        val extras = shown.notification.extras
        val day = extras.getLong(KEY_DAY, Long.MIN_VALUE)
        val until = extras.getInt(KEY_UNTIL, 0)
        val khatma = state.khatma
        val read = khatma == null || (until > 0 && khatma.pagesDone >= until) || khatma.portion(clock.day).done
        if (read || (day != Long.MIN_VALUE && day != clock.day)) {
            manager.cancel(NOTIFICATION)
            return
        }
        // Still due, but reading goes on elsewhere now (the ribbon): it names that page, without a sound.
        val named = extras.getInt(KEY_PAGE, 0)
        if (named > 0 && named != shownPage(khatma!!, Ribbon.leading(RibbonNote.read(context), khatma))) sayAgain(context, state, shown)
    }

    /** The page the reminder names, as the reader opens it: the ribbon's, or where the Khatma goes on. */
    private fun shownPage(khatma: dev.rattil.model.Khatma, stop: Ribbon?): Int = stop?.page ?: khatma.resumePage

    private const val KEY_PAGE = "dev.rattil.page"
    private const val KEY_AT = "at"
    private const val PREFS = "reminders"
    private const val KEY_LATER = "later"
    private const val HANDLED = "handled"
    private const val LATER_HANDLED = "later_handled"
    private const val HELD_DAYS = "held_days"
    private const val RING = 1
    private const val LATER_RING = 2
    private val lock = Any()

    /** Notifications may be shown (asked for on Android 13+, and not switched off). */
    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Sets up the next reminder for the current state, or none. */
    suspend fun schedule(context: Context) {
        val state = (context.applicationContext as RattilApp).container.store.state.first()
        val work = WorkManager.getInstance(context)
        if (!state.settings.reminders || state.khatma == null || !allowed(context)) {
            work.cancelUniqueWork(WORK)
            cancelRing(context, RING)
            return
        }
        val now = Instant.now()
        val clock = dayClockAt(state.settings.city, now)
        val minute = Reminders.nextToday(clock.times, clock.minute, state.settings.sittings, state.settings.sittingsAfter, state.settings.reminderMinute, state.settings.reminderClock)
        // On the city's clock, so a change to or from summer time overnight is kept.
        val at = if (minute != null) {
            Reminders.instantOf(clock.date, minute, clock.zone)
        } else {
            Reminders.instantOf(clock.date.plusDays(1), Reminders.firstTomorrow(clock.times, state.settings.sittings, state.settings.sittingsAfter, state.settings.reminderMinute, state.settings.reminderClock), clock.zone)
        }
        ring(context, RING, at.toEpochMilli(), now.toEpochMilli())
        // The fallback: a lost alarm (a restart of the phone, an update) still brings it, held back.
        work.enqueueUniqueWork(
            WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<Worker>()
                .setInitialDelay(Duration.between(now, at).coerceAtLeast(Duration.ZERO).plusMinutes(Reminders.HELD_MINUTES.toLong()))
                .setInputData(workDataOf(KEY_AT to at.toEpochMilli()))
                .build(),
        )
    }

    /** Sets the alarm [code] towards the moment [at], ringing closer first while it is far off. */
    private fun ring(context: Context, code: Int, at: Long, now: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        // Allowed while the phone dozes and needs no permission; inexact, hence the approach.
        runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Reminders.nextRing(at, now), ringIntent(context, code, at)) }
    }

    private fun cancelRing(context: Context, code: Int) {
        val pending = PendingIntent.getBroadcast(
            context,
            code,
            Intent(context, Ring::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(pending)
        pending.cancel()
    }

    private fun ringIntent(context: Context, code: Int, at: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        code,
        Intent(context, Ring::class.java).putExtra(KEY_AT, at).putExtra(KEY_LATER, code == LATER_RING),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * Claims the reminder meant for [at]: true for the first of its two ways only. A reminder
     * that comes held back is noted for the day it came.
     */
    private fun claim(context: Context, at: Long, later: Boolean, came: Instant, city: String?): Boolean = synchronized(lock) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = if (later) LATER_HANDLED else HANDLED
        if (prefs.getLong(key, 0L) == at) return false
        val edit = prefs.edit().putLong(key, at)
        if (Reminders.heldBack(Instant.ofEpochMilli(at), came)) {
            val today = dayClockAt(city, came).date.toEpochDay()
            edit.putString(HELD_DAYS, Reminders.addHeld(heldDays(prefs), today).joinToString(","))
        }
        edit.commit()
        true
    }

    private fun heldDays(prefs: android.content.SharedPreferences): List<Long> =
        prefs.getString(HELD_DAYS, null).orEmpty().split(',').mapNotNull { it.toLongOrNull() }

    /**
     * Whether the phone has held reminders back on two days or more this week (and Rattil is
     * not already let off the battery saver), so Home and Settings say how to let them through.
     */
    fun heldOften(context: Context, state: AppState): Boolean {
        if (!state.settings.reminders || state.khatma == null || !allowed(context)) return false
        val power = context.getSystemService(android.os.PowerManager::class.java)
        if (power?.isIgnoringBatteryOptimizations(context.packageName) == true) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Reminders.heldOften(heldDays(prefs), dayClockAt(state.settings.city).date.toEpochDay())
    }

    /** Rattil's own page in the phone's settings, where Battery can be set to Unrestricted. */
    fun appSettings(context: Context): Intent =
        Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** The reminder meant for [at] has come, by either way: remind once, then set up the next. */
    private suspend fun arrive(context: Context, at: Long?, later: Boolean) {
        val state = (context.applicationContext as RattilApp).container.store.state.first()
        val now = Instant.now()
        val intended = at?.takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        // An old request without its time (from before the alarm) still comes.
        val first = intended == null || claim(context, intended.toEpochMilli(), later, now, state.settings.city)
        // One that comes long after its time (the phone asleep) would only be noise.
        if (first && state.settings.reminders && allowed(context) && (later || !Reminders.tooLate(intended, now))) {
            remind(context, state, later)
        }
        if (!later) schedule(context)
    }

    /** The reminder itself, if reading is due right now. (The test bot's tour posts one.) */
    @VisibleForTesting
    internal fun remind(context: Context, state: AppState, later: Boolean = false) = post(context, state, later, again = null)

    /**
     * The reminder still showing, said again in Rattil's language now ([Notices]): the same
     * hadith and time, without a sound, not counted as another reminder. Left as it is once its
     * reading is no longer due.
     */
    internal fun sayAgain(context: Context, state: AppState, shown: android.service.notification.StatusBarNotification) =
        post(context, state, later = false, again = shown)

    /**
     * The channel Android's settings list for the reminders, named in Rattil's language;
     * [onlyIfMade]: renamed only if it was made before (a language switch, [Notices.relabel]).
     */
    internal fun channel(manager: NotificationManager, res: android.content.res.Resources, onlyIfMade: Boolean = false) {
        if (onlyIfMade && manager.getNotificationChannel(CHANNEL) == null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, res.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = res.getString(R.string.reminder_channel_desc)
            },
        )
    }

    private fun post(context: Context, state: AppState, later: Boolean, again: android.service.notification.StatusBarNotification?) {
        val khatma = state.khatma ?: return
        // The reading day, which ends at Fajr (model/ReadingDay.kt): a reminder in the night is the night's.
        val clock = dayClockAt(state.settings.city, settings = state.settings)
        val now = clock.times.prayerAt(clock.minute)
        val portion = khatma.portion(clock.day)
        val sittings = state.settings.sittingsOf(portion)
        if (!Reminders.due(portion, sittings, now, clock.dayMinute)) return

        val res = context.uiResources()
        val share = sittings?.nextShare(now, clock.dayMinute)
        val title = if (share != null) {
            val left = share.sitting.pages - share.sitting.read
            res.getString(
                R.string.sitting_label,
                slotName(context, share.nameAfter),
                // In quarters, how many it holds until a page of it is read.
                res.shareSize(left, if (share.sitting.read == 0) share.sitting.quarters else 0),
            )
        } else {
            val left = portion.goal - portion.read
            res.getString(R.string.reminder_today, res.shareSize(left, if (portion.read == 0) portion.quarters else 0))
        }
        val stop = Ribbon.leading(RibbonNote.read(context), khatma)
        val page = stop?.page ?: khatma.nextPage
        val index = (context.applicationContext as RattilApp).container.index
        // Named as the reader opens it: read in quarters, the page where the next quarter begins.
        val shown = shownPage(khatma, stop)
        val surah = ((if (stop != null) stop.surahIn(khatma) else khatma.resumeSurah)?.let(index::surah) ?: index.surahOfPage(shown)).let { if (res.configuration.locales[0]?.language == "ar") it.ar else it.en }
        // How long it takes, in this reader's own minutes: knowing it is short helps to begin.
        val left = share?.let { it.sitting.pages - it.sitting.read } ?: (portion.goal - portion.read)
        val minutes = Pace.minutes(left, state.secondsPerPage)
        val body = res.getString(R.string.page_n, shown) + res.getString(R.string.list_separator) + surah +
            if (minutes > 0) res.getString(R.string.list_separator) + res.aboutTime(minutes) else ""
        // A hadith about the Quran under it, when the notification is opened out.
        val behind = portion.catchUp || portion.overdue || (share != null && share.behind)
        // Behind, at most two a day: one more would be a nag.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = clock.day
        val sameDay = prefs.getLong("day", -1) == today
        val sent = if (sameDay) prefs.getInt("sent", 0) else 0
        // Only those sent while behind count towards the day's limit for a reader who is behind
        // (audit R206-01): two that went on time never silence the rest of the day.
        val sentBehind = if (sameDay) prefs.getInt("sentBehind", 0) else 0
        // One the reader asked for again ("Later") is theirs, not a nag: it is not held back.
        if (again == null && !later && !Reminders.mayRemind(sentBehind, behind)) return
        val hadith = again?.notification?.extras?.getString(KEY_HADITH)?.let { name -> Hadith.entries.firstOrNull { it.name == name } }
            ?: Hadith.forReminder(today, now, behind)
        val expanded = body + "\n\n" + res.getString(hadith.chain) + "\n" + hadith.quoted(res.getString(hadith.text), res.configuration.locales[0]?.language == "ar") + "\n" + res.getString(hadith.source)

        val manager = context.getSystemService(NotificationManager::class.java)
        channel(manager, res)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_PAGE, page)
                .putExtra(MainActivity.EXTRA_GREET, MainActivity.GREET_SITTING)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(Notices.color(context, state))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setContentIntent(open)
            .addAction(
                0,
                res.getString(R.string.reminder_later),
                PendingIntent.getBroadcast(
                    context,
                    0,
                    Intent(context, Later::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addExtras(android.os.Bundle().apply {
                putString(KEY_HADITH, hadith.name)
                putString(Notices.KEY_LANGUAGE, Notices.languageOf(res))
                putString(Notices.KEY_WAX, Notices.waxOf(state))
                // Its day and where its reading ends, so it goes once that is read ([clearRead]).
                putLong(KEY_DAY, today)
                putInt(KEY_PAGE, shown)
                putInt(KEY_UNTIL, share?.sitting?.lastPage ?: portion.lastPage)
            })
            .apply { if (again != null) setWhen(again.notification.`when`).setShowWhen(true).setOnlyAlertOnce(true).setSilent(true) }
            .build()
        if (allowed(context)) {
            manager.notify(NOTIFICATION, notification)
            if (again == null && !later) {
                prefs.edit().putLong("day", today).putInt("sent", sent + 1)
                    .putInt("sentBehind", Reminders.sentBehindAfter(sentBehind, behind)).apply()
            }
        }
    }

    /** The fallback way, [Reminders.HELD_MINUTES] after the reminder's time. */
    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            arrive(applicationContext, inputData.getLong(KEY_AT, 0L), later = false)
            return Result.success()
        }
    }

    /** The alarm's way: on time, or a step closer to it. */
    class Ring : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val at = intent.getLongExtra(KEY_AT, 0L)
            val later = intent.getBooleanExtra(KEY_LATER, false)
            val now = System.currentTimeMillis()
            if (at > 0 && !Reminders.ringIsDue(at, now)) {
                ring(context, if (later) LATER_RING else RING, at, now)
                return
            }
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                try {
                    runCatching { arrive(context.applicationContext, at, later) }
                } finally {
                    pending.finish()
                }
            }
        }
    }

    /** «Later» on a reminder: it goes, and comes back in an hour if the reading is still due then. */
    class Later : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION)
            val now = System.currentTimeMillis()
            val at = now + LATER_DELAY.toMillis()
            ring(context, LATER_RING, at, now)
            WorkManager.getInstance(context).enqueueUniqueWork(
                LATER,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<LaterWorker>()
                    .setInitialDelay(LATER_DELAY.plusMinutes(Reminders.HELD_MINUTES.toLong()))
                    .setInputData(workDataOf(KEY_AT to at))
                    .build(),
            )
        }
    }

    /** The fallback way for «Later». */
    class LaterWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            arrive(applicationContext, inputData.getLong(KEY_AT, 0L), later = true)
            return Result.success()
        }
    }

}
