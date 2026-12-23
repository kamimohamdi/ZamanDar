package ir.zamandar.app.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import ir.zamandar.core.domain.calendar.PrayerTimes
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.coroutines.resume

data class GeoPoint(val latitude: Double, val longitude: Double)

/**
 * موقعیت فقط برای دریافت هوای امروز، بعد از لمس صریح کاربر و در پیش‌زمینه.
 * هیچ ردیابی پس‌زمینه‌ای، ذخیرهٔ مسیر یا ارسال موقعیت بدون درخواست هوا وجود ندارد.
 */
object DeviceLocation {
    private fun hasPermission(context: Context): Boolean {
        val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun current(context: Context, timeoutMsPerProvider: Long = 9_000L): Result<GeoPoint> = runCatching {
        if (!hasPermission(context)) {
            throw WeatherUnavailable("اجازهٔ موقعیت داده نشد؛ می‌توانی شهر را دستی انتخاب کنی.")
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: throw WeatherUnavailable("موقعیت‌یاب گوشی در دسترس نیست؛ شهر را دستی انتخاب کن.")
        val enabled = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        if (enabled.isEmpty()) {
            throw WeatherUnavailable("سرویس موقعیت مکانی خاموش است؛ آن را روشن کن یا شهر را دستی انتخاب کن.")
        }
        val executor = context.mainExecutor
        var found: Location? = null
        for (provider in enabled) {
            val candidate = try {
                listenOnce(manager, provider, timeoutMsPerProvider, executor)
            } catch (_: SecurityException) {
                throw WeatherUnavailable("اجازهٔ موقعیت داده نشد؛ می‌توانی شهر را دستی انتخاب کنی.")
            } catch (_: Exception) {
                null
            }
            if (candidate != null && candidate.latitude.isFinite() && candidate.longitude.isFinite() &&
                candidate.latitude in -90.0..90.0 && candidate.longitude in -180.0..180.0
            ) {
                found = candidate
                break
            }
        }
        val location = found ?: throw WeatherUnavailable("موقعیت فعلی به دست نیامد؛ کمی بعد دوباره تلاش کن یا شهر را دستی انتخاب کن.")
        GeoPoint(location.latitude, location.longitude)
    }

    @SuppressLint("MissingPermission")
    private suspend fun listenOnce(manager: LocationManager, provider: String, timeoutMs: Long, executor: java.util.concurrent.Executor): Location? =
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val cancel = CancellationSignal()
                    continuation.invokeOnCancellation { runCatching { cancel.cancel() } }
                    manager.getCurrentLocation(provider, cancel, executor) { location ->
                        if (continuation.isActive) continuation.resume(location)
                    }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            if (continuation.isActive) {
                                runCatching { manager.removeUpdates(this) }
                                continuation.resume(location)
                            }
                        }
                        override fun onProviderEnabled(provider: String) = Unit
                        override fun onProviderDisabled(provider: String) = Unit
                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                    }
                    continuation.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
                    manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }
            }
        }

    /** فقط برای برچسب فارسی شهر؛ مختصات واقعی (گردشده) همان موقعیت گوشی برای هوا استفاده می‌شود. */
    fun nearestCityName(latitude: Double, longitude: Double, maxDistanceKm: Double = 120.0): String {
        var bestName: String? = null
        var bestKm = Double.MAX_VALUE
        val lat1 = Math.toRadians(latitude)
        val lon1 = Math.toRadians(longitude)
        for (city in PrayerTimes.cities) {
            val lat2 = Math.toRadians(city.latitude)
            val lon2 = Math.toRadians(city.longitude)
            val dLat = lat2 - lat1
            val dLon = lon2 - lon1
            val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
            val km = 6371.0 * 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
            if (km < bestKm) { bestKm = km; bestName = city.name }
        }
        return bestName?.takeIf { bestKm <= maxDistanceKm } ?: "موقعیت فعلی"
    }
}
