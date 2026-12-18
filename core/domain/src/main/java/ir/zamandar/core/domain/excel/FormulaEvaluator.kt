package ir.zamandar.core.domain.excel

import ir.zamandar.core.domain.format.SimpleFormula
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.FieldDef
import ir.zamandar.core.domain.model.FieldType
import ir.zamandar.core.domain.model.TableColumn
import ir.zamandar.core.domain.model.TableData

/**
 * ارزیابی فرمول‌های ساده جدول: هر سلول می‌تواند ارجاع به ستون دیگری با نام یا شناسه آن باشد
 * (مثل {price} * {count}) و یا فرمول‌های آماده مثل SUM / AVG روی کل یک ستون.
 * برای نمونه: SUM({amount})
 */
object FormulaEvaluator {
    fun evaluateCell(column: TableColumn, columns: List<TableColumn>, row: List<String>, rowIndex: Int, allRows: List<List<String>>): String {
        val f = column.formula.trim()
        if (f.isEmpty()) return row.getOrNull(columns.indexOf(column)) ?: ""
        val result: Double? = SimpleFormula.evaluate(f) { name ->
            val idx = columns.indexOfFirst { it.label == name }
            if (idx >= 0) {
                val raw = allRows.getOrNull(rowIndex)?.getOrNull(idx) ?: return@evaluate null
                raw.replace(",", "").replace("٬", "").toDoubleOrNull()
            } else null
        }
        return result?.let { formatNumber(it) } ?: ""
    }

    /** جمع یک ستون عددی با فرمول ساده */
    fun columnSum(columns: List<TableColumn>, rows: List<List<String>>): List<Double> {
        return columns.mapIndexed { idx, _ ->
            rows.sumOf { row -> row.getOrNull(idx)?.replace(",", "")?.replace("٬", "")?.toDoubleOrNull() ?: 0.0 }
        }
    }

    /** ارزیابی فیلدهای نوع فرمول در قالب‌های آماده */
    fun evaluateField(field: FieldDef, entryFields: List<FieldDef>, values: Map<String, String>): String {
        if (field.type != FieldType.FORMULA) return values[field.id] ?: ""
        val result = SimpleFormula.evaluate(field.formula) { name ->
            val f = entryFields.firstOrNull { it.id == name || it.label == name } ?: return@evaluate null
            values[f.id]?.replace(",", "")?.replace("٬", "")?.toDoubleOrNull()
        }
        return result?.let { formatNumber(it) } ?: ""
    }

    /** جمع مقادیر یک قالب آماده برای ستون فیلد داده‌شده */
    fun sumField(entries: List<Entry>, fieldId: String): Double =
        entries.sumOf { e -> e.fields.firstOrNull { it.fieldId == fieldId }?.raw?.replace(",", "")?.toDoubleOrNull() ?: 0.0 }

    /** عدد را بدون اعشار اضافی و با دو رقم اعشار در صورت نیاز قالب‌بندی می‌کند */
    private fun formatNumber(value: Double): String =
        if (kotlin.math.abs(value - kotlin.math.round(value)) < 1e-9) kotlin.math.round(value).toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", value)
}
