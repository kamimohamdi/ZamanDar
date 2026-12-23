package ir.zamandar.feature.reminders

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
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
import ir.zamandar.core.domain.model.Recurrence
import java.time.Instant
import java.time.ZoneId

/**
 * تب «یادآور»: همه زمان‌دارهای دارای یادآور، به ترتیب زمان زنگ.
 * بخش «در انتظار» (زمان‌دارهای آینده) از «انجام‌شده / گذشته» جدا است.
 * زمان‌بندی واقعی زنگ‌ها با AlarmManager در لایه برنامه انجام می‌شود.
 */
@Composable
fun RemindersScreen(
    entries: List<Entry>,
    nowMillis: Long,
    persianDigits: Boolean,
    is24h: Boolean,
    calendarSystem: CalendarSystem,
    notificationsAllowed: Boolean,
    onOpenEntry: (Entry) -> Unit,
    onCreateReminder: () -> Unit,
    onToggleDone: (Entry) -> Unit,
    onSnooze: (Entry, Long) -> Unit,
    onEnableNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val reminders = entries.filter { it.reminderAtMillis != null }
    val upcoming = reminders.filter { !it.reminderDone && (it.reminderAtMillis ?: 0) > nowMillis }
        .sortedBy { it.reminderAtMillis }
    val missed = reminders.filter { !it.reminderDone && (it.reminderAtMillis ?: 0) <= nowMillis }
        .sortedByDescending { it.reminderAtMillis }
    val others = reminders.filter { it.reminderDone || it.done }.sortedByDescending { it.reminderAtMillis }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item("header") {
            PageHeader(
                title = "یادآورها",
                subtitle = if (reminders.isEmpty()) "هیچ زنگی را از دست نده" else Formatters.digits("${upcoming.size + missed.size} یادآور در انتظار", persianDigits),
                trailing = {
                    GlassIconButton(onClick = onCreateReminder, tint = tokens.accent) {
                        Icon(Icons.Filled.Add, contentDescription = "ساخت یادآور جدید", tint = readableTint(tokens.accent, tokens.isDark), modifier = Modifier.size(22.dp))
                    }
                }
            )
        }
        if (!notificationsAllowed) {
            item("permission") {
                GlassCard(
                    tint = Color(0xFFE0A128),
                    alpha = 0.34f,
                    borderColor = Color(0xFFE0A128),
                    cornerRadius = 22.dp,
                    onClick = onEnableNotifications
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(icon = Icons.Filled.Notifications, tint = Color(0xFFE0A128), size = 42.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("اجازه اعلان‌ها هنوز فعال نیست", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("برای دیدن زنگ یادآورها، اعلان‌های زمان‌دار را روشن کن. برای زدن این دکمه ضربه بزن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (reminders.isEmpty()) {
            item("empty") {
                EmptyState(
                    icon = Icons.Filled.Notifications,
                    title = "هنوز یادآوری نداری",
                    subtitle = "در شیت ساخت زمان‌دار، بخش «یادآور» را روشن کن و ساعتش را تعیین کن؛ اینجا مدیریتش می‌شود.",
                    action = {
                        GlassIconButton(onClick = onCreateReminder, tint = tokens.accent) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = readableTint(tokens.accent, tokens.isDark), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ساخت یادآور", style = MaterialTheme.typography.labelLarge, color = readableTint(tokens.accent, tokens.isDark))
                            }
                        }
                    }
                )
            }
        }
        if (missed.isNotEmpty()) {
            item("missed-title") { GroupLabel("رسیده و انجام‌نشده", tint = readableTint(Color(0xFFE0A128), tokens.isDark)) }
            items(missed, key = { "m-${it.id}" }) { e ->
                ReminderRow(e, nowMillis, persianDigits, is24h, calendarSystem, overdue = true, onOpen = { onOpenEntry(e) }, onDone = { onToggleDone(e) }, onSnooze = { onSnooze(e, 15 * 60_000L) })
            }
        }
        if (upcoming.isNotEmpty()) {
            item("upcoming-title") { GroupLabel("زنگ‌های پیش‌رو", tint = readableTint(tokens.accent, tokens.isDark)) }
            items(upcoming, key = { "u-${it.id}" }) { e ->
                ReminderRow(e, nowMillis, persianDigits, is24h, calendarSystem, overdue = false, onOpen = { onOpenEntry(e) }, onDone = { onToggleDone(e) }, onSnooze = { onSnooze(e, 60 * 60_000L) })
            }
        }
        if (others.isNotEmpty()) {
            item("others-title") { GroupLabel("انجام‌شده", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(others, key = { "o-${it.id}" }) { e ->
                ReminderRow(e, nowMillis, persianDigits, is24h, calendarSystem, overdue = false, done = true, onOpen = { onOpenEntry(e) }, onDone = { onToggleDone(e) }, onSnooze = null)
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String, tint: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = tint,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
    )
}

private fun timeParts(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Pair<Int, Int> {
    val z = Instant.ofEpochMilli(millis).atZone(zone)
    return z.hour to z.minute
}

@Composable
private fun ReminderRow(
    entry: Entry,
    nowMillis: Long,
    persianDigits: Boolean,
    is24h: Boolean,
    calendarSystem: CalendarSystem,
    overdue: Boolean,
    done: Boolean = false,
    onOpen: () -> Unit,
    onDone: () -> Unit,
    onSnooze: (() -> Unit)?
) {
    val tokens = LocalGlassTokens.current
    val at = entry.reminderAtMillis ?: 0L
    val tint = Color(EntryFormat.parseColor(entry.colorHex))
    val (h, m) = timeParts(at)
    val epochDay = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    val dateText = Formatters.formatDate(epochDay, calendarSystem, persianDigits)
    val rel = Formatters.relativeLabel(epochDay, PersianCalendar.todayEpochDay(), persianDigits, calendarSystem)
    val until = ir.zamandar.core.domain.reminder.ReminderSchedule.untilLabel(at, nowMillis)
    GlassCard(onClick = onOpen, cornerRadius = 22.dp, contentPadding = PaddingValues(12.dp), alpha = if (done) 0.6f else null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (done) tint else tintedSurface(tint, tokens.isDark, 1.6f)).clickable(onClick = onDone),
                contentAlignment = Alignment.Center
            ) {
                if (done) Icon(Icons.Filled.Check, contentDescription = "برگرداندن به انتظار", tint = Color.White, modifier = Modifier.size(20.dp))
                else Icon(ZamanIcons.forName(entry.icon), contentDescription = null, tint = readableTint(tint, tokens.isDark), modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Formatters.digits(Formatters.formatTime(h, m, is24h, false), persianDigits),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        fontWeight = FontWeight.Bold,
                        color = tint
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "$rel · $dateText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!done) {
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TagChip(
                            text = if (overdue) "رسیده" else Formatters.digits(until, persianDigits),
                            tint = if (overdue) Color(0xFFE0A128) else tokens.accent
                        )
                        if (entry.recurrence != Recurrence.NONE) {
                            Spacer(Modifier.width(6.dp))
                            TagChip(text = entry.recurrence.title, tint = tint)
                        }
                        if (onSnooze != null) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "یادآوری بعدی",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.accent,
                                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onSnooze).padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
