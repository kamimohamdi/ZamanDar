package ir.zamandar.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.zamandar.app.notifications.ReminderNotifier
import ir.zamandar.core.data.repo.EntryRepository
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

    val entries: StateFlow<List<Entry>> = entriesRepo.entries
    val templates: StateFlow<List<Template>> = templatesRepo.templates
    val vaultItems = vaultRepo.items
    val settings: StateFlow<AppSettings> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private var initialized = false

    /** بارگذاری اولیه داده‌ها از پایگاه داده رمزنگاری‌شده */
    fun initialize() {
        if (initialized) return
        initialized = true
        viewModelScope.launch {
            runCatching {
                entriesRepo.refresh()
                templatesRepo.refresh()
                vaultRepo.refresh()
                ReminderNotifier.ensureChannel(getApplication())
            }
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
                if (next != null) ReminderNotifier.schedule(getApplication(), toSave.id, toSave.title, next)
            }
        }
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
    }

    /** به تعویق انداختن یادآور: زمان جدید = حالا + مدت داده‌شده */
    fun snoozeReminder(entry: Entry, delayMillis: Long) = viewModelScope.launch {
        runCatching {
            val next = System.currentTimeMillis() + delayMillis
            val updated = entry.copy(reminderAtMillis = next, reminderDone = false, done = false)
            entriesRepo.upsert(updated)
            ReminderNotifier.cancel(getApplication(), entry.id)
            ReminderNotifier.schedule(getApplication(), entry.id, entry.title, next)
        }
    }

    fun saveTemplate(template: Template) = viewModelScope.launch { runCatching { templatesRepo.save(template) } }

    fun deleteTemplate(id: String) = viewModelScope.launch { runCatching { templatesRepo.delete(id) } }

    fun updateSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepo.update(transform) }

    /* ------------------------------ گاوصندوق ------------------------------ */

    fun saveVaultItem(item: VaultItem) = viewModelScope.launch { runCatching { vaultRepo.save(item) } }

    fun deleteVaultItem(id: String) = viewModelScope.launch { runCatching { vaultRepo.delete(id) } }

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
}
