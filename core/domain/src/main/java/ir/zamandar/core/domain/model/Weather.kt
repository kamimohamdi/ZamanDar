package ir.zamandar.core.domain.model

import kotlinx.serialization.Serializable

/** وضعیت آسمان برای نمایش تصویری؛ کد خام WMO جدا از آن در رکورد ذخیره می‌شود. */
enum class WeatherKind { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, SHOWERS, SNOW_SHOWERS, STORM, UNKNOWN }

/**
 * گزارش هوای یک روز که پس از دریافت موفق، به‌صورت محلی برای همان روز ذخیره می‌شود.
 * دماها سلسیوس و سرعت باد کیلومتر بر ساعت است. برای روزهای گذشته ممکن است دمای کنونی موجود نباشد؛
 * در آن صورت بیشینه/کمینه (اگر موجود باشد) نمایش داده می‌شود. این مدل عمداً هیچ شناسهٔ تبلیغاتی یا کاربری ندارد.
 */
@Serializable
data class WeatherRecord(
    val epochDay: Long,
    val locationName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val temperatureC: Double? = null,
    val apparentC: Double? = null,
    val maxC: Double? = null,
    val minC: Double? = null,
    val conditionCode: Int = 0,
    val humidity: Int? = null,
    val windKmh: Double? = null,
    val fetchedAtMillis: Long = 0L,
    val source: String = WeatherCodes.SOURCE,
    val manual: Boolean = false,
    val isArchive: Boolean = false
)

/** تفسیر خروجی Open-Meteo (کدهای وضعیت جوی WMO) به برچسب فارسی و شکل تصویر. */
object WeatherCodes {
    const val SOURCE = "open-meteo"

    fun kindOf(code: Int): WeatherKind = when (code) {
        0 -> WeatherKind.CLEAR
        1, 2 -> WeatherKind.PARTLY
        3 -> WeatherKind.CLOUDY
        45, 48 -> WeatherKind.FOG
        51, 53, 55, 56, 57 -> WeatherKind.DRIZZLE
        61, 63, 65, 66, 67 -> WeatherKind.RAIN
        71, 73, 75, 77 -> WeatherKind.SNOW
        80, 81, 82 -> WeatherKind.SHOWERS
        85, 86 -> WeatherKind.SNOW_SHOWERS
        95, 96, 99 -> WeatherKind.STORM
        else -> WeatherKind.UNKNOWN
    }

    fun labelOf(code: Int): String = when (code) {
        0 -> "آسمان صاف"
        1 -> "غالباً صاف"
        2 -> "کمی ابری"
        3 -> "ابری"
        45, 48 -> "مه‌آلود"
        51, 53, 55 -> "رگبارهای ریز و نم‌نم"
        56, 57 -> "نم‌نم یخ‌زده"
        61 -> "باران سبک"
        63 -> "باران"
        65 -> "باران شدید"
        66, 67 -> "باران یخ‌زده"
        71 -> "برف سبک"
        73 -> "برف"
        75 -> "برف سنگین"
        77 -> "دانه‌های برف"
        80 -> "رگبار پراکنده"
        81 -> "رگبار باران"
        82 -> "رگبار شدید"
        85 -> "رگبار برف"
        86 -> "رگبار سنگین برف"
        95 -> "رعد و برق"
        96, 99 -> "رعد و برق و تگرگ"
        else -> "وضعیت جوی نامشخص"
    }

    /** مختصات تقریبی (دو رقم اعشار، حدود یک کیلومتر) برای درخواست و ذخیره‌سازی. */
    fun approximate(value: Double): Double = kotlin.math.round(value * 100.0) / 100.0
}

/**
 * انتخاب بازهٔ دریافت: امروز از سرویس پیش‌بینی و روزهای گذشته از آرشیو.
 * روزهای آینده پشتیبانی نمی‌شوند تا چیزی به‌عنوان «هوای ثبت‌شده» جا زده نشود.
 */
object WeatherRequestRules {
    fun modeFor(epochDay: Long, todayEpochDay: Long): WeatherFetchMode =
        if (epochDay == todayEpochDay) WeatherFetchMode.FORECAST
        else if (epochDay < todayEpochDay) WeatherFetchMode.ARCHIVE
        else WeatherFetchMode.UNAVAILABLE
}

enum class WeatherFetchMode { FORECAST, ARCHIVE, UNAVAILABLE }
