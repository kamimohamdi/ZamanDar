package ir.zamandar.core.domain.model

/** جمع‌بندی ساده یک دفتر برای کارت‌های تب «دفاتر» */
data class LedgerSummary(
    val template: Template,
    val count: Int,
    val totalAmount: Double,
    val thisMonthAmount: Double,
    val lastEntryMillis: Long,
    val lastEntryTitle: String
)

/**
 * محاسبات خالص دفترها؛ بدون وابستگی به اندروید تا در تست و پیش‌نمایش هم کار کند.
 */
object LedgerInsights {
    /** جمع رکوردهای یک دفتر؛ برای دفترهای درآمدی مبلغ فیلد `actual` یا `amount` هم لحاظ می‌شود */
    fun summarize(
        templates: List<Template>,
        entries: List<Entry>,
        monthRange: LongRange
    ): List<LedgerSummary> = templates.sortedBy { it.sortOrder }.map { t ->
        val list = entries.filter { it.templateId == t.id }
        fun amountOf(e: Entry): Double = e.amount
            ?: e.fields.firstOrNull { it.fieldId == "actual" }?.raw?.replace(",", "")?.toDoubleOrNull()
            ?: e.fields.firstOrNull { it.fieldId == "cost" }?.raw?.replace(",", "")?.toDoubleOrNull()
            ?: 0.0
        val latest = list.maxByOrNull { it.dateEpochDay * 86_400_000L + it.createdMillis }
        LedgerSummary(
            template = t,
            count = list.size,
            totalAmount = list.sumOf { amountOf(it) },
            thisMonthAmount = list.filter { it.dateEpochDay in monthRange }.sumOf { amountOf(it) },
            lastEntryMillis = latest?.let { it.dateEpochDay * 86_400_000L + it.createdMillis } ?: 0L,
            lastEntryTitle = latest?.title.orEmpty()
        )
    }

    /** مرتب‌سازی رکوردهای یک دفتر: تاریخ نزولی، سپس سنجاق‌شده‌ها */
    fun entriesOf(entries: List<Entry>, templateId: String): List<Entry> =
        entries.filter { it.templateId == templateId }
            .sortedWith(compareByDescending<Entry> { it.pinned }.thenByDescending { it.dateEpochDay }.thenByDescending { it.createdMillis })
}
