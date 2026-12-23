package ir.zamandar.feature.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.format.Formatters

/** حروف کوتاه روزهای هفته برای سرستون شبکه تقویم (شنبه در ستون راست) */
private val weekdayShortNames = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

/**
 * تقویم شمسی قابل ضربه — جایگزین دکمه‌های یکی‌یکی «−» و «+» در شیت ساخت.
 * کل شبکه یک ماه را نشان می‌دهد؛ با «‹» و «›» ماه عوض می‌شود و با «−»/«+» سال.
 * انتخاب روز بلافاصله با onPick برگردانده می‌شود و خود دیالوگ بسته می‌شود.
 */
@Composable
fun JalaliDatePickerDialog(
    selectedEpochDay: Long,
    persianDigits: Boolean,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val readableAccent = readableTint(tokens.accent, tokens.isDark)
    val today = PersianCalendar.todayEpochDay()
    val (selectedYear, selectedMonth) = PersianCalendar.epochDayToJalali(selectedEpochDay)
    var year by remember(selectedEpochDay) { mutableStateOf(selectedYear) }
    var month by remember(selectedEpochDay) { mutableStateOf(selectedMonth) }

    fun shiftMonth(delta: Int) {
        var m = month + delta
        var y = year
        while (m < 1) { m += 12; y -= 1 }
        while (m > 12) { m -= 12; y += 1 }
        month = m
        year = y.coerceIn(1200, 1600)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 14.dp,
                modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "انتخاب تاریخ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "امروز",
                            style = MaterialTheme.typography.labelMedium,
                            color = readableAccent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onPick(today); onDismiss() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        NavArrow("›", "ماه قبل") { shiftMonth(-1) }
                        Text(
                            Formatters.digits("${PersianCalendar.jalaliMonthName(month)} $year", persianDigits),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        NavArrow("‹", "ماه بعد") { shiftMonth(1) }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NavArrow("−", "سال قبل") { year = (year - 1).coerceIn(1200, 1600) }
                        Text(
                            Formatters.digits(year.toString(), persianDigits),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        NavArrow("+", "سال بعد") { year = (year + 1).coerceIn(1200, 1600) }
                    }
                    Spacer(Modifier.height(8.dp))

                    Row(Modifier.fillMaxWidth()) {
                        weekdayShortNames.forEach { name ->
                            Text(
                                name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))

                    DayGrid(
                        year = year,
                        month = month,
                        selectedEpochDay = selectedEpochDay,
                        today = today,
                        persianDigits = persianDigits,
                        accent = tokens.accent,
                        dark = tokens.isDark
                    ) { picked ->
                        onPick(picked)
                        onDismiss()
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "برای بستن، بیرون از کادر ضربه بزن.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DayGrid(
    year: Int,
    month: Int,
    selectedEpochDay: Long,
    today: Long,
    persianDigits: Boolean,
    accent: Color,
    dark: Boolean,
    onPick: (Long) -> Unit
) {
    val offset = PersianCalendar.firstWeekdayOffsetOfJalaliMonth(year, month)
    val length = PersianCalendar.jalaliMonthLength(year, month)
    val weeks = (offset + length + 6) / 7
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(weeks) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { slot ->
                    val day = week * 7 + slot - offset + 1
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).padding(1.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day in 1..length) {
                            val epoch = PersianCalendar.jalaliToEpochDay(year, month, day)
                            val isSelected = epoch == selectedEpochDay
                            val isToday = epoch == today
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSelected -> accent
                                            isToday -> tintedSurface(accent, dark, 1.8f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isToday && !isSelected) Modifier.border(1.dp, accent, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { onPick(epoch) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    Formatters.digits(day.toString(), persianDigits),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavArrow(label: String, description: String, onClick: () -> Unit) {
    val tokens = LocalGlassTokens.current
    Box(
        Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tintedSurface(tokens.accent, tokens.isDark, 1.6f))
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = readableTint(tokens.accent, tokens.isDark), fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}
