package ir.zamandar.app

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import ir.zamandar.app.notifications.ReminderNotifier
import ir.zamandar.core.data.repo.EntryRepository
import ir.zamandar.core.data.repo.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * پس از راه‌اندازی مجدد گوشی، به‌روزرسانی برنامه یا تغییر ساعت/منطقه زمانی، همه یادآورهای فعال
 * دوباره زمان‌بندی می‌شوند؛ همیشه از زمان فعلی به بعد؛ رکوردهای گذشته بدون تکرار دوباره زنگ نمی‌زنند
 * و یادآورهای تکرارشونده به رخداد بعدی منتقل می‌شوند. از [ReminderNotifier.resync] استفاده می‌کند.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!isHandledAction(intent.action)) return
        val appContext = context.applicationContext ?: context
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderNotifier.ensureChannel(appContext)
                val settings = runCatching { SettingsRepository(appContext).load() }.getOrDefault(ReminderNotifier.fallbackSettings(appContext))
                val repo = EntryRepository(appContext)
                repo.refresh()
                ReminderNotifier.resync(appContext, repo.entries.value)
                ReminderNotifier.showPersistentToday(appContext, repo.entries.value, settings = settings, dark = ReminderNotifier.isDarkTheme(appContext, settings))
                ReminderNotifier.scheduleTodayRefresh(appContext)
            } catch (t: Throwable) {
                Log.w(TAG, "زمان‌بندی مجدد یادآورها ناموفق بود", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun isHandledAction(action: String?): Boolean = when (action) {
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        "android.intent.action.QUICKBOOT_POWERON",
        "com.htc.intent.action.QUICKBOOT_POWERON",
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
        AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> true
        else -> false
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
