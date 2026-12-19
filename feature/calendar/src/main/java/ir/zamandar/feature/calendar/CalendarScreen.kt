package ir.zamandar.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.zamandar.core.designsystem.component.EmptyState
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassIconButton
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.EntryFormat

/**
 * تب «تاریخ»: تقویم ماهانه شمسی (یا میلادی بر اساس تنظیمات) با نشان تعداد ثبت در هر روز،
 * جابه‌جایی ماه، انتخاب روز و فهرست زمان‌دارهای همان روز.
 */
@Composable
fun CalendarScreen(
    entries: List<Entry>,
    today: Long,
    persianDigits: Boolean,
    calendarSystem: CalendarSystem,
    onOpenEntry: (Entry) -> Unit,
    onCreateOnDay: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val todayJalali = remember(today) { PersianCalendar.epochDayToJalali(today) }
    // ماه نمایش‌داده‌شده: (سال، ماه) به تقویم شمسی؛ برای میلادی هم با شمسی ذخیره و تبدیل می‌کنیم
    var year by rememberSaveable(todayJalali.first) { mutableLongStateOf(todayJalali.first.toLong()) }
    var month by rememberSaveable(todayJalali.second) { mutableStateOf(todayJalali.second) }
    var selectedDay by rememberSaveable { mutableLongStateOf(today) }

    val monthLength = PersianCalendar.jalaliMonthLength(year.toInt(), month)
    val firstOffset = PersianCalendar.firstWeekdayOffsetOfJalaliMonth(year.toInt(), month)
    val firstEpoch = PersianCalendar.jalaliToEpochDay(year.toInt(), month, 1)
    val counts = remember(entries) { entries.groupingBy { it.dateEpochDay }.eachCount() }
    val dayEntries = entries.filter { it.dateEpochDay == selectedDay }
        .sortedWith(compareByDescending<Entry> { it.pinned }.thenByDescending { it.createdMillis })

    fun shift(delta: Int) {
        var m = month + delta
        var y = year.toInt()
        while (m > 12) { m -= 12; y += 1 }
        while (m < 1) { m += 12; y -= 1 }
        month = m; year = y.toLong()
    }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("تقویم", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    text = if (calendarSystem == CalendarSystem.JALALI) "شمسی" else "میلادی",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            GlassIconButton(onClick = { selectedDay = today; year = todayJalali.first.toLong(); month = todayJalali.second }, tint = tokens.accent) {
                Text("امروز", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
            }
        }

        // کارت تقویم
        GlassCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            cornerRadius = 28.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    SquareIconButton(onClick = { shift(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "ماه قبل", tint = MaterialTheme.colorScheme.onSurface) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = Formatters.digits("${PersianCalendar.jalaliMonthName(month)}", persianDigits),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val g = remember(year, month) { PersianCalendar.epochDayToGregorian(firstEpoch) }
                        Text(
                            text = Formatters.digits("${year} · ${g.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${g.year}", persianDigits),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SquareIconButton(onClick = { shift(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "ماه بعد", tint = MaterialTheme.colorScheme.onSurface) }
                }
                Spacer(Modifier.height(10.dp))
                // سرستون‌های روز هفته: شنبه تا جمعه
                Row(Modifier.fillMaxWidth()) {
                    PersianCalendar.weekdayNames.forEach { name ->
                        Text(
                            text = Formatters.digits(name.take(1), persianDigits),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                // سلول‌های روزها
                val totalCells = ((firstOffset + monthLength + 6) / 7) * 7
                var cell = 0
                while (cell < totalCells) {
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) {
                            val index = cell
                            val dayNum = index - firstOffset + 1
                            if (dayNum in 1..monthLength) {
                                val epoch = firstEpoch + (dayNum - 1)
                                CalendarDayCell(
                                    dayNumber = dayNum,
                                    epochDay = epoch,
                                    isToday = epoch == today,
                                    isSelected = epoch == selectedDay,
                                    isHoliday = (index % 7) == 6,
                                    count = counts[epoch] ?: 0,
                                    persianDigits = persianDigits,
                                    modifier = Modifier.weight(1f),
                                    onClick = { selectedDay = epoch }
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            cell++
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // فهرست ثبت‌های روز انتخاب‌شده
        val (sy, sm, sd) = remember(selectedDay) { PersianCalendar.epochDayToJalali(selectedDay) }
        val weekday = PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(selectedDay)]
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = Formatters.digits("$weekday $sd ${PersianCalendar.jalaliMonthName(sm)} $sy", persianDigits),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    if (selectedDay == today) "امروز" else Formatters.digits("${dayEntries.size} ثبت در این روز", persianDigits),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            GlassIconButton(onClick = { onCreateOnDay(selectedDay) }, tint = tokens.accent) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 2.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ثبت در این روز", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        if (dayEntries.isEmpty()) {
            EmptyState(
                icon = ZamanIcons.Sparkle,
                title = "این روز هنوز ثبت نشده",
                subtitle = "می‌خواهی چیزی برای ${Formatters.digits("$weekday $sd ${PersianCalendar.jalaliMonthName(sm)}", persianDigits)} ثبت کنی؟"
            )
        } else {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(dayEntries.size, key = { dayEntries[it].id }) { i ->
                    val e = dayEntries[i]
                    val tint = Color(EntryFormat.parseColor(e.colorHex))
                    GlassCard(onClick = { onOpenEntry(e) }, cornerRadius = 22.dp, contentPadding = PaddingValues(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(icon = ZamanIcons.forName(e.icon), tint = tint, size = 40.dp, iconSize = 20.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = EntryFormat.subtitle(e, persianDigits)
                                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            e.amount?.let {
                                Spacer(Modifier.width(8.dp))
                                Text(Formatters.formatMoney(it, e.unit, persianDigits), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = tint, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SquareIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(LocalGlassTokens.current.accent.copy(alpha = 0.10f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    epochDay: Long,
    isToday: Boolean,
    isSelected: Boolean,
    isHoliday: Boolean,
    count: Int,
    persianDigits: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val bg = when {
        isSelected -> tokens.accent
        isToday -> tokens.accent.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val textColor = when {
        isSelected -> Color.White
        isHoliday -> Color(0xFFD9534F)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(modifier.aspectRatio(0.92f).padding(2.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(bg)
                .then(if (isToday && !isSelected) Modifier.border(1.dp, tokens.accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp)) else Modifier)
                .clickable(onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = Formatters.digits(dayNumber.toString(), persianDigits),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = textColor
            )
            if (count > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp)) {
                    repeat(count.coerceAtMost(3)) {
                        Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) Color.White else tokens.accent))
                    }
                    if (count > 3) Text("+", fontSize = 7.sp, color = if (isSelected) Color.White else tokens.accent)
                }
            } else {
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
