package ir.zamandar.core.data.db

import android.content.Context
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteOpenHelper

/**
 * پایگاه داده رمزنگاری‌شده با SQLCipher.
 * کلید رمزنگاری ۳۲ بایتی تصادفی است که در Android Keystore پیچیده و نگهداری می‌شود؛
 * خود کلید خام هرگز روی دیسک نمی‌نشیند. ساختار پایگاه داده نسخه‌بندی‌شده است.
 */
object ZamanDarDatabase {
    const val DB_NAME = "zamandar.db"
    const val DB_VERSION = 7

    private var helper: Helper? = null

    private class Helper(
        context: Context,
        passphrase: ByteArray
    ) : SQLiteOpenHelper(context, DB_NAME, passphrase, null, DB_VERSION, 1, null, null, false) {
        override fun onConfigure(db: SQLiteDatabase) {
            super.onConfigure(db)
            db.setForeignKeyConstraintsEnabled(true)
        }

        override fun onCreate(db: SQLiteDatabase) {
            createOrMigrate(db)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            createOrMigrate(db)
        }
    }

    /** بارگذاری کتابخانه بومی SQLCipher (اگر بارگذاری خودکار انجام نشده باشد) */
    fun initLibrary() {
        try { System.loadLibrary("sqlcipher") } catch (_: Throwable) { /* کتابخانه معمولاً خودکار بارگذاری می‌شود */ }
    }

    /**
     * باز کردن یا ساخت پایگاه داده با کلید ۳۲ بایتی مشتق‌شده از Keystore.
     * @param passphrase کلید تصادفی پایگاه داده (از SecureKeyStore)
     */
    @Synchronized
    fun get(context: Context, passphrase: ByteArray): SQLiteDatabase {
        val existing = helper
        if (existing != null) return existing.writableDatabase
        initLibrary()
        val h = Helper(context.applicationContext, passphrase)
        helper = h
        return h.writableDatabase
    }

    @Synchronized
    fun close() {
        try { helper?.close() } catch (_: Throwable) { }
        helper = null
    }

    private fun createOrMigrate(db: SQLiteDatabase) {
        db.rawExecSQL("CREATE TABLE IF NOT EXISTS entries (id TEXT PRIMARY KEY, templateId TEXT, title TEXT NOT NULL, icon TEXT, colorHex TEXT, dateEpochDay INTEGER NOT NULL, createdMillis INTEGER, updatedMillis INTEGER, shortText TEXT, richText TEXT, amount REAL, unit TEXT, listMode TEXT, checklist TEXT, tableData TEXT, tags TEXT, collection TEXT, attachments TEXT, linkedEntryId TEXT, reminderAtMillis INTEGER, recurrence TEXT, reminderDone INTEGER DEFAULT 0, pinned INTEGER DEFAULT 0, done INTEGER DEFAULT 0, fields TEXT, searchText TEXT)")
        db.rawExecSQL("CREATE INDEX IF NOT EXISTS idx_entries_date ON entries(dateEpochDay)")
        db.rawExecSQL("CREATE INDEX IF NOT EXISTS idx_entries_template ON entries(templateId)")
        db.rawExecSQL("CREATE INDEX IF NOT EXISTS idx_entries_reminder ON entries(reminderAtMillis)")
        db.rawExecSQL("CREATE TABLE IF NOT EXISTS templates (id TEXT PRIMARY KEY, name TEXT NOT NULL, icon TEXT, colorHex TEXT, description TEXT, fields TEXT, isBuiltIn INTEGER DEFAULT 0, sortOrder INTEGER DEFAULT 0, kind TEXT DEFAULT 'ledger', folder TEXT DEFAULT '')")
        // نسخه ۶: نوع سند (دفتر دلخواه / وام هوشمند) و پوشه‌بندی اسناد؛ روی پایگاه داده قدیمی هم بی‌خطر افزوده می‌شود.
        ensureColumn(db, "templates", "kind", "TEXT DEFAULT 'ledger'")
        ensureColumn(db, "templates", "folder", "TEXT DEFAULT ''")
        db.rawExecSQL("CREATE TABLE IF NOT EXISTS vault_items (id TEXT PRIMARY KEY, title TEXT NOT NULL, username TEXT, passwordEnc TEXT, url TEXT, notes TEXT, category TEXT, favorite INTEGER DEFAULT 0, createdMillis INTEGER, updatedMillis INTEGER, mediaEnc TEXT NOT NULL DEFAULT '')")
        // نسخه ۵: ستون mediaEnc برای فهرست رمزنگاری‌شده عکس‌ها و فیلم‌های گاوصندوق.
        // روی پایگاه داده‌های قدیمی که جدولشان بدون این ستون ساخته شده، یک‌بار و به‌صورت idempotent اضافه می‌شود.
        ensureColumn(db, "vault_items", "mediaEnc", "TEXT NOT NULL DEFAULT ''")
        db.rawExecSQL("CREATE TABLE IF NOT EXISTS meta (key TEXT PRIMARY KEY, value TEXT)")
        db.rawExecSQL("CREATE TABLE IF NOT EXISTS attachments (id TEXT PRIMARY KEY, entryId TEXT, name TEXT, storedPath TEXT, mime TEXT, kind TEXT, createdMillis INTEGER)")
        db.rawExecSQL("CREATE TABLE IF NOT EXISTS reminder_events (id INTEGER PRIMARY KEY AUTOINCREMENT, entryId TEXT, triggerAtMillis INTEGER, firedAtMillis INTEGER)")
        // نسخه ۷: هوای ثبت‌شدهٔ هر روز (JSON) در همان پایگاه داده رمزنگاری‌شده؛ روی نصب‌های قبلی هم idempotent ساخته می‌شود.
        db.rawExecSQL("CREATE TABLE IF NOT EXISTS weather_days (epochDay INTEGER PRIMARY KEY, json TEXT NOT NULL, updatedAtMillis INTEGER NOT NULL DEFAULT 0)")
    }

    /**
     * افزودن idempotent یک ستون در صورت نبودنش (برای ارتقای پایگاه داده‌های نصب‌شده قبلی).
     * خطای «ستون تکراری» یا هر خطای دیگر نادیده گرفته می‌شود تا باز شدن پایگاه داده هرگز نشکند.
     */
    private fun ensureColumn(db: SQLiteDatabase, table: String, column: String, definition: String) {
        var exists = false
        runCatching {
            db.rawQuery("PRAGMA table_info($table)", null).use { c ->
                val nameIdx = c.getColumnIndex("name")
                while (c.moveToNext()) {
                    if (nameIdx >= 0 && c.getString(nameIdx) == column) { exists = true; break }
                }
            }
        }
        if (exists) return
        runCatching { db.rawExecSQL("ALTER TABLE $table ADD COLUMN $column $definition") }
    }
}
