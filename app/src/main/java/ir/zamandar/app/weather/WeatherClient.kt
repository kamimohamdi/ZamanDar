package ir.zamandar.app.weather

import ir.zamandar.core.domain.model.WeatherCodes
import ir.zamandar.core.domain.model.WeatherFetchMode
import ir.zamandar.core.domain.model.WeatherRecord
import ir.zamandar.core.domain.model.WeatherRequestRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.time.LocalDate
import java.util.Locale

/** خطای قابل‌نمایش برای کاربر؛ پیام آن فارسی و بدون جزئیات حساس شبکه است. */
class WeatherUnavailable(message: String) : Exception(message)

/**
 * دریافت هوا از Open-Meteo بدون کلید API و بدون هیچ کتابخانهٔ اضافه.
 * فقط هنگام درخواست صریح کاربر و در پیش‌زمینه اجرا می‌شود؛ مختصات گرد به دو رقم اعشار فرستاده می‌شوند.
 */
object WeatherClient {
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000

    suspend fun fetch(
        latitude: Double,
        longitude: Double,
        epochDay: Long,
        todayEpochDay: Long,
        locationName: String,
        manual: Boolean
    ): Result<WeatherRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val mode = WeatherRequestRules.modeFor(epochDay, todayEpochDay)
            if (mode == WeatherFetchMode.UNAVAILABLE) {
                throw WeatherUnavailable("هوای روزهای آینده هنوز ثبت نمی‌شود؛ هوای هر روز را فقط در همان روز یا برای روزهای گذشته می‌توانی دریافت کنی.")
            }
            val lat = WeatherCodes.approximate(latitude)
            val lon = WeatherCodes.approximate(longitude)
            if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                throw WeatherUnavailable("مختصات موقعیت معتبر نیست؛ شهر را دستی انتخاب کن.")
            }
            val name = locationName.trim().take(80).ifBlank { "موقعیت فعلی" }
            val url = if (mode == WeatherFetchMode.FORECAST) {
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min,weather_code&timezone=auto&forecast_days=1&wind_speed_unit=kmh"
            } else {
                val date = LocalDate.ofEpochDay(epochDay).toString()
                "https://archive-api.open-meteo.com/v1/archive?latitude=$lat&longitude=$lon" +
                    "&start_date=$date&end_date=$date" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,apparent_temperature_mean&timezone=auto"
            }
            val body = try {
                getJson(url)
            } catch (e: SocketTimeoutException) {
                throw WeatherUnavailable("پاسخی از سرویس هوا نرسید. اتصال اینترنت را بررسی کن و دوباره تلاش کن.")
            } catch (e: UnknownHostException) {
                throw WeatherUnavailable("به سرویس هوا دسترسی نیست. اینترنت گوشی را بررسی کن و دوباره تلاش کن.")
            } catch (e: WeatherUnavailable) {
                throw e
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                throw WeatherUnavailable("دریافت هوا ناموفق بود. اتصال اینترنت را بررسی کن و دوباره تلاش کن.")
            }
            val now = System.currentTimeMillis()
            if (mode == WeatherFetchMode.FORECAST) parseForecast(body, epochDay, lat, lon, name, manual, now)
            else parseArchive(body, epochDay, lat, lon, name, manual, now)
        }
    }

    private fun getJson(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "ZamanDar/1.3.0 (Android; weather request)")
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                throw WeatherUnavailable("سرویس هوا در دسترس نیست (کد $status). کمی بعد دوباره تلاش کن.")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    private fun parseForecast(body: String, day: Long, lat: Double, lon: Double, name: String, manual: Boolean, now: Long): WeatherRecord {
        val root = JSONObject(body)
        val current = root.optJSONObject("current")
        val daily = root.optJSONObject("daily")
        val max = daily.optDoubleArray("temperature_2m_max").firstOrNull()
        val min = daily.optDoubleArray("temperature_2m_min").firstOrNull()
        val dailyCode = daily.optIntArray("weather_code").firstOrNull()
        val temp = current.optDoubleNumber("temperature_2m")
        if (temp == null && max == null && min == null) {
            throw WeatherUnavailable("سرویس هوا داده‌ای برای این روز برنگرداند. کمی بعد دوباره تلاش کن.")
        }
        val condition = current.optDoubleNumber("weather_code")?.toInt() ?: dailyCode ?: 0
        return WeatherRecord(
            epochDay = day,
            locationName = name,
            latitude = lat,
            longitude = lon,
            temperatureC = temp,
            apparentC = current.optDoubleNumber("apparent_temperature"),
            maxC = max,
            minC = min,
            conditionCode = condition,
            humidity = current.optDoubleNumber("relative_humidity_2m")?.toInt(),
            windKmh = current.optDoubleNumber("wind_speed_10m"),
            fetchedAtMillis = now,
            source = WeatherCodes.SOURCE,
            manual = manual,
            isArchive = false
        )
    }

    private fun parseArchive(body: String, day: Long, lat: Double, lon: Double, name: String, manual: Boolean, now: Long): WeatherRecord {
        val daily = JSONObject(body).optJSONObject("daily")
            ?: throw WeatherUnavailable("داده‌ای برای این روز در آرشیو موجود نیست؛ هوای امروز یا روزهای نزدیک‌تر را امتحان کن.")
        val max = daily.optDoubleArray("temperature_2m_max").firstOrNull()
        val min = daily.optDoubleArray("temperature_2m_min").firstOrNull()
        if (max == null && min == null) {
            throw WeatherUnavailable("هوای این روز در آرشیو موجود نیست؛ ممکن است آرشیو هنوز به‌روز نشده باشد. ثبت قبلی‌ات دست‌نخورده ماند.")
        }
        val apparentMean = daily.optDoubleArray("apparent_temperature_mean").firstOrNull()
        val code = daily.optIntArray("weather_code").firstOrNull() ?: 0
        return WeatherRecord(
            epochDay = day,
            locationName = name,
            latitude = lat,
            longitude = lon,
            temperatureC = null,
            apparentC = apparentMean,
            maxC = max,
            minC = min,
            conditionCode = code,
            humidity = null,
            windKmh = null,
            fetchedAtMillis = now,
            source = WeatherCodes.SOURCE,
            manual = manual,
            isArchive = true
        )
    }

    private fun JSONObject?.optDoubleNumber(key: String): Double? {
        if (this == null || !has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isFinite()) v else null
    }

    private fun JSONObject?.optDoubleArray(key: String): List<Double> {
        val a = this?.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<Double>(a.length())
        for (i in 0 until a.length()) {
            if (a.isNull(i)) continue
            val v = a.optDouble(i, Double.NaN)
            if (v.isFinite()) out += v
        }
        return out
    }

    private fun JSONObject?.optIntArray(key: String): List<Int> {
        val a = this?.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<Int>(a.length())
        for (i in 0 until a.length()) {
            if (a.isNull(i)) continue
            if (a.opt(i) is Number) out += a.optInt(i)
        }
        return out
    }

    /** قالب عدد دمای کاربرپسند؛ ارقام فارسی هنگام نمایش در رابط اعمال می‌شوند. */
    fun formatTemperature(value: Double): String = String.format(Locale.US, "%.0f", value) + "°"
}
