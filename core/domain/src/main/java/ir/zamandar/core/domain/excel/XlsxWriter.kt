package ir.zamandar.core.domain.excel

import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.Template
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * تولیدکننده واقعی فایل Excel (.xlsx) بدون وابستگی سنگین.
 * یک فایل ZIPP با بخش‌های استاندارد OOXML می‌سازد؛ ستون «شناسه» پنهان می‌ماند
 * تا در ورود مجدد همان رکورد به‌جای تکراری ساخته شدن، به‌روزرسانی شود.
 * تاریخ شمسی به صورت متن (1405/09/27) و تاریخ میلادی به صورت ISO نوشته می‌شود.
 */
object XlsxWriter {

    data class Column(val title: String, val hidden: Boolean = false, val kind: Kind = Kind.TEXT, val unit: String = "")
    enum class Kind { TEXT, NUMBER, MONEY, DATE, BOOLEAN }

    /** تبدیل رکوردها به سطرهای جداول استاندارد؛ برگردانده: (شناسه، تاریخ شمسی، عنوان، متن، مبلغ، واحد، برچسب‌ها، سنجاق) */
    fun entryRows(entries: List<Entry>, jalali: Boolean = true): Pair<List<Column>, List<List<String>>> {
        val cols = listOf(
            Column("شناسه", hidden = true), Column("تاریخ", kind = Kind.DATE), Column("عنوان"), Column("متن"),
            Column("بلند", kind = Kind.TEXT), Column("مبلغ", kind = Kind.MONEY), Column("واحد"),
            Column("برچسب‌ها"), Column("سنجاق", kind = Kind.BOOLEAN), Column("انجام‌شده", kind = Kind.BOOLEAN)
        )
        val rows = entries.map { e ->
            listOf(
                e.id, dateText(e.dateEpochDay, jalali), e.title, e.shortText, stripRich(e.richText),
                e.amount?.let { plainNumber(it) } ?: "", e.unit, e.tags.joinToString("، "),
                yesNo(e.pinned), yesNo(e.done)
            )
        }
        return cols to rows
    }

    fun templateRows(template: Template, entries: List<Entry>): Pair<List<Column>, List<List<String>>> {
        val cols = mutableListOf(Column("شناسه", hidden = true), Column("تاریخ", kind = Kind.DATE), Column("عنوان"))
        for (f in template.fields) {
            val kind = when (f.type.name) {
                "MONEY" -> Kind.MONEY; "NUMBER", "PERCENT" -> Kind.NUMBER; "DATE" -> Kind.DATE; "BOOLEAN" -> Kind.BOOLEAN; else -> Kind.TEXT
            }
            cols += Column(if (f.unit.isNotBlank()) "${f.label} (${f.unit})" else f.label, kind = kind, unit = f.unit)
        }
        cols += Column("یادداشت")
        val rows = entries.map { e ->
            val values = template.fields.map { f -> e.fields.firstOrNull { it.fieldId == f.id }?.raw ?: "" }
            listOf(e.id, dateText(e.dateEpochDay, true), e.title) + values + e.shortText
        }
        return cols to rows
    }

    fun dateText(epochDay: Long, jalali: Boolean): String =
        if (jalali) PersianCalendar.formatJalali(epochDay) else java.time.LocalDate.ofEpochDay(epochDay).toString()

    private fun yesNo(b: Boolean) = if (b) "بله" else "خیر"
    private fun plainNumber(d: Double): String {
        val r = kotlin.math.round(d)
        return if (kotlin.math.abs(d - r) < 1e-9) r.toLong().toString() else String.format(java.util.Locale.US, "%.2f", d)
    }
    private fun stripRich(s: String): String = s.replace(Regex("<[^>]+>"), " ").replace("&nbsp;", " ").replace("&amp;", "&").replace(Regex("\\s+"), " ").trim()

    private fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun colName(index: Int): String {
        var n = index + 1
        var s = ""
        while (n > 0) { val r = (n - 1) % 26; s = ('A' + r) + s; n = (n - 1) / 26 }
        return s
    }

    fun write(out: OutputStream, sheetName: String, cols: List<Column>, rows: List<List<String>>) {
        writeWorkbook(out, listOf(sheetName to (cols to rows)))
    }

    /**
     * نوشتن یک کارپوشه Excel با چند شیت؛ هر شیت نام + (ستون‌ها، سطرها) دارد.
     * همه شیت‌ها از راست به چپ هستند و نام‌ها به ۲۸ کاراکتر و بدون کاراکترهای غیرمجاز پاک می‌شوند.
     */
    fun writeWorkbook(out: OutputStream, sheets: List<Pair<String, Pair<List<Column>, List<List<String>>>>>) {
        val clean = sheets.ifEmpty { listOf("داده‌ها" to (listOf(Column("عنوان")) to emptyList<List<String>>())) }
            .mapIndexed { index, (rawName, data) ->
                val name = rawName.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().ifBlank { "شیت ${index + 1}" }.take(28)
                Triple(name, data.first, data.second)
            }
        ZipOutputStream(out).use { zip ->
            fun put(name: String, text: String) {
                zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray(Charsets.UTF_8)); zip.closeEntry()
            }
            val types = StringBuilder()
            types.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
            clean.forEachIndexed { i, _ -> types.append("""<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""") }
            types.append("</Types>")
            put("[Content_Types].xml", types.toString())
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            val workbook = StringBuilder()
            workbook.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
            clean.forEachIndexed { i, (name, _, _) -> workbook.append("""<sheet name="${esc(name)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""") }
            workbook.append("</sheets></workbook>")
            put("xl/workbook.xml", workbook.toString())
            val rels = StringBuilder()
            rels.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            clean.forEachIndexed { i, _ -> rels.append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>""") }
            rels.append("""<Relationship Id="rId${clean.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("xl/_rels/workbook.xml.rels", rels.toString())
            // سبک‌ها: ۰ عادی، ۱ هدر پررنگ، ۲ تاریخ، ۳ مبلغ
            put("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Tahoma"/></font><font><b/><sz val="11"/><name val="Tahoma"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border/></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="4"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>""")
            clean.forEachIndexed { sheetIndex, (_, cols, rows) ->
                val sb = StringBuilder()
                sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews><cols>""")
                cols.forEachIndexed { i, c -> sb.append("""<col min="${i + 1}" max="${i + 1}" width="${if (c.hidden) 12 else 22}" hidden="${if (c.hidden) 1 else 0}" customWidth="1"/>""") }
                sb.append("</cols><sheetData>")
                sb.append("""<row r="1">""")
                cols.forEachIndexed { i, c -> sb.append("""<c r="${colName(i)}1" t="inlineStr" s="1"><is><t>${esc(c.title)}</t></is></c>""") }
                sb.append("</row>")
                rows.forEachIndexed { r, row ->
                    val rn = r + 2
                    sb.append("""<row r="$rn">""")
                    cols.forEachIndexed { i, c ->
                        val raw = row.getOrNull(i) ?: return@forEachIndexed
                        if (raw.isEmpty()) return@forEachIndexed
                        val ref = "${colName(i)}$rn"
                        when (c.kind) {
                            XlsxWriter.Kind.NUMBER, XlsxWriter.Kind.MONEY -> {
                                val num = raw.replace(",", "").replace("٬", "").toDoubleOrNull()
                                if (num != null) {
                                    // عدد صحیح بدون «.0» نوشته می‌شود تا بازخوانی همان مقدار ورودی را بدهد
                                    val plain = if (kotlin.math.abs(num - kotlin.math.round(num)) < 1e-9) kotlin.math.round(num).toLong().toString() else num.toString()
                                    sb.append("""<c r="$ref" s="3"><v>$plain</v></c>""")
                                } else sb.append("""<c r="$ref" t="inlineStr"><is><t>${esc(raw)}</t></is></c>""")
                            }
                            else -> sb.append("""<c r="$ref" t="inlineStr" s="2"><is><t xml:space="preserve">${esc(raw)}</t></is></c>""")
                        }
                    }
                    sb.append("</row>")
                }
                sb.append("</sheetData></worksheet>")
                put("xl/worksheets/sheet${sheetIndex + 1}.xml", sb.toString())
            }
        }
    }
}
