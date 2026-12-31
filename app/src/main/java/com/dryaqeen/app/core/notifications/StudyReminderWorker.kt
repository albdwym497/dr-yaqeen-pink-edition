package com.dryaqeen.app.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.dryaqeen.app.MainActivity
import com.dryaqeen.app.R
import com.dryaqeen.app.core.database.AssistantDao
import com.dryaqeen.app.data.local.UserPreferencesDataStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

const val STUDY_CHANNEL_ID = "dryaqeen_study_reminders"
const val ADHKAR_CHANNEL_ID = "dryaqeen_adhkar_reminders"
const val WORK_STUDY_REMINDER = "dryaqeen_study_reminder_work"
const val WORK_ADHKAR_REMINDER = "dryaqeen_adhkar_reminder_work"

/**
 * Optional, non-spammy WorkManager worker that gently reminds Dr. Yaqeen of pending study
 * tasks or a daily sourced dhikr only when enabled in Settings and POST_NOTIFICATIONS is granted.
 */
@HiltWorker
class StudyReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val assistantDao: AssistantDao,
    private val preferences: UserPreferencesDataStore,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settings = preferences.settingsFlow.first()
        val kind = inputData.getString("kind") ?: "study"

        if (kind == "custom") {
            val rid = inputData.getLong(EXTRA_REMINDER_ID, System.currentTimeMillis())
            val title = inputData.getString(EXTRA_REMINDER_TITLE) ?: "تذكير دراسي — د. يقين"
            val body = inputData.getString(EXTRA_REMINDER_BODY) ?: "يا أميرة، حان وقت خطوتك القادمة في الدراسة."
            if (settings.quietHoursEnabled && SmartNotificationHelper.isWithinQuietHours(java.time.LocalTime.now().hour)) {
                return Result.success()
            }
            SmartNotificationHelper.showActionableReminder(
                context = applicationContext,
                channelId = STUDY_CHANNEL_ID,
                notificationId = (3000 + (rid % 500)).toInt(),
                reminderId = rid,
                title = title,
                body = body,
                soundEnabled = settings.celebrationSoundEnabled,
                checkQuietHours = settings.quietHoursEnabled,
            )
            return Result.success()
        }

        if (kind == "study" && !settings.studyRemindersEnabled) return Result.success()
        if (kind == "adhkar" && !settings.adhkarRemindersEnabled) return Result.success()
        if (settings.quietHoursEnabled && SmartNotificationHelper.isWithinQuietHours(java.time.LocalTime.now().hour)) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        ensureChannels(applicationContext)

        if (kind == "adhkar") {
            val adhkar = assistantDao.observeAdhkar().first()
            if (adhkar.isNotEmpty()) {
                val item = adhkar[(LocalDate.now().toEpochDay().toInt().coerceAtLeast(0)) % adhkar.size]
                showNotification(
                    context = applicationContext,
                    channelId = ADHKAR_CHANNEL_ID,
                    notificationId = 2002,
                    title = "طمأنينة القلب — د. يقين",
                    body = "${item.arabicText} (${item.sourceCitation})",
                )
            }
        } else {
            val today = LocalDate.now().toEpochDay()
            val pendingToday = assistantDao.observeTasksForDay(today).first().count { !it.isCompleted }
            val incompleteLectures = assistantDao.observeIncompleteLectures().first().size
            val body = when {
                pendingToday > 0 -> "لديكِ $pendingToday مهام دراسية متبقية اليوم يا دكتورة يقين، ابدئي ولو بعشر دقائق."
                incompleteLectures > 0 -> "لديكِ $incompleteLectures محاضرات قيد الدراسة، يمكنكِ استكمالها الآن."
                else -> "في معلومة محتاجة مراجعة اليوم، خلينا نثبتها في ذاكرتك يا أميرة."
            }
            SmartNotificationHelper.showActionableReminder(
                context = applicationContext,
                channelId = STUDY_CHANNEL_ID,
                notificationId = 2001,
                reminderId = 2001L,
                title = "تذكير دراسي — د. يقين",
                body = body,
            )
        }
        return Result.success()
    }

    private fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(STUDY_CHANNEL_ID, "تذكيرات الدراسة", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "تذكير هادئ بالمحاضرات والمهام والمراجعات" },
        )
        manager.createNotificationChannel(
            NotificationChannel(ADHKAR_CHANNEL_ID, "زاد يومك (أذكار)", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "تذكير يومي بآية أو ذكر موثق" },
        )
    }

    private fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }
}

object ReminderScheduler {
    fun syncStudyReminders(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_STUDY_REMINDER)
            return
        }
        val req = PeriodicWorkRequestBuilder<StudyReminderWorker>(8, TimeUnit.HOURS)
            .setInitialDelay(4, TimeUnit.HOURS)
            .setInputData(workDataOf("kind" to "study"))
            .build()
        wm.enqueueUniquePeriodicWork(WORK_STUDY_REMINDER, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun syncAdhkarReminders(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_ADHKAR_REMINDER)
            return
        }
        val req = PeriodicWorkRequestBuilder<StudyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(12, TimeUnit.HOURS)
            .setInputData(workDataOf("kind" to "adhkar"))
            .build()
        wm.enqueueUniquePeriodicWork(WORK_ADHKAR_REMINDER, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
