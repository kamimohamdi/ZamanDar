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

/** نتیجه ویرایش یک وام: رکوردهای به‌روزشده/تازه برای ذخیره و شناسه‌های اقساط حذف‌شده */
data class LoanEditPlan(
    val save: List<Entry>,
    val removeIds: List<String>,
    val keptPaidCount: Int,
    val addedCount: Int
)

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

    /**
     * رکوردهای قسط پرداخت‌نشده را با مشخصات تازهٔ وام هم‌گام می‌کند. رکوردهای موجود (شناسه، پیوست‌ها و
     * تاریخ ایجاد) حفظ می‌شوند تا پرداخت‌های انجام‌شده و یادآورهای سفارشی از دست نروند.
     */
    private fun unpaidEntry(
        templateId: String?,
        existing: Entry?,
        id: String,
        loanId: String,
        number: Int,
        count: Int,
        name: String,
        lender: String,
        category: String,
        note: String,
        principal: Double,
        amount: Double,
        due: Long,
        remind: Boolean,
        keepReminder: Boolean,
        nowMillis: Long,
        zone: ZoneId
    ): Entry {
        val base = existing ?: Entry(
            id = id, templateId = templateId, title = "", icon = "coins",
            colorHex = templateId?.let { "#1E9BB8" } ?: "#1E9BB8", dateEpochDay = due,
            createdMillis = nowMillis + number, updatedMillis = nowMillis,
            amount = amount, unit = "تومان"
        )
        val dueReminder = if (remind) dueReminderMillis(due, zone).takeIf { it > nowMillis + 30_000L } else null
        // یادآور سفارشی فقط وقتی حفظ می‌شود که هم شمارهٔ قسط و هم تاریخ سررسیدش تغییر نکرده باشد.
        // اگر یادآور خاموش بوده و کاربر دوباره آن را روشن نکرده باشد، خاموش می‌ماند.
        val reminder = when {
            !remind -> null
            keepReminder && existing != null -> existing.reminderAtMillis
            else -> dueReminder
        }
        val sameReminder = keepReminder && existing != null && existing.reminderAtMillis == reminder
        val merged = withFields(
            base.copy(
                title = Formatters.toPersianDigits("قسط $number از $count · $name"),
                dateEpochDay = due,
                updatedMillis = nowMillis,
                shortText = lender,
                richText = note,
                amount = amount,
                category = category,
                tags = listOf("وام", category),
                reminderAtMillis = reminder,
                reminderDone = if (sameReminder && reminder != null) existing!!.reminderDone else false,
                done = false,
                recurrence = Recurrence.NONE
            ),
            mapOf(
                F_LOAN_ID to loanId, F_LOAN_NAME to name, F_LENDER to lender, F_CATEGORY to category,
                F_NOTE to note, F_NUMBER to number.toString(), F_COUNT to count.toString(),
                F_PRINCIPAL to principal.toLong().toString(), F_PAID_AT to "", F_PAID_AMOUNT to ""
            )
        )
        return merged
    }

    /** کمینهٔ تعداد اقساط مجاز برای ویرایش: اقساط پرداخت‌شده و شمارهٔ آن‌ها هرگز حذف نمی‌شوند */
    fun minimumEditableCount(group: LoanGroup): Int {
        val numbered = group.installments.sortedWith(compareBy<Entry> { it.dateEpochDay }.thenBy { it.createdMillis })
        val paid = numbered.mapIndexedNotNull { index, e -> if (e.done) numberOf(e, index) else null }
        return maxOf(paid.size, paid.maxOrNull() ?: 0, 1)
    }

    /**
     * برنامهٔ ویرایش وام: مشخصات (نام، وام‌دهنده، دسته، توضیح، مبلغ کل، مبلغ قسط، تعداد و تاریخ اولین قسط)
     * روی همهٔ اقساط اعمال می‌شود؛ اما اقساط پرداخت‌شده با مبلغ، سررسید و تاریخ پرداخت تاریخی خود دست‌نخورده
     * می‌مانند. اقساط پرداخت‌نشده با همان شناسه به‌روز می‌شوند، اقساط تازه با شماره‌های بعدی ساخته می‌شوند و
     * اقساط مازادِ حذف‌شده در removeIds برمی‌گردند تا رابط کاربری آن‌ها را همراه با زنگ‌ها پاک کند.
     * اگر تعداد درخواستی کمتر از سهم اقساط پرداخت‌شده باشد، null برمی‌گرداند.
     */
    fun editPlan(
        group: LoanGroup,
        draft: LoanDraft,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): LoanEditPlan? {
        val count = draft.installmentCount
        if (count !in 1..360 || count < minimumEditableCount(group)) return null
        val principal = draft.principal.coerceAtLeast(0.0)
        val amount = installmentAmountFor(principal, count, draft.installmentAmount)
        if (amount <= 0.0) return null
        val loanId = group.id
        val name = draft.name.trim()
        val lender = draft.lender.trim()
        val category = draft.category.trim().ifBlank { "سایر" }
        val note = draft.note.trim()
        val ordered = group.installments.sortedWith(compareBy<Entry> { it.dateEpochDay }.thenBy { it.createdMillis })
        val numbered = ordered.mapIndexed { index, e -> numberOf(e, index) to e }
        val originalNumbers = numbered.associate { it.second.id to it.first }
        val allIds = group.installments.map { it.id }.toSet()
        val paidByNo = numbered.filter { it.second.done }.groupBy { it.first }.mapValues { it.value.first().second }
        val dueByNo = (1..count).associateWith { addJalaliMonths(draft.firstDueEpochDay, it - 1) }
        val addedIds = mutableSetOf<String>()
        var nextSuffix = 1
        val save = mutableListOf<Entry>()
        val keepIds = mutableSetOf<String>()
        // فقط اقساط پرداخت‌نشدهٔ واقع در بازهٔ شماره‌های ۱ تا count قابل استفادهٔ مجدد هستند؛
        // اقساطِ بالاتر از count جدید باید حذف شوند و هرگز به شماره‌ای پایین‌تر منتقل نمی‌شوند.
        val editable = numbered.filter { !it.second.done && it.first <= count }.map { it.second }
            .sortedWith(compareBy<Entry> { originalNumbers[it.id] ?: 0 }.thenBy { it.dateEpochDay }.thenBy { it.createdMillis }).toMutableList()
        var added = 0
        for (number in 1..count) {
            val paid = paidByNo[number]
            if (paid != null) {
                val merged = withFields(
                    paid.copy(
                        title = Formatters.toPersianDigits("قسط $number از $count · $name"),
                        updatedMillis = nowMillis,
                        shortText = lender,
                        richText = note,
                        category = category,
                        tags = listOf("وام", category),
                        // یادآور قسط پرداخت‌شده فقط اگر یادآور سفارشی/فعال باشد و کاربر آن را خاموش نکرده باشد حفظ می‌شود؛
                        // یادآور پیش‌فرضِ گذشته (۹ صبح سررسید) روی ردیف تسویه‌شده دیگر کاربردی ندارد.
                        reminderAtMillis = paid.reminderAtMillis?.takeIf { draft.remind && it > nowMillis }
                    ),
                    mapOf(
                        F_LOAN_ID to loanId, F_LOAN_NAME to name, F_LENDER to lender, F_CATEGORY to category,
                        F_NOTE to note, F_NUMBER to number.toString(), F_COUNT to count.toString(),
                        F_PRINCIPAL to principal.toLong().toString()
                    )
                )
                keepIds += paid.id
                save += merged
                continue
            }
            // اگر کاربر تاریخ شروع را جلو/عقب ببرد، قسط‌ها به‌ترتیب روی سررسیدهای جدید می‌نشینند؛
            // هر رکوردی که اتفاقاً روی همان سررسید قبلی خودش بماند، یادآور و پیوستش را حفظ می‌کند.
            val sameDateIndex = editable.indexOfFirst { it.dateEpochDay == dueByNo.getValue(number) }
            val existing = if (sameDateIndex >= 0) editable.removeAt(sameDateIndex) else editable.removeFirstOrNull()
            val keepReminder = existing != null && originalNumbers[existing.id] == number
            // شناسهٔ قسط‌های موجود ثابت می‌ماند. برای قسط تازه، ابتدا شمارهٔ بعد از بزرگ‌ترین شناسهٔ فعلی
            // انتخاب می‌شود تا حتی اگر قسط‌های میانی حذف شده باشند با رکورد دیگری برخورد نکند.
            val id = existing?.id ?: run {
                var candidate = "$loanId-q$nextSuffix"
                while (candidate in allIds || candidate in addedIds) { nextSuffix++; candidate = "$loanId-q$nextSuffix" }
                nextSuffix++
                candidate.also { addedIds += it }
            }
            if (existing == null) added++
            keepIds += id
            save += unpaidEntry(
                templateId = group.installments.firstOrNull()?.templateId,
                existing = existing, id = id, loanId = loanId, number = number, count = count,
                name = name, lender = lender, category = category, note = note, principal = principal,
                amount = amount, due = dueByNo.getValue(number), remind = draft.remind, keepReminder = keepReminder,
                nowMillis = nowMillis, zone = zone
            )
        }
        val removeIds = group.installments.filter { !it.done && it.id !in keepIds }.map { it.id }
        return LoanEditPlan(save = save, removeIds = removeIds, keptPaidCount = paidByNo.size, addedCount = added)
    }

    /** گروه‌بندی اقساط بر اساس شناسه وام؛ مرتب‌سازی بر اساس نزدیک‌ترین سررسید */
    fun groups(entries: List<Entry>, templateId: String): List<LoanGroup> =
        entries.filter { it.templateId == templateId && it.templateId != null }.groupBy { entry ->
            fieldOf(entry, F_LOAN_ID).ifBlank { entry.id }
        }.map { (id, list) ->
            val sorted = list.sortedWith(compareBy<Entry> { it.dateEpochDay }.thenBy { fieldOf(it, F_NUMBER).toIntOrNull() ?: 0 }.thenBy { it.createdMillis })
            val head = sorted.first()
            val count = fieldOf(head, F_COUNT).toIntOrNull() ?: 0
            // مبلغ قسط جاری = مبلغ نخستین قسط پرداخت‌نشده؛ پس از ویرایش، اقساط پرداخت‌شده مبلغ تاریخی خود را نگه می‌دارند.
            val amount = sorted.firstOrNull { !it.done }?.amount ?: head.amount ?: sorted.mapNotNull { it.amount }.firstOrNull() ?: 0.0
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
