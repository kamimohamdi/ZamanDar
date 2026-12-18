package ir.zamandar.feature.home

import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.AppSettings
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.Template

/** بازه زمانی فیلتر جریان کارت‌های خانه */
enum class DateFilter(val title: String) {
    TODAY("امروز"), YESTERDAY("دیروز"), WEEK("هفته"), MONTH("ماه"), ALL("همه")
}

/** وضعیت کامل صفحه خانه؛ از ViewModel می‌آید و به‌صورت یک‌طرفه به رابط کاربری داده می‌شود */
data class HomeUiState(
    val entries: List<Entry> = emptyList(),
    val templates: List<Template> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val filter: DateFilter = DateFilter.TODAY,
    val searchQuery: String = "",
    val today: Long = PersianCalendar.todayEpochDay(),
    val loading: Boolean = true
) {
    /** اعمال فیلتر تاریخ و جست‌وجو روی همه رکوردها */
    val visibleEntries: List<Entry>
        get() {
            val q = searchQuery.trim()
            return entries
                .filter { e ->
                    val inRange = when (filter) {
                        DateFilter.TODAY -> e.dateEpochDay == today
                        DateFilter.YESTERDAY -> e.dateEpochDay == today - 1
                        DateFilter.WEEK -> e.dateEpochDay in (today - 6)..today
                        DateFilter.MONTH -> e.dateEpochDay in (today - 29)..today
                        DateFilter.ALL -> true
                    }
                    inRange && (q.isEmpty() || e.searchableText().contains(q, ignoreCase = true))
                }
                .sortedWith(compareByDescending<Entry> { it.pinned }.thenByDescending { it.dateEpochDay }.thenByDescending { it.createdMillis })
        }

    /** تعداد رکوردهای هر فیلتر برای نمایش نشان کنار دکمه‌ها */
    fun countFor(filter: DateFilter): Int = entries.count { e ->
        when (filter) {
            DateFilter.TODAY -> e.dateEpochDay == today
            DateFilter.YESTERDAY -> e.dateEpochDay == today - 1
            DateFilter.WEEK -> e.dateEpochDay in (today - 6)..today
            DateFilter.MONTH -> e.dateEpochDay in (today - 29)..today
            DateFilter.ALL -> true
        }
    }

    /** جمع مبلغ‌های بازه فعلی (برای نوار خلاصه بالای جریان) */
    val totalAmount: Double get() = visibleEntries.sumOf { it.amount ?: 0.0 }

    /** تاریخ امروز به شکل خوانا: «شنبه ۲۷ آذر ۱۴۰۵» */
    val todayLabel: String
        get() {
            val (jy, jm, jd) = PersianCalendar.epochDayToJalali(today)
            val weekday = PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(today)]
            val raw = "$weekday $jd ${PersianCalendar.jalaliMonthName(jm)} $jy"
            return Formatters.digits(raw, settings.showPersianDigits)
        }

    val todayGregorianLabel: String
        get() {
            val date = PersianCalendar.epochDayToGregorian(today)
            return Formatters.digits(
                "%04d/%02d/%02d".format(date.year, date.monthValue, date.dayOfMonth),
                settings.showPersianDigits
            )
        }

    /** عنوان تقویم بالای فیلترها بر اساس تقویم انتخابی کاربر */
    val calendarTitle: String
        get() = when (settings.calendarSystem) {
            CalendarSystem.JALALI -> {
                val (jy, jm, _) = PersianCalendar.epochDayToJalali(today)
                Formatters.digits("${PersianCalendar.jalaliMonthName(jm)} $jy", settings.showPersianDigits)
            }
            CalendarSystem.GREGORIAN -> {
                val d = PersianCalendar.epochDayToGregorian(today)
                Formatters.digits("${d.monthValue}/${d.year}", settings.showPersianDigits)
            }
        }

    /** هفت روز منتهی به امروز برای نوار تقویم افقی */
    val weekDays: List<Long> get() = (today - 6..today).toList()
}
