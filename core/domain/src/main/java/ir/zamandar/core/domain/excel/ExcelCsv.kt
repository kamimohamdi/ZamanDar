package ir.zamandar.core.domain.excel

import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.model.Entry
import java.io.OutputStream
import java.time.LocalDate

/**
 * ابزار ساده CSV با BOM برای Excel و تبدیل رشته تاریخ شمسی به epochDay.
 * ورود واقعی xlsx از طریق XlsxReader انجام می‌شود؛ این کلاس برای خروجی سریع و تست است.
 */
object ExcelCsv {
    fun writeEntries(out: OutputStream, entries: List<Entry>, jalali: Boolean = true) {
        val (_, rows) = XlsxWriter.entryRows(entries, jalali)
        out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        val header = listOf("شناسه", "تاریخ", "عنوان", "متن", "بلند", "مبلغ", "واحد", "برچسب‌ها", "سنجاق", "انجام‌شده")
        out.write((header.joinToString(",") { csv(it) } + "\r\n").toByteArray(Charsets.UTF_8))
        for (row in rows) out.write((row.joinToString(",") { csv(it) } + "\r\n").toByteArray(Charsets.UTF_8))
    }

    private fun csv(s: String): String = if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    private fun normalizeDigits(text: String): String = text.map { if (it in '۰'..'۹') ('0'.code + (it.code - '۰'.code)).toChar() else it }.joinToString("")

    /** تبدیل تاریخ شمسی متنی مثل 1405/09/27 یا ۱۴۰۵/۰۹/۲۷ به روز مطلق */
    fun parseJalaliDate(text: String): Long? {
        val norm = normalizeDigits(text.trim())
        val parts = norm.replace('-', '/').replace('.', '/').split('/').filter { it.isNotBlank() }
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..PersianCalendar.jalaliMonthLength(y, m)) return null
        return PersianCalendar.jalaliToEpochDay(y, m, d)
    }

    /** پذیرش تاریخ شمسی (سال کمتر از ۱۷۰۰) یا میلادی */
    fun parseAnyDate(text: String): Long? {
        val t = normalizeDigits(text.trim()).replace('/', '-')
        val first = t.substringBefore('-').toIntOrNull() ?: return null
        if (first < 1700) return parseJalaliDate(t)
        return try { LocalDate.parse(t).toEpochDay() } catch (_: Exception) { null }
    }
}
