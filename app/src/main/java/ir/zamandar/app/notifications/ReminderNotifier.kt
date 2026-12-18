package ir.zamandar.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ir.zamandar.app.MainActivity
import ir.zamandar.app.ReminderReceiver
import ir.zamandar.core.domain.model.Entry

/**
 * زمان‌بندی زنگ یادآورها با AlarmManager (بدون WorkManager) و نمایش اعلان.
 * در Android 12+ در صورت نبود مجوز exact alarm از حالت تقریبی استفاده می‌شود.
 */
object ReminderNotifier {
    const val CHANNEL_ID = "zamandar_reminders"
    private const val CHANNEL_NAME = "یادآورهای زمان‌دار"
    const val EXTRA_ENTRY_ID = "entryId"
    const val EXTRA_TITLE = "title"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "زنگ زمان‌دارهای یادآوری"
                    enableVibration(true)
                    enableLights(true)
                }
                mgr.createNotificationChannel(channel)
            }
        }
    }

    private fun pendingIntent(context: Context, entryId: String, title: String, requestSuffix: Int = 0): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = "ir.zamandar.app.REMINDER_FIRE"
            putExtra(EXTRA_ENTRY_ID, entryId)
            putExtra(EXTRA_TITLE, title)
            data = android.net.Uri.parse("zamandar://reminder/$entryId/$requestSuffix")
        }
        var flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, (entryId + requestSuffix).hashCode(), intent, flags)
    }

    /** زمان‌بندی یک زنگ در زمان مشخص */
    fun schedule(context: Context, entryId: String, title: String, triggerAtMillis: Long) {
        if (triggerAtMillis <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, entryId, title)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    /** لغو زنگ ثبت‌شده برای یک زمان‌دار */
    fun cancel(context: Context, entryId: String, title: String = "") {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent(context, entryId, title))
    }

    /** اعلان یادآور رسیده */
    fun notify(context: Context, entryId: String, title: String) {
        ensureChannel(context)
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ENTRY_ID, entryId)
        }
        val contentIntent = PendingIntent.getActivity(
            context, entryId.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("زمان‌دار: $title")
            .setContentText("وقتش رسید! برای دیدن جزئیات ضربه بزن.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("وقتش رسید! برای دیدن جزئیات زمان‌دار «$title» ضربه بزن."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (allowed) {
            try {
                NotificationManagerCompat.from(context).notify(entryId.hashCode(), notification)
            } catch (_: SecurityException) { }
        }
    }
}
