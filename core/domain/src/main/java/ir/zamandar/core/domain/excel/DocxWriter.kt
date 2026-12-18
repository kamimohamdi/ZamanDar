package ir.zamandar.core.domain.excel

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * تولیدکننده واقعی فایل Word (.docx) با OOXML.
 * متن‌نگار غنی داخلی برنامه به HTML ساده ذخیره می‌شود و این کلاس پاراگراف‌ها،
 * تیترها و برچسب‌های پررنگ/کج/زیرخط‌دار را به سند Word راست‌به‌چپ تبدیل می‌کند.
 */
object DocxWriter {
    fun write(out: OutputStream, title: String, dateText: String, tags: List<String>, html: String) {
        val paragraphs = StringBuilder()
        fun para(text: String, bold: Boolean = false, size: Int = 22, color: String = "1F2430", spacing: Int = 120) {
            if (text.isBlank()) return
            val rPr = """<w:rPr><w:rFonts w:ascii="Tahoma" w:hAnsi="Tahoma" w:cs="Tahoma"/><w:sz w:val="$size"/><w:szCs w:val="$size"/><w:color w:val="$color"/>${if (bold) "<w:b/><w:bCs/>" else ""}</w:rPr>"""
            paragraphs.append("""<w:p><w:pPr><w:bidi/><w:spacing w:before="$spacing" w:after="$spacing"/></w:pPr><w:r>$rPr<w:t xml:space="preserve">${esc(text)}</w:t></w:r></w:p>""")
        }
        val docTitle = title.ifBlank { "زمان‌دار" }
        if (dateText.isNotBlank()) para(dateText, size = 18, color = "6B7280", spacing = 60)
        para(docTitle, bold = true, size = 40, color = "2A2A6C", spacing = 160)
        if (tags.isNotEmpty()) para(tags.joinToString("  •  ") { "#$it" }, size = 18, color = "6C5CE7", spacing = 60)
        // تجزیه ساده HTML به بلوک‌های متنی
        val blocks = html.split(Regex("(?i)</(p|div|h[1-6]|li|blockquote)>|<br\\s*/?>"))
        for (raw in blocks) {
            val bold = Regex("(?i)<(b|strong)[ >]").containsMatchIn(raw)
            val italic = Regex("(?i)<(i|em)[ >]").containsMatchIn(raw)
            val text = decode(raw.replace(Regex("<[^>]+>"), "")).trim()
            if (text.isNotEmpty()) {
                val rPr = """<w:rPr><w:rFonts w:ascii="Tahoma" w:hAnsi="Tahoma" w:cs="Tahoma"/><w:sz w:val="24"/><w:szCs w:val="24"/>${if (bold) "<w:b/><w:bCs/>" else ""}${if (italic) "<w:i/><w:iCs/>" else ""}</w:rPr>"""
                paragraphs.append("""<w:p><w:pPr><w:bidi/><w:spacing w:before="80" w:after="80"/></w:pPr><w:r>$rPr<w:t xml:space="preserve">${esc(text)}</w:t></w:r></w:p>""")
            }
        }
        val document = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$paragraphs<w:sectPr><w:bidi/><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>"""
        ZipOutputStream(out).use { zip ->
            fun put(name: String, text: String) { zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray(Charsets.UTF_8)); zip.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""")
            put("word/document.xml", document)
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun decode(s: String) = s.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&")
}
