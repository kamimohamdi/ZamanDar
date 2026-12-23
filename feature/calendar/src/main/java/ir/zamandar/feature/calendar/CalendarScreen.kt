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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import ir.zamandar.core.domain.calendar.Hafez
import ir.zamandar.core.domain.calendar.Hafez.HafezFal
import ir.zamandar.core.domain.calendar.Occasion
import ir.zamandar.core.domain.calendar.OccasionCalendar
import ir.zamandar.core.domain.calendar.Occasions
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.calendar.PrayerTimes
import ir.zamandar.core.domain.calendar.PrayerTimes.PrayerTimes as PrayerTimesData
import java.time.LocalDate
import java.time.ZoneId
import ir.zamandar.core.designsystem.component.GradientButton
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.EntryFormat
import ir.zamandar.core.domain.model.WeatherRecord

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
    modifier: Modifier = Modifier,
    prayerCity: String = "",
    onPrayerCityChange: (String) -> Unit = {},
    weatherRecords: List<WeatherRecord> = emptyList(),
    weatherBusy: Boolean = false,
    weatherMessage: String? = null,
    onWeatherUseLocation: (Long) -> Unit = {},
    onWeatherManualCity: (Long, Double, Double, String) -> Unit = { _, _, _, _ -> },
    onWeatherMessageClear: () -> Unit = {}
) {
    val tokens = LocalGlassTokens.current
    val todayJalali = remember(today) { PersianCalendar.epochDayToJalali(today) }
    // ماه نمایش‌داده‌شده: (سال، ماه) به تقویم شمسی؛ برای میلادی هم با شمسی ذخیره و تبدیل می‌کنیم
    var year by rememberSaveable(todayJalali.first) { mutableLongStateOf(todayJalali.first.toLong()) }
    var month by rememberSaveable(todayJalali.second) { mutableStateOf(todayJalali.second) }
    var selectedDay by rememberSaveable { mutableLongStateOf(today) }
    // دیالوگ پرش سریع به ماه/سال (true = باز)
    var jumpPicker by rememberSaveable { mutableStateOf(false) }
    // فال حافظ: بیت ثابت برای امروز؛ با دکمهٔ «فال دوباره» عوض می‌شود و در دیالوگ شرحش نمایش داده می‌شود
    var hafezFal by remember { mutableStateOf(Hafez.fal()) }
    var showFal by rememberSaveable { mutableStateOf(false) }
    var showPrayers by rememberSaveable { mutableStateOf(false) }
    val jumpYear = remember(year) { year.toInt() }
    val listState = androidx.compose.foundation.rememberScrollState()

    // وقتی روز انتخاب‌شده عوض شود، صفحه به بالای کارت‌های آن روز برمی‌گردد
    androidx.compose.runtime.LaunchedEffect(selectedDay) {
        listState.scrollTo(0)
        if (selectedDay != today) onWeatherMessageClear()
    }
    val weatherRecord = weatherRecords.firstOrNull { it.epochDay == selectedDay }

    val monthLength = PersianCalendar.jalaliMonthLength(year.toInt(), month)
    val firstOffset = PersianCalendar.firstWeekdayOffsetOfJalaliMonth(year.toInt(), month)
    val firstEpoch = PersianCalendar.jalaliToEpochDay(year.toInt(), month, 1)
    val counts = remember(entries) { entries.groupingBy { it.dateEpochDay }.eachCount() }
    // مناسبت‌ها و تعطیلات رسمی این ماه (جدول ثابت ۱۴۰۳ تا ۱۴۰۸)
    val highlights = remember(year, month) { Occasions.monthHighlights(year.toInt(), month) }
    val dayOccasions = remember(selectedDay) { Occasions.forEpochDay(selectedDay) }
    // اوقات شرعی شهر انتخاب‌شده برای روزهای امروز و فردا (برای یافتن «اذان بعدی»)
    val zone = remember { ZoneId.systemDefault() }
    val city = remember(prayerCity) { PrayerTimes.locationFor(prayerCity) }
    val sunDates = remember(today) { listOf(LocalDate.ofEpochDay(today), LocalDate.ofEpochDay(today + 1)) }
    val sunTimes = remember(today, city) { sunDates.map { d -> runCatching { PrayerTimes.forDate(d, PrayerTimes.Location(city.latitude, city.longitude), zone) }.getOrNull() } }
    val nextPrayer = remember(today, sunTimes) {
        val now = java.time.ZonedDateTime.now(zone)
        sunTimes.firstNotNullOfOrNull { tt -> tt?.let { PrayerTimes.next(it, now) } }
    }
    val isFridaySelected = (PersianCalendar.persianWeekdayIndex(selectedDay) % 7) == 6
    val dayEntries = entries.filter { it.dateEpochDay == selectedDay }
        .sortedWith(compareByDescending<Entry> { it.pinned }.thenByDescending { it.createdMillis })

    fun shift(delta: Int) {
        var m = month + delta
        var y = year.toInt()
        while (m > 12) { m -= 12; y += 1 }
        while (m < 1) { m += 12; y -= 1 }
        month = m; year = y.toLong()
    }

    // کل صفحه (هدر، فال، اوقات شرعی، کارت تقویم، عنوان روز و مناسبت‌ها/ثبت‌ها) یک اسکرول واحد دارد
    // تا هیچ بخشی زیر نوار پایین گیر نکند و کاربر بتواند تا انتهای مناسبت‌ها و زمان‌دارهای روز اسکرول کند.
    Column(
        modifier.fillMaxSize().verticalScroll(listState).padding(bottom = 130.dp)
    ) {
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
                Text("امروز", style = MaterialTheme.typography.labelMedium, color = readableTint(tokens.accent, tokens.isDark))
            }
        }

        WeatherCard(
            selectedDay = selectedDay,
            today = today,
            record = weatherRecord,
            busy = weatherBusy,
            message = weatherMessage,
            persianDigits = persianDigits,
            onUseLocation = onWeatherUseLocation,
            onManualCity = onWeatherManualCity,
            onClearMessage = onWeatherMessageClear
        )

        // فال حافظ کوچک بالای تقویم؛ با لمس، شرح بیت در پنجرهٔ شیشه‌ای باز می‌شود
        HafezFalCard(
            fal = hafezFal,
            accent = tokens.accent,
            onClick = { showFal = true },
            onNewFal = { hafezFal = Hafez.fal(previousIndex = hafezFal.index) }
        )

        // نوار اوقات شرعی امروز: اذان بعدی + ورود به جدول کامل
        PrayerStrip(
            next = nextPrayer,
            persianDigits = persianDigits,
            is24h = true,
            accent = tokens.accent,
            cityName = city.name,
            onClick = { showPrayers = true }
        )

        // کارت تقویم
        GlassCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            cornerRadius = 28.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    // آیکون‌های AutoMirrored در چیدمان راست‌به‌چپ آینه می‌شوند؛ برای همین «قبلی» با فلش چپ تعریف می‌شود تا در RTL رو به راست (سمت گذشته) دیده شود.
                    SquareIconButton(onClick = { shift(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "ماه قبل", tint = MaterialTheme.colorScheme.onSurface) }
                    val g = remember(year, month) { PersianCalendar.epochDayToGregorian(firstEpoch) }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { jumpPicker = true }.padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = Formatters.digits("${PersianCalendar.jalaliMonthName(month)}", persianDigits) + " ▾",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = Formatters.digits("${year} · ${g.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${g.year}", persianDigits),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SquareIconButton(onClick = { shift(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "ماه بعد", tint = MaterialTheme.colorScheme.onSurface) }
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
                                    isHoliday = (index % 7) == 6 || (highlights[dayNum]?.any { it.isHoliday } == true),
                                    hasOccasion = highlights.containsKey(dayNum),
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
                Spacer(Modifier.height(6.dp))
                CalendarLegend(tokens.accent, persianDigits)
            }
        }

        Spacer(Modifier.height(10.dp))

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
                val subParts = ArrayList<String>()
                if (selectedDay == today) subParts += "امروز"
                subParts += Formatters.digits(if (dayEntries.size == 0) "بدون ثبت" else "${dayEntries.size} ثبت", persianDigits)
                if (isFridaySelected) subParts += "جمعه"
                Text(
                    subParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            GlassIconButton(onClick = { onCreateOnDay(selectedDay) }, tint = tokens.accent) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 2.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ثبت در این روز", style = MaterialTheme.typography.labelMedium, color = readableTint(tokens.accent, tokens.isDark))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (dayOccasions.isNotEmpty()) {
                DayOccasionsCard(dayOccasions, persianDigits, tokens.accent)
            }
            if (dayEntries.isEmpty()) {
                EmptyState(
                    icon = ZamanIcons.Sparkle,
                    title = "این روز هنوز ثبت نشده",
                    subtitle = "می‌خواهی چیزی برای ${Formatters.digits("$weekday $sd ${PersianCalendar.jalaliMonthName(sm)}", persianDigits)} ثبت کنی؟"
                )
            }
            if (dayEntries.isNotEmpty()) {
                dayEntries.forEach { e ->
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

    if (showFal) {
        HafezFalDialog(
            fal = hafezFal,
            persianDigits = persianDigits,
            onNewFal = { hafezFal = Hafez.fal(previousIndex = hafezFal.index) },
            onDismiss = { showFal = false }
        )
    }
    if (showPrayers) {
        PrayerTimesDialog(
            times = sunTimes.firstOrNull(),
            dateLabel = PersianCalendar.weekdayNames[PersianCalendar.persianWeekdayIndex(today)] + " " + Formatters.digits("${todayJalali.second}/${todayJalali.first}", persianDigits),
            persianDigits = persianDigits,
            is24h = true,
            city = city,
            onPickCity = { name -> onPrayerCityChange(name) },
            onDismiss = { showPrayers = false }
        )
    }
    if (jumpPicker) {
        JumpPickerDialog(
            year = year.toInt(),
            month = month,
            persianDigits = persianDigits,
            onPick = { y, m ->
                year = y.toLong(); month = m; jumpPicker = false
                // روز انتخاب‌شده را در ماه جدید روی روز ۱ می‌بریم تا فهرست فوری خالی نماند؛ «امروز» همیشه بازگشت دارد
                selectedDay = PersianCalendar.jalaliToEpochDay(y, m, 1)
            },
            onDismiss = { jumpPicker = false }
        )
    }
}

@Composable
private fun SquareIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val tokens = LocalGlassTokens.current
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(tintedSurface(tokens.accent, tokens.isDark, 1.6f)).clickable(onClick = onClick),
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
    hasOccasion: Boolean,
    count: Int,
    persianDigits: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val bg = when {
        isSelected -> tokens.accent
        isToday -> tintedSurface(tokens.accent, tokens.isDark, 1.8f)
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
                .then(if (isToday && !isSelected) Modifier.border(1.dp, tokens.accent, RoundedCornerShape(14.dp)) else Modifier)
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
            // نشانگر مناسبت/تعطیل غیرجمعه: ستارهٔ کوچک زیر عدد (در کنار نقطه‌های ثبت)
            if (hasOccasion) {
                Text(
                    text = "✦",
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    color = if (isSelected) Color.White else if (isHoliday) Color(0xFFD9534F) else readableTint(tokens.accent, tokens.isDark),
                    modifier = Modifier.height(9.dp)
                )
            }
        }
    }
}

@Composable
private fun CalendarLegend(accent: Color, persianDigits: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(accent)); Spacer(Modifier.width(4.dp))
        Text(Formatters.digits("ثبت", persianDigits), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text("✦", fontSize = 9.sp, color = accent, modifier = Modifier.height(12.dp)); Spacer(Modifier.width(4.dp))
        Text(Formatters.digits("مناسبت", persianDigits), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFD9534F))); Spacer(Modifier.width(4.dp))
        Text(Formatters.digits("تعطیل رسمی / جمعه", persianDigits), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** کارت مناسبت‌های روز انتخاب‌شده؛ تعطیل رسمی با برچسب قرمز و مناسبت‌های دیگر با برچسب تقویم. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayOccasionsCard(occasions: List<Occasion>, persianDigits: Boolean, accent: Color) {
    GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✦", fontSize = 13.sp, color = accent)
                Spacer(Modifier.width(6.dp))
                Text(
                    Formatters.digits(if (occasions.size == 1) "مناسبت این روز" else "${occasions.size} مناسبت این روز", persianDigits),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                occasions.forEach { o ->
                    val holiday = o.isHoliday
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (holiday) tintedSurface(Color(0xFFD9534F), LocalGlassTokens.current.isDark, 1.1f) else tintedSurface(accent, LocalGlassTokens.current.isDark, 0.8f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (holiday) {
                                Text(
                                    text = "تعطیل رسمی",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD9534F),
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(tintedSurface(Color(0xFFD9534F), LocalGlassTokens.current.isDark, 1.8f)).padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            } else {
                                Text(
                                    text = if (o.calendar == OccasionCalendar.HIJRI) "قمری" else if (o.calendar == OccasionCalendar.GREGORIAN) "میلادی" else "ایران",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = readableTint(accent, LocalGlassTokens.current.isDark),
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(tintedSurface(accent, LocalGlassTokens.current.isDark, 1.5f)).padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = Formatters.digits(if (holiday) "تعطیل" else if (o.calendar == OccasionCalendar.GREGORIAN) "جهانی" else "مناسبت", persianDigits),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = o.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }
    }
}

/** دیالوگ پرش سریع: انتخاب سال (۱۴۰۳ تا ۱۴۰۸ که دادهٔ مناسبت دارد، به‌علاوه سال جاری) و ماه. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JumpPickerDialog(year: Int, month: Int, persianDigits: Boolean, onPick: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    val accent = LocalGlassTokens.current.accent
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("پرش به ماه و سال", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text("سال", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1403..1408).forEach { y ->
                        PickerChip(label = Formatters.digits(y.toString(), persianDigits), selected = y == year, accent = accent) { onPick(y, month) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("ماه", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..12).forEach { m ->
                        PickerChip(label = PersianCalendar.jalaliMonthName(m), selected = m == month, accent = accent) { onPick(year, m) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}

@Composable
private fun PickerChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) readableTint(accent, LocalGlassTokens.current.isDark) else tintedSurface(accent, LocalGlassTokens.current.isDark, 0.9f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

/* ============================ فال حافظ ============================ */

/** کارت کوچک فال حافظ بالای تقویم: یک بیت + دکمه‌های «تفسیر» و «فال دیگر». */
@Composable
private fun HafezFalCard(fal: HafezFal, accent: Color, onClick: () -> Unit, onNewFal: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        cornerRadius = 24.dp,
        tint = accent,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(icon = ZamanIcons.Notebook, tint = accent, size = 30.dp, iconSize = 15.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "فال حافظ",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = readableTint(accent, LocalGlassTokens.current.isDark),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "برای تفسیر بزن",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                fal.verse.text,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 22.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** پنجرهٔ شرح فال: بیت کامل، شماره غزل و تفسیر کوتاه با دکمه‌های بزرگ «فال دیگر» و «بستن». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HafezFalDialog(fal: HafezFal, persianDigits: Boolean, onNewFal: () -> Unit, onDismiss: () -> Unit) {
    val accent = LocalGlassTokens.current.accent
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), cornerRadius = 28.dp, alpha = 1f, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Sparkle, tint = accent, size = 34.dp, iconSize = 17.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("فال حافظ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    fal.verse.first,
                    style = MaterialTheme.typography.titleSmall.copy(lineHeight = 26.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    fal.verse.second,
                    style = MaterialTheme.typography.titleSmall.copy(lineHeight = 26.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (fal.verse.ghazal > 0) "غزل " + Formatters.digits(fal.verse.ghazal.toString(), persianDigits) + " · " + Formatters.digits("${fal.index + 1} از ${Hafez.count}", persianDigits)
                    else Formatters.digits("${fal.index + 1} از ${Hafez.count}", persianDigits) + " بیت برگزیده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Spacer(Modifier.height(12.dp))
                Text(
                    "شرح بیت",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = readableTint(accent, LocalGlassTokens.current.isDark),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    fal.verse.interpretation,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 23.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
                // دکمه‌ها هم‌عرض و بلند؛ «بستن» هم‌اندازهٔ «فال دیگر» تا با انگشت راحت لمس شود
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GradientButton(
                        text = "فال دیگر",
                        modifier = Modifier.weight(1f),
                        onClick = onNewFal,
                        colors = listOf(accent),
                        height = 56.dp
                    )
                    GlassPillAccentButton("بستن", accent, onDismiss, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Text("شرح‌ها پیام‌های امروزی و آزادند؛ فال مایهٔ دلخوشی است.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

/** دکمهٔ کپسولی بزرگ با زمینهٔ کم‌رنگ؛ ارتفاع ۵۶dp برای لمس راحت. */
@Composable
private fun GlassPillAccentButton(text: String, accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dark = LocalGlassTokens.current.isDark
    Box(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(50))
            .background(tintedSurface(accent, dark, 1.6f))
            .border(1.5.dp, accent, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = readableTint(accent, dark)) }
}

/* ============================ اوقات شرعی ============================ */

/** نوار باریک اوقات شرعی زیر فال: اذان بعدی و ساعت آن برای شهر انتخاب‌شده؛ لمس = جدول کامل اوقات امروز. */
@Composable
private fun PrayerStrip(next: Pair<String, java.time.ZonedDateTime>?, persianDigits: Boolean, is24h: Boolean, accent: Color, cityName: String = "تهران", onClick: () -> Unit) {
    val readable = readableTint(accent, LocalGlassTokens.current.isDark)
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        cornerRadius = 24.dp,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon = ZamanIcons.Clock, tint = accent, size = 30.dp, iconSize = 15.dp)
            Spacer(Modifier.width(8.dp))
            Text("اوقات شرعی · $cityName", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            if (next != null) {
                Text(
                    text = "‏" + Formatters.digits(next.first.replace("اذان ", ""), persianDigits) + "  " + Formatters.digits(clockLabel(next.second, is24h), persianDigits),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = readable
                )
            } else {
                Text("مشاهدهٔ اوقات", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = readable)
            }
        }
    }
}

/** ساعت به قالب ۲۴ساعته یا ۱۲ساعته با AM/PM فارسی. */
private fun clockLabel(t: java.time.ZonedDateTime, is24h: Boolean): String {
    return if (is24h) String.format(java.util.Locale.US, "%02d:%02d", t.hour, t.minute)
    else {
        val h = t.hour % 12
        val hour12 = if (h == 0) 12 else h
        val suffix = if (t.hour < 12) "ق.ظ" else "ب.ظ"
        String.format(java.util.Locale.US, "%d:%02d", hour12, t.minute) + " " + suffix
    }
}

/** جدول کامل اوقات شرعی امروز برای شهر انتخاب‌شده + انتخابگر جست‌وجوشوندهٔ شهرها. */
@Composable
private fun PrayerTimesDialog(times: PrayerTimesData?, dateLabel: String, persianDigits: Boolean, is24h: Boolean, city: PrayerTimes.City, onPickCity: (String) -> Unit, onDismiss: () -> Unit) {
    val accent = LocalGlassTokens.current.accent
    val dark = LocalGlassTokens.current.isDark
    val readableAccent = readableTint(accent, dark)
    val now = remember(times, city) { java.time.ZonedDateTime.now(ZoneId.systemDefault()) }
    var showCityPicker by remember { mutableStateOf(false) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp), cornerRadius = 28.dp, alpha = 1f, contentPadding = PaddingValues(18.dp)) {
            Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Clock, tint = accent, size = 34.dp, iconSize = 17.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("اوقات شرعی امروز", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(dateLabel + " · " + city.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                // ردیف انتخاب شهر: لمس = فهرست کامل شهرهای ایران با جست‌وجو
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tintedSurface(accent, dark, 1.3f))
                        .clickable { showCityPicker = true }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("شهر", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(city.name + " · " + city.province, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = readableAccent)
                    }
                    Text("تغییر شهر ▾", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = readableAccent)
                }
                Spacer(Modifier.height(10.dp))
                if (times == null) {
                    Text("اوقات شرعی برای این موقعیت قابل محاسبه نیست.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val rows = listOf(
                        Triple("اذان صبح", times.fajr, readableAccent),
                        Triple("طلوع آفتاب", times.sunrise, MaterialTheme.colorScheme.onSurfaceVariant),
                        Triple("اذان ظهر", times.dhuhr, readableAccent),
                        Triple("اذان عصر", times.asr, readableAccent),
                        Triple("غروب آفتاب", times.sunset, MaterialTheme.colorScheme.onSurfaceVariant),
                        Triple("اذان مغرب", times.maghrib, readableAccent),
                        Triple("اذان عشاء", times.isha, readableAccent),
                        Triple("نیمه‌شب شرعی", times.midnight, MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    rows.forEachIndexed { i, (name, time, color) ->
                        val passed = !time.isAfter(now)
                        val nextOne = !passed && (i == 0 || !rows[i - 1].second.isAfter(now))
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (nextOne) tintedSurface(accent, dark, 1.4f) else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(if (passed) MaterialTheme.colorScheme.outline else color))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (nextOne) FontWeight.Bold else FontWeight.Medium,
                                color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (nextOne) {
                                Text("بعدی", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = readableAccent)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                Formatters.digits(clockLabel(time, is24h), persianDigits),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else color
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val lat = Formatters.digits(String.format(java.util.Locale.US, "%.2f", city.latitude), persianDigits).replace(".", "٫")
                    val lon = Formatters.digits(String.format(java.util.Locale.US, "%.2f", city.longitude), persianDigits).replace(".", "٫")
                    Text(
                        "محاسبهٔ نجومی مستقل برای موقعیت ${city.name} (${lat} شمالی، ${lon} شرقی)؛ ممکن است چند دقیقه با اوقات رسمی اختلاف داشته باشد.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(14.dp))
                GradientButton(
                    text = "بستن",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss,
                    colors = listOf(accent),
                    height = 56.dp
                )
            }
        }
    }
    if (showCityPicker) {
        PrayerCityPickerDialog(
            current = city,
            persianDigits = persianDigits,
            accent = accent,
            onPick = { key -> showCityPicker = false; onPickCity(key) },
            onDismiss = { showCityPicker = false }
        )
    }
}

/** یکسان‌سازی نام برای جست‌وجو: حذف نیم‌فاصله/فاصله و تفاوت‌های «ی/ک/آ/ه» فارسی و عربی. */
private fun normalizeCityQuery(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input.lowercase()) {
        val c = when (ch) {
            'ي', 'ئ', 'ى' -> 'ی'
            'ك' -> 'ک'
            'أ', 'إ', 'آ', 'ٱ' -> 'ا'
            'ۀ', 'ة' -> 'ه'
            'ؤ' -> 'و'
            '٫' -> '.'
            else -> ch
        }
        if (c.isLetterOrDigit()) sb.append(c)
    }
    return sb.toString()
}

/** فهرست کامل شهرهای ایران (بیش از ۱۳۰۰ شهر) با جست‌وجوی نام شهر یا استان. */
@Composable
private fun PrayerCityPickerDialog(current: PrayerTimes.City, persianDigits: Boolean, accent: Color, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val dark = LocalGlassTokens.current.isDark
    val readableAccent = readableTint(accent, dark)
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = normalizeCityQuery(query)
        if (q.isEmpty()) PrayerTimes.cities
        else PrayerTimes.cities.filter { normalizeCityQuery(it.name).contains(q) || normalizeCityQuery(it.province).contains(q) }
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(query) { listState.scrollToItem(0) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 28.dp).imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("انتخاب شهر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("شهر را جست‌وجو کنید یا از فهرست برگزینید", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(tintedSurface(accent, dark, 1.6f)).clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) { Text("✕", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = readableAccent) }
                    }
                    Spacer(Modifier.height(12.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp)).background(tintedSurface(accent, dark, 1.0f)).padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (query.isEmpty()) {
                                    Text("جست‌وجو: نام شهر یا استان…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                inner()
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (query.isBlank()) Formatters.digits("${filtered.size} شهر", persianDigits)
                        else Formatters.digits("${filtered.size} نتیجه", persianDigits),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("شهری با این نام پیدا نشد؛ املای دیگری را امتحان کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    } else {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                            items(filtered, key = { it.province + "|" + it.name }) { c ->
                                val selected = c.name == current.name && c.province == current.province
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) tintedSurface(accent, dark, 1.8f) else Color.Transparent)
                                        .clickable { onPick(PrayerTimes.cityKey(c)) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, color = if (selected) readableAccent else MaterialTheme.colorScheme.onSurface)
                                        Text(c.province, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (selected) Text("✓ انتخاب فعلی", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = readableAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
