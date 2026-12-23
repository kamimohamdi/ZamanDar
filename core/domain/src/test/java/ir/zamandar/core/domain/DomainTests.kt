package ir.zamandar.core.domain

import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.crypto.BackupCrypto
import ir.zamandar.core.domain.excel.DocxWriter
import ir.zamandar.core.domain.excel.ExcelCsv
import ir.zamandar.core.domain.excel.FormulaEvaluator
import ir.zamandar.core.domain.excel.XlsxReader
import ir.zamandar.core.domain.excel.XlsxWriter
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.format.SimpleFormula
import ir.zamandar.core.domain.model.BuiltInTemplates
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.FieldDef
import ir.zamandar.core.domain.model.FieldType
import ir.zamandar.core.domain.model.FieldValue
import ir.zamandar.core.domain.model.LedgerInsights
import ir.zamandar.core.domain.model.Recurrence
import ir.zamandar.core.domain.model.TableColumn
import ir.zamandar.core.domain.model.Template
import ir.zamandar.core.domain.reminder.ReminderSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream

class CalendarTest {
    @Test fun nowruz1405IsMarch21_2026() {
        assertEquals(LocalDate.of(2026, 3, 21), PersianCalendar.epochDayToGregorian(PersianCalendar.jalaliToEpochDay(1405, 1, 1)))
    }

    @Test fun roundTripEveryDayOf1400to1410() {
        val start = PersianCalendar.jalaliToEpochDay(1400, 1, 1)
        val end = PersianCalendar.jalaliToEpochDay(1410, 12, 29)
        var day = start
        while (day <= end) {
            val j = PersianCalendar.epochDayToJalali(day)
            assertEquals("round-trip failed for $day -> $j", day, PersianCalendar.jalaliToEpochDay(j.first, j.second, j.third))
            day++
        }
    }

    @Test fun monthLengthsAreValid() {
        for (y in 1395..1420) {
            for (m in 1..12) {
                val len = PersianCalendar.jalaliMonthLength(y, m)
                assertTrue(len in 29..31)
            }
            val leap = PersianCalendar.isLeapJalali(y)
            assertEquals(if (leap) 30 else 29, PersianCalendar.jalaliMonthLength(y, 12))
        }
        assertTrue(PersianCalendar.isLeapJalali(1403))
        assertFalse(PersianCalendar.isLeapJalali(1404))
    }

    @Test fun weekdaysAndFormat() {
        // 21 March 2026 = Saturday (شنبه)
        val e = PersianCalendar.jalaliToEpochDay(1405, 1, 1)
        assertEquals("شنبه", PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(e)])
        assertEquals("1405/01/01", PersianCalendar.formatJalali(e))
        assertEquals("2026/03/21", PersianCalendar.formatGregorian(e))
        assertEquals(0, PersianCalendar.firstWeekdayOffsetOfJalaliMonth(1405, 1))
    }

    @Test fun formatDateRespectsSystemAndDigits() {
        val e = PersianCalendar.jalaliToEpochDay(1405, 9, 27)
        assertEquals("۱۴۰۵/۰۹/۲۷", Formatters.formatDate(e, ir.zamandar.core.domain.model.CalendarSystem.JALALI, true))
        assertEquals("2026/12/18", Formatters.formatDate(e, ir.zamandar.core.domain.model.CalendarSystem.GREGORIAN, false))
        assertEquals("امروز", Formatters.relativeLabel(e, e, true, ir.zamandar.core.domain.model.CalendarSystem.JALALI))
        assertEquals("فردا", Formatters.relativeLabel(e + 1, e, true, ir.zamandar.core.domain.model.CalendarSystem.JALALI))
    }
}

class FormattersTest {
    @Test fun digitsRoundTrip() {
        val fa = Formatters.toPersianDigits("0123456789")
        assertEquals("۰۱۲۳۴۵۶۷۸۹", fa)
        assertEquals("0123456789", Formatters.toLatinDigits(fa))
        assertEquals("۰۱۲۳۴۵۶۷۸۹", Formatters.toLatinDigits("٠١٢٣٤٥٦٧٨٩").let(Formatters::toPersianDigits))
    }

    @Test fun groupingAndMoney() {
        assertEquals("1,234,567", Formatters.groupThousands(1234567))
        assertEquals("-1,234", Formatters.groupThousands(-1234))
        assertEquals("1,234,567", Formatters.formatNumber(1234567.0, false))
        assertEquals("۱٬۲۳۴ تومان", Formatters.formatMoney(1234.0, "تومان", true))
        assertEquals("۱٬۲۳۴", Formatters.formatMoney(1234.0, "  ", true))
        assertEquals("1,234 تومان", Formatters.formatMoney(1234.0, "تومان", false))
        assertEquals("1,234.50", Formatters.formatNumber(1234.5, false))
        assertEquals("12:05", Formatters.formatTime(12, 5, true, false))
        assertEquals("۱۲:۰۵", Formatters.formatTime(12, 5, true, true))
        assertEquals("12:05 ق.ظ", Formatters.formatTime(0, 5, false, false))
        assertEquals("12:05 ب.ظ", Formatters.formatTime(12, 5, false, false))
        assertEquals("3:07 ب.ظ", Formatters.formatTime(15, 7, false, false))
    }

    @Test fun simpleFormulaOperatorsAndPrecedence() {
        assertEquals(14.0, SimpleFormula.evaluate("2 + 3 * 4")!!, 1e-9)
        assertEquals(20.0, SimpleFormula.evaluate("(2 + 3) * 4")!!, 1e-9)
        assertEquals(-5.0, SimpleFormula.evaluate("-5")!!, 1e-9)
        assertEquals(7.0, SimpleFormula.evaluate("10 - 6 / 2")!!, 1e-9)
        assertEquals(1.0, SimpleFormula.evaluate("7 % 3")!!, 1e-9)
        assertEquals(2500.0, SimpleFormula.evaluate("{price} * {count}", { if (it == "price") 250.0 else 10.0 })!!, 1e-9)
        assertNull(SimpleFormula.evaluate("2 +"))
        assertNull(SimpleFormula.evaluate("(2 + 3"))
        assertNull(SimpleFormula.evaluate("2 / 0"))
        assertNull(SimpleFormula.evaluate("{missing} + 1", { null }))
    }

    @Test fun fieldFormulaAndTableFormula() {
        val cols = listOf(
            TableColumn("تعداد", FieldType.NUMBER), TableColumn("قیمت", FieldType.NUMBER),
            TableColumn("جمع", FieldType.FORMULA, formula = "{تعداد} * {قیمت}")
        )
        val rows = listOf(listOf("3", "2500", ""), listOf("2", "1000", ""))
        assertEquals("7500", FormulaEvaluator.evaluateCell(cols[2], cols, rows[0], 0, rows))
        assertEquals("2000", FormulaEvaluator.evaluateCell(cols[2], cols, rows[1], 1, rows))
        val fields = listOf(FieldDef("a", "مبلغ", FieldType.MONEY), FieldDef("b", "تعداد", FieldType.NUMBER), FieldDef("t", "جمع", FieldType.FORMULA, formula = "{a} * {b}"))
        assertEquals("15000", FormulaEvaluator.evaluateField(fields[2], fields, mapOf("a" to "1500", "b" to "10")))
        assertEquals(listOf(5.0, 3000.0), FormulaEvaluator.columnSum(cols.take(2), listOf(listOf("3", "2500"), listOf("2", "500"))))
    }
}

class BackupCryptoTest {
    @Test fun encryptDecryptRoundTrip() {
        val plain = """{"app":"زمان‌دار","entries":[{"title":"قهوه ☕"}],"n":۱۲۳}"""
        val pass = "رمز-قوی-۱۴۰۵!".toCharArray()
        val enc = BackupCrypto.encrypt(plain, pass)
        assertTrue("base64 of ZDB1 must start with WkRC", enc.startsWith("WkRC"))
        assertFalse(enc.contains("قهوه"))
        assertEquals(plain, BackupCrypto.decrypt(enc, pass))
        // two encryptions of the same plaintext must differ (fresh salt + iv)
        val enc2 = BackupCrypto.encrypt(plain, pass)
        assertTrue(enc != enc2)
        assertEquals(plain, BackupCrypto.decrypt(enc2, pass))
    }

    @Test fun wrongPasswordFails() {
        val enc = BackupCrypto.encrypt("secret", "right".toCharArray())
        try {
            BackupCrypto.decrypt(enc, "wrong".toCharArray())
            fail("wrong password must not decrypt")
        } catch (_: Exception) {
        }
    }

    @Test fun tamperedPayloadFails() {
        val enc = BackupCrypto.encrypt("secret", "right".toCharArray())
        val bytes = java.util.Base64.getDecoder().decode(enc)
        bytes[bytes.size - 2] = (bytes[bytes.size - 2].toInt() xor 0x55).toByte()
        try {
            BackupCrypto.decrypt(java.util.Base64.getEncoder().encodeToString(bytes), "right".toCharArray())
            fail("tampered payload must not decrypt")
        } catch (_: Exception) {
        }
    }

    @Test fun garbageRejected() {
        for (bad in listOf("", "not-base64", java.util.Base64.getEncoder().encodeToString("XXXX1234567890123456789012345678901234567890".toByteArray()))) {
            try { BackupCrypto.decrypt(bad, "x".toCharArray()); fail("accepted garbage: $bad") } catch (_: Exception) { }
        }
    }
}

class ReminderScheduleTest {
    private fun entry(id: String, at: Long?, done: Boolean = false, reminderDone: Boolean = false, rec: Recurrence = Recurrence.NONE) =
        Entry(id = id, title = id, dateEpochDay = 0, reminderAtMillis = at, done = done, reminderDone = reminderDone, recurrence = rec)

    @Test fun activeFiltersAndSorts() {
        val now = 1_800_000_000_000L
        val list = listOf(
            entry("c", now + 3000), entry("a", now + 1000), entry("b", now + 2000, done = true),
            entry("d", now + 500, reminderDone = true), entry("e", null)
        )
        assertEquals(listOf("a", "c"), ReminderSchedule.active(list).map { it.id })
    }

    @Test fun nextOccurrenceDailyWeeklyMonthlyYearly() {
        val zone = java.time.ZoneId.of("Asia/Tehran")
        val base = java.time.ZonedDateTime.of(2026, 3, 21, 9, 30, 0, 0, zone).toInstant().toEpochMilli()
        val now = base + 1000
        assertEquals(base + 24 * 3600_000L, ReminderSchedule.nextOccurrence(base, Recurrence.DAILY, now, zone))
        val week = ReminderSchedule.nextOccurrence(base, Recurrence.WEEKLY, now, zone)!!
        assertEquals(java.time.ZonedDateTime.of(2026, 3, 28, 9, 30, 0, 0, zone).toInstant().toEpochMilli(), week)
        val month = ReminderSchedule.nextOccurrence(base, Recurrence.MONTHLY, now, zone)!!
        assertEquals(java.time.ZonedDateTime.of(2026, 4, 21, 9, 30, 0, 0, zone).toInstant().toEpochMilli(), month)
        val year = ReminderSchedule.nextOccurrence(base, Recurrence.YEARLY, now, zone)!!
        assertEquals(java.time.ZonedDateTime.of(2027, 3, 21, 9, 30, 0, 0, zone).toInstant().toEpochMilli(), year)
        assertNull(ReminderSchedule.nextOccurrence(base, Recurrence.NONE, now, zone))
        // future trigger stays as-is
        assertEquals(base, ReminderSchedule.nextOccurrence(base, Recurrence.DAILY, base - 5000, zone))
        // many periods in the past converge to next future occurrence
        val next = ReminderSchedule.nextOccurrence(base, Recurrence.DAILY, base + 400L * 86_400_000L + 1000L, zone)!!
        // note: base is 09:30 local; now = base + 400 days + 1s = 09:30:01 local, so next is base + 401 days
        assertEquals(base + 401L * 86_400_000L, next)
        assertTrue(next > base + 400L * 86_400_000L + 1000L)
    }

    @Test fun untilLabelPersian() {
        val now = 1_000_000L
        assertEquals("رسیده", ReminderSchedule.untilLabel(now, now))
        assertEquals("کمتر از یک دقیقه دیگر", ReminderSchedule.untilLabel(now + 30_000, now))
        assertEquals("5 دقیقه دیگر", ReminderSchedule.untilLabel(now + 5 * 60_000, now))
        assertEquals("2 ساعت دیگر", ReminderSchedule.untilLabel(now + 2 * 3_600_000, now))
        assertEquals("فردا", ReminderSchedule.untilLabel(now + 24 * 3_600_000, now))
        assertEquals("3 روز دیگر", ReminderSchedule.untilLabel(now + 3 * 86_400_000, now))
    }
}

class ExportTest {
    private val entries = listOf(
        Entry(id = "e1", templateId = BuiltInTemplates.EXPENSES, title = "قهوه <ویژه> & \"تست\"", dateEpochDay = PersianCalendar.jalaliToEpochDay(1405, 9, 27), shortText = "کافه", richText = "<p>سلام <b>دنیا</b>&nbsp;!</p>", amount = 185000.0, unit = "تومان", tags = listOf("خوراک", "روزانه"), pinned = true, done = false,
            fields = listOf(FieldValue("amount", "185000"), FieldValue("category", "خوراک"))),
        Entry(id = "e2", templateId = BuiltInTemplates.INCOME, title = "حقوق آذر", dateEpochDay = PersianCalendar.jalaliToEpochDay(1405, 9, 30), amount = 25_000_000.0, unit = "تومان", tags = listOf("حقوق"), done = true),
        Entry(id = "e3", templateId = BuiltInTemplates.EXPENSES, title = "عدد اعشاری", dateEpochDay = 0, amount = 99.5, unit = "دلار")
    )

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val out = linkedMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { z ->
            var e = z.nextEntry
            while (e != null) { out[e.name] = String(z.readBytes(), Charsets.UTF_8); e = z.nextEntry }
        }
        return out
    }

    @Test fun xlsxIsValidMultiSheetOoxmlAndRoundTrips() {
        val out = ByteArrayOutputStream()
        val sheets = listOf(
            "فهرست کل" to XlsxWriter.entryRows(entries),
            "هزینه‌ها" to XlsxWriter.templateRows(BuiltInTemplates.all[0], entries.filter { it.templateId == BuiltInTemplates.EXPENSES })
        )
        XlsxWriter.writeWorkbook(out, sheets)
        val files = unzip(out.toByteArray())
        for (required in listOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/_rels/workbook.xml.rels", "xl/styles.xml", "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml")) {
            assertTrue("missing part $required", files.containsKey(required))
        }
        // every XML part must be well-formed
        for ((name, text) in files) {
            val f = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
            f.parse(java.io.ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))
        }
        val wb = files["xl/workbook.xml"]!!
        assertTrue(wb.contains("sheetId=\"1\"") && wb.contains("sheetId=\"2\""))
        assertTrue(files["xl/worksheets/sheet1.xml"]!!.contains("rightToLeft=\"1\""))
        // XML escaping round-trip through the real reader
        val read = XlsxReader.read(out.toByteArray(), 1)
        assertEquals(sheets[0].second.first.map { it.title }, read.headers)
        assertEquals(3, read.rows.size)
        assertEquals("قهوه <ویژه> & \"تست\"", read.rows[0][2])
        assertEquals("سلام دنیا !", read.rows[0][4])
        assertEquals("185000", read.rows[0][5])
        assertEquals("99.5", read.rows[2][5])
        assertEquals("1405/09/27", read.rows[0][1])
        assertEquals("بله", read.rows[0][8])
        assertEquals("خیر", read.rows[0][9])
        // second sheet via real reader
        val read2 = XlsxReader.read(out.toByteArray(), 2)
        assertEquals("هزینه‌های روزانه", BuiltInTemplates.all[0].name)
        assertEquals(entries.count { it.templateId == BuiltInTemplates.EXPENSES }, read2.rows.size)
        assertTrue(read2.headers.any { it.contains("مبلغ") })
    }

    @Test fun xlsxSingleSheetAndEmptyInputs() {
        val out = ByteArrayOutputStream()
        XlsxWriter.write(out, "دفتر من", listOf(XlsxWriter.Column("عنوان")), listOf(listOf("یک"), listOf("دو")))
        val read = XlsxReader.read(out.toByteArray(), 1)
        assertEquals(listOf("عنوان"), read.headers)
        assertEquals(listOf(listOf("یک"), listOf("دو")), read.rows)
        // empty workbook falls back to a valid single sheet
        val out2 = ByteArrayOutputStream()
        XlsxWriter.writeWorkbook(out2, emptyList())
        val files = unzip(out2.toByteArray())
        assertTrue(files.containsKey("xl/worksheets/sheet1.xml"))
        // sheet names with illegal chars get sanitized
        val out3 = ByteArrayOutputStream()
        XlsxWriter.writeWorkbook(out3, listOf("a/b:c*?[]" to (listOf(XlsxWriter.Column("x")) to listOf(listOf("v")))))
        val wb3 = unzip(out3.toByteArray())["xl/workbook.xml"]!!
        assertFalse(Regex("[\\\\/?*\\[\\]:]").containsMatchIn(wb3.substringAfter("<sheet name=\"").substringBefore("\"")))
    }

    @Test fun docxIsRealOoxmlWithRtlAndEscaping() {
        val out = ByteArrayOutputStream()
        DocxWriter.write(out, "گزارش <روزانه> & تست", "۱۴۰۵/۰۹/۲۷", listOf("مالی", "مهم"), "<p>پاراگراف <b>پررنگ</b> اول</p><p>خط دوم &amp; ادامه<br/>خط سوم</p>")
        val files = unzip(out.toByteArray())
        assertTrue(files.keys.containsAll(listOf("[Content_Types].xml", "_rels/.rels", "word/document.xml")))
        val f = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
        val doc = f.parse(java.io.ByteArrayInputStream(files["word/document.xml"]!!.toByteArray(Charsets.UTF_8)))
        assertTrue(files["word/document.xml"]!!.contains("<w:bidi/>"))
        val text = doc.getElementsByTagName("w:t")
        val all = (0 until text.length).map { text.item(it).textContent }
        assertTrue(all.contains("گزارش <روزانه> & تست"))
        assertTrue(all.contains("پاراگراف پررنگ اول"))
        assertTrue(all.any { it.startsWith("خط دوم & ادامه") })
        assertTrue(all.any { it.contains("#مالی") })
        assertTrue(all.contains("۱۴۰۵/۰۹/۲۷"))
        // no unescaped raw tag leaked into XML
        val raw = files["word/document.xml"]!!
        assertFalse(raw.contains("<b>"))
    }

    @Test fun csvHasUtf8BomAndQuotes() {
        val out = ByteArrayOutputStream()
        ExcelCsv.writeEntries(out, listOf(entries[0]))
        val b = out.toByteArray()
        assertEquals(0xEF.toByte(), b[0]); assertEquals(0xBB.toByte(), b[1]); assertEquals(0xBF.toByte(), b[2])
        val text = String(b, 3, b.size - 3, Charsets.UTF_8)
        val lines = text.trim().split("\r\n")
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("شناسه,تاریخ,عنوان"))
        assertTrue(lines[1].contains("\"قهوه <ویژه> & \"\"تست\"\"\""))
        assertTrue(lines[1].contains("1405/09/27"))
    }

    @Test fun parseJalaliAndGregorianDates() {
        val e = PersianCalendar.jalaliToEpochDay(1405, 9, 27)
        assertEquals(e, ExcelCsv.parseJalaliDate("1405/09/27"))
        assertEquals(e, ExcelCsv.parseJalaliDate("۱۴۰۵/۰۹/۲۷"))
        assertEquals(e, ExcelCsv.parseJalaliDate("1405-9-27"))
        assertEquals(e, ExcelCsv.parseAnyDate("1405/09/27"))
        assertEquals(e, ExcelCsv.parseAnyDate("2026-12-18"))
        assertNull(ExcelCsv.parseAnyDate("1405/13/01"))
        assertNull(ExcelCsv.parseAnyDate("1404/12/30")) // 1404 is not a leap year
        assertNotNull(ExcelCsv.parseAnyDate("1403/12/30")) // 1403 is leap
        assertNull(ExcelCsv.parseAnyDate("hello"))
        assertEquals("1405/09/27", XlsxWriter.dateText(e, true))
        assertEquals("2026-12-18", XlsxWriter.dateText(e, false))
    }
}

class LedgerInsightsTest {
    private fun e(id: String, tpl: String, day: Long, amount: Double?, vararg fields: Pair<String, String>, pinned: Boolean = false) =
        Entry(id = id, templateId = tpl, title = id, dateEpochDay = day, amount = amount, fields = fields.map { FieldValue(it.first, it.second) }, pinned = pinned)

    @Test fun summarySumsAndLatest() {
        val tpls = BuiltInTemplates.all
        val month = 100L..130L
        val entries = listOf(
            e("a", BuiltInTemplates.EXPENSES, 110, 50_000.0),
            e("b", BuiltInTemplates.EXPENSES, 90, 25_000.0),
            e("c", BuiltInTemplates.EXPENSES, 120, 10_000.0),
            e("i", BuiltInTemplates.INCOME, 121, null, "amount" to "2500000"),
            e("s", BuiltInTemplates.INCOME_SOURCES, 105, 100.5, "actual" to "900000"),
            e("car", BuiltInTemplates.CAR_SERVICE, 122, null, "cost" to "1,200,000")
        )
        val sum = LedgerInsights.summarize(tpls, entries, month).associateBy { it.template.id }
        assertEquals(5, sum.size)
        assertEquals(3, sum[BuiltInTemplates.EXPENSES]!!.count)
        assertEquals(85_000.0, sum[BuiltInTemplates.EXPENSES]!!.totalAmount, 1e-6)
        assertEquals(60_000.0, sum[BuiltInTemplates.EXPENSES]!!.thisMonthAmount, 1e-6)
        assertEquals("c", sum[BuiltInTemplates.EXPENSES]!!.lastEntryTitle)
        assertEquals(1, sum[BuiltInTemplates.INCOME]!!.count)
        assertEquals(2_500_000.0, sum[BuiltInTemplates.INCOME]!!.totalAmount, 1e-6)
        assertEquals(100.5, sum[BuiltInTemplates.INCOME_SOURCES]!!.totalAmount, 1e-6)
        assertEquals(1_200_000.0, sum[BuiltInTemplates.CAR_SERVICE]!!.totalAmount, 1e-6)
        // ordered by sortOrder
        assertEquals(tpls.sortedBy { it.sortOrder }.map { it.id }, LedgerInsights.summarize(tpls, entries, month).map { it.template.id })
    }

    @Test fun entriesOfSortsPinnedThenDate() {
        val day = 100L
        val list = listOf(e("old", "t", day - 1, null), e("new", "t", day, null), e("pinnedOld", "t", day - 5, null, pinned = true), e("other", "x", day + 9, null))
        assertEquals(listOf("pinnedOld", "new", "old"), LedgerInsights.entriesOf(list, "t").map { it.id })
    }

    @Test fun builtInTemplatesSanity() {
        assertEquals(5, BuiltInTemplates.all.size)
        assertTrue(BuiltInTemplates.all.all { it.isBuiltIn })
        assertEquals(BuiltInTemplates.all.map { it.sortOrder }, BuiltInTemplates.all.map { it.sortOrder }.sorted())
        assertTrue(BuiltInTemplates.all.map { it.id }.toSet().size == 5)
        for (t in BuiltInTemplates.all) {
            assertTrue(t.name.isNotBlank() && t.description.isNotBlank())
            if (t.kind == "loan") {
                // سند وام هوشمند فیلدهایش را از مدل قسط می‌سازد و ورودی دستی ندارد.
                assertTrue(t.fields.isEmpty())
            } else {
                assertTrue(t.fields.isNotEmpty())
                assertEquals(t.fields.map { it.id }.toSet().size, t.fields.size)
            }
        }
        assertNotNull(BuiltInTemplates.find(BuiltInTemplates.EXPENSES))
        assertNull(BuiltInTemplates.find("nope"))
    }

    @Test fun parseColorAndFormatHelpers() {
        assertEquals(0xFFE0715A, ir.zamandar.core.domain.model.EntryFormat.parseColor("#E0715A"))
        assertEquals(0xFF6C5CE7, ir.zamandar.core.domain.model.EntryFormat.parseColor("not-a-color"))
        val field = FieldDef("amount", "مبلغ", FieldType.MONEY, unit = "تومان")
        assertEquals("۱۲۳٬۴۵۶ تومان", ir.zamandar.core.domain.model.EntryFormat.displayField(field, "123456", true))
        assertEquals("بله", ir.zamandar.core.domain.model.EntryFormat.displayField(FieldDef("b", "b", FieldType.BOOLEAN), "true", true))
        assertEquals("خیر", ir.zamandar.core.domain.model.EntryFormat.displayField(FieldDef("b", "b", FieldType.BOOLEAN), "false", true))
        val e = Entry(id = "1", title = "ت", dateEpochDay = 0, shortText = "متن", amount = 1234.0, unit = "تومان", tags = listOf("الف"))
        assertTrue(e.searchableText().contains("الف"))
        assertEquals("متن · 1,234 تومان", ir.zamandar.core.domain.model.EntryFormat.subtitle(e, false))
    }
}
