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
 * مخزن قالب‌ها (دفاتر). قالب‌های آماده در اولین بارگذاری داخل پایگاه داده کاشته می‌شوند
 * و کاربر می‌تواند قالب‌های سفارشی خودش را به همان ساختار اضافه و ویرایش یا حذف کند.
 */
class TemplateRepository(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _templates = MutableStateFlow<List<Template>>(emptyList())
    val templates: StateFlow<List<Template>> = _templates.asStateFlow()

    private fun db() = ZamanDarDatabase.get(appContext, SecureKeyStore.databasePassphrase(appContext))

    suspend fun refresh() = withContext(Dispatchers.IO) {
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
                    sortOrder = c.getInt(c.getColumnIndexOrThrow("sortOrder"))
                )
            }
        }
        if (list.isEmpty() && _templates.value.isEmpty()) {
            for (t in BuiltInTemplates.all) saveInternal(t)
            refreshFromDb()
        } else _templates.value = list
    }

    private fun refreshFromDb() {
        val list = mutableListOf<Template>()
        db().rawQuery("SELECT * FROM templates ORDER BY isBuiltIn DESC, sortOrder ASC, name ASC", null).use { c ->
            while (c.moveToNext()) {
                list += Template(
                    id = c.getString(c.getColumnIndexOrThrow("id")), name = c.getStringOrNull("name") ?: "",
                    icon = c.getStringOrNull("icon") ?: "notebook", colorHex = c.getStringOrNull("colorHex") ?: "#6C5CE7",
                    description = c.getStringOrNull("description") ?: "",
                    fields = c.getStringOrNull("fields")?.let { runCatching { json.decodeFromString(ListSerializer(FieldDef.serializer()), it) }.getOrNull() } ?: emptyList(),
                    isBuiltIn = c.getInt(c.getColumnIndexOrThrow("isBuiltIn")) == 1, sortOrder = c.getInt(c.getColumnIndexOrThrow("sortOrder"))
                )
            }
        }
        _templates.value = list
    }

    suspend fun save(template: Template) = withContext(Dispatchers.IO) {
        saveInternal(template)
        refresh()
    }

    private fun saveInternal(t: Template) {
        val v = ContentValues().apply {
            put("id", t.id); put("name", t.name); put("icon", t.icon); put("colorHex", t.colorHex)
            put("description", t.description); put("fields", json.encodeToString(ListSerializer(FieldDef.serializer()), t.fields))
            put("isBuiltIn", if (t.isBuiltIn) 1 else 0); put("sortOrder", t.sortOrder)
        }
        db().insertWithOnConflict("templates", null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        val builtIn = _templates.value.firstOrNull { it.id == id }?.isBuiltIn == true
        if (!builtIn) db().delete("templates", "id = ?", arrayOf(id))
        refresh()
    }

    private fun android.database.Cursor.getStringOrNull(name: String): String? { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) null else getString(i) }
}
