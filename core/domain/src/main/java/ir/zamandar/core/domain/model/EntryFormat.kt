package ir.zamandar.core.domain.model

import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters

/** توابع کمکی خالص برای نمایش و خلاصه‌سازی زمان‌دارها */
object EntryFormat {
    fun parseColor(hex: String): Long = runCatching {
        val clean = hex.removePrefix("#")
        ("FF$clean").toLong(16)
    }.getOrDefault(0xFF6C5CE7)

    fun persianWeekdayName(epochDay: Long): String = PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(epochDay)]

    fun jalaliMonthTitle(jy: Int, jm: Int): String {
        val months = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
        return "${months[(jm - 1).coerceIn(0, 11)]} $jy"
    }

    fun gregorianMonthTitle(year: Int, month: Int): String {
        val months = listOf("ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن", "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر")
        return "${months[(month - 1).coerceIn(0, 11)]} $year"
    }

    /** خلاصه یکخطی از زمان‌دار برای کارت‌ها */
    fun subtitle(entry: Entry, persianDigits: Boolean): String {
        val parts = mutableListOf<String>()
        if (!entry.shortText.isBlank()) parts += entry.shortText
        if (entry.amount != null) parts += Formatters.formatMoney(entry.amount, entry.unit, persianDigits)
        if (parts.isEmpty() && !entry.category.isBlank()) parts += entry.category
        return parts.joinToString(" · ")
    }

    /** نمایش مقدار یک فیلد بر اساس نوع آن */
    fun displayField(field: FieldDef, raw: String, persianDigits: Boolean): String = when (field.type) {
        FieldType.MONEY -> raw.toDoubleOrNull()?.let { Formatters.formatMoney(it, field.unit, persianDigits) } ?: raw
        FieldType.NUMBER -> raw.toDoubleOrNull()?.let { Formatters.formatNumber(it, persianDigits) + if (field.unit.isNotBlank()) " ${field.unit}" else "" } ?: raw
        FieldType.PERCENT -> raw.toDoubleOrNull()?.let { Formatters.formatNumber(it, persianDigits) + "٪" } ?: raw
        FieldType.BOOLEAN -> if (raw == "true" || raw == "1" || raw == "بله") "بله" else "خیر"
        FieldType.DATE -> raw.toLongOrNull()?.let { Formatters.formatDate(it, CalendarSystem.JALALI, persianDigits) } ?: raw
        else -> raw
    }
}
