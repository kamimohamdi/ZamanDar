package ir.zamandar.core.domain.excel

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * خواندن فایل واقعی اکسل (`.xlsx`) بدون کتابخانه سنگین: فایل زیپ OOXML باز می‌شود،
 * `sharedStrings.xml` برای متن‌ها و `sheet1.xml` برای سلول‌ها پارس می‌شود.
 * ستون «شناسه» پنهان برنامه هنگام ورود نادیده گرفته می‌شود تا داده تکراری نسازد.
 */
object XlsxReader {
    data class Sheet(val headers: List<String>, val rows: List<List<String>>)

    fun read(bytes: ByteArray, sheetIndex: Int = 1): Sheet {
        var shared: List<String> = emptyList()
        var sheetBytes: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                if (name == "xl/sharedStrings.xml") shared = parseSharedStrings(zip.readBytes())
                else if (name == "xl/worksheets/sheet$sheetIndex.xml") sheetBytes = zip.readBytes()
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val xml = sheetBytes ?: return Sheet(emptyList(), emptyList())
        val doc = parse(xml)
        val rowNodes = doc.getElementsByTagName("row")
        val matrix = mutableListOf<MutableList<String>>()
        for (r in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(r) as? Element ?: continue
            val cells = rowEl.getElementsByTagName("c")
            val values = mutableListOf<String>()
            for (c in 0 until cells.length) {
                val cell = cells.item(c) as? Element ?: continue
                val ref = cell.getAttribute("r")
                val idx = columnIndex(ref)
                while (values.size < idx) values += ""
                val type = cell.getAttribute("t")
                val vNode = cell.getElementsByTagName("v").item(0)
                val raw = vNode?.textContent ?: ""
                val text = when (type) {
                    "s" -> raw.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                    "inlineStr" -> cell.getElementsByTagName("t").item(0)?.textContent ?: ""
                    else -> raw
                }
                if (values.size == idx) values += text else values[idx] = text
            }
            matrix += values
        }
        if (matrix.isEmpty()) return Sheet(emptyList(), emptyList())
        val headers = matrix.first()
        val out = matrix.drop(1).filter { row -> row.any { it.isNotBlank() } }
        return Sheet(headers, out)
    }

    private fun columnIndex(ref: String): Int {
        var n = 0
        for (ch in ref) { if (ch in 'A'..'Z') n = n * 26 + (ch - 'A' + 1) else break }
        return (n - 1).coerceAtLeast(0)
    }

    private fun parse(bytes: ByteArray): org.w3c.dom.Document {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
        return f.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun parseSharedStrings(bytes: ByteArray?): List<String> {
        if (bytes == null) return emptyList()
        val doc = parse(bytes)
        val sis = doc.getElementsByTagName("si")
        return (0 until sis.length).map { i ->
            val si = sis.item(i) as? Element ?: return@map ""
            val t = si.getElementsByTagName("t")
            buildString { for (j in 0 until t.length) append(t.item(j).textContent) }
        }
    }
}
