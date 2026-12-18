package ir.zamandar.feature.composer

import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.model.Attachment
import ir.zamandar.core.domain.model.ChecklistItem
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.FieldValue
import ir.zamandar.core.domain.model.ListMode
import ir.zamandar.core.domain.model.Recurrence
import ir.zamandar.core.domain.model.TableColumn
import ir.zamandar.core.domain.model.TableData
import ir.zamandar.core.domain.model.Template
import java.util.UUID

/** کدام بخش‌های اختیاری در شیت باز است */
data class ComposerSections(
    val shortText: Boolean = false,
    val richText: Boolean = false,
    val amount: Boolean = false,
    val checklist: Boolean = false,
    val table: Boolean = false,
    val attachments: Boolean = false,
    val reminder: Boolean = false,
    val tags: Boolean = false,
    val link: Boolean = false
)

/**
 * وضعیت کامل شیت ساخت/ویرایش زمان‌دار.
 * فقط نام، آیکون، رنگ و تاریخ اجباری‌اند؛ بقیه با سوییچ باز می‌شوند.
 */
data class ComposerState(
    val id: String = UUID.randomUUID().toString(),
    val templateId: String? = null,
    val title: String = "",
    val icon: String = "note",
    val colorHex: String = "#6C5CE7",
    val dateEpochDay: Long = PersianCalendar.todayEpochDay(),
    val shortText: String = "",
    val richText: String = "",
    val amountText: String = "",
    val unit: String = "تومان",
    val checklist: List<ChecklistItem> = emptyList(),
    val tableColumns: List<TableColumn> = emptyList(),
    val tableRows: List<List<String>> = emptyList(),
    val tags: List<String> = emptyList(),
    val category: String = "",
    val attachments: List<Attachment> = emptyList(),
    val linkedEntryId: String? = null,
    val reminderAtMillis: Long? = null,
    val recurrence: Recurrence = Recurrence.NONE,
    val pinned: Boolean = false,
    val done: Boolean = false,
    val fields: List<FieldValue> = emptyList(),
    val sections: ComposerSections = ComposerSections(),
    val createdMillis: Long = 0,
    val isEditing: Boolean = false
) {
    /** فقط وقتی نام وارد شده باشد ذخیره ممکن است */
    val canSave: Boolean get() = title.isNotBlank()

    val amount: Double? get() = amountText.replace(",", "").replace("٬", "").toDoubleOrNull()

    val listMode: ListMode
        get() = when {
            sections.table && tableColumns.isNotEmpty() -> ListMode.TABLE
            sections.checklist && checklist.isNotEmpty() -> ListMode.CHECKLIST
            else -> ListMode.NONE
        }

    /** تبدیل وضعیت شیت به مدل دامنه برای ذخیره */
    fun toEntry(): Entry = Entry(
        id = id,
        templateId = templateId,
        title = title.trim(),
        icon = icon,
        colorHex = colorHex,
        dateEpochDay = dateEpochDay,
        createdMillis = createdMillis,
        shortText = if (sections.shortText) shortText.trim() else "",
        richText = if (sections.richText) richText else "",
        amount = if (sections.amount) amount else null,
        unit = if (sections.amount) unit.trim() else "",
        listMode = listMode,
        checklist = if (sections.checklist) checklist.filter { it.text.isNotBlank() } else emptyList(),
        table = if (sections.table) TableData(columns = tableColumns, rows = tableRows) else TableData(),
        tags = if (sections.tags) tags else emptyList(),
        category = category.trim(),
        attachments = if (sections.attachments) attachments else emptyList(),
        linkedEntryId = if (sections.link) linkedEntryId else null,
        reminderAtMillis = if (sections.reminder) reminderAtMillis else null,
        recurrence = if (sections.reminder) recurrence else Recurrence.NONE,
        pinned = pinned,
        done = done,
        fields = fields
    )

    companion object {
        /** ساخت وضعیت از یک زمان‌دار موجود برای ویرایش */
        fun from(entry: Entry): ComposerState = ComposerState(
            id = entry.id,
            templateId = entry.templateId,
            title = entry.title,
            icon = entry.icon,
            colorHex = entry.colorHex,
            dateEpochDay = entry.dateEpochDay,
            shortText = entry.shortText,
            richText = entry.richText,
            amountText = entry.amount?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "",
            unit = entry.unit,
            checklist = entry.checklist,
            tableColumns = entry.table.columns,
            tableRows = entry.table.rows,
            tags = entry.tags,
            category = entry.category,
            attachments = entry.attachments,
            linkedEntryId = entry.linkedEntryId,
            reminderAtMillis = entry.reminderAtMillis,
            recurrence = entry.recurrence,
            pinned = entry.pinned,
            done = entry.done,
            fields = entry.fields,
            sections = ComposerSections(
                shortText = entry.shortText.isNotBlank(),
                richText = entry.richText.isNotBlank(),
                amount = entry.amount != null,
                checklist = entry.listMode == ListMode.CHECKLIST,
                table = entry.listMode == ListMode.TABLE,
                attachments = entry.attachments.isNotEmpty(),
                reminder = entry.reminderAtMillis != null,
                tags = entry.tags.isNotEmpty(),
                link = entry.linkedEntryId != null
            ),
            createdMillis = entry.createdMillis,
            isEditing = true
        )

        /** ساخت وضعیت خالی با پیش‌فرض یک قالب دفتر */
        fun forTemplate(template: Template): ComposerState = ComposerState(
            templateId = template.id,
            icon = template.icon,
            colorHex = template.colorHex,
            category = template.name,
            sections = ComposerSections(amount = template.fields.any { it.id == "amount" })
        )
    }
}
