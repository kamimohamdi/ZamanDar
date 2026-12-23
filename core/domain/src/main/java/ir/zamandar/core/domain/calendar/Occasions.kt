package ir.zamandar.core.domain.calendar

import java.time.LocalDate

/** منبع هر مناسبت؛ برای نمایش برچسب یا فیلتر کردن به کار می‌رود. */
enum class OccasionCalendar { PERSIAN, HIJRI, GREGORIAN }

/**
 * یک مناسبت یا تعطیلی رسمی در یک روز معین.
 * @param isHoliday تعطیل رسمی طبق دادهٔ منبع (persian-calendar/events)؛ جمعه‌ها جداگانه در تقویم لحاظ می‌شوند.
 */
data class Occasion(
    val title: String,
    val isHoliday: Boolean,
    val calendar: OccasionCalendar
)

/**
 * مناسبت‌ها و تعطیلات رسمی ایران — دادهٔ ثابت و تولیدشده در [OccasionsTable] (۱۴۰۳ تا ۱۴۰۸ شمسی).
 *
 * منابع: github.com/persian-calendar/events (CC0-1.0) و جدول ماه‌های قمری github.com/persian-calendar/calendar.
 * این داده‌ها راهنمای فرهنگی‌اند، سند رسمی نیستند و ممکن است با اعلان‌های دولتی تفاوت داشته باشند.
 * تاریخ‌های قمری از ۱۴۴۸/۸ به بعد محاسباتی/پیش‌بینی‌اند و ممکن است ±۱ روز اختلاف داشته باشند.
 */
object Occasions {
    /** نخستین روزی که مناسبت دارد (۱۴۰۳/۱/۱) */
    val minEpochDay: Long get() = OccasionsTable.FIRST_EPOCH_DAY
    /** واپسین روزی که مناسبت دارد (۱۴۰۸/۱۲/۲۹) */
    val maxEpochDay: Long get() = OccasionsTable.LAST_EPOCH_DAY

    /**
     * همهٔ مناسبت‌های یک روز؛ تعطیلات اول و سپس به ترتیب شمسی، هجری، میلادی.
     * برای روزهای خارج از بازهٔ جدول فهرست خالی برمی‌گردد.
     */
    fun forEpochDay(epochDay: Long): List<Occasion> {
        if (epochDay < OccasionsTable.FIRST_EPOCH_DAY || epochDay > OccasionsTable.LAST_EPOCH_DAY) return emptyList()
        val t = OccasionsTable
        val i = (epochDay - t.FIRST_EPOCH_DAY).toInt()
        val n = t.counts[i]
        if (n == 0) return emptyList()
        val start = t.offsets[i]
        val out = ArrayList<Occasion>(n)
        for (j in start until start + n) {
            val titleIdx = t.flatTitleIndices[j]
            val src = when (t.source[j]) {
                '0' -> OccasionCalendar.PERSIAN
                '1' -> OccasionCalendar.HIJRI
                else -> OccasionCalendar.GREGORIAN
            }
            out.add(Occasion(t.titles[titleIdx], t.holiday[j] == '1', src))
        }
        return out
    }

    /** مناسبت‌های یک تاریخ شمسی. */
    fun forJalali(jy: Int, jm: Int, jd: Int): List<Occasion> {
        if (jy < 1403 || jy > 1408 || jm !in 1..12 || jd !in 1..31) return emptyList()
        return forEpochDay(PersianCalendar.jalaliToEpochDay(jy, jm, jd))
    }

    /** آیا این روز تعطیل رسمی است؟ (جمعه‌ها اینجا حساب نمی‌شوند و در تقویم جداگانه قرمز می‌مانند.) */
    fun isHoliday(epochDay: Long): Boolean = forEpochDay(epochDay).any { it.isHoliday }

    /** نخستین عنوان تعطیلی رسمی این روز، یا null */
    fun holidayTitle(epochDay: Long): String? = forEpochDay(epochDay).firstOrNull { it.isHoliday }?.title

    /** همهٔ مناسبت‌ها و تعطیلات یک ماه شمسی، بر اساس شمارهٔ روز (۱ تا ۳۱). */
    fun monthHighlights(jy: Int, jm: Int): Map<Int, List<Occasion>> {
        if (jy < 1403 || jy > 1408 || jm !in 1..12) return emptyMap()
        val len = PersianCalendar.jalaliMonthLength(jy, jm)
        val out = LinkedHashMap<Int, List<Occasion>>()
        for (d in 1..len) {
            val list = forJalali(jy, jm, d)
            if (list.isNotEmpty()) out[d] = list
        }
        return out
    }

    /** تعداد روزهای دارای مناسبت در یک ماه شمسی (برای تست/آمار). */
    fun highlightedDayCount(jy: Int, jm: Int): Int = monthHighlights(jy, jm).size

    /** متن خلاصهٔ مناسبت‌ها برای نمایش در نوتیفیکیشن/کارت: «عنوان · تعطیل رسمی، عنوان دوم …» */
    fun summary(epochDay: Long, maxItems: Int = 3): String {
        val all = forEpochDay(epochDay)
        if (all.isEmpty()) return ""
        val shown = all.take(maxItems).joinToString("، ") { if (it.isHoliday) "${it.title} · تعطیل رسمی" else it.title }
        return if (all.size > maxItems) "$shown و ${all.size - maxItems} مورد دیگر" else shown
    }

    /** میان‌بر برای تاریخ امروز دستگاه */
    fun forToday(): List<Occasion> = forEpochDay(LocalDate.now().toEpochDay())
}
