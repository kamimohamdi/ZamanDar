package ir.zamandar.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ir.zamandar.app.notifications.ReminderNotifier
import ir.zamandar.core.data.repo.EntryRepository
import ir.zamandar.core.domain.reminder.ReminderSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * پس از راه‌اندازی مجدد گوشی یا به‌روزرسانی برنامه، همه یادآورهای فعال دوباره زمان‌بندی می‌شوند؛
 * همیشه از زمان فعلی به بعد؛ رکوردهای گذشته بدون تکرار دوباره زنگ نمی‌زنند.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED && action != "android.intent.action.QUICKBOOT_POWERON") return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderNotifier.ensureChannel(context)
                val repo = EntryRepository(context)
                repo.refresh()
                val now = System.currentTimeMillis()
                for (e in ReminderSchedule.active(repo.entries.value)) {
                    val at = e.reminderAtMillis ?: continue
                    val next = if (at > now) at else ReminderSchedule.nextOccurrence(at, e.recurrence, now) ?: continue
                    ReminderNotifier.schedule(context, e.id, e.title, next)
                }
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
