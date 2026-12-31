package com.dryaqeen.app.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.dryaqeen.app.MainActivity
import com.dryaqeen.app.R
import java.time.LocalTime
import java.util.concurrent.TimeUnit

const val ACTION_SNOOZE_REMINDER = "com.dryaqeen.app.ACTION_SNOOZE_REMINDER"
const val ACTION_COMPLETE_REMINDER = "com.dryaqeen.app.ACTION_COMPLETE_REMINDER"
const val EXTRA_REMINDER_ID = "reminder_id"
const val EXTRA_REMINDER_TITLE = "reminder_title"
const val EXTRA_REMINDER_BODY = "reminder_body"
const val EXTRA_NOTIF_ID = "notif_id"

/**
 * Handles Snooze (+10 min) and Mark-Completed notification action buttons directly from the
 * Android notification shade, respecting quiet/sleep hours and preventing duplicate alerts.
 */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 3001)
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, 0L)
        val title = intent.getStringExtra(EXTRA_REMINDER_TITLE) ?: "تذكير دراسي — د. يقين"
        val body = intent.getStringExtra(EXTRA_REMINDER_BODY) ?: "يا يقين، محاضرتك مستنياكِ."

        manager.cancel(notifId)

        when (intent.action) {
            ACTION_SNOOZE_REMINDER -> {
                val data = Data.Builder()
                    .putString("kind", "custom")
                    .putLong(EXTRA_REMINDER_ID, reminderId)
                    .putString(EXTRA_REMINDER_TITLE, title)
                    .putString(EXTRA_REMINDER_BODY, "$body (بعد التأجيل 10 دقائق)")
                    .build()
                val snoozeReq = OneTimeWorkRequestBuilder<StudyReminderWorker>()
                    .setInitialDelay(10, TimeUnit.MINUTES)
                    .setInputData(data)
                    .build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "snooze_${reminderId}_${System.currentTimeMillis() / 60_000L}",
                    ExistingWorkPolicy.REPLACE,
                    snoozeReq,
                )
            }
            ACTION_COMPLETE_REMINDER -> {
                // Cancel any pending follow-up work for this reminder ID
                WorkManager.getInstance(context).cancelUniqueWork("reminder_$reminderId")
            }
        }
    }
}

/**
 * Re-schedules study reminders cleanly after device reboot or timezone/clock changes.
 */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_TIMEZONE_CHANGED || action == Intent.ACTION_TIME_CHANGED) {
            ReminderScheduler.syncStudyReminders(context, true)
        }
    }
}

object SmartNotificationHelper {
    fun isWithinQuietHours(hourNow: Int, quietStartHour: Int = 23, quietEndHour: Int = 6): Boolean =
        if (quietStartHour > quietEndHour) {
            hourNow >= quietStartHour || hourNow < quietEndHour
        } else {
            hourNow in quietStartHour until quietEndHour
        }

    fun showActionableReminder(
        context: Context,
        channelId: String,
        notificationId: Int,
        reminderId: Long,
        title: String,
        body: String,
        soundEnabled: Boolean = true,
        checkQuietHours: Boolean = true,
    ) {
        if (checkQuietHours && isWithinQuietHours(LocalTime.now().hour)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(channelId, "تذكيرات الدراسة الذكية", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "تنبيهات المحاضرات والمراجعات مع خيارات التأجيل والإنجاز"
                if (!soundEnabled) setSound(null, null)
            },
        )

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(context, notificationId, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ACTION_SNOOZE_REMINDER
            putExtra(EXTRA_NOTIF_ID, notificationId)
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_REMINDER_TITLE, title)
            putExtra(EXTRA_REMINDER_BODY, body)
        }
        val snoozePi = PendingIntent.getBroadcast(context, notificationId + 100, snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val completeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ACTION_COMPLETE_REMINDER
            putExtra(EXTRA_NOTIF_ID, notificationId)
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        val completePi = PendingIntent.getBroadcast(context, notificationId + 200, completeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPi)
            .addAction(0, "تأجيل 10 د", snoozePi)
            .addAction(0, "تم الإنجاز", completePi)
            .setAutoCancel(true)
        if (!soundEnabled) builder.setSilent(true)

        manager.notify(notificationId, builder.build())
    }

    fun scheduleLeadReminder(
        context: Context,
        reminderId: Long,
        title: String,
        body: String,
        delayMinutes: Long,
    ) {
        val data = Data.Builder()
            .putString("kind", "custom")
            .putLong(EXTRA_REMINDER_ID, reminderId)
            .putString(EXTRA_REMINDER_TITLE, title)
            .putString(EXTRA_REMINDER_BODY, body)
            .build()
        val req = OneTimeWorkRequestBuilder<StudyReminderWorker>()
            .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("reminder_$reminderId", ExistingWorkPolicy.REPLACE, req)
    }
}
