package ir.zamandar.app.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassIconButton
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.GradientButton
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import ir.zamandar.core.domain.model.AppSettings
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.EntryFormat
import ir.zamandar.core.domain.model.FieldDef
import ir.zamandar.core.domain.model.FieldValue
import ir.zamandar.core.domain.model.Icons as AppIcons
import ir.zamandar.core.domain.model.Palette
import ir.zamandar.core.domain.model.Template
import java.util.UUID

/**
 * ساخت/ویرایش «دفتر سفارشی»: نام، آیکون، رنگ، توضیح و فهرست فیلدهای نوع‌دار.
 * این همان موتور قالب مشترک است؛ قالب‌های آماده هم با همین ساختار کار می‌کنند.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateEditorScreen(
    initial: Template?,
    settings: AppSettings,
    existingCount: Int,
    onBack: () -> Unit,
    onSave: (Template) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val existing = initial != null && !initial.isBuiltIn
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var icon by remember { mutableStateOf(initial?.icon ?: "notebook") }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: Palette.colors[0]) }
    var kind by remember { mutableStateOf(initial?.kind ?: "ledger") }
    var folder by remember { mutableStateOf(initial?.folder.orEmpty()) }
    var newFolder by remember { mutableStateOf("") }
    var showNewFolder by remember { mutableStateOf(false) }
    val isLoan = kind == "loan"
    val knownFolders = listOf("مالی", "شخصی", "کاری", "خانه", "سلامت", "تحصیلی", "سفر")
    val fields = remember { mutableStateListOf<FieldDef>().apply { (initial?.fields ?: defaultFields()).forEach { add(it) } } }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 40.dp)) {
        PageHeader(title = if (existing) "ویرایش سند" else "ساخت سند جدید", subtitle = "نوع سند، پوشه و فیلدهایش را خودت انتخاب کن", onBack = onBack)
        Spacer(Modifier.height(4.dp))

        // پیش‌نمایش
        GlassCard(tint = Color(EntryFormat.parseColor(colorHex)), alpha = 0.32f, borderColor = Color(EntryFormat.parseColor(colorHex)), cornerRadius = 24.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(icon = ZamanIcons.forName(icon), tint = Color(EntryFormat.parseColor(colorHex)), size = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name.ifBlank { if (isLoan) "نام سند وام" else "نام دفتر" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(description.ifBlank { if (isLoan) "اقساط و یادآورهای وام را هوشمند مدیریت کن" else "این سند هنوز توضیحی ندارد" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (folder.isBlank()) "بدون پوشه" else "پوشه: $folder", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (isLoan) "وام هوشمند" else "${fields.size} فیلد", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))

        Label("نوع سند")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPill(selected = !isLoan, tint = tokens.accent, onClick = { kind = "ledger" }) {
                Text("دفتر / سند دلخواه", style = MaterialTheme.typography.labelMedium, color = if (!isLoan) Color.White else MaterialTheme.colorScheme.onSurface)
            }
            GlassPill(selected = isLoan, tint = tokens.accent, onClick = { kind = "loan" }) {
                Text("سند وام هوشمند", style = MaterialTheme.typography.labelMedium, color = if (isLoan) Color.White else MaterialTheme.colorScheme.onSurface)
            }
        }
        if (isLoan) {
            Spacer(Modifier.height(6.dp))
            Text("سند وام هوشمند: با ثبت وام، همه اقساط با تاریخ شمسی ساخته می‌شوند و می‌توانی هر قسط را پرداخت کنی یا برایش یادآور بگذاری.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Label("نام سند")
        EditorField(name, { name = it; error = null }, if (isLoan) "مثلاً وام مسکن من" else "مثلاً خریدهای منزل یا سفر شمال")
        Spacer(Modifier.height(8.dp))
        Label("توضیح (اختیاری)")
        EditorField(description, { description = it }, "این سند برای چه چیزهایی است؟")
        Spacer(Modifier.height(10.dp))
        Label("پوشه (دسته‌بندی اسناد)")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassPill(selected = folder.isBlank(), tint = tokens.accent, onClick = { folder = ""; showNewFolder = false }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                Text("بدون پوشه", style = MaterialTheme.typography.labelSmall, color = if (folder.isBlank()) Color.White else MaterialTheme.colorScheme.onSurface)
            }
            (knownFolders + listOf("مثلاً سلامت", "بیمه")).distinct().forEach { f ->
                val selected = folder == f
                GlassPill(selected = selected, tint = tokens.accent, onClick = { folder = f; showNewFolder = false }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(f, style = MaterialTheme.typography.labelSmall, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                }
            }
            GlassPill(selected = showNewFolder, tint = tokens.accent, onClick = { showNewFolder = !showNewFolder }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                Text("+ پوشه جدید", style = MaterialTheme.typography.labelSmall, color = if (showNewFolder) Color.White else MaterialTheme.colorScheme.onSurface)
            }
        }
        if (showNewFolder) {
            Spacer(Modifier.height(6.dp))
            EditorField(newFolder, { newFolder = it; folder = it }, "نام پوشه جدید، مثلاً «اقساط»")
        } else if (folder.isNotBlank() && folder !in knownFolders) {
            Spacer(Modifier.height(4.dp))
            Text("پوشه فعلی: $folder", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Label("رنگ")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Palette.colors.forEach { hex ->
                val selected = colorHex.equals(hex, ignoreCase = true)
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(Color(EntryFormat.parseColor(hex))).clickable { colorHex = hex },
                    contentAlignment = Alignment.Center
                ) { if (selected) Icon(Icons.Filled.Check, contentDescription = "انتخاب‌شده", tint = Color.White, modifier = Modifier.size(16.dp)) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Label("آیکون")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcons.choices.forEach { (key, label) ->
                val selected = icon == key
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) tokens.accent else tintedSurface(tokens.accent, tokens.isDark, 1.5f)).clickable { icon = key },
                    contentAlignment = Alignment.Center
                ) { Icon(ZamanIcons.forName(key), contentDescription = label, tint = if (selected) Color.White else readableTint(tokens.accent, tokens.isDark), modifier = Modifier.size(20.dp)) }
            }
        }
        Spacer(Modifier.height(14.dp))

        if (isLoan) {
            GlassCard(cornerRadius = 20.dp) {
                Column(Modifier.fillMaxWidth()) {
                    Text("سند وام هوشمند چه چیزهایی دارد؟", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    listOf(
                        "ثبت وام با نام، وام‌دهنده، دسته، مبلغ کل، مبلغ قسط، تعداد اقساط و تاریخ اولین قسط",
                        "ساخت خودکار جدول اقساط با تاریخ شمسی و یادآور پرداخت هر قسط",
                        "ثبت پرداخت قسط بعدی، علامت‌زدن هر قسط و مشاهده باقی‌مانده بدهی",
                        "فیلتر وام‌ها بر اساس دسته (مسکن، خودرو، قرض‌الحسنه و ...)"
                    ).forEach { line ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                            Text("•", color = tokens.accent, modifier = Modifier.width(14.dp))
                            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
        // فیلدها
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("فیلدهای دفتر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text("مثل «مبلغ»، «دسته» یا «یادداشت»؛ نوع هر فیلد را خودت انتخاب می‌کنی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GlassIconButton(onClick = {
                fields.add(FieldDef(id = "f_" + UUID.randomUUID().toString().take(8), label = "", type = ir.zamandar.core.domain.model.FieldType.TEXT))
            }, tint = tokens.accent) { Icon(Icons.Filled.Add, contentDescription = "افزودن فیلد", tint = tokens.accent) }
        }
        Spacer(Modifier.height(6.dp))
        if (fields.isEmpty()) {
            Text("هنوز فیلدی نداری؛ با + یکی اضافه کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
        }
        fields.forEachIndexed { index, field ->
            FieldEditorRow(
                index = index,
                field = field,
                onChange = { fields[index] = it },
                onRemove = { fields.removeAt(index) }
            )
        }
        }
        Spacer(Modifier.height(16.dp))
        error?.let {
            Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 8.dp))
        }
        GradientButton(
            text = when { isLoan && !existing -> "ساخت سند وام هوشمند"; existing -> "ذخیره تغییرات"; else -> "ساخت سند" },
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val cleanName = name.trim()
                val cleanFields = if (isLoan) emptyList() else fields.mapIndexedNotNull { i, f ->
                    val label = f.label.trim()
                    if (label.isEmpty()) null else f.copy(label = label, id = f.id.ifBlank { "f_$i" })
                }
                val cleanFolder = (if (showNewFolder) newFolder else folder).trim()
                when {
                    cleanName.isEmpty() -> error = if (isLoan) "یک نام برای سند وام بنویس." else "یک نام برای سند بنویس."
                    !isLoan && cleanFields.isEmpty() -> error = "حداقل یک فیلد با عنوان مشخص بساز."
                    else -> {
                        error = null
                        onSave(
                            Template(
                                id = initial?.id?.takeIf { existing } ?: (if (isLoan) "loan-" else "custom-") + UUID.randomUUID().toString().take(12),
                                name = cleanName,
                                icon = icon,
                                colorHex = colorHex,
                                description = description.trim(),
                                fields = cleanFields,
                                isBuiltIn = false,
                                sortOrder = initial?.takeIf { existing }?.sortOrder ?: (100 + existingCount),
                                kind = if (isLoan) "loan" else "ledger",
                                folder = cleanFolder
                            )
                        )
                    }
                }
            }
        )
    }
}

private fun defaultFields(): List<FieldDef> = listOf(
    FieldDef(id = "amount", label = "مبلغ", type = ir.zamandar.core.domain.model.FieldType.MONEY, unit = "تومان"),
    FieldDef(id = "note", label = "توضیح", type = ir.zamandar.core.domain.model.FieldType.LONG_TEXT)
)

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 5.dp))
}

@Composable
private fun EditorField(value: String, onValueChange: (String) -> Unit, placeholder: String, singleLine: Boolean = true) {
    val tokens = LocalGlassTokens.current
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (tokens.isDark) Color(0xFF202331) else Color(0xFFF1EDF4))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(tokens.accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FieldEditorRow(index: Int, field: FieldDef, onChange: (FieldDef) -> Unit, onRemove: () -> Unit) {
    val tokens = LocalGlassTokens.current
    GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("فیلد ${index + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(tintedSurface(Color(0xFFD9534F), tokens.isDark, 1.5f)).clickable(onClick = onRemove), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, contentDescription = "حذف فیلد", tint = Color(0xFFD9534F), modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            EditorField(field.label, { onChange(field.copy(label = it)) }, "عنوان فیلد، مثلاً «دسته»")
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ir.zamandar.core.domain.model.FieldType.entries.filter { it != ir.zamandar.core.domain.model.FieldType.FORMULA }.forEach { type ->
                    val selected = field.type == type
                    GlassPill(selected = selected, tint = tokens.accent, onClick = { onChange(field.copy(type = type, options = if (type == ir.zamandar.core.domain.model.FieldType.SELECT) field.options.ifEmpty { listOf("گزینه ۱", "گزینه ۲") } else emptyList())) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                        Text(type.title, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (field.type == ir.zamandar.core.domain.model.FieldType.MONEY || field.type == ir.zamandar.core.domain.model.FieldType.NUMBER) {
                Spacer(Modifier.height(6.dp))
                EditorField(field.unit, { onChange(field.copy(unit = it)) }, "واحد، مثلاً تومان یا کیلومتر")
            }
            if (field.type == ir.zamandar.core.domain.model.FieldType.SELECT) {
                Spacer(Modifier.height(6.dp))
                EditorField(field.options.joinToString("، "), { raw -> onChange(field.copy(options = raw.split("،", ",").map { it.trim() }.filter { it.isNotEmpty() })) }, "گزینه‌ها را با ویرگول جدا کن")
            }
        }
    }
}
