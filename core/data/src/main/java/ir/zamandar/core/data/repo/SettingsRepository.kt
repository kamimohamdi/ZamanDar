package ir.zamandar.core.data.repo

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.zamandar.core.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.settingsStore by preferencesDataStore(name = "zd_settings")

/**
 * تنظیمات برنامه روی DataStore. کل شیء تنظیمات به صورت JSON ذخیره می‌شود تا
 * افزودن گزینه جدید در نسخه‌های بعد بدون مهاجرت داده ممکن باشد.
 */
class SettingsRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val key = stringPreferencesKey("app_settings_json")

    val settings: Flow<AppSettings> = context.settingsStore.data.map { prefs ->
        prefs[key]?.let { runCatching { json.decodeFromString(AppSettings.serializer(), it) }.getOrNull() } ?: AppSettings()
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsStore.edit { prefs ->
            val current = prefs[key]?.let { runCatching { json.decodeFromString(AppSettings.serializer(), it) }.getOrNull() } ?: AppSettings()
            prefs[key] = json.encodeToString(AppSettings.serializer(), transform(current))
        }
    }

    suspend fun save(settings: AppSettings) {
        context.settingsStore.edit { it[key] = json.encodeToString(AppSettings.serializer(), settings) }
    }
}
