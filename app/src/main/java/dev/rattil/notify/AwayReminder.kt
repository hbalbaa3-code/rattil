package dev.rattil.notify

import dev.rattil.ui.uiResources
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.rattil.MainActivity
import dev.rattil.R
import dev.rattil.RattilApp
import dev.rattil.model.AppState
import dev.rattil.model.Away
import dev.rattil.model.Cities
import dev.rattil.model.Reminders
import dev.rattil.model.nextPage
import dev.rattil.model.resumePage
import dev.rattil.model.resumeSurah
import dev.rattil.ui.chain
import dev.rattil.ui.dayClockAt
import dev.rattil.ui.quoted
import dev.rattil.ui.source
import dev.rattil.ui.text
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * The word for a reader who has stayed away (model/Away.kt): «ختمتك بانتظارك», «جدد العهد بصفحة
 * واحدة», where reading stopped and a hadith, after three days and again after seven. A tap opens
 * the reader for that one page. Scheduled each time the app is left; opening it again puts the
 * coming one off.
 */
object AwayReminder {
    private const val WORK = "away-reminder"
    private const val CHANNEL = "away"
    internal const val NOTIFICATION = 3
    private const val KEY_STAGE = "stage"

    /** The reminder for [stage] days after [lastSeen] (millis), at the reader's usual time; or none. */
    suspend fun schedule(context: Context, lastSeen: Long, stage: Int = Away.STAGES.first()) {
        val state = (context.applicationContext as RattilApp).container.store.state.first()
        val work = WorkManager.getInstance(context)
        if (!state.settings.reminders || state.khatma == null || !SittingReminders.allowed(context)) {
            work.cancelUniqueWork(WORK)
            return
        }
        val zone = Cities.zoneOf(state.settings.city, ZoneId.systemDefault())
        val lastDay = Instant.ofEpochMilli(lastSeen).atZone(zone).toLocalDate()
        // A little before the time they usually begin, on a quarter hour; else after Asr.
        val minute = Away.usualMinute(state.readingTimes)?.let { ((it - 10).coerceAtLeast(0) / 15) * 15 }
            ?: Reminders.times(dayClockAt(state.settings.city).times, sittings = false).first()
        val at = Reminders.instantOf(lastDay.plusDays(stage.toLong()), minute, zone)
        work.enqueueUniqueWork(
            WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<Worker>()
                .setInitialDelay(Duration.between(Instant.now(), at).coerceAtLeast(Duration.ZERO))
                .setInputData(workDataOf(KEY_STAGE to stage))
                .build(),
        )
    }

    /** The reader is back: nothing to say. */
    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION)
    }

    /**
     * The channel Android's settings list for this word, named in Rattil's language; [onlyIfMade]:
     * renamed only if it was made before (a language switch, [Notices.relabel]).
     */
    internal fun channel(manager: NotificationManager, res: android.content.res.Resources, onlyIfMade: Boolean = false) {
        if (onlyIfMade && manager.getNotificationChannel(CHANNEL) == null) return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, res.getString(R.string.away_channel), NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** The word still showing, said again in Rattil's language now, without a sound ([Notices]). */
    internal fun sayAgain(context: Context, state: AppState, shown: android.service.notification.StatusBarNotification) =
        show(context, state, shown.notification.extras.getInt(KEY_STAGE, Away.STAGES.first()), shown.notification.`when`)

    /** The word for [stage]; [again]: the time of the one showing, said again quietly in the app's language. */
    private fun show(context: Context, state: AppState, stage: Int, again: Long? = null) {
        val khatma = state.khatma ?: return
        val res = context.uiResources()
        val page = khatma.nextPage
        val index = (context.applicationContext as RattilApp).container.index
        // Named as the reader opens it: read in quarters, the page where the next quarter begins.
        val shown = khatma.resumePage
        val surah = (khatma.resumeSurah?.let(index::surah) ?: index.surahOfPage(shown)).let { if (res.configuration.locales[0]?.language == "ar") it.ar else it.en }
        val where = res.getString(R.string.page_n, shown) + res.getString(R.string.list_separator) + surah
        val hadith = Away.hadith(stage)
        val expanded = res.getString(R.string.away_renew) + "\n" + where + "\n\n" +
            res.getString(hadith.chain) + "\n" + hadith.quoted(res.getString(hadith.text), res.configuration.locales[0]?.language == "ar") + "\n" + res.getString(hadith.source)

        val manager = context.getSystemService(NotificationManager::class.java)
        channel(manager, res)
        val open = PendingIntent.getActivity(
            context,
            NOTIFICATION,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_PAGE, page)
                .putExtra(MainActivity.EXTRA_ONE_PAGE, true)
                .putExtra(MainActivity.EXTRA_GREET, MainActivity.GREET_AWAY)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(Notices.color(context, state))
            .setContentTitle(res.getString(R.string.away_title))
            .setContentText(res.getString(R.string.away_renew))
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addExtras(android.os.Bundle().apply {
                putInt(KEY_STAGE, stage)
                putString(Notices.KEY_LANGUAGE, Notices.languageOf(res))
                putString(Notices.KEY_WAX, Notices.waxOf(state))
            })
            .apply { if (again != null) setWhen(again).setShowWhen(true).setOnlyAlertOnce(true).setSilent(true) }
            .build()
        if (SittingReminders.allowed(context)) manager.notify(NOTIFICATION, notification)
    }

    /** For the test bot's tour: the word as the reader would see it. */
    internal fun showForTour(context: Context, state: AppState, stage: Int) = show(context, state, stage)

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val stage = inputData.getInt(KEY_STAGE, Away.STAGES.first())
            val app = applicationContext
            val state = (app as RattilApp).container.store.state.first()
            val lastSeen = app.getSharedPreferences("session", Context.MODE_PRIVATE).getLong("lastSeen", 0L)
            if (lastSeen <= 0L) return Result.success()
            val zone = Cities.zoneOf(state.settings.city, ZoneId.systemDefault())
            val lastDay = Instant.ofEpochMilli(lastSeen).atZone(zone).toLocalDate().toEpochDay()
            val today = java.time.LocalDate.now(zone).toEpochDay()
            // Still away (opening Rattil since would have put this off): said if it may be (not
            // during a break), and the next one set.
            if (today - lastDay >= stage) {
                if (Away.due(state, today, lastDay, stage) && SittingReminders.allowed(app)) show(app, state, stage)
                Away.next(stage)?.let { schedule(app, lastSeen, it) }
            }
            return Result.success()
        }
    }
}
