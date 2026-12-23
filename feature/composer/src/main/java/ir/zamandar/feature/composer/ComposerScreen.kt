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
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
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
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val androidContext = androidx.compose.ui.platform.LocalContext.current
    var imeOpen by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(androidContext) {
        val view = android.view.View(androidContext)
        val listener = object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                val r = android.graphics.Rect()
                view.getWindowVisibleDisplayFrame(r)
                val metrics = androidContext.resources.displayMetrics
                val hidden = metrics.heightPixels - r.bottom
                val navBar = metrics.density * 48f
                imeOpen = hidden > navBar + metrics.density * 80f
            }
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    // با باز شدن کیبورد، پیش‌نمایش و بخش‌های بالایی جمع می‌شوند تا فیلدهای پایین جا داشته باشند
    val compactTop = imeOpen
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) },
        dragHandle = {
            Box(Modifier.padding(vertical = 8.dp).size(width = 44.dp, height = 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
        }
    ) {
        ComposerContent(state, onChange, onSave, onDismiss, templates, onPickTemplate, persianDigits, onDelete, compactTop = compactTop)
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
    onDelete: (() -> Unit)? = null,
    compactTop: Boolean = false
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        if (compactTop) {
            // نوار باریک هنگام باز بودن کیبورد: عنوان + دکمه ذخیره همیشه در دسترس
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Text(
                    text = if (state.isEditing) "ویرایش زمان‌دار" else "زمان‌دار جدید",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                GradientButton(
                    text = "ذخیره",
                    enabled = state.canSave,
                    onClick = onSave,
                    colors = listOf(Color(EntryFormat.parseColor(state.colorHex)), LocalGlassTokens.current.accent)
                )
                Spacer(Modifier.width(6.dp))
                GlassIconButtonSmall(onClick = {
                    focusManager.clearFocus(force = true)
                    onDismiss()
                }, contentDescription = "بستن") {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        } else {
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
                val dark = LocalGlassTokens.current.isDark
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (selected) tint else tintedSurface(tint, dark, 1.4f))
                        .clickable { onChange(state.copy(icon = name)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(ZamanIcons.forName(name), contentDescription = null, tint = if (selected) Color.White else readableTint(tint, dark), modifier = Modifier.size(21.dp))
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

        // بخش‌های اختیاری — گرید دوستونه منظم با کارت‌های هم‌اندازه
        val optionalCards: List<OptionalSection> = listOf(
            OptionalSection("متن کوتاه", ZamanIcons.Notebook, state.sections.shortText) { onChange(state.copy(sections = state.sections.copy(shortText = it))) },
            OptionalSection("متن بلند", ZamanIcons.Pencil, state.sections.richText) { onChange(state.copy(sections = state.sections.copy(richText = it))) },
            OptionalSection("مبلغ", ZamanIcons.Coins, state.sections.amount) { onChange(state.copy(sections = state.sections.copy(amount = it))) },
            OptionalSection("چک‌لیست", ZamanIcons.Checklist, state.sections.checklist) { onChange(state.copy(sections = state.sections.copy(checklist = it, table = if (it) false else state.sections.table))) },
            OptionalSection("جدول", ZamanIcons.Table, state.sections.table) { onChange(state.copy(sections = state.sections.copy(table = it, checklist = if (it) false else state.sections.checklist))) },
            OptionalSection("پیوست", ZamanIcons.Paperclip, state.sections.attachments) { onChange(state.copy(sections = state.sections.copy(attachments = it))) },
            OptionalSection("یادآور", ZamanIcons.Clock, state.sections.reminder) { onChange(state.copy(sections = state.sections.copy(reminder = it))) },
            OptionalSection("برچسب", ZamanIcons.Sparkle, state.sections.tags) { onChange(state.copy(sections = state.sections.copy(tags = it))) },
            OptionalSection("سنجاق", ZamanIcons.Pin, state.pinned) { onChange(state.copy(pinned = it)) },
            OptionalSection("انجام‌شده", ZamanIcons.Shield, state.done) { onChange(state.copy(done = it)) }
        )
        OptionalSectionTitle(active = optionalCards.count { it.checked })
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            optionalCards.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { card ->
                        OptionalSectionCard(card, Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(10.dp))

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
            .background(MaterialTheme.colorScheme.surfaceVariant)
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
    val bg = MaterialTheme.colorScheme.surfaceVariant
    val border = MaterialTheme.colorScheme.outline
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
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    inner()
                }
            }
        )
    }
}

/** مدل یک ردیف اختیاری برای ساخت کارت‌های هم‌اندازه در گرید دوستونه */
private data class OptionalSection(
    val title: String,
    val icon: ImageVector,
    val checked: Boolean,
    val onChecked: (Boolean) -> Unit
)

@Composable
private fun OptionalSectionTitle(active: Int) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "بخش‌های اختیاری",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.weight(1f))
        TagChip(
            text = if (active == 0) "همه خاموش" else "${Formatters.digits(active.toString(), true)} بخش فعال",
            tint = LocalGlassTokens.current.accent
        )
    }
}

@Composable
private fun OptionalSectionCard(item: OptionalSection, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    val accent = tokens.accent
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (item.checked) tintedSurface(accent, tokens.isDark, 1.8f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { item.onChecked(!item.checked) }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (item.checked) tintedSurface(accent, tokens.isDark, 1.5f) else MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = if (item.checked) readableTint(accent, tokens.isDark) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium,
                color = if (item.checked) readableTint(accent, tokens.isDark) else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (item.checked) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(2.dp))
            Switch(
                checked = item.checked,
                onCheckedChange = item.onChecked,
                modifier = Modifier.height(30.dp),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent,
                    checkedBorderColor = accent,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
        }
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
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(tintedSurface(tokens.accent, tokens.isDark, 1.8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.DateRange, contentDescription = null, tint = readableTint(tokens.accent, tokens.isDark), modifier = Modifier.size(20.dp))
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
                    color = readableTint(tokens.accent, tokens.isDark),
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
        borderColor = readableTint(tint, tokens.isDark),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("پیش‌نمایش زنده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (state.pinned) TagChip("سنجاق", tint = readableTint(tint, tokens.isDark))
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
                        color = if (state.title.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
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
                            Icon(Icons.Filled.Notifications, contentDescription = "یادآور", tint = readableTint(tint, tokens.isDark), modifier = Modifier.size(13.dp))
                        }
                        if (state.sections.tags) state.tags.forEach { tag -> Spacer(Modifier.width(6.dp)); TagChip("#$tag", tint = readableTint(tint, tokens.isDark)) }
                        Spacer(Modifier.weight(1f))
                        if (state.done) Icon(Icons.Filled.Check, contentDescription = "انجام‌شده", tint = readableTint(tint, tokens.isDark), modifier = Modifier.size(16.dp))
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
                Modifier.clip(RoundedCornerShape(10.dp)).background(tintedSurface(LocalGlassTokens.current.accent, LocalGlassTokens.current.isDark, 1.0f)).padding(horizontal = 8.dp, vertical = 5.dp)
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
                        .background(if (item.done) LocalGlassTokens.current.accent else MaterialTheme.colorScheme.outline)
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
    // ورودی محلی؛ برچسب فقط با Enter، ویرگول یا دکمه «افزودن» ثبت می‌شود تا هر کاراکتر جدا نشود.
    var draft by rememberSaveable { mutableStateOf("") }
    fun commit(raw: String) {
        val parts = raw.split("،", ",", " ", "\n").map { it.trim().trimStart('#') }.filter { it.isNotEmpty() }
        if (parts.isNotEmpty()) onChange(state.copy(tags = (state.tags + parts).distinct()))
        draft = ""
    }
    SectionLabel("برچسب‌ها")
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlassField(
            value = draft,
            onValueChange = { raw ->
                if (raw.any { it == '،' || it == ',' || it == '\n' }) commit(raw) else draft = raw
            },
            placeholder = "برچسب بنویس؛ Enter یا ویرگول برای افزودن…",
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        GlassPill(
            onClick = { if (draft.isNotBlank()) commit(draft) },
            tint = LocalGlassTokens.current.accent,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text("افزودن", style = MaterialTheme.typography.labelMedium, color = LocalGlassTokens.current.accent)
        }
    }
    if (state.tags.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.tags.forEach { tag ->
                GlassPill(onClick = { onChange(state.copy(tags = state.tags - tag)) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("#$tag  ×", style = MaterialTheme.typography.labelSmall, color = LocalGlassTokens.current.accent)
                }
            }
        }
    }
}

/**
 * ویرایشگر یادآور (بازطراحی‌شده):
 * تاریخِ یادآور از تاریخِ خودِ زمان‌دار گرفته می‌شود؛ اگر زمان‌دار برای روزهای آینده باشد،
 * زنگ دقیقاً روی همان روزِ آینده کوک می‌شود (نه امروز). ساعت و دقیقه با شبکهٔ چیپ‌های
 * خوانا انتخاب می‌شوند و خلاصهٔ «چه روزی، چه ساعتی» همیشه بالای کارت دیده می‌شود.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderEditor(state: ComposerState, onChange: (ComposerState) -> Unit, persianDigits: Boolean) {
    SectionLabel("یادآور")
    val tokens = LocalGlassTokens.current
    val accent = tokens.accent
    val readableAccent = readableTint(accent, tokens.isDark)
    val millis = state.reminderAtMillis
    val zone = remember { java.time.ZoneId.systemDefault() }
    val now = remember(millis, state.dateEpochDay) { java.time.ZonedDateTime.now(zone) }
    val today = now.toLocalDate()
    val entryDate = remember(state.dateEpochDay) { java.time.LocalDate.ofEpochDay(state.dateEpochDay) }
    // تاریخ مبنای یادآور: اگر زنگی تنظیم شده باشد، روزِ همان زنگ؛ وگرنه روز ثبت (اگر گذشته باشد، امروز)
    val baseDate: java.time.LocalDate = remember(millis, entryDate, today) {
        when {
            millis != null -> java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().let { d -> if (d.isBefore(today)) today else d }
            entryDate.isBefore(today) -> today
            else -> entryDate
        }
    }
    val moment = remember(millis, baseDate) {
        millis?.let { java.time.Instant.ofEpochMilli(it).atZone(zone) } ?: baseDate.atTime(9, 0).atZone(zone)
    }
    val hour: Int = moment.hour
    val minute: Int = moment.minute
    var use24 by remember { mutableStateOf(true) }
    var movedNote by remember { mutableStateOf(false) }
    fun at(date: java.time.LocalDate, h: Int, m: Int): java.time.ZonedDateTime =
        date.atTime(h, m).atZone(zone).withSecond(0).withNano(0)
    fun commit(date: java.time.LocalDate, h: Int, m: Int) {
        var candidate = at(date, h, m)
        var moved = false
        // ساعت گذشته برای امروز: به همان ساعت در فردا منتقل می‌شود و به کاربر اطلاع داده می‌شود
        while (!candidate.isAfter(java.time.ZonedDateTime.now(zone))) {
            candidate = candidate.plusDays(1)
            moved = true
        }
        movedNote = moved
        onChange(state.copy(reminderAtMillis = candidate.toInstant().toEpochMilli()))
    }
    fun setTime(h: Int, m: Int) {
        val current = millis?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        val date = if (current != null && !current.isBefore(today)) current else baseDate
        commit(date, (h + 24) % 24, (m + 60) % 60)
    }
    fun enableDefault() {
        val date = if (entryDate.isBefore(today)) today else entryDate
        if (date.isAfter(today)) {
            movedNote = false
            onChange(state.copy(reminderAtMillis = at(date, 9, 0).toInstant().toEpochMilli()))
        } else {
            val next = now.plusHours(1).withMinute(0).withSecond(0).withNano(0)
            movedNote = false
            onChange(state.copy(reminderAtMillis = next.toInstant().toEpochMilli()))
        }
    }
    val jalali = remember(baseDate) { PersianCalendar.epochDayToJalali(baseDate.toEpochDay()) }
    val weekday = remember(baseDate) { PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(baseDate.toEpochDay())] }
    val dateSummary = weekday + " " + Formatters.digits("${jalali.third} ${PersianCalendar.jalaliMonthName(jalali.second)}", persianDigits)

    GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(14.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(tintedSurface(accent, tokens.isDark, 1.8f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = readableAccent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (millis == null) "یادآور خاموش است" else Formatters.formatTime(hour, minute, use24, persianDigits),
                        style = if (millis == null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = if (millis == null) MaterialTheme.colorScheme.onSurface else readableAccent
                    )
                    if (millis != null) {
                        Text(dateSummary, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (millis != null) {
                    GlassPill(onClick = { movedNote = false; onChange(state.copy(reminderAtMillis = null)) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Text("خاموش", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (millis == null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        entryDate.isAfter(today) -> "یادآور روی همین روزِ ثبت‌شده ($dateSummary) در ساعت ۹:۰۰ کوک می‌شود؛ می‌توانی ساعتش را هم عوض کنی."
                        entryDate.isBefore(today) -> "این زمان‌دار برای گذشته است؛ یادآور از امروز در دسترس خواهد بود."
                        else -> "یک ساعت بعد از الان یادآوری می‌شود؛ می‌توانی ساعت و دقیقه را دقیق‌تر انتخاب کنی."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                GradientButton(text = "فعال‌سازی یادآور", onClick = { enableDefault() }, colors = listOf(accent), height = 42.dp, modifier = Modifier.fillMaxWidth())
            } else {
                Spacer(Modifier.height(10.dp))
                // خلاصهٔ زمان دقیق
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tintedSurface(accent, tokens.isDark, 1.4f)).padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⏰", fontSize = 14.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "یادآور: " + dateSummary + " · " + Formatters.formatTime(hour, minute, use24, persianDigits),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = readableAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (movedNote) {
                    Spacer(Modifier.height(6.dp))
                    Text("این ساعت قبلاً گذشته بود؛ یادآور به همان ساعت در روز بعد منتقل شد.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("قالب ساعت", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    GlassPill(selected = use24, onClick = { use24 = true }, tint = accent, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)) {
                        Text("۲۴ ساعته", style = MaterialTheme.typography.labelSmall, color = if (use24) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.width(6.dp))
                    GlassPill(selected = !use24, onClick = { use24 = false }, tint = accent, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)) {
                        Text("۱۲ ساعته", style = MaterialTheme.typography.labelSmall, color = if (!use24) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(10.dp))
                // انتخاب ساعت
                Text(if (use24) "ساعت" else if (hour < 12) "ساعت (ق.ظ)" else "ساعت (ب.ظ)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                val hours: List<Int> = if (use24) (0..23).toList() else (1..12).toList()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    maxItemsInEachRow = 6,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    hours.forEach { h ->
                        val realHour = if (use24) h else if (h == 12) (if (hour < 12) 0 else 12) else (h % 12) + (if (hour < 12) 0 else 12)
                        val selected = if (use24) hour == h else ((hour % 12).let { if (it == 0) 12 else it } == h)
                        TimeDialChip(
                            label = Formatters.digits(h.toString(), persianDigits),
                            selected = selected,
                            accent = accent,
                            description = "ساعت " + Formatters.digits(h.toString(), persianDigits),
                            onClick = { setTime(realHour, minute) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (!use24) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val isAm = hour < 12
                        GlassPill(selected = isAm, onClick = { setTime(if (hour >= 12) hour - 12 else hour, minute) }, tint = accent, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp), modifier = Modifier.weight(1f)) {
                            Text("قبل از ظهر (ق.ظ)", style = MaterialTheme.typography.labelMedium, color = if (isAm) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                        GlassPill(selected = !isAm, onClick = { setTime(if (hour < 12) hour + 12 else hour, minute) }, tint = accent, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp), modifier = Modifier.weight(1f)) {
                            Text("بعد از ظهر (ب.ظ)", style = MaterialTheme.typography.labelMedium, color = if (!isAm) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // انتخاب دقیقه
                Text("دقیقه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    maxItemsInEachRow = 6,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    (0..55 step 5).forEach { m ->
                        TimeDialChip(
                            label = Formatters.digits("%02d".format(m), persianDigits),
                            selected = minute == m,
                            accent = accent,
                            description = Formatters.digits("دقیقه $m", persianDigits),
                            onClick = { setTime(hour, m) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("تکرار", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Recurrence.entries.forEach { r ->
                        GlassPill(selected = state.recurrence == r, tint = accent, onClick = { onChange(state.copy(recurrence = r)) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(r.title, style = MaterialTheme.typography.labelSmall, color = if (state.recurrence == r) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

/** چیپ شبکهٔ ساعت/دقیقه: قرص هم‌اندازه با حالت انتخاب‌شدهٔ گرادیانی ملایم. */
@Composable
private fun TimeDialChip(label: String, selected: Boolean, accent: Color, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    val bg = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .then(if (!selected) Modifier.clip(RoundedCornerShape(12.dp)).background(tintedSurface(accent, tokens.isDark, 0.85f)) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
        )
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
            GlassCard(cornerRadius = 16.dp, contentPadding = PaddingValues(10.dp)) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "ردیف ${Formatters.digits((ri + 1).toString(), true)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalGlassTokens.current.accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.errorContainer).clickable {
                                onChange(state.copy(tableRows = state.tableRows.toMutableList().also { it.removeAt(ri) }))
                            },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Delete, contentDescription = "حذف ردیف", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp)) }
                    }
                    cols.forEachIndexed { ci, col ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                col.label.ifBlank { "ستون ${ci + 1}" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(72.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            GlassField(
                                value = row.getOrNull(ci).orEmpty(),
                                onValueChange = { v ->
                                    val rows = state.tableRows.map { it.toMutableList() }
                                    while (rows[ri].size <= ci) rows[ri].add("")
                                    rows[ri][ci] = v
                                    onChange(state.copy(tableRows = rows.map { it.toList() }))
                                },
                                placeholder = col.type.title,
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
