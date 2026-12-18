package ir.zamandar.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.AppSettings
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.GlassQuality
import ir.zamandar.core.domain.model.ThemeMode
import android.os.Build

/**
 * صفحه تنظیمات زمان‌دار: ظاهر، شیشه، تقویم و اعداد، یادآورها، گاوصندوق و پشتیبان.
 * ظاهر و تقویم فوراً روی vm.updateSettings اعمال و ذخیره می‌شوند.
 * بخش‌هایی که به لایه‌های امنیتی/فایل نیاز دارند (گاوصندوق و پشتیبان‌گیری) با callback به لایه برنامه وصل می‌شوند.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    dark: Boolean,
    notificationsAllowed: Boolean,
    vaultUnlocked: Boolean,
    onBack: () -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val persian = settings.showPersianDigits
    ScrollContainer(modifier) {
        item { PageHeader(title = "تنظیمات", subtitle = "ظاهر، تقویم، امنیت و پشتیبان", onBack = onBack) }

        item {
            SectionCard("ظاهر", ZamanIcons.Palette, "تم و رنگ برنامه را همان‌طور که دوست داری تنظیم کن") {
                Label("حالت نمایش")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        GlassPill(selected = settings.themeMode == mode, tint = tokens.accent, onClick = { onUpdate { it.copy(themeMode = mode) } }) {
                            Text(mode.title, style = MaterialTheme.typography.labelMedium, color = if (settings.themeMode == mode) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Label("رنگ اصلی")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ir.zamandar.core.domain.model.Palette.colors.forEach { hex ->
                        val argb = 0xFF000000L or hex.removePrefix("#").toLong(16)
                        val selected = (settings.accentArgb and 0xFFFFFF) == (argb and 0xFFFFFF)
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .background(Color(argb))
                                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { onUpdate { it.copy(accentArgb = argb) } },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Filled.Check, contentDescription = "انتخاب‌شده", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Label("پس‌زمینه")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("بنفش-آبی", "غروب", "اقیانوس", "زمرد").forEachIndexed { i, name ->
                        GlassPill(selected = settings.backgroundStyle == i, tint = tokens.accent, onClick = { onUpdate { it.copy(backgroundStyle = i) } }) {
                            Text(name, style = MaterialTheme.typography.labelMedium, color = if (settings.backgroundStyle == i) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SliderRow("شفافیت شیشه", settings.glassAlpha, 0.25f..0.90f, persian, onPercent = { v -> onUpdate { it.copy(glassAlpha = v) } })
                SliderRow("گردی گوشه‌ها", settings.cornerRadiusDp, 8f..36f, persian, onPercent = { v -> onUpdate { it.copy(cornerRadiusDp = v) } }, showPercent = false)
                SliderRow("بزرگی فونت", settings.fontScale, 0.85f..1.25f, persian, onPercent = { v -> onUpdate { it.copy(fontScale = v) } }, showPercent = false)
            }
        }

        item {
            SectionCard("کیفیت شیشه", ZamanIcons.Sparkle, "بر اساس قدرت گوشی انتخاب کن") {
                GlassQuality.entries.forEach { q ->
                    val selected = settings.glassQuality == q
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).clickable { onUpdate { it.copy(glassQuality = q) } }.padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (selected) tokens.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) { if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(tokens.accent)) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(q.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text(q.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                SwitchRow("کاهش شفافیت", "برای خوانایی بیشتر یا گوشی‌های ضعیف", settings.reduceTransparency) { v -> onUpdate { it.copy(reduceTransparency = v) } }
            }
        }

        item {
            SectionCard("تقویم و اعداد", ZamanIcons.Clock, "نمایش تاریخ و عددها") {
                Label("تقویم")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalendarSystem.entries.forEach { c ->
                        val label = if (c == CalendarSystem.JALALI) "شمسی" else "میلادی"
                        GlassPill(selected = settings.calendarSystem == c, tint = tokens.accent, onClick = { onUpdate { it.copy(calendarSystem = c) } }) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (settings.calendarSystem == c) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                SwitchRow("اعداد فارسی", "نمایش ۱۲۳ به‌جای 123", settings.showPersianDigits) { v -> onUpdate { it.copy(showPersianDigits = v) } }
                SwitchRow("ساعت ۲۴ ساعته", "نمایش ۲۳:۴۵ به‌جای ۱۱:۴۵ ب.ظ", settings.timeFormat24h) { v -> onUpdate { it.copy(timeFormat24h = v) } }
            }
        }

        item {
            SectionCard("یادآورها", ZamanIcons.Clock, "اعلان و زنگ") {
                SwitchRow(if (notificationsAllowed) "اعلان‌ها فعال است" else "اعلان‌ها خاموش است", "برای زنگ یادآورها به اعلان‌ها نیاز داریم", notificationsAllowed) { _ -> onRequestNotifications() }
            }
        }

        item {
            SectionCard("گاوصندوق رمزها", ZamanIcons.Vault, "محل امن رمز عبورها و اطلاعات حساس، جدا از زمان‌دارها") {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpenVault).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBubble(icon = Icons.Filled.Lock, tint = tokens.accent, size = 40.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (vaultUnlocked) "ورود به گاوصندوق" else "گاوصندوق قفل است", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("رمزها با کلید گوشی (Keystore) و AES-256 رمزنگاری می‌شوند", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("باز کردن", style = MaterialTheme.typography.labelMedium, color = tokens.accent)
                }
            }
        }

        item {
            SectionCard("پشتیبان و خروجی", ZamanIcons.Cloud, "از داده‌هایت نسخه پشتیبان امن بگیر یا خروجی اکسل و ورد بساز") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassPill(modifier = Modifier.weight(1f), tint = tokens.accent, onClick = onOpenBackup) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ZamanIcons.Upload, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("پشتیبان", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    GlassPill(modifier = Modifier.weight(1f), tint = tokens.accent, onClick = onOpenExport) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(ZamanIcons.Download, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروجی اکسل/ورد", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                SwitchRow("پشتیبان خودکار", "یادآوری دوره‌ای پشتیبان‌گیری", settings.autoBackup) { v -> onUpdate { it.copy(autoBackup = v) } }
            }
        }

        item {
            SectionCard("راهنما و درباره", ZamanIcons.Book, "آموزش و اطلاعات برنامه") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassPill(modifier = Modifier.weight(1f), onClick = onOpenGuide) { Text("راهنمای استفاده", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface) }
                    GlassPill(modifier = Modifier.weight(1f), onClick = onOpenAbout) { Text("درباره زمان‌دار", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
        item {
            Text(
                text = "زمان‌دار · نسخه ۱.۰.۰ · ساخته‌شده برای نگه‌داشتن روزهای خوب",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/* --- helpers --- */

@Composable
private fun ScrollContainer(modifier: Modifier, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
private fun SectionCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, subtitle: String, content: @Composable () -> Unit) {
    val tokens = LocalGlassTokens.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            IconBubble(icon = icon, tint = tokens.accent, size = 38.dp, iconSize = 19.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        GlassCard(cornerRadius = 24.dp, contentPadding = PaddingValues(14.dp)) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, persian: Boolean, onPercent: (Float) -> Unit, showPercent: Boolean = true) {
    val tokens = LocalGlassTokens.current
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            val shown = if (showPercent) "${((value - range.start) / (range.endInclusive - range.start) * 100).toInt().coerceIn(0, 100)}٪" else Formatters.digits("%.2f".format(value), persian)
            Text(shown, style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = { onPercent(it) },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
            )
        )
    }
}
