package ir.zamandar.core.data.repo

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import ir.zamandar.core.data.db.ZamanDarDatabase
import ir.zamandar.core.data.security.SecureKeyStore
import ir.zamandar.core.domain.model.Attachment
import ir.zamandar.core.domain.model.VaultItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * گاوصندوق رمزها؛ زیرسیستم مستقل از زمان‌دارها.
 * هر رمز با کلید داده گاوصندوق (AES-256-GCM، کلید در Android Keystore) رمز می‌شود؛
 * بنابراین حتی با دسترسی به فایل پایگاه داده، رمزها خوانا نیستند.
 * فهرست عکس‌ها و فیلم‌های هر مورد هم در ستون mediaEnc به همان روش رمز می‌شود؛
 * خود فایل‌های رسانه در حافظه خصوصی برنامه (filesDir/vault) نگهداری می‌شوند.
 */
class VaultRepository(context: Context) {
    private val appContext = context.applicationContext
    private val _items = MutableStateFlow<List<VaultItem>>(emptyList())
    val items: StateFlow<List<VaultItem>> = _items.asStateFlow()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun db() = ZamanDarDatabase.get(appContext, SecureKeyStore.databasePassphrase(appContext))
    private fun key() = SecretKeySpec(SecureKeyStore.vaultDataKey(appContext), "AES")
    private fun mediaDir() = File(appContext.filesDir, "vault").apply { mkdirs() }

    private fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return android.util.Base64.encodeToString(byteArrayOf(iv.size.toByte()) + iv + ct, android.util.Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        if (stored.isEmpty()) return ""
        return runCatching {
            val bytes = android.util.Base64.decode(stored, android.util.Base64.NO_WRAP)
            val ivLen = bytes[0].toInt()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(1, 1 + ivLen)))
            String(cipher.doFinal(bytes.copyOfRange(1 + ivLen, bytes.size)), Charsets.UTF_8)
        }.getOrDefault("")
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val list = mutableListOf<VaultItem>()
        db().rawQuery("SELECT * FROM vault_items ORDER BY favorite DESC, title COLLATE NOCASE ASC", null).use { c ->
            while (c.moveToNext()) list += c.toItem()
        }
        _items.value = list
    }

    /** همهٔ اقلام گاوصندوق با رمزهای رمزگشایی‌شده (برای ساخت بستهٔ پشتیبان) */
    suspend fun snapshot(): List<VaultItem> = withContext(Dispatchers.IO) {
        val list = mutableListOf<VaultItem>()
        db().rawQuery("SELECT * FROM vault_items ORDER BY favorite DESC, title COLLATE NOCASE ASC", null).use { c ->
            while (c.moveToNext()) list += c.toItem()
        }
        list
    }

    suspend fun save(item: VaultItem) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        // فهرست رسانه‌ها به JSON تبدیل و با همان کلید AES-GCM رمز می‌شود؛ فهرست خالی به رشته خالی می‌رود.
        val mediaEnc = runCatching {
            if (item.media.isEmpty()) "" else encrypt(json.encodeToString(ListSerializer(Attachment.serializer()), item.media))
        }.getOrDefault("")
        val values = ContentValues().apply {
            put("id", item.id); put("title", item.title); put("username", item.username)
            put("passwordEnc", encrypt(item.password)); put("url", item.url); put("notes", item.notes)
            put("category", item.category); put("favorite", if (item.favorite) 1 else 0)
            put("createdMillis", if (item.createdMillis == 0L) now else item.createdMillis); put("updatedMillis", now)
            put("mediaEnc", mediaEnc)
        }
        db().insertWithOnConflict("vault_items", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        // فایل‌های رسانه‌ای که از این مورد حذف شده‌اند از حافظه خصوصی پاک می‌شوند.
        runCatching {
            val old = _items.value.firstOrNull { it.id == item.id }?.media ?: emptyList()
            val keep = item.media.map { it.storedPath }.toSet()
            old.filter { it.storedPath !in keep }.forEach { deleteMediaFile(it.storedPath) }
        }
        refresh()
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        // فایل‌های رسانه‌ای مورد پیش از حذف ردیف پاک می‌شوند.
        runCatching {
            val old = _items.value.firstOrNull { it.id == id }?.media ?: emptyList()
            old.forEach { deleteMediaFile(it.storedPath) }
        }
        db().delete("vault_items", "id = ?", arrayOf(id))
        refresh()
    }

    /**
     * جایگزینی کامل اقلام گاوصندوق هنگام بازیابی پشتیبان.
     * فایل‌های رسانهٔ اقلام تازه از قبل در پوشهٔ vault نوشته شده‌اند و مسیرشان در [VaultItem.media] است؛
     * فایل‌های رسانهٔ اقلام قدیمی که دیگر ارجاعی ندارند پس از موفقیت پاک می‌شوند.
     */
    suspend fun replaceAll(list: List<VaultItem>) = withContext(Dispatchers.IO) {
        val oldPaths = _items.value.flatMap { it.media }.map { it.storedPath }
        val newPaths = list.flatMap { it.media }.map { it.storedPath }.toSet()
        val d = db()
        d.beginTransaction()
        try {
            d.delete("vault_items", null, null)
            val now = System.currentTimeMillis()
            for (item in list) {
                val mediaEnc = runCatching {
                    if (item.media.isEmpty()) "" else encrypt(json.encodeToString(ListSerializer(Attachment.serializer()), item.media))
                }.getOrDefault("")
                val values = ContentValues().apply {
                    put("id", item.id); put("title", item.title); put("username", item.username)
                    put("passwordEnc", encrypt(item.password)); put("url", item.url); put("notes", item.notes)
                    put("category", item.category); put("favorite", if (item.favorite) 1 else 0)
                    put("createdMillis", if (item.createdMillis == 0L) now else item.createdMillis); put("updatedMillis", now)
                    put("mediaEnc", mediaEnc)
                }
                d.insertWithOnConflict("vault_items", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
            }
            d.setTransactionSuccessful()
        } finally { d.endTransaction() }
        oldPaths.filter { it !in newPaths }.forEach { deleteMediaFile(it) }
        refresh()
    }

    /** ساخت مسیر تازه و یکتا برای فایل رسانه (هنگام بازیابی پشتیبان) */
    fun newMediaFile(extension: String): File {
        val ext = extension.lowercase().takeIf { it.length in 1..8 && it.all { ch -> ch.isLetterOrDigit() } } ?: "bin"
        return File(mediaDir(), "v_" + java.util.UUID.randomUUID().toString().replace("-", "") + "." + ext)
    }

    /**
     * کپی امن یک فایل انتخاب‌شده (عکس، ویدیو یا هر فایل دیگر) به حافظه خصوصی گاوصندوق.
     * نام مقصد یکتا و مستقل از نام مبدأ است؛ نام اصلی فقط برای نمایش در فهرست رسانه می‌ماند.
     * در صورت خطا (مثلاً قطع دسترسی به Uri یا پرشدن حافظه) null برمی‌گردد.
     */
    suspend fun importMedia(uri: android.net.Uri, displayName: String? = null, mimeFromPicker: String? = null, requestedKind: String? = null): Attachment? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = appContext.contentResolver
            val rawMime = (mimeFromPicker ?: runCatching { resolver.getType(uri) }.getOrNull()).orEmpty().ifBlank { "application/octet-stream" }
            val ext = extensionFor(rawMime, displayName)
            val target = File(mediaDir(), "v_" + java.util.UUID.randomUUID().toString().replace("-", "") + "." + ext)
            val input = resolver.openInputStream(uri) ?: error("سازنده جریان خواندن فایل در دسترس نیست")
            input.use { src -> target.outputStream().use { dst -> src.copyTo(dst, DEFAULT_BUFFER_SIZE) } }
            val name = displayName?.takeIf { it.isNotBlank() } ?: queryDisplayName(resolver, uri) ?: ("پیوست." + ext)
            val kind = kindOf(rawMime, ext)
            // اگر کاربر از دکمه «عکس» انتخاب کرد ولی provider نوع را اعلام نکرد، از پسوند نتیجه بگیر
            val finalKind = if (kind == "file" && requestedKind == "image" && ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")) "image" else kind
            // نوع MIME را برای پخش/بازکردن بعدی هم اصلاح می‌کنیم تا FileProvider محتوای درست را اعلام کند
            val mime = when {
                rawMime != "application/octet-stream" -> rawMime
                finalKind == "image" -> "image/" + if (ext == "jpg") "jpeg" else ext
                finalKind == "video" -> "video/" + if (ext == "mov") "quicktime" else ext
                else -> rawMime
            }
            Attachment(name = name, storedPath = target.absolutePath, mime = mime, kind = finalKind)
        }.getOrNull()
    }

    private fun kindOf(mime: String, ext: String): String = when {
        mime.lowercase().startsWith("image/") -> "image"
        mime.lowercase().startsWith("video/") -> "video"
        else -> when (ext.lowercase()) {
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif" -> "image"
            "mp4", "mkv", "webm", "3gp", "mov", "avi", "m4v" -> "video"
            else -> "file"
        }
    }

    private fun extensionFor(mime: String, displayName: String?): String {
        val fromName = displayName?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.length in 1..8 && it.all { ch -> ch.isLetterOrDigit() } }
        if (fromName != null) return fromName
        return when (mime.lowercase()) {
            "image/jpeg" -> "jpg"; "image/png" -> "png"; "image/webp" -> "webp"; "image/gif" -> "gif"; "image/heic" -> "heic"
            "video/mp4" -> "mp4"; "video/webm" -> "webm"; "video/3gpp" -> "3gp"; "video/quicktime" -> "mov"; "video/x-matroska" -> "mkv"
            "application/pdf" -> "pdf"; "text/plain" -> "txt"; "application/zip" -> "zip"
            else -> "bin"
        }
    }

    private fun queryDisplayName(resolver: android.content.ContentResolver, uri: android.net.Uri): String? = runCatching {
        resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    /** حجم فایل رسانه روی دیسک (برای نمایش در فهرست) */
    fun mediaSize(path: String): Long = runCatching { File(path).length() }.getOrDefault(0L)

    /** حذف امن یک فایل رسانه؛ فقط فایل‌های واقع در پوشه vault برنامه حذف می‌شوند. */
    private fun deleteMediaFile(path: String) {
        runCatching {
            if (path.isBlank()) return
            val f = File(path)
            val dir = mediaDir().canonicalFile
            val target = f.canonicalFile
            if (target.parentFile == dir && target.isFile) target.delete()
        }
    }

    private fun decodeMedia(raw: String?): List<Attachment> {
        if (raw.isNullOrEmpty()) return emptyList()
        return runCatching { json.decodeFromString(ListSerializer(Attachment.serializer()), raw) }.getOrDefault(emptyList())
    }

    private fun Cursor.toItem() = VaultItem(
        id = getString(getColumnIndexOrThrow("id")),
        title = getStringOrNull("title") ?: "",
        username = getStringOrNull("username") ?: "",
        password = decrypt(getStringOrNull("passwordEnc") ?: ""),
        url = getStringOrNull("url") ?: "",
        notes = getStringOrNull("notes") ?: "",
        category = getStringOrNull("category") ?: "عمومی",
        favorite = getIntOrZero("favorite") == 1,
        createdMillis = getLongOrZero("createdMillis"),
        updatedMillis = getLongOrZero("updatedMillis"),
        media = decodeMedia(decrypt(getStringOrNull("mediaEnc") ?: ""))
    )

    private fun Cursor.getStringOrNull(name: String): String? { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) null else getString(i) }
    private fun Cursor.getLongOrZero(name: String): Long { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) 0L else getLong(i) }
    private fun Cursor.getIntOrZero(name: String): Int { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) 0 else getInt(i) }
}
