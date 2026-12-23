package ir.zamandar.feature.ledgers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.zamandar.core.designsystem.component.EmptyState
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassIconButton
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.SectionTitle
import ir.zamandar.core.designsystem.component.TagChip
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.EntryFormat
import ir.zamandar.core.domain.model.LedgerInsights
import ir.zamandar.core.domain.model.LedgerSummary
import ir.zamandar.core.domain.model.Template

/**
 * تب «دفاتر و اسناد»: پوشه‌بندی، گرید کارت‌های دفترها (قالب‌های آماده + سفارشی + سند وام هوشمند) با جمع ماه جاری و تعداد رکورد.
 */
@Composable
fun LedgersScreen(
    templates: List<Template>,
    entries: List<Entry>,
    today: Long,
    persianDigits: Boolean,
    onOpenLedger: (Template) -> Unit,
    onNewLedger: () -> Unit,
    onOpenEntry: (Entry) -> Unit,
    onEditLedger: (Template) -> Unit,
    modifier: Modifier = Modifier
) {
    val (jy, jm, _) = PersianCalendar.epochDayToJalali(today)
    val monthStart = PersianCalendar.jalaliToEpochDay(jy, jm, 1)
    val monthEnd = PersianCalendar.jalaliToEpochDay(jy, jm, PersianCalendar.jalaliMonthLength(jy, jm))
    val allSummaries = LedgerInsights.summarize(templates, entries, monthStart..monthEnd)
    val tokens = LocalGlassTokens.current
    val folders = templates.map { it.folder.trim() }.filter { it.isNotEmpty() }.distinct()
    var selectedFolder by rememberSaveable { mutableStateOf("") } // "" = همه، "—" = بدون پوشه
    val visible = when (selectedFolder) {
        "" -> allSummaries
        "—" -> allSummaries.filter { it.template.folder.isBlank() }
        else -> allSummaries.filter { it.template.folder.trim() == selectedFolder }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("header") {
            PageHeader(
                title = "دفاتر و اسناد",
                subtitle = Formatters.digits("${templates.size} سند در ${folders.size.coerceAtLeast(if (templates.any { it.folder.isNotBlank() }) 1 else 0)} پوشه · ${entries.size} ثبت", persianDigits),
                trailing = {
                    GlassIconButton(onClick = onNewLedger, tint = tokens.accent) {
                        Icon(Icons.Filled.Add, contentDescription = "ساخت سند جدید", tint = tokens.accent, modifier = Modifier.size(22.dp))
                    }
                }
            )
        }
        if (folders.isNotEmpty()) {
            item("folders") {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FolderChip("همه", selectedFolder == "", tokens.accent) { selectedFolder = "" }
                    folders.forEach { f ->
                        FolderChip("📁 $f", selectedFolder == f, tokens.accent) { selectedFolder = f }
                    }
                    FolderChip("بدون پوشه", selectedFolder == "—", tokens.accent) { selectedFolder = "—" }
                }
            }
        }
        item("month") {
            GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Chart, tint = tokens.accent, size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("خلاصه این ماه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = Formatters.digits("${PersianCalendar.jalaliMonthName(jm)} $jy", persianDigits),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    val monthTotal = allSummaries.filter { it.template.kind != "loan" }.sumOf { it.thisMonthAmount }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("جمع مبلغ‌ها", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = Formatters.formatMoney(monthTotal, "تومان", persianDigits),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.accent
                        )
                    }
                }
            }
        }
        item("section") {
            SectionTitle(
                if (selectedFolder.isEmpty()) "دفترها و اسناد من" else if (selectedFolder == "—") "اسناد بدون پوشه" else "پوشه $selectedFolder",
                subtitle = "روی هر سند بزن تا ثبت‌ها و یادآورهایش را ببینی"
            )
        }
        if (visible.isEmpty()) {
            item("emptyFolder") {
                EmptyState(
                    icon = ZamanIcons.forName("book"),
                    title = "در این پوشه سندی نیست",
                    subtitle = "با دکمه + یک سند جدید بساز و پوشه‌اش را انتخاب کن."
                )
            }
        }
        items(visible.chunked(2), key = { row -> row.joinToString("|") { it.template.id } }) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { summary ->
                    LedgerCard(
                        summary = summary,
                        persianDigits = persianDigits,
                        onClick = { onOpenLedger(summary.template) },
                        onEdit = { onEditLedger(summary.template) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FolderChip(text: String, selected: Boolean, tint: Color, onClick: () -> Unit) {
    GlassPill(selected = selected, tint = tint, onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LedgerCard(summary: LedgerSummary, persianDigits: Boolean, onClick: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val template = summary.template
    val isLoan = template.kind == "loan"
    val tint = Color(EntryFormat.parseColor(template.colorHex))
    GlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        tint = tint,
        alpha = 0.30f,
        borderColor = tint,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(icon = ZamanIcons.forName(template.icon), tint = tint, size = 42.dp, iconSize = 21.dp)
                Spacer(Modifier.weight(1f))
                if (!template.isBuiltIn) {
                    Box(
                        Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(tintedSurface(tint, MaterialTheme.colorScheme.surface.luminance() < 0.4f, 1.6f)).clickable(onClick = onEdit),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "ویرایش سند ${template.name}", tint = readableTint(tint, MaterialTheme.colorScheme.surface.luminance() < 0.4f), modifier = Modifier.size(15.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                template.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                when {
                    isLoan && summary.count == 0 -> "هنوز وامی نداری"
                    summary.count == 0 -> "هنوز خالی است"
                    isLoan -> Formatters.digits("${summary.count} قسط", persianDigits)
                    else -> Formatters.digits("${summary.count} ثبت", persianDigits)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text(if (isLoan) "جمع اقساط" else "این ماه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (summary.totalAmount == 0.0 && isLoan) "—" else if (summary.thisMonthAmount == 0.0 && !isLoan) "—" else Formatters.formatMoney(if (isLoan) summary.totalAmount else summary.thisMonthAmount, "", persianDigits),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    isLoan -> TagChip("وام هوشمند", tint = tint)
                    template.isBuiltIn -> TagChip(if (template.id == "builtin-income") "درآمدی" else if (template.id == "builtin-expenses") "هزینه‌ای" else "آماده", tint = tint)
                    else -> TagChip("سفارشی", tint = tint)
                }
                if (template.folder.isNotBlank() && !isLoan) TagChip(template.folder.trim(), tint = tint)
            }
        }
    }
}

/**
 * صفحه جزئیات یک دفتر یا سند: فهرست ثبت‌ها + یادآورهای داخل سند + دکمه‌های افزودن ثبت و یادآور.
 */
@Composable
fun LedgerDetailScreen(
    template: Template,
    entries: List<Entry>,
    persianDigits: Boolean,
    calendarSystem: ir.zamandar.core.domain.model.CalendarSystem,
    onBack: () -> Unit,
    onAddEntry: () -> Unit,
    onOpenEntry: (Entry) -> Unit,
    onToggleDone: (Entry) -> Unit,
    onDeleteTemplate: () -> Unit,
    onEditTemplate: () -> Unit,
    modifier: Modifier = Modifier,
    onAddReminder: () -> Unit = {},
    onToggleReminderDone: (Entry) -> Unit = {},
    onDeleteEntry: ((Entry) -> Unit)? = null,
    is24h: Boolean = true
) {
    val tint = Color(EntryFormat.parseColor(template.colorHex))
    val list = LedgerInsights.entriesOf(entries, template.id)
    val total = list.sumOf { it.amount ?: 0.0 }
    val reminders = remember(list) { list.filter { it.reminderAtMillis != null }.sortedBy { it.reminderAtMillis } }
    Column(modifier.fillMaxSize()) {
        PageHeader(
            title = template.name,
            subtitle = template.description.ifBlank { null },
            onBack = onBack,
            trailing = {
                if (!template.isBuiltIn) {
                    GlassIconButton(onClick = onEditTemplate, tint = tint) {
                        Icon(Icons.Filled.Edit, contentDescription = "ویرایش سند", tint = tint, modifier = Modifier.size(20.dp))
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item("summary") {
                GlassCard(tint = tint, alpha = 0.30f, borderColor = tint, cornerRadius = 24.dp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(icon = ZamanIcons.forName(template.icon), tint = tint, size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Formatters.digits("${list.size} ثبت", persianDigits), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(if (total == 0.0) "جمع مبلغ: —" else "جمع مبلغ: " + Formatters.formatMoney(total, "تومان", persianDigits), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (template.folder.isNotBlank()) Text("پوشه: ${template.folder.trim()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        GlassIconButton(onClick = onAddEntry, tint = tint) {
                            Icon(Icons.Filled.Add, contentDescription = "ثبت جدید در ${template.name}", tint = tint, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
            // یادآورهای داخل همین سند
            item("remindersHeader") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Clock, tint = tint, size = 38.dp, iconSize = 19.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("یادآورهای این سند", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            if (reminders.isEmpty()) "هنوز یادآوری برای این سند نگذاشتی" else Formatters.digits("${reminders.size} یادآور · ${reminders.count { !it.reminderDone }} فعال", persianDigits),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GlassPill(onClick = onAddReminder, tint = tint, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("افزودن یادآور", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            items(reminders, key = { "rem_" + it.id }) { entry ->
                InDocumentReminderRow(entry, tint, persianDigits, is24h, onClick = { onOpenEntry(entry) }, onToggle = { onToggleReminderDone(entry) })
            }
            if (template.fields.isNotEmpty()) {
                item("fields") {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        template.fields.forEach { f -> TagChip(f.label, tint = tint) }
                    }
                }
            }
            if (list.isEmpty()) {
                item("empty") {
                    EmptyState(
                        icon = ZamanIcons.forName(template.icon),
                        title = "این سند هنوز ثبتی ندارد",
                        subtitle = "با + اولین ثبت را اضافه کن؛ یا با «افزودن یادآور» یک یادآور زمان‌دار داخل همین سند بساز."
                    )
                }
            } else {
                items(list, key = { it.id }) { entry ->
                    LedgerEntryRow(entry, template, persianDigits, calendarSystem, onClick = { onOpenEntry(entry) }, onToggleDone = { onToggleDone(entry) }, onDelete = onDeleteEntry?.let { { it(entry) } })
                }
            }
            if (!template.isBuiltIn) {
                item("delete") {
                    Spacer(Modifier.height(8.dp))
                    GlassPill(onClick = onDeleteTemplate, tint = Color(0xFFD9534F)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFD9534F), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حذف این سند سفارشی", style = MaterialTheme.typography.labelMedium, color = Color(0xFFD9534F))
                        }
                    }
                }
            }
        }
    }
}

/** سطر یادآور داخل سند: زمان، وضعیت و دکمه انجام/بازگردانی */
@Composable
internal fun InDocumentReminderRow(entry: Entry, tint: Color, persianDigits: Boolean, is24h: Boolean, onClick: () -> Unit, onToggle: () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
    val at = entry.reminderAtMillis ?: return
    val zoned = remember(at) { java.time.ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(at), java.time.ZoneId.systemDefault()) }
    val epochDay = zoned.toLocalDate().toEpochDay()
    val done = entry.reminderDone
    val past = at < System.currentTimeMillis()
    val statusColor = readableTint(when { done -> Color(0xFF2E9D6A); past -> Color(0xFF8A8F98); else -> tint }, dark)
    val statusText = when { done -> "انجام شد"; past -> "زمان گذشته"; else -> "فعال" }
    GlassCard(onClick = onClick, tint = tint, alpha = 0.22f, cornerRadius = 20.dp, contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (done) Color(0xFF2E9D6A) else tintedSurface(tint, dark, 1.8f)).clickable(onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                if (done) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                else Icon(Icons.Filled.Notifications, contentDescription = "علامت انجام یادآور ${entry.title}", tint = readableTint(tint, dark), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    PersianCalendar.formatJalali(epochDay).let { Formatters.digits(it, persianDigits) } + " · " + Formatters.formatTime(zoned.hour, zoned.minute, is24h, persianDigits),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
                Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.Bold)
            }
            if (!done) {
                GlassPill(onClick = onToggle, tint = statusColor, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("انجام شد", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = statusColor)
                }
            }
        }
    }
}

@Composable
internal fun LedgerEntryRow(entry: Entry, template: Template, persianDigits: Boolean, calendarSystem: ir.zamandar.core.domain.model.CalendarSystem, onClick: () -> Unit, onToggleDone: () -> Unit, onDelete: (() -> Unit)? = null) {
    val tint = Color(EntryFormat.parseColor(template.colorHex))
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.4f
    GlassCard(onClick = onClick, cornerRadius = 20.dp, contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (entry.done) tint else tintedSurface(tint, dark, 1.8f)).clickable(onClick = onToggleDone),
                contentAlignment = Alignment.Center
            ) {
                if (entry.done) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                else Icon(ZamanIcons.forName(entry.icon), contentDescription = null, tint = readableTint(tint, dark), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.reminderAtMillis != null) {
                        Text(if (entry.reminderDone) "🔔" else "⏰", fontSize = 11.sp)
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        Formatters.formatDate(entry.dateEpochDay, calendarSystem, persianDigits) + if (entry.shortText.isNotBlank()) " · ${entry.shortText}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            entry.amount?.let {
                Spacer(Modifier.width(8.dp))
                Text(Formatters.formatMoney(it, entry.unit, persianDigits), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = readableTint(tint, dark), fontSize = 12.sp)
            }
            if (onDelete != null) {
                Spacer(Modifier.width(4.dp))
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(tintedSurface(Color(0xFFD9534F), dark, 1.4f)).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Delete, contentDescription = "حذف ${entry.title}", tint = Color(0xFFD9534F), modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}
