package ir.zamandar.core.domain.model

import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.ceil

/** ورودی فرم «ثبت وام جدید» برای ساخت خودکار جدول اقساط */
data class LoanDraft(
    val name: String,
    val lender: String = "",
    val category: String = "مسکن",
    val principal: Double = 0.0,
    /** مبلغ هر قسط؛ صفر یعنی از روی مبلغ کل و تعداد اقساط محاسبه شود */
    val installmentAmount: Double = 0.0,
    val installmentCount: Int = 12,
    val firstDueEpochDay: Long = PersianCalendar.todayEpochDay(),
    val note: String = "",
    val remind: Boolean = true
)

/** یک وام = گروهی از ثبت‌های قسط با تاریخ سررسید و وضعیت پرداخت */
data class LoanGroup(
    val id: String,
    val name: String,
    val lender: String,
    val category: String,
    val principal: Double,
    val installmentAmount: Double,
    val count: Int,
    val note: String,
    val installments: List<Entry>
) {
    val paidCount: Int get() = installments.count { it.done }
    val paidAmount: Double get() = installments.filter { it.done }.sumOf { it.amount ?: 0.0 }
    val totalAmount: Double get() = installments.sumOf { it.amount ?: 0.0 }
    val remainingAmount: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
    val remainingCount: Int get() = (count - paidCount).coerceAtLeast(0)
    val nextDue: Entry? get() = installments.filter { !it.done }.minWithOrNull(compareBy<Entry> { it.dateEpochDay }.thenBy { it.createdMillis })
    val progress: Float get() = if (count <= 0) 0f else (paidCount.toFloat() / count).coerceIn(0f, 1f)

    companion object {
        /** دسته‌های پیشنهادی وام */
        val categories = listOf("مسکن", "خودرو", "قرض‌الحسنه", "تحصیلی", "تجاری", "سایر")
    }
}

/**
 * منطق خالص سند وام هوشمند: ساخت جدول اقساط با تقویم شمسی، گروه‌بندی اقساط هر وام،
 * محاسبه بدهی باقی‌مانده و علامت‌زدن پرداخت. اقساط مثل هر ثبت دیگری در پایگاه داده ذخیره می‌شوند.
 */
object LoanInsights {
    const val F_LOAN_ID = "loan_id"
    const val F_LOAN_NAME = "loan_name"
    const val F_LENDER = "lender"
    const val F_CATEGORY = "loan_category"
    const val F_NOTE = "loan_note"
    const val F_NUMBER = "installment_no"
    const val F_COUNT = "installment_count"
    const val F_PRINCIPAL = "principal"
    const val F_PAID_AT = "paid_at"
    const val F_PAID_AMOUNT = "paid_amount"

    fun fieldOf(entry: Entry, id: String): String = entry.fields.firstOrNull { it.fieldId == id }?.raw.orEmpty()

    /** جایگزینی/افزودن مقادیر فیلدها با حفظ ترتیب */
    fun withFields(entry: Entry, updates: Map<String, String>): Entry {
        val next = entry.fields.toMutableList()
        updates.forEach { (id, raw) ->
            val index = next.indexOfFirst { it.fieldId == id }
            if (index >= 0) next[index] = FieldValue(id, raw) else next += FieldValue(id, raw)
        }
        return entry.copy(fields = next)
    }

    /** تبدیل تاریخ میلادی (epochDay) به تاریخ شمسی با افزودن k ماه؛ روز در ماه‌های کوتاه‌تر به آخرین روز ماه محدود می‌شود */
    fun addJalaliMonths(epochDay: Long, months: Int): Long {
        val (jy, jm, jd) = PersianCalendar.epochDayToJalali(epochDay)
        val total = jy * 12 + (jm - 1) + months
        val ny = Math.floorDiv(total, 12)
        val nm = Math.floorMod(total, 12) + 1
        val nd = jd.coerceAtMost(PersianCalendar.jalaliMonthLength(ny, nm))
        return PersianCalendar.jalaliToEpochDay(ny, nm, nd)
    }

    /** ساعت ۹ صبح روز سررسید به وقت محلی */
    fun dueReminderMillis(epochDay: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.ofEpochDay(epochDay).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

    /** محاسبه مبلغ هر قسط: اگر کاربر وارد نکرده باشد، از مبلغ کل تقسیم بر تعداد (گرد به بالا) */
    fun installmentAmountFor(principal: Double, count: Int, explicit: Double): Double {
        if (explicit > 0.0) return explicit
        if (count <= 0 || principal <= 0.0) return 0.0
        return ceil(principal / count).coerceAtLeast(1.0)
    }

    /**
     * ساخت همه اقساط یک وام به صورت ثبت‌های زمان‌دار. برای اقساط پرداخت‌نشدهٔ آینده، یادآور
     * ساعت ۹ صبح روز سررسید تنظیم می‌شود تا برنامه مثل یک دستیار وام یادآوری کند.
     */
    fun buildInstallments(
        template: Template,
        draft: LoanDraft,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Entry> {
        val count = draft.installmentCount.coerceIn(1, 360)
        val amount = installmentAmountFor(draft.principal, count, draft.installmentAmount)
        val loanId = "loan-" + UUID.randomUUID().toString().take(12)
        val name = draft.name.trim()
        val lender = draft.lender.trim()
        val category = draft.category.trim().ifBlank { "سایر" }
        val note = draft.note.trim()
        return (0 until count).map { i ->
            val due = addJalaliMonths(draft.firstDueEpochDay, i)
            val reminder = if (draft.remind) {
                dueReminderMillis(due, zone).takeIf { it > nowMillis + 30_000L }
            } else null
            val fields = listOf(
                FieldValue(F_LOAN_ID, loanId),
                FieldValue(F_LOAN_NAME, name),
                FieldValue(F_LENDER, lender),
                FieldValue(F_CATEGORY, category),
                FieldValue(F_NOTE, note),
                FieldValue(F_NUMBER, (i + 1).toString()),
                FieldValue(F_COUNT, count.toString()),
                FieldValue(F_PRINCIPAL, draft.principal.toLong().toString()),
                FieldValue(F_PAID_AT, ""),
                FieldValue(F_PAID_AMOUNT, "")
            )
            Entry(
                id = "$loanId-q${i + 1}",
                templateId = template.id,
                title = Formatters.toPersianDigits("قسط ${i + 1} از $count · $name"),
                icon = "coins",
                colorHex = template.colorHex,
                dateEpochDay = due,
                createdMillis = nowMillis + i,
                updatedMillis = nowMillis + i,
                shortText = lender,
                richText = note,
                amount = amount,
                unit = "تومان",
                tags = listOf("وام", category),
                category = category,
                reminderAtMillis = reminder,
                recurrence = Recurrence.NONE,
                reminderDone = false,
                done = false,
                fields = fields
            )
        }
    }

    /** گروه‌بندی اقساط بر اساس شناسه وام؛ مرتب‌سازی بر اساس نزدیک‌ترین سررسید */
    fun groups(entries: List<Entry>, templateId: String): List<LoanGroup> =
        entries.filter { it.templateId == templateId && it.templateId != null }.groupBy { entry ->
            fieldOf(entry, F_LOAN_ID).ifBlank { entry.id }
        }.map { (id, list) ->
            val sorted = list.sortedWith(compareBy<Entry> { it.dateEpochDay }.thenBy { fieldOf(it, F_NUMBER).toIntOrNull() ?: 0 }.thenBy { it.createdMillis })
            val head = sorted.first()
            val count = fieldOf(head, F_COUNT).toIntOrNull() ?: 0
            val amount = head.amount ?: sorted.mapNotNull { it.amount }.firstOrNull() ?: 0.0
            val explicitCount = if (count > 0) count else sorted.size
            val total = amount * explicitCount
            LoanGroup(
                id = id,
                name = fieldOf(head, F_LOAN_NAME).ifBlank { "وام" },
                lender = fieldOf(head, F_LENDER).ifBlank { head.shortText },
                category = fieldOf(head, F_CATEGORY).ifBlank { head.category }.ifBlank { "سایر" },
                principal = fieldOf(head, F_PRINCIPAL).toDoubleOrNull() ?: total,
                installmentAmount = amount,
                count = explicitCount,
                note = fieldOf(head, F_NOTE).ifBlank { head.richText },
                installments = sorted
            )
        }.sortedWith(compareBy<LoanGroup> { it.nextDue?.dateEpochDay ?: Long.MAX_VALUE }.thenByDescending { it.installments.firstOrNull()?.createdMillis ?: 0L })

    /** شماره قسط داخل وام */
    fun numberOf(entry: Entry, index: Int): Int = fieldOf(entry, F_NUMBER).toIntOrNull() ?: (index + 1)

    /** ثبت پرداخت قسط: انجام‌شده + یادآور خاموش + ثبت تاریخ پرداخت */
    fun markPaid(entry: Entry, paidEpochDay: Long, nowMillis: Long = System.currentTimeMillis()): Entry =
        withFields(
            entry.copy(done = true, reminderDone = true, updatedMillis = nowMillis),
            mapOf(F_PAID_AT to paidEpochDay.toString(), F_PAID_AMOUNT to ((entry.amount ?: 0.0).toLong()).toString())
        )

    /** لغو ثبت پرداخت قسط */
    fun undoPaid(entry: Entry, nowMillis: Long = System.currentTimeMillis()): Entry =
        withFields(
            entry.copy(done = false, reminderDone = false, updatedMillis = nowMillis),
            mapOf(F_PAID_AT to "", F_PAID_AMOUNT to "")
        )

    /** زمان یادآور پیشنهادی برای قسطی که یادآور ندارد: ۹ صبح سررسید اگر آینده است، وگرنه ساعت بعدی */
    fun suggestedReminderMillis(entry: Entry, nowMillis: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Long {
        val due = dueReminderMillis(entry.dateEpochDay, zone)
        if (due > nowMillis + 60_000L) return due
        val next = Instant.ofEpochMilli(nowMillis).atZone(zone).plusHours(1).withMinute(0).withSecond(0).withNano(0)
        return next.toInstant().toEpochMilli()
    }

    /** خلاصه کل سبد وام‌ها برای کارت بالای سند */
    fun totals(groups: List<LoanGroup>): Triple<Double, Double, Int> {
        val remaining = groups.sumOf { it.remainingAmount }
        val total = groups.sumOf { it.totalAmount }
        val paidCount = groups.sumOf { it.paidCount }
        return Triple(remaining, total, paidCount)
    }
}
