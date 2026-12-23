package ir.zamandar.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.zamandar.app.notifications.ReminderNotifier
import ir.zamandar.app.weather.WeatherClient
import ir.zamandar.core.data.repo.EntryRepository
import ir.zamandar.core.data.repo.WeatherRepository
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.model.WeatherRecord
import ir.zamandar.core.data.repo.SettingsRepository
import ir.zamandar.core.data.repo.TemplateRepository
import ir.zamandar.core.data.repo.VaultRepository
import ir.zamandar.core.domain.model.AppSettings
import ir.zamandar.core.domain.model.BuiltInTemplates
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.Template
import ir.zamandar.core.domain.model.VaultItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/**
 * مدل نمایش اصلی برنامه: تنها منبع حقیقت برای داده‌های مشترک بین صفحه‌ها.
 * جریان‌ها از مخازن می‌آیند و رویدادهای کاربر فقط از طریق متدهای این کلاس تغییر داده می‌دهند (UDF).
 */
class ZamanViewModel(app: Application) : AndroidViewModel(app) {
    val entriesRepo = EntryRepository(app)
    val templatesRepo = TemplateRepository(app)
    val settingsRepo = SettingsRepository(app)
    val vaultRepo = VaultRepository(app)
    val weatherRepo = WeatherRepository(app)

    val entries: StateFlow<List<Entry>> = entriesRepo.entries
    val weatherRecords: StateFlow<List<WeatherRecord>> = weatherRepo.records
    val templates: StateFlow<List<Template>> = templatesRepo.templates
    val vaultItems = vaultRepo.items
    val settings: StateFlow<AppSettings> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private var initialized = false

    init {
        // کش همگام تنظیمات برای اعلان‌ها و گیرنده‌ها (بی‌صدا در پس‌زمینه)
        runCatching { settingsRepo.observe(viewModelScope) }
    }

    /** بارگذاری اولیه داده‌ها از پایگاه داده رمزنگاری‌شده */
    fun initialize() {
        if (initialized) return
        initialized = true
        viewModelScope.launch {
            runCatching {
                entriesRepo.refresh()
                templatesRepo.refresh()
                vaultRepo.refresh()
                weatherRepo.refresh()
                ReminderNotifier.ensureChannel(getApplication())
            }
            runCatching { settingsRepo.load() }
            // پس از بارگذاری، همه زنگ‌ها با وضعیت واقعی داده‌ها هم‌گام می‌شوند تا زنگ جامانده یا کهنه نماند.
            refreshReminderAlarms()
        }
    }

    /**
     * هم‌گام‌سازی زنگ‌ها با فهرست فعلی زمان‌دارها (بدون suspend).
     * در ON_RESUME هم صدا زده می‌شود تا پس از بازگشت از تنظیمات مجوز اعلان/زنگ دقیق، زنگ‌ها فوراً
     * با حالت دقیق دوباره ثبت شوند.
     */
    fun refreshReminderAlarms() {
        runCatching {
            ReminderNotifier.ensureChannel(getApplication())
            ReminderNotifier.resync(getApplication(), entries.value)
        }
        // اعلان دائمی «امروز» و زنگ تازه‌سازی نیمه‌شب آن جدا از زنگ یادآورها مدیریت می‌شوند تا خطای یکی به دیگری آسیب نزند.
        runCatching {
            val app = getApplication<Application>()
            val s = settingsRepo.snapshot()
            ReminderNotifier.showPersistentToday(app, entries.value, settings = s, dark = ReminderNotifier.isDarkTheme(app, s))
        }
        runCatching { ReminderNotifier.scheduleTodayRefresh(getApplication()) }
    }

    /** ذخیره رکورد و همگام‌سازی زنگ یادآور آن در AlarmManager */
    fun saveEntry(entry: Entry, onDone: () -> Unit = {}) = viewModelScope.launch {
        runCatching {
            val existing = entries.value.firstOrNull { it.id == entry.id }
            val merged = entry.copy(pinned = entry.pinned, done = entry.done)
            // اگر زمان یادآور تغییر نکرده بود، وضعیت reminderDone قبلی حفظ می‌شود
            val toSave = if (existing != null && existing.reminderAtMillis == merged.reminderAtMillis) merged.copy(reminderDone = existing.reminderDone) else merged
            entriesRepo.upsert(toSave)
            ReminderNotifier.cancel(getApplication(), entry.id)
            val at = toSave.reminderAtMillis
            val now = System.currentTimeMillis()
            if (at != null && !toSave.reminderDone && !toSave.done) {
                // زمان آینده همان زمان است؛ زمان گذشته با تکرار به رخداد بعدی منتقل می‌شود
                val next = ReminderNotifier.nextTrigger(toSave, now)
                if (next != null) ReminderNotifier.scheduleReminder(getApplication(), toSave.id, toSave.title, next, settingsRepo.snapshot())
            }
        }
        // پس از هر ذخیره/تغییر، اعلان دائمی امروز و زنگ‌ها با داده‌های تازه هم‌گام می‌شوند
        refreshReminderAlarms()
        onDone()
    }

    fun deleteEntry(id: String) = viewModelScope.launch {
        runCatching {
            ReminderNotifier.cancel(getApplication(), id)
            ReminderNotifier.dismiss(getApplication(), id)
            val localPaths = entries.value.firstOrNull { it.id == id }?.attachments?.map { it.storedPath }.orEmpty()
            entriesRepo.delete(id)
            deleteLocalAttachments(localPaths)
        }
        refreshReminderAlarms()
    }

    /** ذخیره گروهی ثبت‌ها (مثلاً اقساط یک وام تازه‌ساخته): ابتدا همه ذخیره، سپس زنگ‌ها یک‌بار هم‌گام می‌شوند */
    fun saveEntries(list: List<Entry>, onDone: () -> Unit = {}) = viewModelScope.launch {
        if (list.isEmpty()) return@launch
        runCatching {
            val now = System.currentTimeMillis()
            val app = getApplication<Application>()
            val s = settingsRepo.snapshot()
            list.forEach { raw ->
                val e = raw.copy(createdMillis = if (raw.createdMillis == 0L) now else raw.createdMillis, updatedMillis = now)
                entriesRepo.upsert(e)
                ReminderNotifier.cancel(app, e.id)
                val at = e.reminderAtMillis
                if (at != null && !e.reminderDone && !e.done) {
                    ReminderNotifier.nextTrigger(e, now)?.let { next -> ReminderNotifier.scheduleReminder(app, e.id, e.title, next, s) }
                }
            }
        }
        refreshReminderAlarms()
        onDone()
    }

    /** حذف گروهی ثبت‌ها (لوازمی مثل پاک‌کردن کل اقساط یک وام) با پاک‌سازی زنگ‌ها و یک هم‌گام‌سازی نهایی */
    fun deleteEntries(items: List<Entry>) = viewModelScope.launch {
        if (items.isEmpty()) return@launch
        runCatching {
            val app = getApplication<Application>()
            val files = mutableListOf<String>()
            items.forEach { e ->
                ReminderNotifier.cancel(app, e.id)
                ReminderNotifier.dismiss(app, e.id)
                e.attachments.map { it.storedPath }.filter { it.isNotBlank() }.let { files += it }
                entriesRepo.delete(e.id)
            }
            deleteLocalAttachments(files)
        }
        refreshReminderAlarms()
    }

    /**
     * اعمال ویرایش یک وام به‌صورت یک عملیات ترتیبی: اول رکوردهای تغییریافته ذخیره و زنگ‌هایشان دوباره تنظیم
     * می‌شوند، سپس اقساط مازاد (فقط پرداخت‌نشده‌ها) با زنگ و پیوست پاک می‌شوند. در پایان اعلان امروز یک‌بار
     * هم‌گام می‌شود تا نه اعلان قدیمی بماند و نه آماری لحظه‌ای نادرست نشان داده شود.
     */
    fun applyLoanEdit(saved: List<Entry>, removedIds: List<String>) = viewModelScope.launch {
        if (saved.isEmpty() && removedIds.isEmpty()) return@launch
        val now = System.currentTimeMillis()
        val app = getApplication<Application>()
        runCatching {
            // ابتدا همهٔ تغییرات در یک تراکنش پایگاه داده ذخیره می‌شوند؛ خروجی دقیقاً ردیف‌های حذف‌شده است.
            val deleted = entriesRepo.applyLoanChanges(saved, removedIds.toSet())
            val files = mutableListOf<String>()
            deleted.forEach { e ->
                ReminderNotifier.cancel(app, e.id)
                ReminderNotifier.dismiss(app, e.id)
                files += e.attachments.map { it.storedPath }.filter { it.isNotBlank() }
            }
            deleteLocalAttachments(files)
            // سپس زنگ‌های ردیف‌های باقی‌مانده/جدید بر اساس وضعیت تازه تنظیم می‌شوند.
            val s = settingsRepo.snapshot()
            saved.forEach { raw ->
                val e = raw.copy(createdMillis = if (raw.createdMillis == 0L) now else raw.createdMillis, updatedMillis = now)
                ReminderNotifier.cancel(app, e.id)
                val at = e.reminderAtMillis
                if (at != null && !e.reminderDone && !e.done) {
                    ReminderNotifier.nextTrigger(e, now)?.let { next -> ReminderNotifier.scheduleReminder(app, e.id, e.title, next, s) }
                }
            }
        }
        refreshReminderAlarms()
    }

    /** حذف فایل‌های پیوست فقط اگر داخل پوشه اختصاصی برنامه (filesDir) باشند */
    private fun deleteLocalAttachments(paths: List<String>) {
        val base = getApplication<Application>().filesDir.absoluteFile
        for (path in paths) {
            runCatching {
                if (path.isBlank()) return@runCatching
                val file = File(path).absoluteFile
                val canonical = file.canonicalPath
                val basePath = base.canonicalPath + File.separator
                // فقط مسیرهای واقعاً داخل filesDir حذف می‌شوند؛ مسیرهای بیرونی دست‌نخورده می‌مانند
                if (canonical.startsWith(basePath) && file.isFile) file.delete()
            }
        }
    }

    fun togglePin(entry: Entry) = saveEntry(entry.copy(pinned = !entry.pinned))

    fun toggleDone(entry: Entry) = saveEntry(entry.copy(done = !entry.done))

    /** علامت‌زدن یادآور به‌عنوان انجام‌شده و لغو زنگ بعدی */
    fun markReminderDone(entry: Entry) = viewModelScope.launch {
        runCatching {
            ReminderNotifier.cancel(getApplication(), entry.id)
            entriesRepo.upsert(entry.copy(reminderDone = !entry.reminderDone))
        }
        refreshReminderAlarms()
    }

    /** به تعویق انداختن یادآور: زمان جدید = حالا + مدت داده‌شده */
    fun snoozeReminder(entry: Entry, delayMillis: Long) = viewModelScope.launch {
        runCatching {
            val next = System.currentTimeMillis() + delayMillis
            val updated = entry.copy(reminderAtMillis = next, reminderDone = false, done = false)
            entriesRepo.upsert(updated)
            ReminderNotifier.cancel(getApplication(), entry.id)
            ReminderNotifier.scheduleReminder(getApplication(), entry.id, entry.title, next, settingsRepo.snapshot())
        }
        refreshReminderAlarms()
    }

    fun saveTemplate(template: Template) = viewModelScope.launch { runCatching { templatesRepo.save(template) } }

    fun deleteTemplate(id: String) = viewModelScope.launch { runCatching { templatesRepo.delete(id) } }

    fun updateSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        settingsRepo.update(transform)
        // اطمینان از اینکه کش همگام تازه شده و اعلان‌ها با تنظیمات جدید بازسازی شوند
        runCatching { settingsRepo.load() }
        refreshReminderAlarms()
    }

    /* ------------------------------ گاوصندوق ------------------------------ */

    fun saveVaultItem(item: VaultItem) = viewModelScope.launch { runCatching { vaultRepo.save(item) } }

    fun deleteVaultItem(id: String) = viewModelScope.launch { runCatching { vaultRepo.delete(id) } }

    /* ------------------------------ هوا ------------------------------ */

    /**
     * دریافت هوای یک روز فقط به درخواست کاربر؛ پس از موفقیت همان لحظه در پایگاه دادهٔ رمزنگاری‌شدهٔ
     * دستگاه ذخیره می‌شود. در صورت خطا یا نبود داده، رکورد قبلی همان روز دست‌نخورده می‌ماند.
     */
    suspend fun fetchAndSaveWeather(
        latitude: Double,
        longitude: Double,
        locationName: String,
        epochDay: Long,
        manual: Boolean
    ): Result<WeatherRecord> = runCatching {
        val today = PersianCalendar.todayEpochDay()
        val record = WeatherClient.fetch(latitude, longitude, epochDay, today, locationName, manual).getOrThrow()
        weatherRepo.upsert(record)
        record
    }

    suspend fun weatherSnapshot(): List<WeatherRecord> = runCatching { weatherRepo.snapshot() }.getOrDefault(weatherRecords.value)

    suspend fun replaceWeather(list: List<WeatherRecord>): Boolean = runCatching {
        weatherRepo.replaceAll(list)
        true
    }.getOrDefault(false)

    /* ------------------------------ پشتیبان ------------------------------ */

    fun replaceEntries(list: List<Entry>) = viewModelScope.launch {
        runCatching { entriesRepo.replaceAll(list) }
        // پس از بازیابی پشتیبان، زنگ‌ها با داده‌های تازه هم‌گام می‌شوند
        refreshReminderAlarms()
    }

    fun replaceTemplates(list: List<Template>) = viewModelScope.launch {
        runCatching {
            list.forEach { templatesRepo.save(it) }
            templatesRepo.refresh()
        }
    }

    /** جایگزینی کامل گاوصندوق هنگام بازیابی پشتیبان (اقلام و فایل‌های رسانه‌ای که پیش‌تر در پوشهٔ vault نوشته شده‌اند) */
    suspend fun replaceVault(list: List<VaultItem>): Boolean = runCatching {
        vaultRepo.replaceAll(list)
        true
    }.getOrDefault(false)

    /** خواندن اقلام تازهٔ گاوصندوق برای بستهٔ پشتیبان */
    suspend fun vaultSnapshot(): List<VaultItem> = runCatching { vaultRepo.snapshot() }.getOrDefault(vaultItems.value)
}
