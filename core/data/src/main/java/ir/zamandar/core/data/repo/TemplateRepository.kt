package ir.zamandar.core.data.repo

import android.content.ContentValues
import android.content.Context
import ir.zamandar.core.data.db.ZamanDarDatabase
import ir.zamandar.core.data.security.SecureKeyStore
import ir.zamandar.core.domain.model.BuiltInTemplates
import ir.zamandar.core.domain.model.FieldDef
import ir.zamandar.core.domain.model.Template
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * مخزن قالب‌ها (دفاتر و اسناد). قالب‌های آماده در اولین بارگذاری داخل پایگاه داده کاشته می‌شوند
 * و کاربر می‌تواند قالب‌های سفارشی خودش را به همان ساختار اضافه و ویرایش یا حذف کند.
 */
class TemplateRepository(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _templates = MutableStateFlow<List<Template>>(emptyList())
    val templates: StateFlow<List<Template>> = _templates.asStateFlow()

    private fun db() = ZamanDarDatabase.get(appContext, SecureKeyStore.databasePassphrase(appContext))

    private fun readList(): MutableList<Template> {
        val list = mutableListOf<Template>()
        db().rawQuery("SELECT * FROM templates ORDER BY isBuiltIn DESC, sortOrder ASC, name ASC", null).use { c ->
            while (c.moveToNext()) {
                val fieldsRaw = c.getStringOrNull("fields")
                list += Template(
                    id = c.getString(c.getColumnIndexOrThrow("id")),
                    name = c.getStringOrNull("name") ?: "",
                    icon = c.getStringOrNull("icon") ?: "notebook",
                    colorHex = c.getStringOrNull("colorHex") ?: "#6C5CE7",
                    description = c.getStringOrNull("description") ?: "",
                    fields = fieldsRaw?.let { runCatching { json.decodeFromString(ListSerializer(FieldDef.serializer()), it) }.getOrNull() } ?: emptyList(),
                    isBuiltIn = c.getInt(c.getColumnIndexOrThrow("isBuiltIn")) == 1,
                    sortOrder = c.getInt(c.getColumnIndexOrThrow("sortOrder")),
                    kind = c.getStringOrNull("kind")?.takeIf { it.isNotBlank() } ?: "ledger",
                    folder = c.getStringOrNull("folder") ?: ""
                )
            }
        }
        return list
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val before = readList()
        if (before.isEmpty() && _templates.value.isEmpty()) {
            for (t in BuiltInTemplates.all) saveInternal(t)
        } else {
            // ارتقای نسخه‌های قبلی: قالب‌های آماده تازه‌ای که هنوز در پایگاه داده نیستند اضافه می‌شوند
            val existing = before.map { it.id }.toSet()
            var seeded = false
            for (t in BuiltInTemplates.all) {
                if (t.id !in existing) {
                    // وام‌ها را فقط اگر نسخه قدیمی هرگز آن را نداشته اضافه کن
                    saveInternal(t)
                    seeded = true
                }
            }
            if (!seeded) {
                _templates.value = before.sortedWith(compareByDescending<Template> { it.isBuiltIn }.thenBy { it.sortOrder }.thenBy { it.name })
                return@withContext
            }
        }
        _templates.value = readList()
    }

    suspend fun save(template: Template) = withContext(Dispatchers.IO) {
        saveInternal(template)
        // فقط به‌روزرسانی حافظه؛ نیازی به کاشتن دوباره نیست
        _templates.value = readList()
    }

    private fun saveInternal(t: Template) {
        val v = ContentValues().apply {
            put("id", t.id); put("name", t.name); put("icon", t.icon); put("colorHex", t.colorHex)
            put("description", t.description); put("fields", json.encodeToString(ListSerializer(FieldDef.serializer()), t.fields))
            put("isBuiltIn", if (t.isBuiltIn) 1 else 0); put("sortOrder", t.sortOrder)
            put("kind", t.kind); put("folder", t.folder)
        }
        db().insertWithOnConflict("templates", null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        val builtIn = _templates.value.firstOrNull { it.id == id }?.isBuiltIn == true
        if (!builtIn) db().delete("templates", "id = ?", arrayOf(id))
        _templates.value = readList()
    }

    private fun android.database.Cursor.getStringOrNull(name: String): String? { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) null else getString(i) }
}
