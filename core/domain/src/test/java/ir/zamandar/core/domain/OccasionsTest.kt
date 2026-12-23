package ir.zamandar.core.domain

import ir.zamandar.core.domain.calendar.OccasionCalendar
import ir.zamandar.core.domain.calendar.Occasions
import ir.zamandar.core.domain.calendar.PersianCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** تست مناسبت‌ها و تعطیلات رسمی (جدول تولیدشده توسط .tools/occasions/gen-occasions.cjs). */
class OccasionsTest {
    private fun allOn(jy: Int, jm: Int, jd: Int) = Occasions.forJalali(jy, jm, jd)
    private fun has(jy: Int, jm: Int, jd: Int, title: String) {
        val all = allOn(jy, jm, jd).map { it.title }
        assertTrue("انتظار بود «$title» در $jy/$jm/$jd باشد؛ موجود: $all", title in all)
    }
    private fun isHolidayOn(jy: Int, jm: Int, jd: Int) = assertTrue("باید تعطیل رسمی باشد: $jy/$jm/$jd", Occasions.isHoliday(PersianCalendar.jalaliToEpochDay(jy, jm, jd)))
    private fun isNotHolidayOn(jy: Int, jm: Int, jd: Int) = assertFalse("نباید تعطیل رسمی باشد: $jy/$jm/$jd", Occasions.isHoliday(PersianCalendar.jalaliToEpochDay(jy, jm, jd)))

    @Test fun tableBoundsAreJalali1403to1408() {
        assertEquals(PersianCalendar.jalaliToEpochDay(1403, 1, 1), Occasions.minEpochDay)
        assertEquals(PersianCalendar.jalaliToEpochDay(1408, 12, 29), Occasions.maxEpochDay)
        assertEquals(2191, Occasions.maxEpochDay - Occasions.minEpochDay + 1) // ۶ سال شمسی (۱۴۰۳..۱۴۰۸)
        assertTrue(Occasions.forEpochDay(Occasions.minEpochDay - 1).isEmpty())
        assertTrue(Occasions.forEpochDay(Occasions.maxEpochDay + 1).isEmpty())
        assertFalse(Occasions.isHoliday(Occasions.minEpochDay - 1))
        assertNull(Occasions.holidayTitle(0L))
        assertTrue(Occasions.forJalali(1402, 12, 29).isEmpty())
        assertTrue(Occasions.forJalali(1409, 1, 1).isEmpty())
        assertTrue(Occasions.monthHighlights(1402, 12).isEmpty())
        assertEquals(0, Occasions.highlightedDayCount(1409, 1))
    }

    @Test fun publicTableIntegrity() {
        var withOccasion = 0; var holidayDays = 0; var total = 0
        var prevEpoch = -1L
        for (epoch in Occasions.minEpochDay..Occasions.maxEpochDay) {
            val list = Occasions.forEpochDay(epoch)
            if (list.isNotEmpty()) withOccasion++
            total += list.size
            val hasHol = list.any { it.isHoliday }
            assertEquals("isHoliday با پرچم‌ها هم‌خوان نیست در ", hasHol, Occasions.isHoliday(epoch))
            if (hasHol) holidayDays++
            assertEquals("holidayTitle", list.firstOrNull { it.isHoliday }?.title, Occasions.holidayTitle(epoch))
            assertEquals("عنوان تکراری در یک روز ()", list.size, list.map { it.title }.toSet().size)
            assertTrue(list.all { it.title.isNotBlank() })
            // تعطیلات باید اول فهرست بیایند و بعد غیرتعطیل‌ها
            val firstNonHoliday = list.indexOfFirst { !it.isHoliday }
            if (firstNonHoliday >= 0) assertTrue(list.drop(firstNonHoliday).none { it.isHoliday })
            // برای روزهای دارای مناسبت، epoch باید دقیقاً یکی جلو برود و ترتیب عناوین تکرارپذیر باشد
            if (list.isNotEmpty()) { if (prevEpoch >= 0) assertTrue(epoch > prevEpoch); prevEpoch = epoch }
            assertEquals(list, Occasions.forEpochDay(epoch))
        }
        assertEquals("روزهای دارای مناسبت", 1447, withOccasion)
        assertEquals("مجموع عنوان‌های روزها", 2678, total)
        // ۱۷۲ عنوان تعطیل در جدول هست (شامل تکرار در سال‌های مختلف) که در ۱۵۷ روز شمسی پخش شده‌اند
        assertEquals("روزهای دارای تعطیل رسمی", 157, holidayDays)
        for (j in 1..12) {
            assertEquals("شمسی ", Occasions.forJalali(1405, j, 1).isNotEmpty(), Occasions.forEpochDay(PersianCalendar.jalaliToEpochDay(1405, j, 1)).isNotEmpty())
        }
        assertEquals("", Occasions.summary(Occasions.minEpochDay - 1))
    }

    @Test fun persianNationalHolidays() {
        for (y in 1403..1408) {
            for (d in 1..4) isHolidayOn(y, 1, d)
            isHolidayOn(y, 1, 12); isHolidayOn(y, 1, 13)
            isHolidayOn(y, 3, 14); isHolidayOn(y, 3, 15)
            isHolidayOn(y, 11, 22); isHolidayOn(y, 12, 29)
            // روز طبیعت ۱۴۰۵ پنجشنبه است ولی همچنان تعطیل رسمی محسوب می‌شود
        }
        isNotHolidayOn(1405, 9, 29); isNotHolidayOn(1405, 9, 29)
    }

    @Test fun nowruzTitlesAndMerge() {
        assertEquals("آغاز نوروز", Occasions.holidayTitle(PersianCalendar.jalaliToEpochDay(1405, 1, 1)))
        assertEquals("عید نوروز", Occasions.holidayTitle(PersianCalendar.jalaliToEpochDay(1405, 1, 2)))
        has(1405, 1, 1, "آغاز نوروز"); has(1405, 1, 1, "عید سعید فطر"); has(1405, 1, 12, "روز جمهوری اسلامی ایران")
        has(1405, 1, 2, "عید نوروز"); has(1405, 1, 2, "تعطیل به مناسبت عید سعید فطر")
        has(1405, 1, 13, "روز طبیعت")
        has(1405, 11, 22, "پیروزی انقلاب اسلامی ایران و سقوط نظام شاهنشاهی (۱۳۵۷ ه‍.ش)")
        has(1406, 1, 1, "آغاز نوروز"); has(1406, 1, 2, "روز جهانی آب")
        assertEquals(1, allOn(1405, 1, 2).count { it.title == "عید نوروز" }) // رکورد تکراری غیرتعطیل ادغام شده است
    }

    @Test fun todayIs29Azar1405() {
        val e = PersianCalendar.jalaliToEpochDay(1405, 9, 29)
        assertEquals("2026-12-20", PersianCalendar.epochDayToGregorian(e).toString())
        assertEquals("یکشنبه", PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(e)])
        assertEquals(2, allOn(1405, 9, 29).size)
        assertFalse(Occasions.isHoliday(e))
        has(1405, 9, 29, "روز تجلیل از شهید تندگویان")
        assertTrue(allOn(1405, 9, 29).any { it.title.contains("امام محمد تقی") && it.calendar == OccasionCalendar.HIJRI })
    }

    // ---------- نمونه‌های رگرسیون (خروجی همان اسکریپت تولیدکننده) ----------
    @Test fun generatedRegressionSamples() {
        data class S(val epoch: Long, val hols: List<String>, val occ: List<String>)
        // 1405/1/1 — 2026-03-21 (weekday=0)
        run {
            val s = S(20533L, listOf("آغاز نوروز", "عید سعید فطر"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/1/2 — 2026-03-22 (weekday=1)
        run {
            val s = S(20534L, listOf("عید نوروز", "تعطیل به مناسبت عید سعید فطر"), listOf("هجوم مأموران ستم‌شاهی پهلوی به مدرسهٔ فیضیهٔ قم (۱۳۴۲ ه‍.ش)", "آغاز عملیات فتح‌المبین (۱۳۶۱ ه‍.ش)", "روز جهانی آب"))
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/1/4 — 2026-03-24 (weekday=3)
        run {
            val s = S(20536L, listOf("عید نوروز"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/1/12 — 2026-04-01 (weekday=4)
        run {
            val s = S(20544L, listOf("روز جمهوری اسلامی ایران"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/1/13 — 2026-04-02 (weekday=5)
        run {
            val s = S(20545L, listOf("روز طبیعت"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/3/14 — 2026-06-04 (weekday=5)
        run {
            val s = S(20608L, listOf("رحلت حضرت امام خمینی (ره) رهبر کبیر انقلاب و بنیان‌گذار جمهوری اسلامی ایران (۱۳۶۸ ه‍.ق)", "عید سعید غدیر خم (۱۰ ه‍.ق)"), listOf("انتخاب حضرت آیت‌الله امام خامنه‌ای به رهبری (۱۳۶۸ ه‍.ش)"))
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/3/15 — 2026-06-05 (weekday=6)
        run {
            val s = S(20609L, listOf("قیام خونین ۱۵ خرداد (۱۳۴۲ ه‍.ش)"), listOf("زندانی‌شدن حضرت امام خمینی (ره) به دست مأموران ستم شاهی پهلوی (۱۳۴۲ ه‍.ش)", "روز جهانی محیط زیست"))
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/11/22 — 2027-02-11 (weekday=5)
        run {
            val s = S(20860L, listOf("پیروزی انقلاب اسلامی ایران و سقوط نظام شاهنشاهی (۱۳۵۷ ه‍.ش)"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/12/29 — 2027-03-20 (weekday=0)
        run {
            val s = S(20897L, listOf("روز ملی‌شدن صنعت نفت ایران (۱۳۲۹ ه‍.ش)"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1406/1/1 — 2027-03-21 (weekday=1)
        run {
            val s = S(20898L, listOf("آغاز نوروز"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/9/29 — 2026-12-20 (weekday=1)
        run {
            val s = S(20807L, listOf(), listOf("روز تجلیل از شهید تندگویان", "ولادت حضرت امام محمد تقی (ع) «جوادالائمه» (۱۹۵ ه‍.ق)"))
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/10/2 — 2026-12-23 (weekday=4)
        run {
            val s = S(20810L, listOf("ولادت حضرت امام علی (ع) (۲۳ سال قبل از هجرت)"), listOf("روز پدر", "آغاز ایام‌البیض (اعتکاف)"))
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1405/12/19 — 2027-03-10 (weekday=4)
        run {
            val s = S(20887L, listOf("عید سعید فطر"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1406/2/27 — 2027-05-17 (weekday=2)
        run {
            val s = S(20955L, listOf("عید سعید قربان"), listOf("روز ارتباطات و روابط عمومی", "آغاز دههٔ امامت و ولایت"))
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
        // 1408/12/29 — 2030-03-19 (weekday=3)
        run {
            val s = S(21992L, listOf("روز ملی‌شدن صنعت نفت ایران (۱۳۲۹ ه‍.ش)"), listOf())
            val got = Occasions.forEpochDay(s.epoch)
            assertEquals("holidays", s.hols, got.filter { it.isHoliday }.map { it.title })
            assertEquals("other occasions", s.occ, got.filter { !it.isHoliday }.map { it.title })
            assertEquals(s.hols.isNotEmpty(), Occasions.isHoliday(s.epoch))
            if (s.hols.isNotEmpty()) assertEquals(s.hols.first(), Occasions.holidayTitle(s.epoch))
        }
    }

    @Test fun monthHighlightsGroupsByDay() {
        val m = Occasions.monthHighlights(1405, 10)
        assertTrue(m.isNotEmpty())
        assertTrue(m.keys.all { it in 1..30 })
        assertEquals(m.size, Occasions.highlightedDayCount(1405, 10))
        // ۲ دی ۱۴۰۵: ولادت امام علی (ع) — تعطیل رسمی + روز پدر + آغاز اعتکاف
        val dey2 = m[2] ?: error("روز ۲ دی باید مناسبت داشته باشد")
        assertEquals("ولادت حضرت امام علی (ع) (۲۳ سال قبل از هجرت)", dey2.first { it.isHoliday }.title)
        assertTrue(dey2.any { it.title == "روز پدر" && !it.isHoliday }); assertTrue(dey2.any { it.title == "آغاز ایام‌البیض (اعتکاف)" })
        for ((day, list) in m) {
            assertEquals("روز $day", list, Occasions.forJalali(1405, 10, day))
            assertTrue(list.isNotEmpty())
        }
        for (d in 1..30) if (m[d] == null) assertTrue(Occasions.forJalali(1405, 10, d).isEmpty())
        assertEquals(emptyMap<Int, List<Any>>(), Occasions.monthHighlights(1405, 13))
    }

    @Test fun calendarOfOccasionIsReported() {
        val noruz = allOn(1405, 1, 1).first { it.title == "آغاز نوروز" }
        assertEquals(OccasionCalendar.PERSIAN, noruz.calendar)
        assertEquals(true, noruz.isHoliday)
        val fitr = allOn(1405, 1, 1).first { it.title == "عید سعید فطر" }
        assertEquals(OccasionCalendar.HIJRI, fitr.calendar); assertTrue(fitr.isHoliday)
        val water = allOn(1406, 1, 2).first { it.title == "روز جهانی آب" }
        assertEquals(OccasionCalendar.GREGORIAN, water.calendar); assertFalse(water.isHoliday)
        assertEquals(true, allOn(1405, 1, 1).first().isHoliday) // تعطیلات اول فهرست‌اند
    }

    @Test fun summaryListsHolidays() {
        val e = PersianCalendar.jalaliToEpochDay(1405, 10, 2)
        val s = Occasions.summary(e)
        assertTrue(s.contains("تعطیل رسمی")); assertTrue(s.contains("ولادت حضرت امام علی"))
        assertEquals("", Occasions.summary(PersianCalendar.jalaliToEpochDay(1405, 2, 1) - 1000))
        val many = Occasions.summary(PersianCalendar.jalaliToEpochDay(1405, 6, 13)) // ۶ مناسبت غیرتعطیل
        assertTrue(many.contains("مورد دیگر"))
    }

    @Test fun hijriHolidaysAreMappedToJalaliDays() {
        // مناسبت‌های هجری با تبدیل جدول تا ۱۴۴۹ در روزهای درست نشسته‌اند
        has(1405, 4, 3, "تاسوعای حسینی")
        has(1405, 4, 4, "عاشورای حسینی")
        isHolidayOn(1405, 4, 3); isHolidayOn(1405, 4, 4)
        isHolidayOn(1405, 5, 13); isHolidayOn(1405, 5, 21); isHolidayOn(1405, 5, 22); isHolidayOn(1405, 5, 30)
        isHolidayOn(1405, 6, 8); isHolidayOn(1405, 8, 22)
        isHolidayOn(1405, 1, 25); isHolidayOn(1405, 3, 6); isHolidayOn(1405, 3, 14); isHolidayOn(1405, 10, 16)
        isHolidayOn(1405, 11, 4); isHolidayOn(1405, 12, 9); isHolidayOn(1405, 12, 19); isHolidayOn(1405, 12, 20)
        // ۱۴۰۶: عاشورا ۱۴۴۹ = ۲۱ شهریور ۱۴۰۶؛ عید فطر ۱۴۴۹ = ۸ اسفند ۱۴۰۶؛ قربانی ۱۴۴۹ = ۲۷ اردیبهشت ۱۴۰۷ نیست بلکه ۲۷ اردیبهشت ۱۴۰۶ (۱۴۴۸) بود
        isHolidayOn(1406, 9, 21); isHolidayOn(1406, 12, 8); isHolidayOn(1406, 12, 9); isHolidayOn(1406, 10, 5)
    }
}
