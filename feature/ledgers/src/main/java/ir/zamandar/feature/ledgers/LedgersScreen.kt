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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import ir.zamandar.core.designsystem.component.TagChip
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.EntryFormat
import ir.zamandar.core.domain.model.LedgerInsights
import ir.zamandar.core.domain.model.LedgerSummary
import ir.zamandar.core.domain.model.Template

/**
 * تب «دفاتر»: گرید کارت‌های دفترها (قالب‌های آماده + قالب‌های سفارشی) با جمع ماه جاری و تعداد رکورد.
 * با انتخاب هر دفتر، فهرست رکوردهای همان دفتر نمایش داده می‌شود.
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
    val summaries = LedgerInsights.summarize(templates, entries, monthStart..monthEnd)
    val tokens = LocalGlassTokens.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("header") {
            PageHeader(
                title = "دفاتر",
                subtitle = Formatters.digits("${templates.size} دفتر · ${entries.size} ثبت", persianDigits),
                trailing = {
                    GlassIconButton(onClick = onNewLedger, tint = tokens.accent) {
                        Icon(Icons.Filled.Add, contentDescription = "ساخت دفتر جدید", tint = tokens.accent, modifier = Modifier.size(22.dp))
                    }
                }
            )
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
                    val monthTotal = summaries.sumOf { it.thisMonthAmount }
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
            ir.zamandar.core.designsystem.component.SectionTitle("دفترهای من", subtitle = "روی هر دفتر بزن تا ثبت‌هایش را ببینی")
        }
        items(summaries.chunked(2), key = { row -> row.joinToString("|") { it.template.id } }) { row ->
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
private fun LedgerCard(summary: LedgerSummary, persianDigits: Boolean, onClick: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val tint = Color(EntryFormat.parseColor(summary.template.colorHex))
    GlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        tint = tint,
        alpha = 0.30f,
        borderColor = tint.copy(alpha = 0.30f),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(icon = ZamanIcons.forName(summary.template.icon), tint = tint, size = 42.dp, iconSize = 21.dp)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(tint.copy(alpha = 0.12f)).clickable(onClick = onEdit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "ویرایش قالب ${summary.template.name}", tint = tint, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                summary.template.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (summary.count == 0) "هنوز خالی است" else Formatters.digits("${summary.count} ثبت", persianDigits),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Text("این ماه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (summary.thisMonthAmount == 0.0) "—" else Formatters.formatMoney(summary.thisMonthAmount, "", persianDigits),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (summary.template.isBuiltIn) {
                Spacer(Modifier.height(8.dp))
                TagChip(if (summary.template.id.startsWith("builtin-income") || summary.template.id == "builtin-income") "درآمدی" else if (summary.template.id == "builtin-expenses") "هزینه‌ای" else "آماده", tint = tint)
            } else {
                Spacer(Modifier.height(8.dp))
                TagChip("سفارشی", tint = tint)
            }
        }
    }
}

/**
 * صفحه جزئیات یک دفتر: فهرست ثبت‌های آن + دکمه افزودن ثبت جدید با قالب همین دفتر.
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
    modifier: Modifier = Modifier
) {
    val tint = Color(EntryFormat.parseColor(template.colorHex))
    val tokens = LocalGlassTokens.current
    val list = LedgerInsights.entriesOf(entries, template.id)
    val total = list.sumOf { it.amount ?: 0.0 }
    Column(modifier.fillMaxSize()) {
        PageHeader(
            title = template.name,
            subtitle = template.description.ifBlank { null },
            onBack = onBack,
            trailing = {
                if (!template.isBuiltIn) {
                    GlassIconButton(onClick = onEditTemplate, tint = tint) {
                        Icon(Icons.Filled.Edit, contentDescription = "ویرایش قالب", tint = tint, modifier = Modifier.size(20.dp))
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
                GlassCard(tint = tint, alpha = 0.30f, borderColor = tint.copy(alpha = 0.30f), cornerRadius = 24.dp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(icon = ZamanIcons.forName(template.icon), tint = tint, size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Formatters.digits("${list.size} ثبت", persianDigits), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(if (total == 0.0) "جمع مبلغ: —" else "جمع مبلغ: " + Formatters.formatMoney(total, "تومان", persianDigits), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        GlassIconButton(onClick = onAddEntry, tint = tint) {
                            Icon(Icons.Filled.Add, contentDescription = "ثبت جدید در ${template.name}", tint = tint, modifier = Modifier.size(22.dp))
                        }
                    }
                }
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
                        title = "این دفتر هنوز ثبتی ندارد",
                        subtitle = "اولین ثبت را با دکمه + اضافه کن؛ فیلدهایش از همین قالب پر می‌شوند."
                    )
                }
            } else {
                items(list, key = { it.id }) { entry ->
                    LedgerEntryRow(entry, template, persianDigits, calendarSystem, onClick = { onOpenEntry(entry) }, onToggleDone = { onToggleDone(entry) })
                }
            }
            if (!template.isBuiltIn) {
                item("delete") {
                    Spacer(Modifier.height(8.dp))
                    GlassPill(onClick = onDeleteTemplate, tint = Color(0xFFD9534F)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFD9534F), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حذف این قالب سفارشی", style = MaterialTheme.typography.labelMedium, color = Color(0xFFD9534F))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerEntryRow(entry: Entry, template: Template, persianDigits: Boolean, calendarSystem: ir.zamandar.core.domain.model.CalendarSystem, onClick: () -> Unit, onToggleDone: () -> Unit) {
    val tint = Color(EntryFormat.parseColor(template.colorHex))
    GlassCard(onClick = onClick, cornerRadius = 20.dp, contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(if (entry.done) tint else tint.copy(alpha = 0.14f)).clickable(onClick = onToggleDone),
                contentAlignment = Alignment.Center
            ) {
                if (entry.done) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                else Icon(ZamanIcons.forName(entry.icon), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    Formatters.formatDate(entry.dateEpochDay, calendarSystem, persianDigits) + if (entry.shortText.isNotBlank()) " · ${entry.shortText}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            entry.amount?.let {
                Spacer(Modifier.width(8.dp))
                Text(Formatters.formatMoney(it, entry.unit, persianDigits), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = tint, fontSize = 12.sp)
            }
        }
    }
}
