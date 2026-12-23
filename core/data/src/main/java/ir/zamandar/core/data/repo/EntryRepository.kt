package ir.zamandar.core.data.repo

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import ir.zamandar.core.data.db.ZamanDarDatabase
import ir.zamandar.core.data.security.SecureKeyStore
import ir.zamandar.core.domain.model.Attachment
import ir.zamandar.core.domain.model.ChecklistItem
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.FieldValue
import ir.zamandar.core.domain.model.ListMode
import ir.zamandar.core.domain.model.Recurrence
import ir.zamandar.core.domain.model.TableColumn
import ir.zamandar.core.domain.model.TableData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * مخزن «زمان‌دارها» روی پایگاه داده رمزنگاری‌شده.
 * همه عملیات نوشتن روی Dispatchers.IO و در یک تراکنش انجام می‌شود؛
 * جریان StateFlow پس از هر تغییر تازه می‌شود تا رابط کاربری واکنشی بماند.
 */
class EntryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    private fun db() = ZamanDarDatabase.get(appContext, SecureKeyStore.databasePassphrase(appContext))

    /** بارگذاری همه رکوردها از پایگاه داده */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        val list = mutableListOf<Entry>()
        db().rawQuery("SELECT * FROM entries ORDER BY dateEpochDay DESC, createdMillis DESC", null).use { c ->
            while (c.moveToNext()) list += c.toEntry()
        }
        _entries.value = list
    }

    suspend fun upsert(entry: Entry) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val e = entry.copy(createdMillis = if (entry.createdMillis == 0L) now else entry.createdMillis, updatedMillis = now)
        db().insertWithOnConflict("entries", null, e.toValues(), android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        refresh()
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        db().delete("entries", "id = ?", arrayOf(id))
        db().delete("attachments", "entryId = ?", arrayOf(id))
        refresh()
    }

    /**
     * اعمال اتمی ویرایش یک وام: ذخیرهٔ ردیف‌های ویرایش‌شده و حذف اقساط مازاد در یک تراکنش.
     * حذف فقط برای ردیف‌های done=0 انجام می‌شود تا سابقهٔ پرداخت‌شده هرگز از دست نرود.
     * خروجی، ردیف‌های واقعاً حذف‌شده (برای لغو زنگ‌ها و پاک‌کردن پیوست‌ها) است.
     */
    suspend fun applyLoanChanges(saved: List<Entry>, removedIds: Set<String>): List<Entry> = withContext(Dispatchers.IO) {
        val d = db()
        val deleted = mutableListOf<Entry>()
        d.beginTransaction()
        try {
            for (entry in saved) {
                val e = entry.copy(createdMillis = if (entry.createdMillis == 0L) System.currentTimeMillis() else entry.createdMillis)
                d.insertWithOnConflict("entries", null, e.toValues(), android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
            }
            if (removedIds.isNotEmpty()) {
                val candidates = mutableListOf<Entry>()
                d.rawQuery("SELECT * FROM entries", null).use { c -> while (c.moveToNext()) candidates += c.toEntry() }
                for (old in candidates) {
                    if (old.id in removedIds && !old.done) {
                        d.delete("entries", "id = ? AND done = 0", arrayOf(old.id))
                        d.delete("attachments", "entryId = ?", arrayOf(old.id))
                        deleted += old
                    }
                }
            }
            d.setTransactionSuccessful()
        } finally { d.endTransaction() }
        refresh()
        deleted
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        db().delete("entries", null, null)
        refresh()
    }

    suspend fun replaceAll(list: List<Entry>) = withContext(Dispatchers.IO) {
        val d = db()
        d.beginTransaction()
        try {
            d.delete("entries", null, null)
            for (e in list) d.insertWithOnConflict("entries", null, e.toValues(), android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
            d.setTransactionSuccessful()
        } finally { d.endTransaction() }
        refresh()
    }

    private fun Entry.toValues() = ContentValues().apply {
        put("id", id); put("templateId", templateId); put("title", title); put("icon", icon); put("colorHex", colorHex)
        put("dateEpochDay", dateEpochDay); put("createdMillis", createdMillis); put("updatedMillis", updatedMillis)
        put("shortText", shortText); put("richText", richText); amount?.let { put("amount", it) }; put("unit", unit)
        put("listMode", listMode.name)
        put("checklist", json.encodeToString(ListSerializer(ChecklistItem.serializer()), checklist))
        put("tableData", json.encodeToString(TableData.serializer(), table))
        put("tags", json.encodeToString(ListSerializer(String.serializer()), tags))
        put("collection", category)
        put("attachments", json.encodeToString(ListSerializer(Attachment.serializer()), attachments))
        put("linkedEntryId", linkedEntryId); reminderAtMillis?.let { put("reminderAtMillis", it) }
        put("recurrence", recurrence.name); put("reminderDone", if (reminderDone) 1 else 0)
        put("pinned", if (pinned) 1 else 0); put("done", if (done) 1 else 0)
        put("fields", json.encodeToString(ListSerializer(FieldValue.serializer()), fields))
        put("searchText", searchableText())
    }

    private fun Cursor.toEntry(): Entry = Entry(
        id = getString(getColumnIndexOrThrow("id")),
        templateId = getStringOrNull("templateId"),
        title = getString(getColumnIndexOrThrow("title")),
        icon = getStringOrNull("icon") ?: "note",
        colorHex = getStringOrNull("colorHex") ?: "#6C5CE7",
        dateEpochDay = getLong(getColumnIndexOrThrow("dateEpochDay")),
        createdMillis = getLongOrZero("createdMillis"), updatedMillis = getLongOrZero("updatedMillis"),
        shortText = getStringOrNull("shortText") ?: "", richText = getStringOrNull("richText") ?: "",
        amount = getDoubleOrNull("amount"), unit = getStringOrNull("unit") ?: "",
        listMode = runCatching { ListMode.valueOf(getStringOrNull("listMode") ?: "NONE") }.getOrDefault(ListMode.NONE),
        checklist = decodeList(getStringOrNull("checklist"), ChecklistItem.serializer()),
        table = getStringOrNull("tableData")?.let { runCatching { json.decodeFromString(TableData.serializer(), it) }.getOrNull() } ?: TableData(),
        tags = decodeList(getStringOrNull("tags"), String.serializer()),
        category = getStringOrNull("collection") ?: "",
        attachments = decodeList(getStringOrNull("attachments"), Attachment.serializer()),
        linkedEntryId = getStringOrNull("linkedEntryId"),
        reminderAtMillis = getLongOrNull("reminderAtMillis"),
        recurrence = runCatching { Recurrence.valueOf(getStringOrNull("recurrence") ?: "NONE") }.getOrDefault(Recurrence.NONE),
        reminderDone = getIntOrZero("reminderDone") == 1, pinned = getIntOrZero("pinned") == 1, done = getIntOrZero("done") == 1,
        fields = decodeList(getStringOrNull("fields"), FieldValue.serializer())
    )

    private fun <T> decodeList(raw: String?, ser: KSerializer<T>): List<T> =
        raw?.let { runCatching { json.decodeFromString(ListSerializer(ser), it) }.getOrNull() } ?: emptyList()

    private fun Cursor.getStringOrNull(name: String): String? { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) null else getString(i) }
    private fun Cursor.getLongOrZero(name: String): Long { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) 0L else getLong(i) }
    private fun Cursor.getLongOrNull(name: String): Long? { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) null else getLong(i) }
    private fun Cursor.getIntOrZero(name: String): Int { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) 0 else getInt(i) }
    private fun Cursor.getDoubleOrNull(name: String): Double? { val i = getColumnIndex(name); return if (i < 0 || isNull(i)) null else getDouble(i) }

    /** ساخت ستون‌های جدول با نوع (کمکی برای فرمول‌ساز) */
    fun emptyTable(columns: List<TableColumn>) = TableData(columns = columns, rows = emptyList())
}
