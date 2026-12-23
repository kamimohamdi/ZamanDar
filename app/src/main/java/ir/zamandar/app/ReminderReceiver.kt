package ir.zamandar.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import ir.zamandar.app.notifications.ReminderNotifier
import ir.zamandar.core.data.repo.EntryRepository
import ir.zamandar.core.data.repo.SettingsRepository
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.reminder.ReminderSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * گیرنده زنگ یادآور: اعلان را نمایش می‌دهد، برای تکرار زمان بعدی را زمان‌بندی می‌کند
 * و یادآور بدون تکرار را «انجام‌شده» علامت می‌زند. از goAsync برای کار کوتاه IO استفاده می‌کنیم.
 *
 * اعلان به محض رسیدن زنگ (با عنوان داخل Intent) نمایش داده می‌شود تا کندی پایگاه داده
 * باعث تأخیر یا از دست رفتن زنگ نشود؛ اگر پایگاه داده خوانده نشد، فقط اعلان نمایش داده می‌شود.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appCtx = context.applicationContext ?: context
        // برادکست نیمه‌شب: تازه‌سازی اعلان دائمی امروز و زمان‌بندی تازه‌سازی فردا
        if (intent.action == ReminderNotifier.ACTION_TODAY_REFRESH) {
            val pendingRefresh = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = EntryRepository(appCtx)
                    val ok = runCatching { repo.refresh() }
                    if (ok.isFailure) Log.w(TAG, "خواندن زمان‌دارها برای تازه‌سازی اعلان امروز ناموفق بود", ok.exceptionOrNull())
                    val s = runCatching { SettingsRepository(appCtx).load() }.getOrDefault(ReminderNotifier.fallbackSettings(appCtx))
                    ReminderNotifier.showPersistentToday(appCtx, if (ok.isSuccess) repo.entries.value else emptyList(), settings = s, dark = ReminderNotifier.isDarkTheme(appCtx, s))
                } catch (t: Throwable) {
                    Log.w(TAG, "تازه‌سازی اعلان دائمی امروز ناموفق بود", t)
                } finally {
                    runCatching { ReminderNotifier.scheduleTodayRefresh(appCtx) }
                    pendingRefresh.finish()
                }
            }
            return
        }
        val entryId = intent.getStringExtra(ReminderNotifier.EXTRA_ENTRY_ID) ?: return
        val titleFromIntent = intent.getStringExtra(ReminderNotifier.EXTRA_TITLE) ?: ""
        val appContext = context.applicationContext ?: context
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val repo = EntryRepository(appContext)
                var entry: Entry? = null
                val loaded = runCatching {
                    repo.refresh()
                    repo.entries.value.firstOrNull { it.id == entryId }
                }
                if (loaded.isSuccess) {
                    entry = loaded.getOrNull()
                    // زنگ کهنه/لغوشده: رکورد حذف شده یا یادآور قبلاً انجام شده است
                    if (entry == null || entry.reminderDone || entry.done) return@launch
                } else {
                    Log.w(TAG, "خواندن پایگاه داده برای یادآور ناموفق بود؛ اعلان با اطلاعات Intent نمایش داده می‌شود", loaded.exceptionOrNull())
                }

                val current = entry
                // عنوان از رکورد تازه‌خوانده‌شده گرفته می‌شود؛ اگر پایگاه داده در دسترس نبود از عنوان Intent
                val displayTitle = current?.title?.takeIf { it.isNotBlank() } ?: titleFromIntent
                val settings = runCatching { SettingsRepository(appContext).load() }.getOrDefault(ReminderNotifier.fallbackSettings(appContext))
                ReminderNotifier.notify(appContext, entryId, displayTitle, settings)
                if (current == null) return@launch

                val trigger = current.reminderAtMillis ?: now
                val next = ReminderSchedule.nextOccurrence(trigger, current.recurrence, now)
                runCatching {
                    if (next != null) {
                        repo.upsert(current.copy(reminderAtMillis = next, reminderDone = false, updatedMillis = now))
                    } else {
                        repo.upsert(current.copy(reminderDone = true, updatedMillis = now))
                    }
                }.onFailure { Log.w(TAG, "به‌روزرسانی یادآور پس از زنگ ناموفق بود", it) }
                if (next != null) {
                    // زمان‌بندی زنگ بعدی مستقل از موفقیت ذخیره انجام می‌شود تا تکرار از دست نرود
                    ReminderNotifier.scheduleReminder(appContext, current.id, current.title, next, settings)
                }
                // اعلان دائمی امروز هم با وضعیت تازه (یادآور انجام‌شده/زمان بعدی) هم‌گام شود
                runCatching { ReminderNotifier.showPersistentToday(appContext, repo.entries.value, settings = settings, dark = ReminderNotifier.isDarkTheme(appContext, settings)) }
            } catch (t: Throwable) {
                Log.w(TAG, "پردازش زنگ یادآور ناموفق بود", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "ReminderReceiver"
    }
}
