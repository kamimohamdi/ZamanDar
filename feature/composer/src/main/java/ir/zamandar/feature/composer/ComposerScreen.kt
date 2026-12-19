package ir.zamandar.feature.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.GradientButton
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.TagChip
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.excel.FormulaEvaluator
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.ChecklistItem
import ir.zamandar.core.domain.model.EntryFormat
import ir.zamandar.core.domain.model.FieldType
import ir.zamandar.core.domain.model.Icons as AppIcons
import ir.zamandar.core.domain.model.Palette
import ir.zamandar.core.domain.model.Recurrence
import ir.zamandar.core.domain.model.TableColumn
import ir.zamandar.core.domain.model.Template

/**
 * شیت ساخت/ویرایش زمان‌دار:
 * بالای شیت پیش‌نمایش زنده کارت دیده می‌شود و پایین آن فرم قرار دارد.
 * نام، آیکون، رنگ و تاریخ همیشه باز هستند؛ بقیه بخش‌ها با سوییچ باز می‌شوند.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComposerSheet(
    state: ComposerState,
    onChange: (ComposerState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    templates: List<Template> = emptyList(),
    onPickTemplate: (Template) -> Unit = {},
    persianDigits: Boolean = true,
    onDelete: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            Box(Modifier.padding(vertical = 10.dp).size(width = 44.dp, height = 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)))
        }
    ) {
        ComposerContent(state, onChange, onSave, onDismiss, templates, onPickTemplate, persianDigits, onDelete)
    }
}

/** محتوای شیت به صورت مستقل تا در تست و پیش‌نمایش هم قابل استفاده باشد */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComposerContent(
    state: ComposerState,
    onChange: (ComposerState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    templates: List<Template> = emptyList(),
    onPickTemplate: (Template) -> Unit = {},
    persianDigits: Boolean = true,
    onDelete: (() -> Unit)? = null
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (state.isEditing) "ویرایش زمان‌دار" else "ساخت زمان‌دار جدید",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (state.isEditing && onDelete != null) {
                GlassIconButtonSmall(onClick = { showDeleteConfirm = true }, contentDescription = "حذف زمان‌دار") {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(6.dp))
            }
            GlassIconButtonSmall(onClick = onDismiss, contentDescription = "بستن") {
                Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))

        // پیش‌نمایش زنده — دقیقاً همان کارتی که در خانه دیده می‌شود
        LivePreview(state, persianDigits)
        Spacer(Modifier.height(14.dp))

        if (templates.isNotEmpty() && !state.isEditing) {
            SectionLabel("شروع از یک قالب")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                templates.forEach { t ->
                    val selected = t.id == state.templateId
                    GlassPill(selected = selected, tint = Color(EntryFormat.parseColor(t.colorHex)), onClick = { onPickTemplate(t) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ZamanIcons.forName(t.icon), contentDescription = null, tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(t.name, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // نام
        SectionLabel("نام زمان‌دار *")
        GlassField(
            value = state.title,
            onValueChange = { onChange(state.copy(title = it)) },
            placeholder = "مثلاً پرداخت اجاره خانه",
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))

        // آیکون
        SectionLabel("آیکون")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcons.choices.forEach { (name, _) ->
                val selected = state.icon == name
                val tint = Color(EntryFormat.parseColor(state.colorHex))
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (selected) tint else tint.copy(alpha = 0.10f))
                        .clickable { onChange(state.copy(icon = name)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(ZamanIcons.forName(name), contentDescription = null, tint = if (selected) Color.White else tint, modifier = Modifier.size(21.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // رنگ
        SectionLabel("رنگ")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Palette.colors.forEach { hex ->
                val c = Color(EntryFormat.parseColor(hex))
                val selected = state.colorHex.equals(hex, ignoreCase = true)
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(c)
                        .clickable { onChange(state.copy(colorHex = hex)) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) Icon(Icons.Filled.Check, contentDescription = "انتخاب‌شده", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // تاریخ
        SectionLabel("تاریخ *")
        DateSelector(
            epochDay = state.dateEpochDay,
            persianDigits = persianDigits,
            onPick = { onChange(state.copy(dateEpochDay = it)) },
            onOpenCalendar = { showCalendar = true }
        )
        Spacer(Modifier.height(14.dp))

        // سوییچ بخش‌های اختیاری
        SectionLabel("بخش‌های اختیاری")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionToggle("متن کوتاه", state.sections.shortText) { onChange(state.copy(sections = state.sections.copy(shortText = it))) }
            SectionToggle("متن بلند", state.sections.richText) { onChange(state.copy(sections = state.sections.copy(richText = it))) }
            SectionToggle("مبلغ", state.sections.amount) { onChange(state.copy(sections = state.sections.copy(amount = it))) }
            SectionToggle("چک‌لیست", state.sections.checklist) { onChange(state.copy(sections = state.sections.copy(checklist = it, table = if (it) false else state.sections.table))) }
            SectionToggle("جدول", state.sections.table) { onChange(state.copy(sections = state.sections.copy(table = it, checklist = if (it) false else state.sections.checklist))) }
            SectionToggle("پیوست", state.sections.attachments) { onChange(state.copy(sections = state.sections.copy(attachments = it))) }
            SectionToggle("یادآور", state.sections.reminder) { onChange(state.copy(sections = state.sections.copy(reminder = it))) }
            SectionToggle("برچسب", state.sections.tags) { onChange(state.copy(sections = state.sections.copy(tags = it))) }
            SectionToggle("سنجاق", state.pinned) { onChange(state.copy(pinned = it)) }
            SectionToggle("انجام‌شده", state.done) { onChange(state.copy(done = it)) }
        }
        Spacer(Modifier.height(6.dp))

        if (state.sections.shortText) {
            SectionLabel("متن کوتاه")
            GlassField(state.shortText, { onChange(state.copy(shortText = it)) }, "یک جمله کوتاه درباره این ثبت…")
            Spacer(Modifier.height(10.dp))
        }
        if (state.sections.richText) {
            SectionLabel("متن بلند")
            GlassField(state.richText, { onChange(state.copy(richText = it)) }, "جزئیات، توضیحات یا یادداشت بلند…", singleLine = false, minHeight = 100.dp)
            Spacer(Modifier.height(10.dp))
        }
        if (state.sections.amount) {
            SectionLabel("مبلغ")
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassField(
                    value = state.amountText,
                    onValueChange = { v -> onChange(state.copy(amountText = v.filter { it.isDigit() || it == '.' || it == ',' })) },
                    placeholder = "۰",
                    singleLine = true,
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                GlassField(
                    value = state.unit,
                    onValueChange = { onChange(state.copy(unit = it)) },
                    placeholder = "واحد",
                    singleLine = true,
                    modifier = Modifier.width(96.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        if (state.sections.checklist) {
            ChecklistEditor(state, onChange)
            Spacer(Modifier.height(10.dp))
        }
        if (state.sections.table) {
            TableEditor(state, onChange)
            Spacer(Modifier.height(10.dp))
        }
        if (state.sections.attachments) {
            AttachmentsEditor(state = state, onChange = onChange, persianDigits = persianDigits)
            Spacer(Modifier.height(10.dp))
        }
        if (state.sections.reminder) {
            ReminderEditor(state, onChange, persianDigits)
            Spacer(Modifier.height(10.dp))
        }
        if (state.sections.tags) {
            TagsEditor(state, onChange)
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(8.dp))
        GradientButton(
            text = if (state.isEditing) "ذخیره تغییرات" else "ذخیره زمان‌دار",
            modifier = Modifier.fillMaxWidth(),
            enabled = state.canSave,
            onClick = onSave,
            colors = listOf(Color(EntryFormat.parseColor(state.colorHex)), LocalGlassTokens.current.accent)
        )
        if (!state.canSave) {
            Spacer(Modifier.height(6.dp))
            Text(
                "برای ذخیره، نام زمان‌دار را وارد کن.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف زمان‌دار؟", fontWeight = FontWeight.Bold) },
            text = { Text("«${state.title}» برای همیشه حذف می‌شود و این کار برگشت‌پذیر نیست.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) {
                    Text("حذف", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("انصراف", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showCalendar) {
        JalaliDatePickerDialog(
            selectedEpochDay = state.dateEpochDay,
            persianDigits = persianDigits,
            onPick = { picked ->
                onChange(state.copy(dateEpochDay = picked))
                showCalendar = false
            },
            onDismiss = { showCalendar = false }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun GlassIconButtonSmall(onClick: () -> Unit, contentDescription: String, content: @Composable () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** فیلد شیشه‌ای ساده با BasicTextField */
@Composable
private fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minHeight: androidx.compose.ui.unit.Dp = 50.dp,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val tokens = LocalGlassTokens.current
    val bg = if (tokens.isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.65f)
    val border = if (tokens.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.9f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .heightIn(min = minHeight),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Right),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f))
                    inner()
                }
            }
        )
    }
}

@Composable
private fun SectionToggle(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (checked) tokens.accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
            .clickable { onChecked(!checked) }
            .padding(start = 12.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (checked) tokens.accent else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(4.dp))
        Switch(checked = checked, onCheckedChange = onChecked, modifier = Modifier.size(width = 36.dp, height = 24.dp))
    }
}

@Composable
private fun DateSelector(
    epochDay: Long,
    persianDigits: Boolean,
    onPick: (Long) -> Unit,
    onOpenCalendar: () -> Unit
) {
    val today = PersianCalendar.todayEpochDay()
    val (jy, jm, jd) = PersianCalendar.epochDayToJalali(epochDay)
    val gregorianText = Formatters.formatDate(epochDay, CalendarSystem.GREGORIAN, persianDigits)
    val weekday = PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(epochDay)]
    val tokens = LocalGlassTokens.current
    GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(12.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenCalendar)
                    .semantics { contentDescription = "انتخاب تاریخ از تقویم" }
                    .padding(4.dp)
            ) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(tokens.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.DateRange, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        Formatters.digits("$jd ${PersianCalendar.jalaliMonthName(jm)} $jy", persianDigits),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "$weekday · $gregorianText میلادی",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "انتخاب از تقویم",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 72.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("دیروز" to today - 1, "امروز" to today, "فردا" to today + 1).forEach { (label, day) ->
                    GlassPill(selected = epochDay == day, onClick = { onPick(day) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = if (epochDay == day) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

/* ----------------------------- پیش‌نمایش زنده ----------------------------- */

/** پیش‌نمایش زنده کارت در بالای شیت؛ با هر تغییر فوراً به‌روز می‌شود */
@Composable
fun LivePreview(state: ComposerState, persianDigits: Boolean) {
    val tint = Color(EntryFormat.parseColor(state.colorHex))
    val tokens = LocalGlassTokens.current
    val dateText = Formatters.relativeLabel(state.dateEpochDay, PersianCalendar.todayEpochDay(), persianDigits, CalendarSystem.JALALI)
    val unit = if (state.sections.amount) state.unit else ""
    val subtitle = buildList {
        if (state.sections.shortText && state.shortText.isNotBlank()) add(state.shortText)
        if (state.sections.amount) state.amount?.let { add(Formatters.formatMoney(it, unit, persianDigits)) }
        if (state.sections.checklist) state.checklist.count { it.text.isNotBlank() }.let { if (it > 0) add("${Formatters.digits(it.toString(), persianDigits)} مورد چک‌لیست") }
    }.joinToString(" · ")
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        tint = tint,
        alpha = 0.28f,
        borderColor = tint.copy(alpha = 0.35f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("پیش‌نمایش زنده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (state.pinned) TagChip("سنجاق", tint = tint)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Top) {
                IconBubble(icon = ZamanIcons.forName(state.icon), tint = tint, size = 46.dp, iconSize = 23.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = state.title.ifBlank { "نام زمان‌دار" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (state.title.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(dateText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (state.sections.reminder && state.reminderAtMillis != null) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Filled.Notifications, contentDescription = "یادآور", tint = tint, modifier = Modifier.size(13.dp))
                        }
                        if (state.sections.tags) state.tags.forEach { tag -> Spacer(Modifier.width(6.dp)); TagChip("#$tag", tint = tint) }
                        Spacer(Modifier.weight(1f))
                        if (state.done) Icon(Icons.Filled.Check, contentDescription = "انجام‌شده", tint = tint, modifier = Modifier.size(16.dp))
                    }
                }
            }
            if (state.sections.table && state.tableColumns.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                TablePreview(state, persianDigits)
            }
        }
    }
}

@Composable
private fun TablePreview(state: ComposerState, persianDigits: Boolean) {
    val columns = state.tableColumns
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        columns.forEachIndexed { ci, col ->
            Column(
                Modifier.clip(RoundedCornerShape(10.dp)).background(LocalGlassTokens.current.accent.copy(alpha = 0.08f)).padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(col.label.ifBlank { "ستون ${ci + 1}" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val first = state.tableRows.firstOrNull()?.getOrNull(ci).orEmpty()
                Text(if (first.isBlank()) "—" else first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/* ----------------------------- ویرایشگرها ----------------------------- */

@Composable
private fun ChecklistEditor(state: ComposerState, onChange: (ComposerState) -> Unit) {
    SectionLabel("چک‌لیست")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.checklist.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(24.dp).clip(CircleShape)
                        .background(if (item.done) LocalGlassTokens.current.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                        .clickable {
                            val next = state.checklist.toMutableList()
                            next[index] = item.copy(done = !item.done)
                            onChange(state.copy(checklist = next))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (item.done) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.width(8.dp))
                GlassField(
                    value = item.text,
                    onValueChange = { v ->
                        val next = state.checklist.toMutableList()
                        next[index] = item.copy(text = v)
                        onChange(state.copy(checklist = next))
                    },
                    placeholder = "آیتم ${index + 1}",
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).clickable {
                        onChange(state.copy(checklist = state.checklist.toMutableList().also { it.removeAt(index) }))
                    },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Delete, contentDescription = "حذف آیتم", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
            }
        }
        GlassPill(onClick = { onChange(state.copy(checklist = state.checklist + ChecklistItem(""))) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = LocalGlassTokens.current.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("افزودن آیتم", style = MaterialTheme.typography.labelMedium, color = LocalGlassTokens.current.accent)
            }
        }
    }
}

@Composable
private fun TagsEditor(state: ComposerState, onChange: (ComposerState) -> Unit) {
    SectionLabel("برچسب‌ها")
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlassField(
            value = "",
            onValueChange = { raw ->
                val parts = raw.split("،", ",", " ", "\n").map { it.trim().trimStart('#') }.filter { it.isNotEmpty() }
                if (parts.isNotEmpty()) onChange(state.copy(tags = (state.tags + parts).distinct()))
            },
            placeholder = "برچسب بنویس و با فاصله یا ویرگول جدا کن…",
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
    if (state.tags.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.tags.forEach { tag ->
                GlassPill(onClick = { onChange(state.copy(tags = state.tags - tag)) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("#$tag  ×", style = MaterialTheme.typography.labelSmall, color = LocalGlassTokens.current.accent)
                }
            }
        }
    }
}

@Composable
private fun ReminderEditor(state: ComposerState, onChange: (ComposerState) -> Unit, persianDigits: Boolean) {
    SectionLabel("یادآور")
    val millis = state.reminderAtMillis
    val zone = remember { java.time.ZoneId.systemDefault() }
    val moment = remember(millis) {
        java.time.Instant.ofEpochMilli(millis ?: System.currentTimeMillis()).atZone(zone)
    }
    val hour: Int = moment.hour
    val minute: Int = moment.minute
    fun setTime(h: Int, m: Int) {
        val base = java.time.Instant.ofEpochMilli(millis ?: System.currentTimeMillis()).atZone(zone)
        val next = base.withHour((h + 24) % 24).withMinute((m + 60) % 60).withSecond(0).withNano(0)
        onChange(state.copy(reminderAtMillis = next.toInstant().toEpochMilli()))
    }
    GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(12.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = LocalGlassTokens.current.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (millis == null) "هنوز زمانی انتخاب نشده — با تغییر ساعت، یادآور فعال می‌شود" else Formatters.formatTime(hour, minute, true, persianDigits),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            if (millis != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimeStepper(
                        label = "ساعت",
                        value = Formatters.digits("%02d".format(hour), persianDigits),
                        onMinus = { setTime(hour - 1, minute) },
                        onPlus = { setTime(hour + 1, minute) },
                        minusDescription = "یک ساعت کمتر",
                        plusDescription = "یک ساعت بیشتر"
                    )
                    TimeStepper(
                        label = "دقیقه",
                        value = Formatters.digits("%02d".format(minute), persianDigits),
                        onMinus = { setTime(hour, minute - 5) },
                        onPlus = { setTime(hour, minute + 5) },
                        minusDescription = "پنج دقیقه کمتر",
                        plusDescription = "پنج دقیقه بیشتر"
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Recurrence.entries.forEach { r ->
                        GlassPill(selected = state.recurrence == r, onClick = { onChange(state.copy(recurrence = r)) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(r.title, style = MaterialTheme.typography.labelSmall, color = if (state.recurrence == r) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            } else {
                GlassPill(
                    onClick = {
                        val base = java.time.Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone)
                        val next = base.plusHours(1).withMinute(0).withSecond(0).withNano(0)
                        onChange(state.copy(reminderAtMillis = next.toInstant().toEpochMilli()))
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                ) { Text("فعال‌سازی یادآور", style = MaterialTheme.typography.labelMedium, color = LocalGlassTokens.current.accent) }
            }
        }
    }
}

@Composable
private fun TimeStepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    minusDescription: String,
    plusDescription: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        StepArrow("−", minusDescription, onMinus)
        Text(
            value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 30.dp).padding(horizontal = 4.dp)
        )
        StepArrow("+", plusDescription, onPlus)
    }
}

@Composable
private fun StepArrow(label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(LocalGlassTokens.current.accent.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = LocalGlassTokens.current.accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
private fun TableEditor(state: ComposerState, onChange: (ComposerState) -> Unit) {
    SectionLabel("جدول")
    val cols = state.tableColumns
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (cols.isEmpty()) {
            Text("ستون‌ها را اضافه کن؛ می‌توانی متن یا عدد داشته باشی.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        cols.forEachIndexed { ci, col ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassPill(onClick = {
                    val next = cols.toMutableList()
                    val types = listOf(FieldType.TEXT, FieldType.NUMBER, FieldType.MONEY, FieldType.PERCENT)
                    next[ci] = col.copy(type = types[(types.indexOf(col.type).coerceAtLeast(0) + 1) % types.size])
                    onChange(state.copy(tableColumns = next))
                }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(col.type.title, style = MaterialTheme.typography.labelSmall, color = LocalGlassTokens.current.accent)
                }
                Spacer(Modifier.width(6.dp))
                GlassField(
                    value = col.label,
                    onValueChange = { v ->
                        val next = cols.toMutableList(); next[ci] = col.copy(label = v)
                        onChange(state.copy(tableColumns = next))
                    },
                    placeholder = "نام ستون ${ci + 1}",
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).clickable {
                        onChange(state.copy(tableColumns = cols.toMutableList().also { it.removeAt(ci) }, tableRows = state.tableRows.map { r -> r.toMutableList().also { it.removeAt(ci.coerceAtMost(it.lastIndex)) } }))
                    },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Delete, contentDescription = "حذف ستون", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPill(onClick = {
                val n = cols.size + 1
                onChange(state.copy(tableColumns = cols + TableColumn("ستون $n", FieldType.TEXT)))
            }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Add, contentDescription = null, tint = LocalGlassTokens.current.accent, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("افزودن ستون", style = MaterialTheme.typography.labelMedium, color = LocalGlassTokens.current.accent) }
            }
            if (cols.isNotEmpty()) {
                GlassPill(onClick = { onChange(state.copy(tableRows = state.tableRows + listOf(List(cols.size) { "" }))) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Add, contentDescription = null, tint = LocalGlassTokens.current.accent, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("افزودن ردیف", style = MaterialTheme.typography.labelMedium, color = LocalGlassTokens.current.accent) }
                }
            }
        }
        state.tableRows.forEachIndexed { ri, row ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                cols.forEachIndexed { ci, _ ->
                    GlassField(
                        value = row.getOrNull(ci).orEmpty(),
                        onValueChange = { v ->
                            val rows = state.tableRows.map { it.toMutableList() }
                            rows[ri][ci] = v
                            onChange(state.copy(tableRows = rows.map { it.toList() }))
                        },
                        placeholder = "—",
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).clickable {
                        onChange(state.copy(tableRows = state.tableRows.toMutableList().also { it.removeAt(ri) }))
                    },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Delete, contentDescription = "حذف ردیف", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp)) }
            }
        }
    }
}
