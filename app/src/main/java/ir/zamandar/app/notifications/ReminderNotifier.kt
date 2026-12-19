package ir.zamandar.app.notifications

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ir.zamandar.app.MainActivity
import ir.zamandar.app.R
import ir.zamandar.app.ReminderReceiver
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.reminder.ReminderSchedule

/**
 * زمان‌بندی زنگ یادآورها با AlarmManager (بدون WorkManager) و نمایش اعلان.
 *
 * برای اینکه زنگ «سر دقیقه» برسد، روی Android 12+ باید مجوز exact alarm داشته باشیم.
 * با اعلام `USE_EXACT_ALARM` در مانیفست، [canScheduleExact] همیشه true است؛ اگر مجوز نبود
 * به‌صورت امن به `setAndAllowWhileIdle` برمی‌گردیم تا زنگ به‌کل از دست نرود.
 */
object ReminderNotifier {
    const val CHANNEL_ID = "zamandar_reminders"
    private const val CHANNEL_NAME = "یادآورهای زمان‌دار"
    const val EXTRA_ENTRY_ID = "entryId"
    const val EXTRA_TITLE = "title"

    /** اکشن برادکست زنگ یادآور؛ باید با intent-filter/گیرنده هم‌خوان بماند */
    const val ACTION_FIRE = "ir.zamandar.app.REMINDER_FIRE"

    private const val TAG = "ReminderNotifier"

    /** کانال اعلان باید حتی در پروسه تازه (مثلاً گیرنده پس از بوت) موجود باشد */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
            description = "زنگ زمان‌دارهای یادآوری"
            enableVibration(true)
            enableLights(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        // اگر کانال از قبل ساخته شده باشد، این فراخوانی فقط نام/توضیح را تازه می‌کند
        // و اهمیت یا تنظیمات دستی کاربر را پایین نمی‌آورد.
        runCatching { mgr.createNotificationChannel(channel) }
    }

    /** آیا اجازه زمان‌بندی دقیق داریم؟ (Android 12+ نیازمند مجوز است) */
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
    }

    /** آیا اجازه نمایش اعلان داریم؟ (Android 13+ نیازمند POST_NOTIFICATIONS) */
    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    private fun pendingIntent(context: Context, entryId: String, title: String, requestSuffix: Int = 0): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            putExtra(EXTRA_ENTRY_ID, entryId)
            putExtra(EXTRA_TITLE, title)
            data = Uri.parse("zamandar://reminder/$entryId/$requestSuffix")
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        // کد درخواست باید ثابت بماند تا زنگ‌های ثبت‌شده قبلی هم قابل لغو باشند.
        return PendingIntent.getBroadcast(context, (entryId + requestSuffix).hashCode(), intent, flags)
    }

    /** زمان زنگ بعدی یک زمان‌دار: زمان ذخیره‌شده اگر در آینده است، وگرنه رخداد بعدی تکرار */
    fun nextTrigger(entry: Entry, nowMillis: Long): Long? {
        val at = entry.reminderAtMillis ?: return null
        return if (at > nowMillis) at else ReminderSchedule.nextOccurrence(at, entry.recurrence, nowMillis)
    }

    /** زمان‌بندی یک زنگ در زمان مشخص؛ در صورت نبود مجوز دقیق، تقریبی زمان‌بندی می‌شود */
    fun schedule(context: Context, entryId: String, title: String, triggerAtMillis: Long) {
        if (triggerAtMillis <= System.currentTimeMillis()) return
        // کانال را همین‌جا بساز تا گیرنده در پروسه تازه هم اعلان معتبر داشته باشد.
        runCatching { ensureChannel(context) }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = pendingIntent(context, entryId, title)
        if (canScheduleExact(context)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                return
            } catch (e: SecurityException) {
                Log.w(TAG, "زمان‌بندی دقیق رد شد؛ استفاده از حالت تقریبی", e)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "AlarmManager آماده نبود؛ استفاده از حالت تقریبی", e)
            }
        }
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } catch (e: SecurityException) {
            Log.w(TAG, "زمان‌بندی تقریبی هم رد شد", e)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "زمان‌بندی تقریبی ممکن نشد", e)
        }
    }

    /** لغو زنگ ثبت‌شده برای یک زمان‌دار */
    fun cancel(context: Context, entryId: String, title: String = "") {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { alarmManager.cancel(pendingIntent(context, entryId, title)) }
    }

    /**
     * هم‌گام‌سازی همه زنگ‌ها با فهرست فعلی زمان‌دارها:
     * زنگ‌های کهنه لغو و برای همه یادآورهای فعال، زنگ بعدی ثبت می‌شود.
     * غیر suspend است تا از ViewModel/گیرنده بدون کوروتین هم قابل فراخوانی باشد.
     */
    fun resync(context: Context, entries: List<Entry>) {
        runCatching { ensureChannel(context) }
        val now = System.currentTimeMillis()
        val active = ReminderSchedule.active(entries)
        val activeIds = active.mapTo(HashSet()) { it.id }
        // فقط زنگ‌های رکوردهای غیرفعال (انجام‌شده/بدون یادآور/حذف‌شده) لغو می‌شوند؛
        // زنگ رکوردهای فعال با همان PendingIntent دوباره ثبت می‌شود و لحظهٔ رسیدن زنگ را از دست نمی‌دهیم.
        for (entry in entries) {
            if (entry.id !in activeIds) runCatching { cancel(context, entry.id) }
        }
        for (entry in active) {
            val at = nextTrigger(entry, now) ?: continue
            runCatching { schedule(context, entry.id, entry.title, at) }
        }
    }

    /** اعلان یادآور رسیده */
    fun notify(context: Context, entryId: String, title: String) {
        runCatching { ensureChannel(context) }
        val safeTitle = title.ifBlank { "یادآور" }
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ENTRY_ID, entryId)
            putExtra(EXTRA_TITLE, safeTitle)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            entryId.hashCode(),
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("زمان‌دار: $safeTitle")
            .setContentText("وقتش رسید! برای دیدن جزئیات ضربه بزن.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("وقتش رسید! برای دیدن جزئیات زمان‌دار «$safeTitle» ضربه بزن."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        if (!canPostNotifications(context)) return
        try {
            NotificationManagerCompat.from(context).notify(entryId.hashCode(), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "نمایش اعلان مجاز نبود", e)
        }
    }

    /** بستن اعلان یک زمان‌دار (مثلاً پس از انجام‌شدن یا حذف) */
    fun dismiss(context: Context, entryId: String) {
        runCatching { NotificationManagerCompat.from(context).cancel(entryId.hashCode()) }
    }
}
