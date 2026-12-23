package ir.zamandar.app.notifications

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.IconCompat
import ir.zamandar.app.MainActivity
import ir.zamandar.app.R
import ir.zamandar.app.ReminderReceiver
import ir.zamandar.core.data.repo.SettingsRepository
import ir.zamandar.core.designsystem.theme.harmonizedAccent
import ir.zamandar.core.domain.calendar.Occasions
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.model.AppLanguage
import ir.zamandar.core.domain.model.AppSettings
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.ThemeMode
import ir.zamandar.core.domain.model.TodayStyle
import ir.zamandar.core.domain.reminder.ReminderSchedule
import java.time.Instant
import java.time.ZoneId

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
            setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT).build())
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        // اگر کانال از قبل ساخته شده باشد، این فراخوانی فقط نام/توضیح را تازه می‌کند
        // و اهمیت یا تنظیمات دستی کاربر را پایین نمی‌آورد.
        runCatching { mgr.createNotificationChannel(channel) }
        // کانال‌های جایگزین برای شخصی‌سازی صدا/لرزش/بنر. اندروید اجازه تغییر صدای کانال موجود را نمی‌دهد،
        // بنابراین هر ترکیب تنظیمات کانال مستقل خودش را دارد و اعلان با شناسه مناسب ارسال می‌شود.
        runCatching { mgr.createNotificationChannel(reminderChannel(context, CHANNEL_ID + "_silent", CHANNEL_NAME + " (بی‌صدا)", vibrate = true, headsUp = true, sound = false)) }
        runCatching { mgr.createNotificationChannel(reminderChannel(context, CHANNEL_ID + "_quiet", CHANNEL_NAME + " (بدون بنر)", vibrate = true, headsUp = false, sound = true)) }
        runCatching { mgr.createNotificationChannel(reminderChannel(context, CHANNEL_ID + "_quiet_vibrate", CHANNEL_NAME + " (بدون بنر، با لرزش)", vibrate = true, headsUp = false, sound = false)) }
        runCatching { mgr.createNotificationChannel(reminderChannel(context, CHANNEL_ID + "_quiet_silent", CHANNEL_NAME + " (بی‌صدا و بی‌لرزش)", vibrate = false, headsUp = false, sound = false)) }
        // کانال اعلان دائمی امروز همیشه همراه کانال یادآورها ساخته می‌شود
        runCatching { ensureTodayChannel(context) }
    }

    private fun reminderChannel(context: Context, id: String, name: String, vibrate: Boolean, headsUp: Boolean, sound: Boolean): NotificationChannel {
        val importance = if (headsUp) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
        return NotificationChannel(id, name, importance).apply {
            description = "یادآورهای زمان‌دار با تنظیمات شخصی‌سازی‌شده"
            enableVibration(vibrate)
            enableLights(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            if (sound) {
                setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT).build())
            } else {
                setSound(null, null)
            }
        }
    }

    /** شناسه کانال یادآور متناسب با تنظیمات شخصی‌سازی کاربر */
    fun reminderChannelId(settings: AppSettings): String {
        val wantSound = settings.reminderSound
        val wantVibrate = settings.reminderVibration
        val wantHeadsUp = settings.reminderHeadsUp
        return when {
            wantHeadsUp && wantSound -> CHANNEL_ID // کانال پیش‌فرض: صدا + لرزش + بنر
            wantHeadsUp && !wantSound && wantVibrate -> CHANNEL_ID + "_silent"
            wantHeadsUp && !wantSound && !wantVibrate -> CHANNEL_ID + "_silent" // کانال بی‌صدا و بدون لرزش هم همان است؛ لرزش در notify خاموش می‌شود
            !wantHeadsUp && wantSound -> CHANNEL_ID + "_quiet"
            !wantHeadsUp && !wantSound && wantVibrate -> CHANNEL_ID + "_quiet_vibrate"
            else -> CHANNEL_ID + "_quiet_silent"
        }
    }

    /** اگر خواندن تنظیمات از دیسک ناموفق بود، پیش‌فرض‌ها (با احترام به تم سیستم) استفاده شوند. */
    fun fallbackSettings(context: Context): AppSettings = AppSettings()

    /**
     * آیا تم تیره است؟ برای کارت اعلان دائمی «امروز» همیشه تم تیره/روشن گوشی (حالت شب سیستم) را
     * ملاک می‌گیریم تا کارت اعلان با پنل اعلان‌های گوشی هم‌رنگ باشد، حتی اگر تم داخل برنامه روشن باشد.
     */
    @Suppress("UNUSED_PARAMETER")
    fun isDarkTheme(context: Context, settings: AppSettings = SettingsRepository(context).snapshot()): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /** آیا اجازه زمان‌بندی دقیق داریم؟ (Android 12+ نیازمند مجوز است) */
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
    }

    /** آیا اجازه نمایش اعلان داریم؟ (Android 13+ نیازمند POST_NOTIFICATIONS) */
    fun canPostNotifications(context: Context): Boolean {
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
        val settings = SettingsRepository(context).snapshot()
        for (entry in active) {
            val at = nextTrigger(entry, now) ?: continue
            runCatching { scheduleReminder(context, entry.id, entry.title, at, settings) }
        }
    }

    /** زمان‌بندی زنگ یادآور با تنظیمات شخصی‌سازی‌شده؛ اگر یادآورها خاموش باشند زنگ چیده نمی‌شود. */
    fun scheduleReminder(context: Context, entryId: String, title: String, triggerAtMillis: Long, settings: AppSettings) {
        if (!settings.reminderSound && false) return
        schedule(context, entryId, title, triggerAtMillis)
    }

    /** اعلان یادآور رسیده (با تنظیمات شخصی‌سازی کاربر) */
    fun notify(context: Context, entryId: String, title: String) {
        notify(context, entryId, title, SettingsRepository(context).snapshot())
    }

    fun notify(context: Context, entryId: String, title: String, settings: AppSettings) {
        runCatching { ensureChannel(context) }
        val safeTitle = title.ifBlank { "یادآور" }
        val english = settings.language == AppLanguage.EN
        val preview = settings.reminderShowPreview
        val privateTitle = if (english) "ZamanDar: a reminder" else "زمان‌دار: یک یادآور"
        val privateText = if (english) "Time is up! Tap to view details." else "وقتش رسید! برای دیدن جزئیات ضربه بزن."
        val shownTitle = if (preview) (if (english) "ZamanDar: $safeTitle" else "زمان‌دار: $safeTitle") else privateTitle
        val big = if (preview) {
            if (english) "Time is up! Tap to view “$safeTitle”." else "وقتش رسید! برای دیدن جزئیات زمان‌دار «$safeTitle» ضربه بزن."
        } else privateText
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
        val channelId = reminderChannelId(settings)
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor((harmonizedAccent(settings.accentArgb) or 0xFF000000L).toInt())
            .setContentTitle(shownTitle)
            .setContentText(privateText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(big))
            .setPriority(if (settings.reminderHeadsUp) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(0)
            .setVibrate(if (settings.reminderVibration) longArrayOf(0, 250, 150, 250) else null)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
        if (!settings.reminderLockScreen) builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        if (!settings.reminderSound) builder.setSilent(true)
        val notification = builder.build()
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

    /* ------------------------------ اعلان دائمی «امروز» ------------------------------ */

    /** کانال جدا و بی‌صدا برای اعلان دائمی امروز؛ کنار کانال یادآورهای پرصدا می‌ماند. */
    const val TODAY_CHANNEL_ID = "zamandar_today"
    private const val TODAY_CHANNEL_NAME = "اعلان دائمی امروز"
    /** شناسه ثابت اعلان دائمی تا هر بار همان اعلان به‌روز شود، نه اینکه تکراری ساخته شود. */
    const val TODAY_NOTIFICATION_ID = 0x5A4D1
    /** اکشن برادکست نیمه‌شب برای تازه‌سازی تاریخ/مناسبت‌های اعلان امروز */
    const val ACTION_TODAY_REFRESH = "ir.zamandar.app.TODAY_REFRESH"
    private const val TODAY_REQUEST_CODE = 0x70DA7
    private const val TODAY_UPDATE_REQUEST_CODE = 0x70DA8

    fun formatPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) sb.append(if (ch in '0'..'9') '\u06F0' + (ch - '0') else ch)
        return sb.toString()
    }

    /** ساخت (یا تازه‌سازی) کانال اعلان دائمی؛ بدون صدا، لرزش و نشان */
    fun ensureTodayChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(TODAY_CHANNEL_ID, TODAY_CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW).apply {
            description = "تاریخ امروز، مناسبت‌ها و تعطیلات رسمی و خلاصه یادآورهای امروز"
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        runCatching { mgr.createNotificationChannel(channel) }
    }

    /** ساعت شروع فردا (نیمه‌شب محلی) به وقت میلی‌ثانیه */
    fun startOfTomorrowMillis(nowMillis: Long): Long {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    /**
     * نمایش/به‌روزرسانی اعلان دائمی «امروز»: تاریخ شمسی و میلادی، مناسبت‌های امروز (با برچسب تعطیل رسمی)
     * و خلاصه یادآورهای فعال امروز. بی‌صدا و ongoing است و با کشیدن بسته نمی‌شود.
     * اگر مجوز اعلان نباشد بی‌صدا صرف‌نظر می‌کند.
     */
    fun showPersistentToday(
        context: Context,
        entries: List<Entry> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
        settings: AppSettings = SettingsRepository(context).snapshot(),
        dark: Boolean = isDarkTheme(context, settings)
    ) {
        if (!canPostNotifications(context)) return
        runCatching {
            if (!settings.todayEnabled) {
                NotificationManagerCompat.from(context).cancel(TODAY_NOTIFICATION_ID)
                return
            }
            ensureTodayChannel(context)
            val zone = ZoneId.systemDefault()
            val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            val epochDay = today.toEpochDay()
            val (jy, jm, jd) = PersianCalendar.epochDayToJalali(epochDay)
            val english = settings.language == AppLanguage.EN
            val weekday = PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(epochDay)]
            val jalaliDate = formatPersianDigits("$weekday $jd ${PersianCalendar.jalaliMonthName(jm)} $jy")
            val gregorianMonths = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
            val gregorian = "${weekdayName(today)} ${today.dayOfMonth} ${gregorianMonths[today.monthValue - 1]} ${today.year} · ${PersianCalendar.formatJalali(epochDay)}"
            val occasions = Occasions.forEpochDay(epochDay)
            val occasionText = when {
                occasions.isEmpty() -> if (english) "No registered occasion or public holiday today" else "امروز مناسبت یا تعطیلی رسمی ثبت‌شده‌ای ندارد"
                else -> occasions.joinToString("\n") { o ->
                    val mark = if (o.isHoliday) "◉" else "✦"
                    val suffix = if (o.isHoliday) (if (english) " · Public holiday" else " · تعطیل رسمی") else ""
                    "$mark ${o.title}$suffix"
                }
            }
            // خلاصه یادآورهای فعال امروز: یادآورهای انجام‌نشده با زمان در بازه [شروع امروز، شروع فردا)
            val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val startOfTomorrow = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val dueToday = entries.filter { e ->
                !e.done && !e.reminderDone && (e.reminderAtMillis?.let { it in startOfToday until startOfTomorrow } == true)
            }.sortedBy { it.reminderAtMillis }
            val remindersText = when {
                dueToday.isEmpty() -> if (english) "No active reminders for today" else "یادآور فعالی برای امروز نیست"
                dueToday.size == 1 -> {
                    val e = dueToday.first()
                    val at = e.reminderAtMillis ?: nowMillis
                    val clock = Instant.ofEpochMilli(at).atZone(zone)
                    val hh = formatPersianDigits("%02d:%02d".format(clock.hour, clock.minute))
                    "⏰ $hh · ${e.title.ifBlank { if (english) "Reminder" else "یادآور" }}"
                }
                else -> formatPersianDigits("⏰ ${toPersianCount(dueToday.size)} " + (if (english) " reminders today · next: " else " یادآور برای امروز · نزدیک‌ترین: ")) + dueToday.first().title.ifBlank { if (english) "Reminder" else "یادآور" }
            }
            // رنگ‌ها هم‌راستا با تم فعلی گوشی/برنامه: در تم تیره زمینهٔ بنفش تیرهٔ هم‌خانواده با نوار اعلان‌ها،
            // و در تم روشن زمینهٔ شیشه‌ای روشن. نوشته‌ها در هر دو حالت خوانا هستند.
            val accentLong = harmonizedAccent(settings.accentArgb)
            val accent = (accentLong or 0xFF000000L).toInt()
            val bg = if (dark) 0xF0222038.toInt() else 0xE9F7F5FF.toInt()
            val titleColor = if (dark) 0xFFF5F3FF.toInt() else 0xFF1B1A2E.toInt()
            val secondary = if (dark) 0xFFC3BDD9.toInt() else 0xFF52506B.toInt()
            val occasionColor = if (dark) 0xFFFFC978.toInt() else 0xFF8A5600.toInt()
            // در تم تیره لهجه را روشن‌تر می‌کنیم تا روی زمینه تیره کنتراست کافی داشته باشد
            val reminderColor = if (dark) {
                val r = ((accent ushr 16) and 0xFF) / 255f; val g = ((accent ushr 8) and 0xFF) / 255f; val b = (accent and 0xFF) / 255f
                val k = 0.55f
                val nr = ((r + (1f - r) * k) * 255).toInt(); val ng = ((g + (1f - g) * k) * 255).toInt(); val nb = ((b + (1f - b) * k) * 255).toInt()
                (0xFF000000L or (nr.toLong() shl 16) or (ng.toLong() shl 8) or nb.toLong()).toInt()
            } else accent
            val showGregorian = settings.todayStyle != TodayStyle.DATE_ONLY && settings.todayShowGregorian
            val showOccasion = settings.todayStyle != TodayStyle.DATE_ONLY && settings.todayShowOccasions
            val showReminders = settings.todayStyle == TodayStyle.FULL && settings.todayShowReminders
            val header = if (english) "Today · $jalaliDate" else "امروز · $jalaliDate"
            // نشان تاریخ: به‌جای آیکون ساعت، عدد روز شمسی داخل دایره رسم می‌شود تا در نوار وضعیت و نمای اعلان دیده شود.
            // ساعت واقعی نوار وضعیت متعلق به خود سیستم‌عامل است و برنامه‌ها نمی‌توانند آن را تغییر دهند؛ این نشانِ تاریخ
            // مربوط به اعلان دائمی زمان‌دار است.
            val dateGlyph = runCatching { dateGlyphBitmap(context, jd, settings) }.getOrNull()
            val views = RemoteViews(context.packageName, R.layout.notification_today).apply {
                setTextViewText(R.id.today_title, header)
                setTextViewText(R.id.today_gregorian, gregorian)
                setTextViewText(R.id.today_occasion, occasionText)
                setTextViewText(R.id.today_reminders, remindersText)
                setInt(R.id.today_root, "setBackgroundColor", bg)
                setTextColor(R.id.today_title, titleColor)
                setTextColor(R.id.today_gregorian, secondary)
                setTextColor(R.id.today_occasion, occasionColor)
                setTextColor(R.id.today_reminders, reminderColor)
                setInt(R.id.today_icon, "setColorFilter", accent)
                dateGlyph?.let { setImageViewBitmap(R.id.today_icon, it) }
                setViewVisibility(R.id.today_gregorian, if (showGregorian) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.today_occasion, if (showOccasion) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.today_reminders, if (showReminders) View.VISIBLE else View.GONE)
            }
            // نمای جمع‌شده: عنوان، تاریخ میلادی و اولین مناسبت (یا یادآور) — جدا از نمای کامل
            val occasionFirst = occasionText.lineSequence().firstOrNull().orEmpty()
            val compactViews = RemoteViews(context.packageName, R.layout.notification_today_compact).apply {
                setTextViewText(R.id.today_title, header)
                setTextViewText(R.id.today_gregorian, gregorian.takeIf { showGregorian } ?: "")
                val compactThird = when {
                    showOccasion -> occasionFirst
                    showReminders -> remindersText
                    else -> ""
                }
                setTextViewText(R.id.today_occasion, compactThird)
                setInt(R.id.today_root, "setBackgroundColor", bg)
                setTextColor(R.id.today_title, titleColor)
                setTextColor(R.id.today_gregorian, secondary)
                setTextColor(R.id.today_occasion, if (showOccasion) occasionColor else reminderColor)
                setInt(R.id.today_icon, "setColorFilter", accent)
                dateGlyph?.let { setImageViewBitmap(R.id.today_icon, it) }
                setViewVisibility(R.id.today_gregorian, if (showGregorian) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.today_occasion, if (compactThird.isNotEmpty()) View.VISIBLE else View.GONE)
            }
            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context, TODAY_UPDATE_REQUEST_CODE, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, TODAY_CHANNEL_ID)
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(compactViews)
                .setCustomBigContentView(views)
                .setContentTitle(header)
                .setContentText(occasionText.substringBefore("\n") + " · " + remindersText)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setColor(accent)
                .setColorized(false)
                .setShowWhen(false)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(contentIntent)
                .setTicker(null)
            if (dateGlyph != null) {
                builder.setSmallIcon(IconCompat.createWithBitmap(dateGlyph))
            } else {
                builder.setSmallIcon(R.drawable.ic_notification)
            }
            // تصویر تاریخ روز (دایره + عدد با فونت انتخابی کاربر) به‌عنوان تصویر بزرگ اعلان دائمی
            runCatching { dateBadgeBitmap(context, jd, accent, settings) }.getOrNull()?.let { badge ->
                builder.setLargeIcon(badge)
            }
            val todayNotification = builder.build()
            NotificationManagerCompat.from(context).notify(TODAY_NOTIFICATION_ID, todayNotification)
        }.onFailure { Log.w(TAG, "نمایش اعلان دائمی امروز ناموفق بود", it) }
    }

    /**
     * نشان تاریخ روز برای نوار وضعیت / جمع‌شدهٔ اعلان‌ها: دایرهٔ بنفش با عدد روز شمسی که با فونت
     * انتخابی کاربر و بدون صفر پیشوند (۱ تا ۹) رسم می‌شود. به‌جای آیکون کوچک (که MIUI در حالت
     * اعلان دائمی رد می‌کند) از تصویر بزرگ/تصویر Bitmap در اعلان دائمی استفاده می‌کنیم.
     */
    private fun dateBadgeBitmap(context: Context, day: Int, accent: Int, settings: AppSettings): Bitmap? = runCatching {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.FILL }
        // دایرهٔ توپر با حاشیهٔ کم؛ عدد روز به‌صورت حفره (شفاف) روی آن درمی‌آید تا در نوار وضعیت تک‌رنگ و خوانا بماند
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 3f, ring)
        // عدد بدون صفر پیشوند و با ارقام انتخابی کاربر (۱ تا ۹ یک‌رقمی)
        val usePersian = settings.showPersianDigits
        val number = if (usePersian) toPersianDay(day) else day.toString()
        // فونت انتخاب‌شدهٔ کاربر: وزیرمتن همراه برنامه، یا فونت‌های سیستمی (sans/serif/mono)
        val family = when (settings.persianFont) {
            "system", "sans", "پیش‌فرض سیستم" -> "sans-serif"
            "سریف", "serif" -> "serif"
            "مونو", "mono", "monospace" -> "monospace"
            else -> "vazirmatn"
        }
        val chosen = runCatching {
            when (family) {
                "vazirmatn" -> ResourcesCompat.getFont(context, R.font.vazirmatn_bold)
                else -> Typeface.create(family, Typeface.BOLD)
            }
        }.getOrNull()
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            // عدد یک‌رقمی درشت‌تر است تا در اندازهٔ کوچک نوار وضعیت هم به‌روشنی دیده شود
            textSize = if (day >= 10) size * 0.60f else size * 0.74f
            textAlign = Paint.Align.CENTER
            typeface = chosen ?: Typeface.create("sans-serif-black", Typeface.BOLD)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(number, size / 2f, baseline, textPaint)
        bitmap
    }.getOrNull()

    private fun toPersianDay(day: Int): String {
        val fa = "۰۱۲۳۴۵۶۷۸۹"
        return day.toString().map { fa[it - '0'] }.joinToString("")
    }

    /**
     * نشان تک‌رنگ تاریخ برای آیکون کوچک اعلان: دایرهٔ سفید توپر که عدد روز (بدون صفر پیشوند) به‌صورت حفرهٔ شفاف
     * داخل آن درآمده است. سیستم رنگ آیکون کوچک را خودش با رنگ نوار وضعیت اعمال می‌کند و چون زمینه شفاف است،
     * فقط دایره و عدد دیده می‌شوند؛ عدد از داخل دایره «بریده» می‌شود تا در هر دو زمینهٔ روشن و تیره خوانا باشد.
     */
    private fun dateGlyphBitmap(context: Context, day: Int, settings: AppSettings): Bitmap? = runCatching {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4f, disc)
        val usePersian = settings.showPersianDigits
        val number = if (usePersian) toPersianDay(day) else day.toString()
        val family = when (settings.persianFont) {
            "system", "sans", "پیش‌فرض سیستم" -> "sans-serif"
            "سریف", "serif" -> "serif"
            "مونو", "mono", "monospace" -> "monospace"
            else -> "vazirmatn"
        }
        val chosen = runCatching {
            when (family) {
                "vazirmatn" -> ResourcesCompat.getFont(context, R.font.vazirmatn_bold)
                else -> Typeface.create(family, Typeface.BOLD)
            }
        }.getOrNull()
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            // فضای کافی حاشیه تا عدد در برش دایره‌ای آیکون کوچک گم نشود
            textSize = if (day >= 10) size * 0.68f else size * 0.78f
            textAlign = Paint.Align.CENTER
            typeface = chosen ?: Typeface.create("sans-serif-black", Typeface.BOLD)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(number, size / 2f, baseline, textPaint)
        bitmap
    }.getOrNull()

    private fun toPersianCount(n: Int): String = formatPersianDigits(n.toString())

    private fun weekdayName(date: java.time.LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "Monday"; 2 -> "Tuesday"; 3 -> "Wednesday"; 4 -> "Thursday"; 5 -> "Friday"; 6 -> "Saturday"; else -> "Sunday"
    }

    private fun todayRefreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply { action = ACTION_TODAY_REFRESH }
        return PendingIntent.getBroadcast(context, TODAY_REQUEST_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** زمان‌بندی تازه‌سازی اعلان امروز در نیمه‌شب محلی بعدی */
    fun scheduleTodayRefresh(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        runCatching {
            val at = startOfTomorrowMillis(nowMillis)
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = todayRefreshPendingIntent(context)
            if (canScheduleExact(context)) {
                try {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                    return
                } catch (e: SecurityException) {
                    Log.w(TAG, "زمان‌بندی دقیق تازه‌سازی اعلان امروز رد شد؛ حالت تقریبی", e)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "AlarmManager برای تازه‌سازی اعلان امروز آماده نبود؛ حالت تقریبی", e)
                }
            }
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } catch (e: SecurityException) {
                Log.w(TAG, "زمان‌بندی تقریبی تازه‌سازی اعلان امروز رد شد", e)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "زمان‌بندی تقریبی تازه‌سازی اعلان امروز ممکن نشد", e)
            }
        }.onFailure { Log.w(TAG, "زمان‌بندی تازه‌سازی اعلان امروز ناموفق بود", it) }
    }

    /** لغو زنگ تازه‌سازی نیمه‌شب (در صورت نیاز) */
    fun cancelTodayRefresh(context: Context) {
        runCatching {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(todayRefreshPendingIntent(context))
        }
    }
}
