package ir.zamandar.core.domain.calendar

import java.time.LocalDate

/**
 * تقویم شمسی (جلالی) — تبدیل دقیق بین تاریخ شمسی و میلادی بر پایه الگوریتم جلالی.
 * همه تاریخ‌ها در سراسر برنامه به صورت «روز مطلق» (epochDay) ذخیره می‌شوند تا
 * مقایسه، مرتب‌سازی و تغییر تقویم نمایشی بدون خطا و بدون وابستگی به رشته انجام شود.
 */
object PersianCalendar {
    private val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )
    val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )
    val weekdayNames = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

    private fun div(a: Int, b: Int) = a / b
    private fun mod(a: Int, b: Int) = a - div(a, b) * b

    /** خروجی: (سال میلادی متناظر، روز مارس برای نوروز، آیا سال کبیسه است) */
    private data class JalCal(val gy: Int, val march: Int, val leap: Int)

    private fun jalCal(jy: Int, withoutLeap: Boolean = false): JalCal {
        val bl = breaks.size
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump: Int
        var leap = -1
        var i = 1
        while (i < bl) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += div(jump, 33) * 8 + div(mod(jump, 33), 4)
            jp = jm
            i++
        }
        var n = jy - jp
        jump = breaks[if (i < bl) i else bl - 1] - jp
        leapJ += div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) leapJ += 1
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG
        if (!withoutLeap) {
            if (jump - n < 6) n = n - jump + div(jump + 4, 33) * 33
            leap = mod(mod(n + 1, 33) - 1, 4)
            if (leap == -1) leap = 4
        }
        return JalCal(gy, march, leap)
    }

    /** تاریخ میلادی → عدد روز ژولینی (JDN) */
    fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) + div(153 * mod(gm + 9, 12) + 2, 5) + gd - 34840408
        d = d - div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) + 752
        return d
    }

    fun d2g(jdn: Int): Triple<Int, Int, Int> {
        var j = 4 * jdn + 139361631
        j += div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908
        val i = div(mod(j, 1461), 4) * 5 + 308
        val gd = div(mod(i, 153), 5) + 1
        val gm = mod(div(i, 153), 12) + 1
        val gy = div(j, 1461) - 100100 + div(8 - gm, 6)
        return Triple(gy, gm, gd)
    }

    fun j2d(jy: Int, jm: Int, jd: Int): Int {
        val r = jalCal(jy, true)
        return g2d(r.gy, 3, r.march) + (jm - 1) * 31 - div(jm, 7) * (jm - 7) + jd - 1
    }

    fun d2j(jdn: Int): Triple<Int, Int, Int> {
        val gy = d2g(jdn).first
        var jy = gy - 621
        val r = jalCal(jy)
        val jdn1f = g2d(gy, 3, r.march)
        var k = jdn - jdn1f
        if (k >= 0) {
            if (k <= 185) return Triple(jy, 1 + div(k, 31), mod(k, 31) + 1)
            k -= 186
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        return Triple(jy, 7 + div(k, 30), mod(k, 30) + 1)
    }

    fun isLeapJalali(jy: Int): Boolean = jalCal(jy).leap == 0

    fun jalaliMonthLength(jy: Int, jm: Int): Int = when {
        jm <= 6 -> 31
        jm <= 11 -> 30
        isLeapJalali(jy) -> 30
        else -> 29
    }

    fun jalaliToEpochDay(jy: Int, jm: Int, jd: Int): Long = (j2d(jy, jm, jd) - 2440588).toLong()

    fun epochDayToJalali(epochDay: Long): Triple<Int, Int, Int> = d2j((epochDay + 2440588).toInt())

    fun epochDayToGregorian(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun gregorianToEpochDay(date: LocalDate): Long = date.toEpochDay()

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    /** شاخص روز هفته ایرانی: شنبه=۰ ... جمعه=۶ */
    fun persianWeekdayIndex(epochDay: Long): Int = ((LocalDate.ofEpochDay(epochDay).dayOfWeek.value + 1) % 7)

    fun jalaliMonthName(jm: Int): String = monthNames[(jm - 1).coerceIn(0, 11)]

    fun formatJalali(epochDay: Long): String {
        val (y, m, d) = epochDayToJalali(epochDay)
        return "%04d/%02d/%02d".format(y, m, d)
    }

    fun formatGregorian(epochDay: Long): String {
        val dt = LocalDate.ofEpochDay(epochDay)
        return "%04d/%02d/%02d".format(dt.year, dt.monthValue, dt.dayOfMonth)
    }

    /** تعداد روزهای ماه شمسی با شاخص ۰ تا ۱۱ */
    fun firstWeekdayOffsetOfJalaliMonth(jy: Int, jm: Int): Int {
        return persianWeekdayIndex(jalaliToEpochDay(jy, jm, 1))
    }
}
