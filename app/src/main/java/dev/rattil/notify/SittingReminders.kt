package dev.rattil.notify

import dev.rattil.ui.uiResources
import dev.rattil.model.behind
import dev.rattil.ui.shareSize
import dev.rattil.ui.slotName
import android.Manifest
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
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import androidx.work.workDataOf

/**
 * The sitting reminders: one quiet notification a little after each prayer whose sitting is
 * still unread (or once after Asr without sittings). Only one is ever scheduled, the next; each
 * one schedules the one after it. WorkManager keeps it across restarts of the phone.
 */
object SittingReminders {
    private const val WORK = "sitting-reminder"
    private const val LATER = "sitting-later"
    private val LATER_DELAY: Duration = Duration.ofHours(1)
    private const val CHANNEL = "sittings"
    private const val NOTIFICATION = 1
    private const val KEY_AT = "at"
    private const val PREFS = "reminders"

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
        work.enqueueUniqueWork(
            WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<Worker>()
                .setInitialDelay(Duration.between(now, at).coerceAtLeast(Duration.ZERO))
                .setInputData(workDataOf(KEY_AT to at.toEpochMilli()))
                .build(),
        )
    }

    /** The reminder itself, if reading is due right now. (The test bot's tour posts one.) */
    @VisibleForTesting
    internal fun remind(context: Context, state: AppState, later: Boolean = false) {
        val khatma = state.khatma ?: return
        val clock = dayClockAt(state.settings.city)
        val now = clock.times.prayerAt(clock.minute)
        val portion = khatma.portion(clock.date.toEpochDay())
        val sittings = state.settings.sittingsOf(portion)
        if (!Reminders.due(portion, sittings, now, clock.minute)) return

        val res = context.uiResources()
        val share = sittings?.nextShare(now, clock.minute)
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
        val page = khatma.nextPage
        val index = (context.applicationContext as RattilApp).container.index
        val surah = index.surahOfPage(page).let { if (res.configuration.locales[0]?.language == "ar") it.ar else it.en }
        // How long it takes, in this reader's own minutes: knowing it is short helps to begin.
        val left = share?.let { it.sitting.pages - it.sitting.read } ?: (portion.goal - portion.read)
        val minutes = Pace.minutes(left, state.secondsPerPage)
        val body = res.getString(R.string.page_n, page) + res.getString(R.string.list_separator) + surah +
            if (minutes > 0) res.getString(R.string.list_separator) + res.getQuantityString(R.plurals.minutes_about, minutes, minutes) else ""
        // A hadith about the Quran under it, when the notification is opened out.
        val behind = portion.catchUp || portion.overdue || (share != null && share.behind)
        // Behind, at most two a day: one more would be a nag.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = clock.date.toEpochDay()
        val sent = if (prefs.getLong("day", -1) == today) prefs.getInt("sent", 0) else 0
        // One the reader asked for again ("Later") is theirs, not a nag: it is not held back.
        if (!later && !Reminders.mayRemind(sent, behind)) return
        val hadith = Hadith.forReminder(today, now, behind)
        val expanded = body + "\n\n" + res.getString(hadith.chain) + "\n" + hadith.quoted(res.getString(hadith.text)) + "\n" + res.getString(hadith.source)

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, res.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = res.getString(R.string.reminder_channel_desc)
            },
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_PAGE, page)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(androidx.core.content.ContextCompat.getColor(context, R.color.notification))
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
            .build()
        if (allowed(context)) {
            manager.notify(NOTIFICATION, notification)
            if (!later) prefs.edit().putLong("day", today).putInt("sent", sent + 1).apply()
        }
    }

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val state = (applicationContext as RattilApp).container.store.state.first()
            // One that comes long after its time (the phone asleep) would only be noise.
            val intended = inputData.getLong(KEY_AT, 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
            val late = Reminders.tooLate(intended, Instant.now())
            if (state.settings.reminders && allowed(applicationContext) && !late) remind(applicationContext, state)
            schedule(applicationContext)
            return Result.success()
        }
    }

    /** «Later» on a reminder: it goes, and comes back in an hour if the reading is still due then. */
    class Later : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION)
            WorkManager.getInstance(context).enqueueUniqueWork(
                LATER,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<LaterWorker>().setInitialDelay(LATER_DELAY).build(),
            )
        }
    }

    class LaterWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val state = (applicationContext as RattilApp).container.store.state.first()
            if (state.settings.reminders && allowed(applicationContext)) remind(applicationContext, state, later = true)
            return Result.success()
        }
    }

}
