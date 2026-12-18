package ir.zamandar.core.domain.reminder

import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.Recurrence
import java.time.Instant
import java.time.ZoneId

/**
 * محاسبه زمان زنگ بعدی یادآورها؛ خالص و قابل تست.
 * تکرارها بر اساس زمان محلی گوشی محاسبه می‌شوند تا ساعت یادآور پس از تغییر ساعت تابستانی جابه‌جا نشود.
 */
object ReminderSchedule {
    const val MIN_TRIGGER_GAP_MILLIS = 15_000L

    /** فهرست یادآورهای فعال (زمان‌دارهایی که زمان یادآور دارند و انجام نشده‌اند) */
    fun active(entries: List<Entry>): List<Entry> =
        entries.filter { it.reminderAtMillis != null && !it.reminderDone && !it.done }
            .sortedBy { it.reminderAtMillis }

    /** زمان رخداد بعدی برای یک تکرار؛ اگر تکرار ندارد null */
    fun nextOccurrence(triggerMillis: Long, recurrence: Recurrence, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (recurrence == Recurrence.NONE) return null
        var t = triggerMillis
        var guard = 0
        while (t <= nowMillis && guard < 10_000) {
            val z = Instant.ofEpochMilli(t).atZone(zone)
            t = when (recurrence) {
                Recurrence.DAILY -> z.plusDays(1).toInstant().toEpochMilli()
                Recurrence.WEEKLY -> z.plusWeeks(1).toInstant().toEpochMilli()
                Recurrence.MONTHLY -> z.plusMonths(1).toInstant().toEpochMilli()
                Recurrence.YEARLY -> z.plusYears(1).toInstant().toEpochMilli()
                Recurrence.NONE -> return null
            }
            guard++
        }
        return if (t > nowMillis) t else null
    }

    /** مقدار باقی‌مانده تا یادآور به زبان آدمیزاد */
    fun untilLabel(triggerMillis: Long, nowMillis: Long): String {
        val diff = triggerMillis - nowMillis
        if (diff <= 0) return "رسیده"
        val minutes = diff / 60_000
        val hours = minutes / 60
        val days = hours / 24
        return when {
            minutes < 1 -> "کمتر از یک دقیقه دیگر"
            minutes < 60 -> "$minutes دقیقه دیگر"
            hours < 24 -> "$hours ساعت دیگر"
            days == 1L -> "فردا"
            else -> "$days روز دیگر"
        }
    }
}
