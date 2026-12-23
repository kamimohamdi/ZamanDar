package ir.zamandar.feature.ledgers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.zamandar.core.designsystem.component.EmptyState
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassIconButton
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.GradientButton
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.TagChip
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.EntryFormat
import ir.zamandar.core.domain.model.LoanDraft
import ir.zamandar.core.domain.model.LoanGroup
import ir.zamandar.core.domain.model.LoanInsights
import ir.zamandar.core.domain.model.Template
import ir.zamandar.feature.composer.JalaliDatePickerDialog
import java.time.ZonedDateTime

/**
 * سند وام هوشمند: خلاصه بدهی، فیلتر دسته‌بندی، کارت هر وام با نوار پیشرفت و سررسید بعدی،
 * ثبت پرداخت قسط، بازکردن جدول اقساط با تاریخ شمسی و یادآور هر قسط، و ساخت وام جدید با تولید خودکار اقساط.
 */
@Composable
fun LoanDocumentScreen(
    template: Template,
    entries: List<Entry>,
    persianDigits: Boolean,
    calendarSystem: CalendarSystem,
    onBack: () -> Unit,
    onAddEntries: (List<Entry>) -> Unit,
    onSaveEntry: (Entry) -> Unit,
    onDeleteEntry: (Entry) -> Unit,
    onEditTemplate: () -> Unit,
    onOpenEntry: (Entry) -> Unit,
    onApplyLoanEdit: (save: List<Entry>, removedIds: List<String>) -> Unit = { _, _ -> },
    onDeleteLoan: (List<Entry>) -> Unit = {},
    modifier: Modifier = Modifier,
    onAddGeneralReminder: () -> Unit = {},
    is24h: Boolean = true
) {
    val tint = Color(EntryFormat.parseColor(template.colorHex))
    val tokens = LocalGlassTokens.current
    val all = remember(entries, template.id) { entries.filter { it.templateId == template.id } }
    val groups = remember(all) { LoanInsights.groups(all, template.id) }
    var category by rememberSaveable { mutableStateOf("همه") }
    var expandedLoan by rememberSaveable { mutableStateOf<String?>(null) }
    var showNewLoan by remember { mutableStateOf(false) }
    var editingLoanId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingLoanId by rememberSaveable { mutableStateOf<String?>(null) }
    val categories = remember(groups) { groups.map { it.category }.distinct() }
    val visible = if (category == "همه") groups else groups.filter { it.category == category }
    val (remaining, total, paidCount) = remember(groups) { LoanInsights.totals(groups) }
    val now = System.currentTimeMillis()
    val upcoming = remember(groups) { groups.mapNotNull { it.nextDue }.filter { it.dateEpochDay >= PersianCalendar.todayEpochDay() }.take(3) }
    val reminders = remember(all) { all.filter { it.reminderAtMillis != null }.sortedBy { it.reminderAtMillis } }

    Column(modifier.fillMaxSize()) {
        PageHeader(
            title = template.name,
            subtitle = template.description.ifBlank { "اقساط وام‌ها را هوشمند مدیریت کن" },
            onBack = onBack,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!template.isBuiltIn) {
                        GlassIconButton(onClick = onEditTemplate, tint = tint) {
                            Icon(Icons.Filled.Edit, contentDescription = "ویرایش سند وام", tint = tint, modifier = Modifier.size(20.dp))
                        }
                    }
                    GlassIconButton(onClick = { showNewLoan = true }, tint = tint) {
                        Icon(Icons.Filled.Add, contentDescription = "ثبت وام جدید", tint = tint, modifier = Modifier.size(22.dp))
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item("loanHero") {
                GlassCard(tint = tint, alpha = 0.30f, borderColor = tint, cornerRadius = 24.dp) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(icon = ZamanIcons.forName(template.icon), tint = tint, size = 46.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("باقی‌مانده بدهی", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    if (total == 0.0) "—" else Formatters.formatMoney(remaining, "تومان", persianDigits),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            GradientButton(text = "+ وام جدید", onClick = { showNewLoan = true }, height = 42.dp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatBox("تعداد وام‌ها", Formatters.digits(groups.size.toString(), persianDigits), tint, Modifier.weight(1f))
                            StatBox("قسط پرداخت‌شده", Formatters.digits(paidCount.toString(), persianDigits), tint, Modifier.weight(1f))
                            StatBox("کل اقساط", Formatters.digits(groups.sumOf { it.count }.toString(), persianDigits), tint, Modifier.weight(1f))
                        }
                        if (groups.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            val allCount = groups.sumOf { it.count }.coerceAtLeast(1)
                            val paidRatio = paidCount.toFloat() / allCount
                            Text("پیشرفت بازپرداخت: ${Formatters.digits("${(paidRatio * 100).toInt()}٪", persianDigits)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            ProgressBar(paidRatio, tint)
                        }
                    }
                }
            }
            if (groups.isEmpty()) {
                item("loanEmpty") {
                    EmptyState(
                        icon = ZamanIcons.forName("coins"),
                        title = "هنوز وامی ثبت نشده",
                        subtitle = "با دکمه «وام جدید» نام وام، وام‌دهنده، مبلغ، تعداد اقساط و تاریخ اولین قسط را وارد کن؛ جدول اقساط و یادآورها خودکار ساخته می‌شوند."
                    ) {
                        GradientButton(text = "ثبت وام جدید", onClick = { showNewLoan = true })
                    }
                }
            } else {
                if (categories.size > 1) {
                    item("loanCats") {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (listOf("همه") + categories).forEach { c ->
                                val selected = category == c
                                GlassPill(selected = selected, tint = tint, onClick = { category = c }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                                    Text(c, style = MaterialTheme.typography.labelSmall, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
                if (upcoming.isNotEmpty()) {
                    item("loanUpcoming") {
                        GlassCard(cornerRadius = 22.dp, tint = tint, alpha = 0.22f, contentPadding = PaddingValues(14.dp)) {
                            Column(Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("اقساط نزدیک", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Spacer(Modifier.height(6.dp))
                                upcoming.forEach { due ->
                                    val num = LoanInsights.fieldOf(due, LoanInsights.F_NUMBER)
                                    val count = LoanInsights.fieldOf(due, LoanInsights.F_COUNT)
                                    val name = LoanInsights.fieldOf(due, LoanInsights.F_LOAN_NAME)
                                    val days = due.dateEpochDay - PersianCalendar.todayEpochDay()
                                    val relative = when (days) { 0L -> "امروز"; 1L -> "فردا"; else -> "${Formatters.digits(days.toString(), persianDigits)} روز دیگر" }
                                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("•", color = tint)
                                        Spacer(Modifier.width(6.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text("قسط ${Formatters.digits(num, persianDigits)} از ${Formatters.digits(count, persianDigits)} · $name", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${Formatters.digits(PersianCalendar.formatJalali(due.dateEpochDay), persianDigits)} · $relative${if (due.reminderAtMillis != null) " · یادآور فعال" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(Formatters.formatMoney(due.amount ?: 0.0, "", persianDigits), style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                items(visible, key = { "loan_" + it.id }) { group ->
                    LoanCard(
                        group = group,
                        tint = tint,
                        persianDigits = persianDigits,
                        calendarSystem = calendarSystem,
                        expanded = expandedLoan == group.id,
                        is24h = is24h,
                        nowMillis = now,
                        onToggleExpand = { expandedLoan = if (expandedLoan == group.id) null else group.id },
                        onPayNext = {
                            val next = group.nextDue ?: return@LoanCard
                            onSaveEntry(LoanInsights.markPaid(next, PersianCalendar.todayEpochDay()))
                        },
                        onToggleInstallment = { e ->
                            onSaveEntry(if (e.done) LoanInsights.undoPaid(e) else LoanInsights.markPaid(e, PersianCalendar.todayEpochDay()))
                        },
                        onEditInstallment = { onOpenEntry(it) },
                        onOpenEntry = onOpenEntry,
                        onEditLoan = { editingLoanId = group.id },
                        onDeleteLoan = { deletingLoanId = group.id },
                        onToggleReminder = { e ->
                            val updated = if (e.reminderAtMillis != null) e.copy(reminderAtMillis = null, reminderDone = false)
                            else e.copy(reminderAtMillis = LoanInsights.suggestedReminderMillis(e, now), reminderDone = false, done = false)
                            onSaveEntry(updated)
                        }
                    )
                }
            }
            // یادآورهای همین سند (قسط‌ها و یادآورهای عمومی)
            item("loanRemindersHeader") {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Clock, tint = tint, size = 38.dp, iconSize = 19.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("یادآورهای این سند", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            if (reminders.isEmpty()) "برای هر قسط می‌توانی یادآور بگذاری؛ یادآور عمومی هم اضافه کن" else Formatters.digits("${reminders.size} یادآور · ${reminders.count { !it.reminderDone && !it.done }} فعال", persianDigits),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GlassPill(onClick = onAddGeneralReminder, tint = tint, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("افزودن یادآور", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            items(reminders, key = { "loan_rem_" + it.id }) { entry ->
                InDocumentReminderRow(
                    entry = entry,
                    tint = tint,
                    persianDigits = persianDigits,
                    is24h = is24h,
                    onClick = { onOpenEntry(entry) },
                    onToggle = { onSaveEntry(entry.copy(reminderDone = !entry.reminderDone)) }
                )
            }
        }
    }

    // state مشترک برای انتخاب یادآور هر قسط
    if (showNewLoan) {
        LoanEditorDialog(
            template = template,
            persianDigits = persianDigits,
            onDismiss = { showNewLoan = false },
            onCreate = { draft ->
                val list = LoanInsights.buildInstallments(template, draft)
                onAddEntries(list)
                showNewLoan = false
            }
        )
    }
    // ویرایش و حذف وام: کلید پایدار، حتی وقتی گروه پس از ذخیره تغییر می‌کند، فرم درست را باز نگه می‌دارد.
    val editingLoan = editingLoanId?.let { id -> groups.firstOrNull { it.id == id } }
    if (editingLoan != null) {
        key("loan_edit_" + editingLoan.id) {
            LoanEditorDialog(
                template = template,
                persianDigits = persianDigits,
                initial = editingLoan,
                onDismiss = { editingLoanId = null },
                onCreate = { draft ->
                    val plan = LoanInsights.editPlan(editingLoan, draft)
                    if (plan != null) {
                        onApplyLoanEdit(plan.save, plan.removeIds)
                        editingLoanId = null
                    }
                }
            )
        }
    }
    val deletingLoan = deletingLoanId?.let { id -> groups.firstOrNull { it.id == id } }
    if (deletingLoan != null) {
        DeleteLoanDialog(
            group = deletingLoan,
            persianDigits = persianDigits,
            tint = tint,
            onDismiss = { deletingLoanId = null },
            onConfirm = {
                if (expandedLoan == deletingLoan.id) expandedLoan = null
                onDeleteLoan(deletingLoan.installments)
                deletingLoanId = null
            }
        )
    }
}

/** تأیید حذف کامل وام؛ فقط این وام (همهٔ اقساط، پرداخت‌ها و یادآورهایش) حذف می‌شود و سایر اسناد دست‌نخورده می‌مانند. */
@Composable
private fun DeleteLoanDialog(
    group: LoanGroup,
    persianDigits: Boolean,
    tint: Color,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val danger = Color(0xFFD9534F)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable(onClick = onDismiss).padding(horizontal = 18.dp, vertical = 28.dp), contentAlignment = Alignment.Center) {
            GlassCard(
                modifier = Modifier.fillMaxWidth().clickable(enabled = false, onClick = {}),
                cornerRadius = 26.dp, alpha = 0.98f, tint = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(icon = ZamanIcons.forName("coins"), tint = danger, size = 42.dp, iconSize = 20.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("حذف وام «${group.name}»؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("این کار قابل بازگشت نیست", style = MaterialTheme.typography.labelSmall, color = danger)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "همهٔ ${Formatters.digits(group.installments.size.toString(), persianDigits)} قسط این وام، شامل ${Formatters.digits(group.paidCount.toString(), persianDigits)} قسط پرداخت‌شده و ${Formatters.digits(group.remainingCount.toString(), persianDigits)} قسط باقی‌مانده، به‌همراه یادآورها و پیوست‌هایشان برای همیشه حذف می‌شوند.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "وام‌ها و اسناد دیگر دست‌نخورده می‌مانند.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassPill(onClick = onDismiss, tint = tint, modifier = Modifier.weight(1f), selected = true, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
                            Text("انصراف", style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.Bold)
                        }
                        GradientButton(
                            text = "حذف کامل وام",
                            onClick = onConfirm,
                            height = 48.dp,
                            colors = listOf(danger, Color(0xFFB93B37)),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(title: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(tintedSurface(tint, dark, 1.4f)).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = readableTint(tint, dark))
            Text(title, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, tint: Color) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(tintedSurface(tint, dark, 0.8f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(10.dp).clip(RoundedCornerShape(50)).background(tint))
    }
}

@Composable
private fun LoanCard(
    group: LoanGroup,
    tint: Color,
    persianDigits: Boolean,
    calendarSystem: CalendarSystem,
    expanded: Boolean,
    is24h: Boolean,
    nowMillis: Long,
    onToggleExpand: () -> Unit,
    onPayNext: () -> Unit,
    onToggleInstallment: (Entry) -> Unit,
    onEditInstallment: (Entry) -> Unit,
    onOpenEntry: (Entry) -> Unit,
    onEditLoan: () -> Unit,
    onDeleteLoan: () -> Unit,
    onToggleReminder: (Entry) -> Unit
) {
    val next = group.nextDue
    val nextNo = next?.let { e -> group.installments.indexOf(e) + 1 }
    GlassCard(cornerRadius = 24.dp, tint = tint, alpha = 0.28f, borderColor = tint, contentPadding = PaddingValues(14.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(icon = ZamanIcons.forName("coins"), tint = tint, size = 42.dp, iconSize = 20.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(group.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (group.lender.isBlank()) "وام‌دهنده ثبت نشده" else group.lender, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TagChip(group.category, tint = tint)
            }
            Spacer(Modifier.height(8.dp))
            // ویرایش و حذف برای «هر وام» مستقل از قالب است؛ حتی اگر سند داخلی باشد کاربر می‌تواند وام‌های خودش را مدیریت کند.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassPill(onClick = onEditLoan, tint = tint, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Edit, contentDescription = "ویرایش وام ${group.name}", tint = tint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("ویرایش وام", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                    }
                }
                GlassPill(onClick = onDeleteLoan, tint = Color(0xFFD9534F), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف وام ${group.name}", tint = Color(0xFFD9534F), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("حذف وام", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD9534F), fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LoanStat("مبلغ وام", Formatters.formatMoney(group.principal, "", persianDigits), Modifier.weight(1f))
                LoanStat("هر قسط", Formatters.formatMoney(group.installmentAmount, "", persianDigits), Modifier.weight(1f))
                LoanStat("باقی‌مانده", Formatters.formatMoney(group.remainingAmount, "", persianDigits), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("پرداخت‌شده ${Formatters.digits("${group.paidCount} از ${group.count}", persianDigits)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(Formatters.digits("${(group.progress * 100).toInt()}٪", persianDigits), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tint)
            }
            Spacer(Modifier.height(4.dp))
            ProgressBar(group.progress, tint)
            if (next != null) {
                Spacer(Modifier.height(10.dp))
                GlassCard(cornerRadius = 16.dp, alpha = 0.35f, contentPadding = PaddingValues(10.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        val days = next.dateEpochDay - PersianCalendar.todayEpochDay()
                        Text(
                            "قسط بعدی: ${Formatters.digits((nextNo ?: 1).toString(), persianDigits)} از ${Formatters.digits(group.count.toString(), persianDigits)}",
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            Formatters.formatMoney(next.amount ?: 0.0, "تومان", persianDigits) + " · " + Formatters.formatDate(next.dateEpochDay, calendarSystem, persianDigits) +
                                if (days < 0) " · ${Formatters.digits((-days).toString(), persianDigits)} روز گذشته" else if (days == 0L) " · امروز" else " · ${Formatters.digits(days.toString(), persianDigits)} روز دیگر",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val nextRemindAt = next.reminderAtMillis
                        Text(
                            when { nextRemindAt == null -> "یادآور این قسط خاموش است"; next.reminderDone -> "یادآور این قسط انجام شده"; else -> "یادآور فعال: " + Formatters.digits(persianDateTime(nextRemindAt, persianDigits, is24h), persianDigits) },
                            style = MaterialTheme.typography.labelSmall, color = if (nextRemindAt != null && !next.reminderDone) tint else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            GradientButton(text = if (group.paidCount == 0) "ثبت پرداخت اولین قسط" else "ثبت پرداخت قسط بعدی", onClick = onPayNext, height = 42.dp, modifier = Modifier.weight(1f))
                            if (next.reminderAtMillis == null) {
                                GlassPill(onClick = { onToggleReminder(next) }, tint = tint, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("یادآور", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
                TagChip("🎉 همه اقساط پرداخت شد", tint = Color(0xFF2E9D6A))
            }
            Spacer(Modifier.height(8.dp))
            GlassPill(onClick = onToggleExpand, tint = tint, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (expanded) "بستن جدول اقساط" else "مشاهده جدول ${Formatters.digits(group.count.toString(), persianDigits)} قسط", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Text(if (expanded) "▲" else "▼", fontSize = 10.sp, color = tint)
                }
            }
            if (group.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(group.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    group.installments.forEachIndexed { index, e ->
                        InstallmentRow(
                            number = index + 1,
                            count = group.count,
                            entry = e,
                            tint = tint,
                            persianDigits = persianDigits,
                            calendarSystem = calendarSystem,
                            is24h = is24h,
                            nowMillis = nowMillis,
                            onToggle = { onToggleInstallment(e) },
                            onEdit = { onEditInstallment(e) },
                            onOpenEntry = onOpenEntry,
                            onToggleReminder = { onToggleReminder(e) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanStat(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
    }
}

@Composable
private fun InstallmentRow(
    number: Int,
    count: Int,
    entry: Entry,
    tint: Color,
    persianDigits: Boolean,
    calendarSystem: CalendarSystem,
    is24h: Boolean,
    nowMillis: Long,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onOpenEntry: (Entry) -> Unit,
    onToggleReminder: () -> Unit
) {
    val paidAt = LoanInsights.fieldOf(entry, LoanInsights.F_PAID_AT).toLongOrNull()
    val dark = LocalGlassTokens.current.isDark
    val bg = if (entry.done) tintedSurface(Color(0xFF2E9D6A), dark, 1.5f) else MaterialTheme.colorScheme.surfaceVariant
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(if (entry.done) Color(0xFF2E9D6A) else tintedSurface(tint, dark, 1.8f)).clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            if (entry.done) Icon(Icons.Filled.Check, contentDescription = "پرداخت‌شده", tint = Color.White, modifier = Modifier.size(17.dp))
            else Text(Formatters.digits(number.toString(), persianDigits), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = readableTint(tint, dark))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f).clickable { onOpenEntry(entry) }) {
            Text("قسط ${Formatters.digits(number.toString(), persianDigits)} از ${Formatters.digits(count.toString(), persianDigits)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(Formatters.formatDate(entry.dateEpochDay, calendarSystem, persianDigits), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            entry.reminderAtMillis?.let { at ->
                val overdue = at < nowMillis && !entry.reminderDone && !entry.done
                val zoned = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(at), java.time.ZoneId.systemDefault())
                Text(
                    (if (entry.done) "✓ " else if (entry.reminderDone) "انجام‌شده · " else if (overdue) "عقب‌افتاده · " else "یادآور · ") + Formatters.formatTime(zoned.hour, zoned.minute, is24h, persianDigits),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (overdue) Color(0xFFD9534F) else if (entry.reminderDone || entry.done) Color(0xFF2E9D6A) else tint,
                    fontWeight = FontWeight.Medium
                )
            }
            if (entry.done && paidAt != null) {
                Text("پرداخت در ${Formatters.digits(PersianCalendar.formatJalali(paidAt), persianDigits)}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = Color(0xFF2E9D6A))
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Formatters.formatMoney(entry.amount ?: 0.0, "", persianDigits), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (entry.done) Color(0xFF2E9D6A) else tint)
            Box(
                Modifier.padding(top = 3.dp).clip(RoundedCornerShape(50)).background(if (entry.reminderAtMillis != null) tintedSurface(tint, dark, 1.8f) else MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onToggleReminder).padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, contentDescription = "یادآور قسط", tint = if (entry.reminderAtMillis != null) readableTint(tint, dark) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(if (entry.reminderAtMillis != null) "روشن" else "خاموش", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = if (entry.reminderAtMillis != null) readableTint(tint, dark) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun persianDateTime(millis: Long, persianDigits: Boolean, is24h: Boolean): String {
    val z = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), java.time.ZoneId.systemDefault())
    return Formatters.digits(PersianCalendar.formatJalali(z.toLocalDate().toEpochDay()), persianDigits) + " " + Formatters.formatTime(z.hour, z.minute, is24h, persianDigits)
}

/** فرم ثبت یا ویرایش وام: اقلام اصلی وام + انتخاب دسته + انتخابگر تاریخ شمسی اولین قسط + پیش‌نمایش مبلغ قسط */
@Composable
private fun LoanEditorDialog(
    template: Template,
    persianDigits: Boolean,
    initial: LoanGroup? = null,
    onDismiss: () -> Unit,
    onCreate: (LoanDraft) -> Unit
) {
    val tint = Color(EntryFormat.parseColor(template.colorHex))
    val tokens = LocalGlassTokens.current
    val editing = initial != null
    fun whole(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var lender by remember { mutableStateOf(initial?.lender.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category?.takeIf { it in LoanGroup.categories } ?: LoanGroup.categories.first()) }
    var customCategory by remember { mutableStateOf(initial?.category?.takeIf { it !in LoanGroup.categories }.orEmpty()) }
    var principal by remember { mutableStateOf(initial?.principal?.let(::whole).orEmpty()) }
    var installment by remember { mutableStateOf(initial?.installmentAmount?.takeIf { it > 0.0 }?.let(::whole).orEmpty()) }
    var count by remember { mutableStateOf(initial?.count?.toString() ?: "12") }
    var firstDue by remember { mutableStateOf(initial?.installments?.minOfOrNull { it.dateEpochDay } ?: PersianCalendar.todayEpochDay()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var remind by remember { mutableStateOf(initial?.installments?.filter { !it.done }?.any { it.reminderAtMillis != null } ?: true) }
    var showDate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val minCount = remember(initial) { initial?.let { LoanInsights.minimumEditableCount(it) } ?: 1 }
    val keptPaid = initial?.paidCount ?: 0

    fun parse(raw: String): Double = Formatters.toLatinDigits(raw).replace(",", "").replace("٬", "").replace(" ", "").toDoubleOrNull() ?: 0.0

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable(onClick = onDismiss).padding(horizontal = 14.dp, vertical = 28.dp), contentAlignment = Alignment.Center) {
            GlassCard(
                modifier = Modifier.fillMaxWidth().clickable(enabled = false, onClick = {}),
                cornerRadius = 26.dp,
                alpha = if (tokens.isDark) 0.96f else 0.98f,
                tint = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(0.dp)
            ) {
                Column(Modifier.fillMaxWidth().heightIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(icon = ZamanIcons.forName("coins"), tint = tint, size = 40.dp, iconSize = 19.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (editing) "ویرایش وام" else "ثبت وام جدید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(if (editing) "مشخصات و اقساط را به‌روز کن؛ سابقهٔ پرداخت حفظ می‌شود" else "مشخصات وام را وارد کن؛ اقساط خودکار ساخته می‌شوند", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(Modifier.size(30.dp).clip(CircleShape).background(tintedSurface(tint, tokens.isDark, 1.6f)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, contentDescription = "بستن", tint = readableTint(tint, tokens.isDark), modifier = Modifier.size(17.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LoanField("نام وام", name, { name = it; error = null }, "مثلاً وام مسکن بانک ملی")
                    LoanField("وام‌دهنده / بانک (اختیاری)", lender, { lender = it }, "مثلاً بانک ملی")
                    LabelText("دسته وام")
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LoanGroup.categories.forEach { c ->
                            val selected = category == c
                            GlassPill(selected = selected, tint = tint, onClick = { category = c; error = null }, contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)) {
                                Text(c, style = MaterialTheme.typography.labelSmall, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    if (category == "سایر") {
                        LoanField("نام دسته دلخواه", customCategory, { customCategory = it }, "مثلاً وام ازدواج")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            LoanField("مبلغ کل وام (تومان)", principal, { principal = it; error = null }, "مثلاً ۱۲۰٬۰۰۰٬۰۰۰", number = true)
                        }
                        Column(Modifier.weight(1f)) {
                            LoanField(if (editing) "تعداد کل اقساط" else "تعداد اقساط", count, { count = it; error = null }, "۱۲", number = true)
                        }
                    }
                    LoanField("مبلغ هر قسط (اختیاری)", installment, { installment = it; error = null }, "خالی بگذار تا خودکار حساب شود", number = true)
                    LabelText("تاریخ اولین قسط")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill(selected = true, tint = tint, onClick = { showDate = true }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                            Text("📅 " + Formatters.digits(PersianCalendar.formatJalali(firstDue), persianDigits), style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.Bold)
                        }
                        GlassPill(onClick = { firstDue = PersianCalendar.todayEpochDay() }, tint = tint, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                            Text("امروز", style = MaterialTheme.typography.labelMedium, color = tint)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LoanField("توضیح (اختیاری)", note, { note = it }, "مثلاً برای خرید خانه")
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(if (remind) tint else tintedSurface(tint, tokens.isDark, 1.8f)).clickable { remind = !remind },
                            contentAlignment = Alignment.Center
                        ) { if (remind) Icon(Icons.Filled.Check, contentDescription = "فعال", tint = Color.White, modifier = Modifier.size(15.dp)) }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f).clickable { remind = !remind }) {
                            Text("یادآور پرداخت هر قسط", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                            Text(if (editing) "۹ صبح روز سررسید اقساط پرداخت‌نشده (برای تاریخ‌های آینده)" else "۹ صبح روز سررسید هر قسط (اقساط آینده)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val principalValue = parse(principal)
                    val countValue = parse(count).toInt()
                    val each = LoanInsights.installmentAmountFor(principalValue, countValue, parse(installment))
                    if (editing && initial != null) {
                        Spacer(Modifier.height(4.dp))
                        GlassCard(cornerRadius = 16.dp, tint = tint, alpha = 0.15f, contentPadding = PaddingValues(10.dp)) {
                            Column(Modifier.fillMaxWidth()) {
                                Text("ویرایش امن سابقهٔ پرداخت", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                                Text(
                                    if (keptPaid > 0) "${Formatters.digits(keptPaid.toString(), persianDigits)} قسط پرداخت‌شده با مبلغ، تاریخ سررسید و تاریخ پرداخت اصلی دست‌نخورده می‌ماند؛ مبلغ و تاریخ اقساط پرداخت‌نشده طبق مقادیر بالا به‌روز می‌شود."
                                    else "با تغییر مبلغ، تعداد یا تاریخ شروع، اقساط پرداخت‌نشده به‌روز و در صورت کاهش تعداد، فقط اقساط آخر حذف می‌شوند.",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (name.isNotBlank() && each > 0.0 && countValue > 0) {
                        Spacer(Modifier.height(4.dp))
                        GlassCard(cornerRadius = 16.dp, tint = tint, alpha = 0.18f, contentPadding = PaddingValues(10.dp)) {
                            Column(Modifier.fillMaxWidth()) {
                                Text("پیش‌نمایش", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                                Text("${Formatters.digits(countValue.toString(), persianDigits)} قسط ماهانه · هر قسط ${Formatters.formatMoney(each, "تومان", persianDigits)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                                val last = LoanInsights.addJalaliMonths(firstDue, countValue - 1)
                                Text("از ${Formatters.digits(PersianCalendar.formatJalali(firstDue), persianDigits)} تا ${Formatters.digits(PersianCalendar.formatJalali(last), persianDigits)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text((if (editing) "جمع اقساط جدید (بدون سابقهٔ پرداخت‌شده): " else "جمع کل بازپرداخت: ") + Formatters.formatMoney(each * countValue, "تومان", persianDigits), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    error?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = Color(0xFFD9534F), style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    GradientButton(
                        text = if (editing) "ذخیره تغییرات وام" else "ساخت وام و جدول اقساط",
                        onClick = {
                            val n = name.trim()
                            val principalValue2 = parse(principal)
                            val countValue2 = parse(count).toInt()
                            val cat = if (category == "سایر") customCategory.trim().ifBlank { "سایر" } else category
                            error = when {
                                n.isEmpty() -> "نام وام را بنویس."
                                principalValue2 <= 0.0 -> "مبلغ کل وام را درست وارد کن."
                                countValue2 !in 1..360 -> "تعداد اقساط باید بین ۱ تا ۳۶۰ باشد."
                                countValue2 < minCount -> "تعداد اقساط نمی‌تواند کمتر از ${Formatters.digits(minCount.toString(), persianDigits)} باشد؛ اقساط پرداخت‌شده باید حفظ شوند."
                                parse(installment) < 0.0 -> "مبلغ هر قسط نمی‌تواند منفی باشد."
                                else -> null
                            }
                            if (error == null) {
                                onCreate(LoanDraft(name = n, lender = lender.trim(), category = cat, principal = principalValue2, installmentAmount = parse(installment), installmentCount = countValue2, firstDueEpochDay = firstDue, note = note.trim(), remind = remind))
                            }
                        },
                        enabled = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
    if (showDate) {
        JalaliDatePickerDialog(
            selectedEpochDay = firstDue,
            persianDigits = persianDigits,
            onPick = { firstDue = it; showDate = false },
            onDismiss = { showDate = false }
        )
    }
}

@Composable
private fun LabelText(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun LoanField(label: String, value: String, onChange: (String) -> Unit, placeholder: String, number: Boolean = false, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    Column(modifier.padding(bottom = 8.dp)) {
        LabelText(label)
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(if (tokens.isDark) Color(0xFF202331) else Color(0xFFF1EDF4))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value = value,
                onValueChange = { raw -> onChange(if (number) Formatters.toLatinDigits(raw).filter { it.isDigit() || it == '.' } else raw) },
                singleLine = true,
                keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(tokens.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
