package ir.zamandar.core.domain

import ir.zamandar.core.domain.model.WeatherCodes
import ir.zamandar.core.domain.model.WeatherFetchMode
import ir.zamandar.core.domain.model.WeatherKind
import ir.zamandar.core.domain.model.WeatherRecord
import ir.zamandar.core.domain.model.WeatherRequestRules
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {
    @Test fun wmoCodesAreMappedToExpectedWeatherKinds() {
        val expected = mapOf(
            0 to WeatherKind.CLEAR,
            1 to WeatherKind.PARTLY, 2 to WeatherKind.PARTLY, 3 to WeatherKind.CLOUDY,
            45 to WeatherKind.FOG, 48 to WeatherKind.FOG,
            51 to WeatherKind.DRIZZLE, 53 to WeatherKind.DRIZZLE, 55 to WeatherKind.DRIZZLE, 56 to WeatherKind.DRIZZLE, 57 to WeatherKind.DRIZZLE,
            61 to WeatherKind.RAIN, 63 to WeatherKind.RAIN, 65 to WeatherKind.RAIN, 66 to WeatherKind.RAIN, 67 to WeatherKind.RAIN,
            71 to WeatherKind.SNOW, 73 to WeatherKind.SNOW, 75 to WeatherKind.SNOW, 77 to WeatherKind.SNOW,
            80 to WeatherKind.SHOWERS, 81 to WeatherKind.SHOWERS, 82 to WeatherKind.SHOWERS,
            85 to WeatherKind.SNOW_SHOWERS, 86 to WeatherKind.SNOW_SHOWERS,
            95 to WeatherKind.STORM, 96 to WeatherKind.STORM, 99 to WeatherKind.STORM
        )
        for ((code, kind) in expected) assertEquals("کد $code", kind, WeatherCodes.kindOf(code))
        assertEquals(WeatherKind.UNKNOWN, WeatherCodes.kindOf(4))
        assertEquals(WeatherKind.UNKNOWN, WeatherCodes.kindOf(-1))
        assertEquals("وضعیت جوی نامشخص", WeatherCodes.labelOf(999))
        assertEquals("آسمان صاف", WeatherCodes.labelOf(0))
        assertEquals("رعد و برق و تگرگ", WeatherCodes.labelOf(99))
    }

    @Test fun coordinatesAreApproximatedToTwoDecimals() {
        assertEquals(35.69, WeatherCodes.approximate(35.6892), 0.000001)
        assertEquals(51.39, WeatherCodes.approximate(51.389), 0.000001)
        assertEquals(-0.0, WeatherCodes.approximate(-0.001), 0.000001)
    }

    @Test fun requestsOnlyTodayOrPastDays() {
        assertEquals(WeatherFetchMode.FORECAST, WeatherRequestRules.modeFor(100, 100))
        assertEquals(WeatherFetchMode.ARCHIVE, WeatherRequestRules.modeFor(99, 100))
        assertEquals(WeatherFetchMode.UNAVAILABLE, WeatherRequestRules.modeFor(101, 100))
    }

    @Test fun recordRoundTripsAndMissingFieldsHaveDefaults() {
        val record = WeatherRecord(epochDay = 100, locationName = "تهران", latitude = 35.69, longitude = 51.39, temperatureC = 21.5, maxC = 26.0, minC = 15.2, conditionCode = 2, humidity = 35, windKmh = 8.4, fetchedAtMillis = 123, manual = true)
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        assertEquals(record, json.decodeFromString(WeatherRecord.serializer(), json.encodeToString(WeatherRecord.serializer(), record)))
        val legacy = json.decodeFromString(WeatherRecord.serializer(), "{\"epochDay\":7}")
        assertEquals(7L, legacy.epochDay)
        assertEquals(null, legacy.temperatureC)
        assertEquals(WeatherCodes.SOURCE, legacy.source)
    }
}
