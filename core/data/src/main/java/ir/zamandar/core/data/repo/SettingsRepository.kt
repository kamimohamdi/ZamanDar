package ir.zamandar.core.data.repo

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.zamandar.core.domain.model.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val Context.settingsStore by preferencesDataStore(name = "zd_settings")

/**
 * تنظیمات برنامه روی DataStore. کل شیء تنظیمات به صورت JSON ذخیره می‌شود تا
 * افزودن گزینه جدید در نسخه‌های بعد بدون مهاجرت داده ممکن باشد.
 */
class SettingsRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val key = stringPreferencesKey("app_settings_json")

    /** آخرین نسخهٔ خوانده‌شده از تنظیمات برای دسترسی همگام (مثلاً در نوتیفیکیشن‌ها و گیرنده‌ها) */
    @Volatile
    private var cached: AppSettings? = null

    val settings: Flow<AppSettings> = context.settingsStore.data.map { prefs ->
        decode(prefs[key]).also { cached = it }
    }

    /** مقدار همگام آخرین تنظیمات؛ اگر هنوز بارگذاری نشده باشد پیش‌فرض‌ها برگردانده می‌شوند. */
    fun snapshot(): AppSettings = cached ?: AppSettings()

    /** خواندن یک‌بارهٔ تنظیمات از دیسک و به‌روزرسانی کش؛ برای گیرنده‌ها و پس‌زمینه. */
    suspend fun load(): AppSettings = settings.first().also { cached = it }

    /** گردآوری دائمی تغییرات تنظیمات در کش تا سرویس‌های غیر Compose همیشه مقدار تازه را ببینند. */
    fun observe(scope: CoroutineScope) {
        scope.launch { settings.collect { cached = it } }
    }

    private fun decode(raw: String?): AppSettings =
        raw?.let { runCatching { json.decodeFromString(AppSettings.serializer(), it) }.getOrNull() } ?: AppSettings()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsStore.edit { prefs ->
            val next = transform(decode(prefs[key]))
            prefs[key] = json.encodeToString(AppSettings.serializer(), next)
            cached = next
        }
    }

    suspend fun save(settings: AppSettings) {
        context.settingsStore.edit { it[key] = json.encodeToString(AppSettings.serializer(), settings) }
        cached = settings
    }
}
