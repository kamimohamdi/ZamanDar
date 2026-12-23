package ir.zamandar.app.backup

import android.content.Context
import ir.zamandar.core.data.repo.VaultRepository
import ir.zamandar.core.domain.model.AppSettings
import ir.zamandar.core.domain.model.Attachment
import ir.zamandar.core.domain.model.BackupFile
import ir.zamandar.core.domain.model.BackupPayload
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.Template
import ir.zamandar.core.domain.model.VaultItem
import ir.zamandar.core.domain.model.WeatherRecord
import java.io.File
import java.util.Base64
import java.util.UUID

/**
 * بستهٔ کامل پشتیبان: زمان‌دارها، دفترها، تنظیمات، عکس‌ها/پیوست‌ها و گاوصندوق (اقلام و رسانه‌ها).
 * همهٔ محتوا در [BackupPayload] قرار می‌گیرد و سپس کل رشته با رمز کاربر (AES-256-GCM) رمز می‌شود؛
 * بنابراین رمزهای گاوصندوق و فایل‌های رسانه هرگز بدون رمز پشتیبان روی دیسک خوانا نیستند.
 */
object ZamanBackup {
    /** سقف کل حجم خام فایل‌های یک بسته، برای جلوگیری از پر شدن حافظهٔ برنامه هنگام ساخت رشتهٔ Base64 */
    const val MAX_TOTAL_BYTES: Long = 160L * 1024 * 1024
    const val FORMAT_VERSION: Int = 3

    class TooLargeException(message: String) : Exception(message)

    fun buildPayload(
        context: Context,
        entries: List<Entry>,
        templates: List<Template>,
        settings: AppSettings,
        vaultItems: List<VaultItem>,
        weatherDays: List<WeatherRecord> = emptyList()
    ): BackupPayload {
        var total = 0L
        fun read(path: String, name: String, mime: String): BackupFile? {
            if (path.isBlank()) return null
            val file = runCatching { File(path) }.getOrNull() ?: return null
            if (!file.isFile || !file.canRead()) return null
            val length = file.length()
            if (length <= 0L) return null
            if (length > MAX_TOTAL_BYTES || total + length > MAX_TOTAL_BYTES) {
                throw TooLargeException("حجم عکس‌ها و پیوست‌ها برای یک بستهٔ پشتیبان بیش از حد مجاز است (حداکثر حدود ۱۶۰ مگابایت).")
            }
            total += length
            val encoded = Base64.getEncoder().encodeToString(file.readBytes())
            return BackupFile(originalPath = path, name = name, mime = mime, dataBase64 = encoded)
        }

        val attachmentFiles = LinkedHashMap<String, BackupFile>()
        for (entry in entries) {
            for (a in entry.attachments) {
                if (a.storedPath.isBlank() || attachmentFiles.containsKey(a.storedPath)) continue
                read(a.storedPath, a.name, a.mime)?.let { attachmentFiles[a.storedPath] = it }
            }
        }
        val vaultFiles = LinkedHashMap<String, BackupFile>()
        for (item in vaultItems) {
            for (m in item.media) {
                if (m.storedPath.isBlank() || vaultFiles.containsKey(m.storedPath)) continue
                read(m.storedPath, m.name, m.mime)?.let { vaultFiles[m.storedPath] = it }
            }
        }
        return BackupPayload(
            formatVersion = FORMAT_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            entries = entries,
            templates = templates,
            settings = settings,
            attachmentFiles = attachmentFiles.values.toList(),
            vaultItems = vaultItems,
            vaultFiles = vaultFiles.values.toList(),
            weatherDays = weatherDays
        )
    }

    class Restored(
        val entries: List<Entry>,
        val vaultItems: List<VaultItem>,
        val attachmentCount: Int,
        val vaultMediaCount: Int
    )

    /**
     * نوشتن فایل‌های داخل بستهٔ پشتیبان در حافظهٔ خصوصی برنامه با نام‌های تازه و یکتا،
     * و بازنویسی مسیر پیوست‌ها/رسانه‌های گاوصندوق به همان نام‌های تازه.
     * اگر نوشتن نیمه‌کاره شکست بخورد، فایل‌های ساخته‌شده پاک می‌شوند.
     */
    fun restoreFiles(context: Context, payload: BackupPayload, vaultRepo: VaultRepository): Restored {
        val written = mutableListOf<File>()
        try {
            val attDir = File(context.filesDir, "attachments").apply { mkdirs() }
            val attMap = HashMap<String, String>()
            var attachmentCount = 0
            for (bf in payload.attachmentFiles) {
                val target = File(attDir, "att_" + UUID.randomUUID().toString().replace("-", "").take(12) + "." + extensionOf(bf.originalPath.ifBlank { bf.name }))
                target.writeBytes(Base64.getDecoder().decode(bf.dataBase64))
                written += target
                if (bf.originalPath.isNotBlank()) attMap[bf.originalPath] = target.absolutePath
                attachmentCount++
            }
            val vaultMap = HashMap<String, String>()
            var vaultMediaCount = 0
            for (bf in payload.vaultFiles) {
                val target = vaultRepo.newMediaFile(extensionOf(bf.originalPath.ifBlank { bf.name }))
                target.writeBytes(Base64.getDecoder().decode(bf.dataBase64))
                written += target
                if (bf.originalPath.isNotBlank()) vaultMap[bf.originalPath] = target.absolutePath
                vaultMediaCount++
            }
            val entries = payload.entries.map { e ->
                val attachments = e.attachments.map { a -> attMap[a.storedPath]?.let { a.copy(storedPath = it) } ?: a }
                e.copy(attachments = attachments)
            }
            val vaultItems = payload.vaultItems.map { item ->
                val media = item.media.map { m -> vaultMap[m.storedPath]?.let { m.copy(storedPath = it) } ?: m }
                item.copy(media = media)
            }
            return Restored(entries, vaultItems, attachmentCount, vaultMediaCount)
        } catch (t: Throwable) {
            written.forEach { runCatching { if (it.isFile) it.delete() } }
            throw t
        }
    }

    private fun extensionOf(pathOrName: String): String {
        val ext = pathOrName.substringAfterLast('.', "").substringAfterLast('/', "").substringAfterLast('\\', "").lowercase()
        return if (ext.length in 1..8 && ext.all { it.isLetterOrDigit() }) ext else "bin"
    }
}
