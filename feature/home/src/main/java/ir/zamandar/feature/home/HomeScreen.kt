package ir.zamandar.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.zamandar.core.designsystem.component.EmptyState
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassIconButton
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.TagChip
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.backgroundGradient
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.EntryFormat

/**
 * صفحه خانه: هدر سلام و تاریخ، نوار همیشگی ساخت زمان‌دار، فیلتر تاریخ،
 * نوار هفت‌روزه و جریان کارت‌ها. همه محتوا از [HomeUiState] می‌آید.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onFilterChange: (DateFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onCreateEntry: () -> Unit,
    onOpenEntry: (Entry) -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePin: (Entry) -> Unit,
    onToggleDone: (Entry) -> Unit,
    onDeleteEntry: (Entry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    var searching by remember { mutableStateOf(false) }
    // پس از تأیید کاربر، کارتِ در انتظار حذف نگه داشته می‌شود تا دیالوگ بسته نشود
    var pendingDelete by remember { mutableStateOf<Entry?>(null) }
    val visible = state.visibleEntries
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item("header") {
            HomeHeader(
                state = state,
                searching = searching,
                onSearchToggle = { searching = !searching; if (!searching) onSearchChange("") },
                onOpenSettings = onOpenSettings
            )
        }
        if (searching) {
            item("search") { SearchField(state.searchQuery, onSearchChange) }
        }
        item("create") { CreateBar(onClick = onCreateEntry) }
        item("filters") {
            FilterRow(current = state.filter, state = state, onSelect = onFilterChange)
        }
        item("week") { WeekStrip(state = state, onPick = { }) }
        if (visible.isNotEmpty()) {
            item("summary") { SummaryBar(state = state, count = visible.size) }
        }
        if (visible.isEmpty()) {
            item("empty") {
                EmptyState(
                    icon = ZamanIcons.Sparkle,
                    title = if (state.searchQuery.isBlank()) "هنوز چیزی برای این بازه نیست" else "چیزی پیدا نشد",
                    subtitle = if (state.searchQuery.isBlank()) "با دکمه بالا اولین زمان‌دارت را ثبت کن؛ هر ثبت، یک تکه از تاریخ زندگی توست."
                    else "عبارت دیگری را امتحان کن یا فیلتر تاریخ را روی «همه» بگذار."
                )
            }
        } else {
            items(visible, key = { it.id }) { entry ->
                EntryCard(
                    entry = entry,
                    persianDigits = state.settings.showPersianDigits,
                    calendar = state.settings.calendarSystem,
                    onClick = { onOpenEntry(entry) },
                    onTogglePin = { onTogglePin(entry) },
                    onToggleDone = { onToggleDone(entry) },
                    onDelete = { pendingDelete = entry }
                )
            }
        }
    }
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("حذف زمان‌دار؟", fontWeight = FontWeight.Bold) },
            text = { Text("«" + target.title + "» برای همیشه حذف می‌شود؛ یادآور و پیوست‌های محلی‌اش هم پاک می‌شوند. این کار برگشت‌پذیر نیست.") },
            confirmButton = {
                TextButton(onClick = { val e = target; pendingDelete = null; onDeleteEntry(e) }) {
                    Text("حذف کن", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("بی‌خیال") }
            }
        )
    }
}

@Composable
private fun HomeHeader(state: HomeUiState, searching: Boolean, onSearchToggle: () -> Unit, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = greeting(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.todayLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GlassIconButton(onClick = onSearchToggle, tint = MaterialTheme.colorScheme.onBackground) {
            Icon(Icons.Filled.Search, contentDescription = "جست‌وجو", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        GlassIconButton(onClick = onOpenSettings, tint = MaterialTheme.colorScheme.onBackground) {
            Icon(Icons.Filled.Settings, contentDescription = "تنظیمات", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(20.dp))
        }
    }
}

/** سلام بر اساس ساعت روز */
private fun greeting(): String {
    val hour = java.time.LocalTime.now().hour
    return when (hour) {
        in 5..11 -> "صبح بخیر"
        in 12..15 -> "ظهر بخیر"
        in 16..19 -> "عصر بخیر"
        else -> "شب بخیر"
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onBackground),
                modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text("جست‌وجو در همه زمان‌دارها…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                }
            )
        }
    }
}

/** نوار همیشگی ساخت زمان‌دار جدید با گرادیان زنده */
@Composable
private fun CreateBar(onClick: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(tokens.accent, tokens.accent.copy(alpha = 0.72f))))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("ساخت زمان‌دار جدید", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("هر چیزی که ارزش ثبت و یادآوری دارد", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
            }
            Icon(ZamanIcons.Sparkle, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun FilterRow(current: DateFilter, state: HomeUiState, onSelect: (DateFilter) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(DateFilter.entries) { f ->
            val count = state.countFor(f)
            GlassPill(selected = f == current, onClick = { onSelect(f) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = f.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (f == current) Color.White else MaterialTheme.colorScheme.onBackground
                    )
                    if (count > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = Formatters.digits(count.toString(), state.settings.showPersianDigits),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (f == current) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** نوار افقی هفت روز اخیر با نقطه رکوردها */
@Composable
private fun WeekStrip(state: HomeUiState, onPick: (Long) -> Unit) {
    val digits = state.settings.showPersianDigits
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.weekDays) { day ->
            val isToday = day == state.today
            val count = state.entries.count { it.dateEpochDay == day }
            val (_, _, jd) = PersianCalendar.epochDayToJalali(day)
            val weekday = PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(day)].take(1)
            Column(
                modifier = Modifier
                    .width(52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (isToday) LocalGlassTokens.current.accent.copy(alpha = 0.9f)
                        else if (LocalGlassTokens.current.isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.55f)
                    )
                    .clickable { onPick(day) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    weekday,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    Formatters.digits(jd.toString(), digits),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isToday) Color.White else MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier.size(5.dp).clip(CircleShape).background(
                        when {
                            count == 0 -> Color.Transparent
                            isToday -> Color.White
                            else -> LocalGlassTokens.current.accent
                        }
                    )
                )
            }
        }
    }
}

@Composable
private fun SummaryBar(state: HomeUiState, count: Int) {
    val digits = state.settings.showPersianDigits
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${Formatters.digits(count.toString(), digits)} مورد",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        if (state.totalAmount > 0) {
            Text(
                Formatters.formatMoney(state.totalAmount, "تومان", digits),
                style = MaterialTheme.typography.labelLarge,
                color = LocalGlassTokens.current.accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** کارت یک زمان‌دار در جریان خانه */
@Composable
fun EntryCard(
    entry: Entry,
    persianDigits: Boolean,
    calendar: ir.zamandar.core.domain.model.CalendarSystem,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tint = Color(EntryFormat.parseColor(entry.colorHex))
    val subtitle = EntryFormat.subtitle(entry, persianDigits)
    GlassCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            IconBubble(icon = ZamanIcons.forName(entry.icon), tint = tint, size = 46.dp, iconSize = 23.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (entry.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.pinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(ZamanIcons.Pin, contentDescription = "سنجاق‌شده", tint = tint, modifier = Modifier.size(14.dp))
                    }
                }
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Formatters.relativeLabel(entry.dateEpochDay, PersianCalendar.todayEpochDay(), persianDigits, calendar),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    entry.reminderAtMillis?.let {
                        Spacer(Modifier.width(8.dp))
                        Icon(ZamanIcons.Clock, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
                    }
                    if (entry.attachments.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Icon(ZamanIcons.Paperclip, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(
                            Formatters.digits(entry.attachments.size.toString(), persianDigits),
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (entry.category.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        TagChip(entry.category, tint = tint)
                    }
                    Spacer(Modifier.weight(1f))
                    if (entry.done) {
                        Icon(Icons.Filled.Check, contentDescription = "انجام شد", tint = tint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    // حذف مستقیم از روی کارت؛ پس از تأیید در دیالوگ، همراه زنگ و پیوست‌ها پاک می‌شود
                    // ناحیه لمسی ۳۶dp تا هم در ارتفاع ردیف جا شود و هم انگشت راحت بزند؛ کلیک آن توسط کلیک کارت بلعیده می‌شود
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "حذف " + entry.title,
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
