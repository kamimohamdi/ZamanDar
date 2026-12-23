package ir.zamandar.feature.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GradientButton
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import ir.zamandar.core.domain.calendar.PrayerTimes
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.WeatherCodes
import ir.zamandar.core.domain.model.WeatherKind
import ir.zamandar.core.domain.model.WeatherRecord
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * هوای روز انتخاب‌شده در تب تاریخ. فقط با لمس کاربر دریافت می‌شود و پس از موفقیت همان روز
 * به‌صورت رمزنگاری‌شده روی دستگاه می‌ماند. برای آینده داده‌ای ساخته یا نمایش داده نمی‌شود.
 */
@Composable
internal fun WeatherCard(
    selectedDay: Long,
    today: Long,
    record: WeatherRecord?,
    busy: Boolean,
    message: String?,
    persianDigits: Boolean,
    onUseLocation: (Long) -> Unit,
    onManualCity: (Long, Double, Double, String) -> Unit,
    onClearMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val accent = tokens.accent
    val future = selectedDay > today
    var showCityPicker by rememberSaveable { mutableStateOf(false) }
    val canRequest = !future && !busy
    GlassCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        cornerRadius = 26.dp,
        tint = accent,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("هوای این روز", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.width(8.dp))
                if (record?.isArchive == true) WeatherBadge("آرشیو", accent)
                if (record?.manual == true) WeatherBadge("شهر انتخابی", accent)
            }
            Spacer(Modifier.height(10.dp))
            if (future) {
                Text(
                    "هوا فقط برای امروز و روزهای گذشته در دسترس است.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (record == null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    WeatherArt(WeatherKind.UNKNOWN, Modifier.size(76.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("هوای این روز ثبت نشده", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (selectedDay == today) "هوای امروز را از موقعیت فعلی گوشی یا شهر دلخواهت دریافت کن؛ روی همین دستگاه می‌ماند."
                            else "می‌توانی هوای این روز گذشته را از آرشیو دریافت کنی یا شهر دیگری را برگزینی.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = if (busy) "در حال دریافت هوا…" else if (selectedDay == today) "ثبت هوای امروز" else "دریافت هوای این روز",
                    onClick = { if (canRequest) onUseLocation(selectedDay) },
                    enabled = canRequest,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                WeatherSecondary("انتخاب شهر دستی", canRequest) { showCityPicker = true }
            } else {
                WeatherDetails(record, persianDigits, accent)
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = if (busy) "در حال دریافت هوا…" else if (record.isArchive) "به‌روزرسانی از آرشیو" else "به‌روزرسانی هوا",
                    onClick = {
                        if (canRequest) {
                            // گزارش ذخیره‌شده شهر دستی را دوباره از همان شهر به‌روز کن، نه از موقعیت گوشی.
                            if (record.manual) onManualCity(selectedDay, record.latitude, record.longitude, record.locationName)
                            else onUseLocation(selectedDay)
                        }
                    },
                    enabled = canRequest,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                WeatherSecondary("تغییر شهر", canRequest) { showCityPicker = true }
                Spacer(Modifier.height(10.dp))
                Text(
                    "این گزارش برای همین روز روی دستگاه ذخیره شده است.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (busy) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("در حال دریافت هوا…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            val note = message?.takeIf { it.isNotBlank() }
            if (note != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(tintedSurface(accent, tokens.isDark)).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(note, style = MaterialTheme.typography.bodySmall, color = readableTint(accent, tokens.isDark), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "بستن",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = readableTint(accent, tokens.isDark),
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClearMessage).padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                "منبع: Open-Meteo · فقط با درخواست تو",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
    if (showCityPicker) {
        WeatherCityPicker(accent = accent, onPick = { city ->
            showCityPicker = false
            onManualCity(selectedDay, city.latitude, city.longitude, city.name)
        }, onDismiss = { showCityPicker = false })
    }
}

@Composable
private fun WeatherBadge(text: String, accent: Color) {
    val dark = LocalGlassTokens.current.isDark
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = readableTint(accent, dark),
        modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(50)).background(tintedSurface(accent, dark, 1.3f)).padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun WeatherSecondary(text: String, enabled: Boolean, onClick: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val dark = tokens.isDark
    val bg = if (!enabled) (if (dark) Color(0xFF202331) else Color(0xFFE8E4F0)) else (if (dark) Color(0xFF202331) else Color(0xFFF1EEF8))
    val fg = if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant else readableTint(tokens.accent, dark)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(16.dp)).background(bg)
            .border(1.dp, if (dark) Color(0xFF323648) else Color(0xFFDCD6E8), RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = fg, textAlign = TextAlign.Center)
    }
}

private fun formatTemperature(value: Double): String = String.format(Locale.US, "%.0f°", value)

@Composable
private fun WeatherDetails(record: WeatherRecord, persianDigits: Boolean, accent: Color) {
    val dark = LocalGlassTokens.current.isDark
    val zone = remember { ZoneId.systemDefault() }
    val current = record.temperatureC
    val dailyMax = record.maxC
    val dailyMin = record.minC
    val apparent = record.apparentC
    val kind = remember(record.conditionCode) { WeatherCodes.kindOf(record.conditionCode) }
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WeatherArt(kind, Modifier.size(92.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (current != null) {
                    Text(Formatters.digits(formatTemperature(current), persianDigits), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 40.sp, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                } else if (dailyMax != null) {
                    Text("بیشینهٔ روز", style = MaterialTheme.typography.labelSmall, color = secondary)
                    Text(Formatters.digits(formatTemperature(dailyMax), persianDigits), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                } else if (dailyMin != null) {
                    Text("کمینهٔ روز", style = MaterialTheme.typography.labelSmall, color = secondary)
                    Text(Formatters.digits(formatTemperature(dailyMin), persianDigits), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 38.sp, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                }
                Text(WeatherCodes.labelOf(record.conditionCode), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(ZamanIcons.Pin, contentDescription = null, tint = readableTint(accent, dark), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(record.locationName.ifBlank { "موقعیت فعلی" }, style = MaterialTheme.typography.labelMedium, color = secondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val metrics = buildList {
            if (dailyMax != null) add("بیشینه" to Formatters.digits(formatTemperature(dailyMax), persianDigits))
            if (dailyMin != null) add("کمینه" to Formatters.digits(formatTemperature(dailyMin), persianDigits))
            if (apparent != null) add((if (record.isArchive) "میانگین احساس دما" else "احساس دما") to Formatters.digits(formatTemperature(apparent), persianDigits))
            if (record.humidity != null) add("رطوبت" to Formatters.digits("${record.humidity}٪", persianDigits))
            if (record.windKmh != null) add("باد" to Formatters.digits(String.format(Locale.US, "%.0f", record.windKmh) + " km/h", persianDigits))
        }
        if (metrics.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((label, value) in metrics.take(3)) {
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(tintedSurface(accent, dark, 0.75f)).padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    }
                }
            }
            if (metrics.size > 3) {
                Spacer(Modifier.height(6.dp))
                Text(metrics.drop(3).joinToString("  ·  ") { "${it.first}: ${it.second}" }, style = MaterialTheme.typography.labelSmall, color = secondary)
            }
        }
        val fetched = record.fetchedAtMillis.takeIf { it > 0L }?.let { Instant.ofEpochMilli(it).atZone(zone) }
        if (fetched != null) {
            val whenText = Formatters.digits("${String.format(Locale.US, "%02d:%02d", fetched.hour, fetched.minute)}", persianDigits)
            val dayText = Formatters.formatDate(record.epochDay, ir.zamandar.core.domain.model.CalendarSystem.JALALI, persianDigits)
            Text("دریافت: $dayText، ساعت $whenText" + if (record.isArchive) " · آرشیو ممکن است دمای کنونی، رطوبت یا باد را نداشته باشد." else "", style = MaterialTheme.typography.labelSmall, color = secondary, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** نقش‌مایهٔ هندسی مینیمال؛ همهٔ شکل‌ها مات و بدون تصویر یا کتابخانه بیرونی‌اند. */
@Composable
private fun WeatherArt(kind: WeatherKind, modifier: Modifier = Modifier) {
    val dark = LocalGlassTokens.current.isDark
    val accent = LocalGlassTokens.current.accent
    val gold = if (dark) Color(0xFFE7B86A) else Color(0xFF9A6415)
    val cloud = if (dark) Color(0xFFD5DDF2) else Color(0xFF43546F)
    val cool = if (dark) Color(0xFF8FC5DB) else Color(0xFF266B8A)
    val storm = if (dark) Color(0xFFF2C76E) else Color(0xFF875510)
    val mist = if (dark) Color(0xFFA8B8CC) else Color(0xFF4F657F)
    val bg = tintedSurface(accent, dark, 1.45f)
    Box(modifier.clip(RoundedCornerShape(28.dp)).background(bg), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width
            val h = size.height
            val stroke = (w * 0.038f).coerceAtLeast(1.6.dp.toPx())
            fun sun(cx: Float, cy: Float, r: Float) {
                drawCircle(gold, r, Offset(cx, cy))
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45).toDouble())
                    val c = Math.cos(a).toFloat(); val s = Math.sin(a).toFloat()
                    drawLine(gold, Offset(cx + c * r * 1.38f, cy + s * r * 1.38f), Offset(cx + c * r * 1.9f, cy + s * r * 1.9f), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }
            fun cloud(cx: Float, cy: Float, s: Float, color: Color) {
                // ابر از سه دایره و خط افقی مات؛ بدون سایه یا لبهٔ نیمه‌شفاف
                drawCircle(color, s * 0.28f, Offset(cx - s * 0.24f, cy + s * 0.03f))
                drawCircle(color, s * 0.38f, Offset(cx + s * 0.02f, cy - s * 0.14f))
                drawCircle(color, s * 0.25f, Offset(cx + s * 0.34f, cy + s * 0.04f))
                drawRoundRect(color, Offset(cx - s * 0.24f, cy + s * 0.02f), androidx.compose.ui.geometry.Size(s * 0.60f, s * 0.28f), androidx.compose.ui.geometry.CornerRadius(s * 0.12f))
            }
            fun drops(count: Int, yStart: Float, color: Color) {
                for (i in 0 until count) {
                    val x = w * (0.34f + i * 0.16f)
                    val y = yStart + ((i % 3) * h * 0.04f)
                    drawLine(color, Offset(x + w * 0.02f, y), Offset(x, y + h * 0.11f), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }
            when (kind) {
                WeatherKind.CLEAR -> { sun(w * 0.5f, h * 0.5f, w * 0.21f) }
                WeatherKind.PARTLY -> { sun(w * 0.63f, h * 0.35f, w * 0.17f); cloud(w * 0.43f, h * 0.56f, w * 0.78f, cloud) }
                WeatherKind.CLOUDY -> { cloud(w * 0.44f, h * 0.48f, w * 0.78f, cloud); cloud(w * 0.55f, h * 0.58f, w * 0.56f, cool) }
                WeatherKind.FOG -> { cloud(w * 0.5f, h * 0.42f, w * 0.74f, mist); for (i in 0 until 3) { val y = h * (0.63f + i * 0.085f); drawLine(mist, Offset(w * (0.23f + i * 0.04f), y), Offset(w * (0.77f - i * 0.035f), y), strokeWidth = stroke, cap = StrokeCap.Round) } }
                WeatherKind.DRIZZLE -> { cloud(w * 0.5f, h * 0.39f, w * 0.72f, cloud); drops(3, h * 0.62f, cool) }
                WeatherKind.RAIN -> { cloud(w * 0.5f, h * 0.39f, w * 0.72f, cloud); drops(3, h * 0.64f, cool) }
                WeatherKind.SHOWERS -> { sun(w * 0.34f, h * 0.32f, w * 0.12f); cloud(w * 0.53f, h * 0.45f, w * 0.68f, cloud); drops(3, h * 0.66f, cool) }
                WeatherKind.SNOW, WeatherKind.SNOW_SHOWERS -> { if (kind == WeatherKind.SNOW_SHOWERS) sun(w * 0.32f, h * 0.30f, w * 0.12f); cloud(w * 0.5f, h * 0.4f, w * 0.71f, cloud); for (i in 0 until 3) { val cx = w * (0.32f + i * 0.17f); val cy = h * (0.7f + (i % 2) * 0.06f); drawCircle(cool, w * 0.045f, Offset(cx, cy)) } }
                WeatherKind.STORM -> { cloud(w * 0.5f, h * 0.38f, w * 0.72f, cloud); val bolt = Path().apply { moveTo(w * 0.55f, h * 0.52f); lineTo(w * 0.4f, h * 0.72f); lineTo(w * 0.51f, h * 0.72f); lineTo(w * 0.44f, h * 0.93f); lineTo(w * 0.64f, h * 0.65f); lineTo(w * 0.52f, h * 0.65f); close() }; drawPath(bolt, storm); drops(2, h * 0.78f, cool) }
                WeatherKind.UNKNOWN -> { drawCircle(accent, w * 0.25f, Offset(w * 0.5f, h * 0.5f), style = Stroke(width = stroke)); drawCircle(readableTint(accent, dark), w * 0.05f, Offset(w * 0.5f, h * 0.5f)) }
            }
        }
    }
}

private fun normalizeWeatherCity(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input.lowercase()) {
        val c = when (ch) {
            'ي', 'ئ', 'ى' -> 'ی'
            'ك' -> 'ک'
            'أ', 'إ', 'آ', 'ٱ' -> 'ا'
            'ۀ', 'ة' -> 'ه'
            'ؤ' -> 'و'
            else -> ch
        }
        if (c.isLetterOrDigit()) sb.append(c)
    }
    return sb.toString()
}

/** انتخاب شهر دستی از فهرست شهرهای ایران؛ بدون نیاز به مجوز موقعیت. */
@Composable
private fun WeatherCityPicker(accent: Color, onPick: (PrayerTimes.City) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query) {
        val q = normalizeWeatherCity(query)
        if (q.isEmpty()) PrayerTimes.cities
        else PrayerTimes.cities.filter { normalizeWeatherCity(it.name).contains(q) || normalizeWeatherCity(it.province).contains(q) }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(query) { listState.scrollToItem(0) }
    val dark = LocalGlassTokens.current.isDark
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 28.dp).imePadding(), contentAlignment = Alignment.Center) {
            Surface(Modifier.fillMaxWidth().fillMaxHeight(0.9f), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, tonalElevation = 0.dp) {
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("انتخاب شهر برای هوا", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("شهر را جست‌وجو کن یا از فهرست برگزین", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(Modifier.size(44.dp).clip(CircleShape).background(tintedSurface(accent, dark)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                            Text("✕", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = readableTint(accent, dark))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp)).background(tintedSurface(accent, dark, 1.1f)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) Text("جست‌وجو: نام شهر یا استان…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                inner()
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (query.isBlank()) Formatters.digits("${filtered.size} شهر", true) else Formatters.digits("${filtered.size} نتیجه", true),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("شهری با این نام پیدا نشد؛ املای دیگری را امتحان کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    } else {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                            items(filtered, key = { it.province + "|" + it.name }) { c ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp))
                                        .background(if (normalizeWeatherCity(c.name) == normalizeWeatherCity(query)) tintedSurface(accent, dark, 1.2f) else Color.Transparent)
                                        .clickable { onPick(c) }.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(c.province, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("انتخاب", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = readableTint(accent, dark))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
