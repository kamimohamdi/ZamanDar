package ir.zamandar.core.domain.model

import kotlinx.serialization.Serializable

/* ------------------------------ سیستم تقویم ------------------------------ */

@Serializable
enum class CalendarSystem { JALALI, GREGORIAN }

/* ------------------------------ انواع فیلد ------------------------------ */

/** نوع فیلدهای قابل استفاده در قالب‌های سفارشی و ستون‌های جدول */
@Serializable
enum class FieldType(val title: String) {
    TEXT("متن کوتاه"),
    LONG_TEXT("متن بلند"),
    NUMBER("عدد"),
    MONEY("مبلغ"),
    PERCENT("درصد"),
    DATE("تاریخ"),
    BOOLEAN("بله / خیر"),
    SELECT("انتخاب از فهرست"),
    FORMULA("فرمول ساده")
}

/** تعریف یک فیلد در قالب */
@Serializable
data class FieldDef(
    val id: String,
    val label: String,
    val type: FieldType = FieldType.TEXT,
    val unit: String = "",
    val options: List<String> = emptyList(),
    val formula: String = "",
    val required: Boolean = false,
    val hint: String = ""
)

/** مقدار ثبت‌شده برای یک فیلد — همه مقادیر به صورت رشته ذخیره می‌شوند و نوعشان از تعریف فیلد می‌آید */
@Serializable
data class FieldValue(val fieldId: String, val raw: String)

/* ------------------------------ قالب / دفتر ------------------------------ */

/**
 * قالب قابل استفاده مجدد؛ یک بار ساخته می‌شود و ده‌ها «زمان‌دار» تاریخ‌دار در آن ثبت می‌شود.
 * قالب‌های آماده (دفاتر) هم از همین ساختار استفاده می‌کنند تا موتور مشترک باشد.
 */
@Serializable
data class Template(
    val id: String,
    val name: String,
    val icon: String = "notebook",
    val colorHex: String = "#6C5CE7",
    val description: String = "",
    val fields: List<FieldDef> = emptyList(),
    val isBuiltIn: Boolean = false,
    val sortOrder: Int = 0,
    /** نوع سند: "ledger" دفتر دلخواه، "loan" سند وام هوشمند */
    val kind: String = "ledger",
    /** نام پوشه/دسته‌بندی سند؛ خالی یعنی بدون پوشه */
    val folder: String = ""
)

/* ------------------------------ زمان‌دار ------------------------------ */

@Serializable
enum class Recurrence(val title: String) {
    NONE("بدون تکرار"), DAILY("روزانه"), WEEKLY("هفتگی"), MONTHLY("ماهانه"), YEARLY("سالانه")
}

@Serializable
data class ChecklistItem(val text: String, val done: Boolean = false)

@Serializable
data class TableColumn(
    val label: String,
    val type: FieldType = FieldType.TEXT,
    val unit: String = "",
    val formula: String = "",
    val options: List<String> = emptyList()
)

/** جدول اکسل‌مانند داخل یک زمان‌دار: ستون‌های نوع‌دار و ردیف‌ها */
@Serializable
data class TableData(
    val columns: List<TableColumn> = emptyList(),
    val rows: List<List<String>> = emptyList()
)

@Serializable
enum class ListMode { NONE, CHECKLIST, TABLE }

@Serializable
data class Attachment(
    val name: String,
    val storedPath: String,
    val mime: String,
    val kind: String // image | video | file
)

/**
 * قلب برنامه: یک «زمان‌دار» = یک ثبت تاریخ‌دار قابل استفاده مجدد.
 * فقط نام، آیکون، رنگ و تاریخ اجباری‌اند؛ باقی بخش‌ها اختیاری‌اند.
 */
@Serializable
data class Entry(
    val id: String,
    val templateId: String? = null,
    val title: String,
    val icon: String = "note",
    val colorHex: String = "#6C5CE7",
    val dateEpochDay: Long,
    val createdMillis: Long = 0,
    val updatedMillis: Long = 0,
    val shortText: String = "",
    val richText: String = "",
    val amount: Double? = null,
    val unit: String = "",
    val listMode: ListMode = ListMode.NONE,
    val checklist: List<ChecklistItem> = emptyList(),
    val table: TableData = TableData(),
    val tags: List<String> = emptyList(),
    val category: String = "",
    val attachments: List<Attachment> = emptyList(),
    val linkedEntryId: String? = null,
    val reminderAtMillis: Long? = null,
    val recurrence: Recurrence = Recurrence.NONE,
    val reminderDone: Boolean = false,
    val pinned: Boolean = false,
    val done: Boolean = false,
    val fields: List<FieldValue> = emptyList()
) {
    /** متن قابل جست‌وجو شامل متن‌ها، برچسب‌ها، دسته و مقادیر فیلدها */
    fun searchableText(): String = buildString {
        append(title).append(' ').append(shortText).append(' ').append(richText).append(' ')
        append(tags.joinToString(" ")).append(' ').append(category).append(' ')
        append(fields.joinToString(" ") { it.raw }).append(' ')
        append(checklist.joinToString(" ") { it.text })
    }
}

/* ------------------------------ گاوصندوق ------------------------------ */

@Serializable
data class VaultItem(
    val id: String,
    val title: String,
    val username: String = "",
    val password: String = "", // فقط در حافظه؛ در پایگاه داده رمزنگاری‌شده ذخیره می‌شود
    val url: String = "",
    val notes: String = "",
    val category: String = "عمومی", // دسته «بحرانی» برای رمزهای بانکی
    val favorite: Boolean = false,
    val createdMillis: Long = 0,
    val updatedMillis: Long = 0,
    /**
     * عکس‌ها و فیلم‌های پیوست این مورد.
     * خود فایل‌ها در حافظه خصوصی برنامه (filesDir/vault) می‌مانند و فقط فهرست و نامشان
     * به‌صورت رمزنگاری‌شده در ستون mediaEnc پایگاه داده ذخیره می‌شود.
     */
    val media: List<Attachment> = emptyList()
)

/* ------------------------------ تنظیمات ------------------------------ */

@Serializable
enum class ThemeMode(val title: String) { SYSTEM("هماهنگ با سیستم"), LIGHT("روشن"), DARK("تیره") }

@Serializable
enum class GlassQuality(val title: String, val description: String) {
    FULL("کامل", "سطوح مات و یکدست برای خوانایی بالا"),
    BALANCED("متعادل", "ظاهر پیش‌فرض تیره و آرام با تضاد کافی"),
    LIGHT("سبک", "کمترین تزئین بصری و تمرکز روی محتوا")
}

@Serializable
enum class AppLanguage(val title: String) { FA("فارسی"), EN("English") }

/**
 * همه تنظیمات ظاهری و رفتاری. مقادیر پیش‌فرض همان چیزی است که کاربر تأیید کرده است:
 * فارسی RTL، تقویم شمسی، فونت وزیرمتن، شیشه متعادل.
 */
@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentArgb: Long = 0xFF6C5CE7,
    val tintArgb: Long = 0xFFFFFFFF,
    val glassAlpha: Float = 0.55f,
    val backgroundStyle: Int = 0, // 0: بنفش-آبی، 1: غروب، 2: اقیانوس، 3: سبز زمرد
    val cornerRadiusDp: Float = 28f,
    val spacingScale: Float = 1f,
    val iconSizeDp: Float = 24f,
    val fontScale: Float = 1f,
    val navHeightDp: Float = 68f,
    val hapticEnabled: Boolean = true,
    val animationSpeed: Float = 1f,
    val glassQuality: GlassQuality = GlassQuality.BALANCED,
    val reduceMotion: Boolean = false,
    val reduceTransparency: Boolean = false,
    val showPersianDigits: Boolean = true,
    val persianFont: String = "وزیرمتن",
    val latinFont: String = "Inter",
    val calendarSystem: CalendarSystem = CalendarSystem.JALALI,
    val timeFormat24h: Boolean = true,
    val language: AppLanguage = AppLanguage.FA,
    val firstRunCompleted: Boolean = false,
    val autoBackup: Boolean = false,
    val autoBackupFolderUri: String = "",
    val driveBackupEnabled: Boolean = false,
    /* ---------- شخصی‌سازی اعلان‌ها (همه با پیش‌فرض سازگار با نسخه‌های قبل) ---------- */
    /** نمایش اعلان دائمی «امروز» در نوار اعلان‌ها */
    val todayEnabled: Boolean = true,
    /** میزان جزئیات اعلان دائمی امروز */
    val todayStyle: TodayStyle = TodayStyle.FULL,
    val todayShowGregorian: Boolean = true,
    val todayShowOccasions: Boolean = true,
    val todayShowReminders: Boolean = true,
    /** نمایش نشان دایره‌ای تاریخ روز در نوار وضعیت کنار ساعت */
    val todayStatusDate: Boolean = true,
    /** صدای اعلان یادآور */
    val reminderSound: Boolean = true,
    /** لرزش اعلان یادآور */
    val reminderVibration: Boolean = true,
    /** نمایش اعلان یادآور به‌صورت بنر/peek در بالای صفحه */
    val reminderHeadsUp: Boolean = true,
    /** نمایش اعلان یادآور روی صفحه قفل */
    val reminderLockScreen: Boolean = true,
    /** نمایش عنوان یادآور در اعلان؛ اگر خاموش باشد متن خصوصی نمایش داده می‌شود */
    val reminderShowPreview: Boolean = true,
    /** مدت تعویق یادآور (دقیقه) */
    val snoozeMinutes: Int = 10,
    /** نام شهر انتخاب‌شده برای محاسبهٔ اوقات شرعی (خالی = تهران) */
    val prayerCity: String = ""
)

/** سبک نمایش اعلان دائمی امروز */
@Serializable
enum class TodayStyle(val title: String, val titleEn: String) {
    FULL("کامل (تاریخ، مناسبت و یادآورها)", "Full (date, occasions & reminders)"),
    COMPACT("خلاصه (تاریخ و مناسبت‌ها)", "Compact (date & occasions)"),
    DATE_ONLY("فقط تاریخ", "Date only")
}

/* ------------------------------ یادآور / اعلان ------------------------------ */

@Serializable
data class ReminderEvent(
    val entryId: String,
    val title: String,
    val triggerAtMillis: Long,
    val recurrence: Recurrence
)

/* ------------------------------ پشتیبان ------------------------------ */

/**
 * یک فایل دودویی (عکس/ویدیو/سند پیوست یا رسانهٔ گاوصندوق) داخل بستهٔ پشتیبان.
 * [originalPath] مسیر ذخیره‌شده در دادهٔ اصلی است تا هنگام بازیابی پیوست‌ها به فایل تازه وصل شوند.
 */
@Serializable
data class BackupFile(
    val originalPath: String,
    val name: String = "",
    val mime: String = "",
    val dataBase64: String = ""
)

@Serializable
data class BackupPayload(
    val formatVersion: Int = 1,
    val exportedAtMillis: Long = 0,
    val entries: List<Entry> = emptyList(),
    val templates: List<Template> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val vaultItemsEncrypted: String = "", // برای سازگاری با نسخه‌های قبلی؛ اقلام گاوصندوق در [vaultItems] هستند
    /** فایل‌های پیوست زمان‌دارها؛ کل بسته با رمز کاربر (AES-GCM) رمزنگاری می‌شود */
    val attachmentFiles: List<BackupFile> = emptyList(),
    /** اقلام گاوصندوق (شامل رمزها) که همراه کل بسته با رمز پشتیبان رمزنگاری می‌شوند */
    val vaultItems: List<VaultItem> = emptyList(),
    /** فایل‌های رسانهٔ گاوصندوق */
    val vaultFiles: List<BackupFile> = emptyList(),
    /** هوای روزهای ثبت‌شده؛ در پشتیبان‌های قدیمی وجود ندارد و خالی خوانده می‌شود */
    val weatherDays: List<WeatherRecord> = emptyList()
)
