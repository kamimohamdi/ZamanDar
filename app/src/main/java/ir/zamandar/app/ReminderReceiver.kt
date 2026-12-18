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
 * گیرنده زنگ یادآور: اعلان را نمایش می‌دهد، برای تکرار زمان بعدی را زمان‌بندی می‌کند
 * و یادآور بدون تکرار را «انجام‌شده» علامت می‌زند. از goAsync برای کار کوتاه IO استفاده می‌کنیم.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entryId = intent.getStringExtra(ReminderNotifier.EXTRA_ENTRY_ID) ?: return
        val title = intent.getStringExtra(ReminderNotifier.EXTRA_TITLE) ?: ""
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = EntryRepository(context)
                repo.refresh()
                val entry = repo.entries.value.firstOrNull { it.id == entryId } ?: return@launch
                if (entry.reminderDone || entry.done) return@launch
                val now = System.currentTimeMillis()
                val trigger = entry.reminderAtMillis ?: now
                ReminderNotifier.notify(context, entry.id, title.ifBlank { entry.title })
                val next = ReminderSchedule.nextOccurrence(trigger, entry.recurrence, now)
                if (next != null) {
                    repo.upsert(entry.copy(reminderAtMillis = next, reminderDone = false, updatedMillis = now))
                    ReminderNotifier.schedule(context, entry.id, entry.title, next)
                } else {
                    repo.upsert(entry.copy(reminderDone = true, updatedMillis = now))
                }
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
