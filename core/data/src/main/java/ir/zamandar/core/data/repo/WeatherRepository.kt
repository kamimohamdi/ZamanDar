package ir.zamandar.core.data.repo

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import ir.zamandar.core.data.db.ZamanDarDatabase
import ir.zamandar.core.data.security.SecureKeyStore
import ir.zamandar.core.domain.model.WeatherRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** ذخیرهٔ محلی هوای هر روز؛ یک ردیف برای هر روز و جایگزینی اتمی رکورد همان روز. */
class WeatherRepository(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _records = MutableStateFlow<List<WeatherRecord>>(emptyList())
    val records: StateFlow<List<WeatherRecord>> = _records.asStateFlow()

    private fun db() = ZamanDarDatabase.get(appContext, SecureKeyStore.databasePassphrase(appContext))

    private fun readAll(): List<WeatherRecord> {
        val list = mutableListOf<WeatherRecord>()
        db().rawQuery("SELECT json FROM weather_days ORDER BY epochDay DESC", null).use { c ->
            while (c.moveToNext()) {
                val raw = c.getString(0) ?: continue
                runCatching { json.decodeFromString(WeatherRecord.serializer(), raw) }.getOrNull()?.let { list += it }
            }
        }
        return list
    }

    suspend fun refresh() = withContext(Dispatchers.IO) { _records.value = readAll() }

    suspend fun upsert(record: WeatherRecord) = withContext(Dispatchers.IO) {
        val safe = record.copy(
            latitude = ir.zamandar.core.domain.model.WeatherCodes.approximate(record.latitude),
            longitude = ir.zamandar.core.domain.model.WeatherCodes.approximate(record.longitude)
        )
        val values = ContentValues().apply {
            put("epochDay", safe.epochDay)
            put("json", json.encodeToString(WeatherRecord.serializer(), safe))
            put("updatedAtMillis", System.currentTimeMillis())
        }
        db().insertWithOnConflict("weather_days", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        _records.value = readAll()
    }

    /** بازگردانی پشتیبان: فقط هوا جایگزین می‌شود و سایر داده‌ها دست نمی‌خورند. */
    suspend fun replaceAll(list: List<WeatherRecord>) = withContext(Dispatchers.IO) {
        val d = db()
        d.beginTransaction()
        try {
            d.delete("weather_days", null, null)
            for (record in list) {
                val v = ContentValues().apply {
                    put("epochDay", record.epochDay)
                    put("json", json.encodeToString(WeatherRecord.serializer(), record))
                    put("updatedAtMillis", System.currentTimeMillis())
                }
                d.insertWithOnConflict("weather_days", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            d.setTransactionSuccessful()
        } finally { d.endTransaction() }
        _records.value = readAll()
    }

    suspend fun snapshot(): List<WeatherRecord> = withContext(Dispatchers.IO) { readAll() }
}
