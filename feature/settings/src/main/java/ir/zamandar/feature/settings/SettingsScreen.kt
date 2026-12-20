package ir.zamandar.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.AppFontOptions
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.AppLanguage
import ir.zamandar.core.domain.model.AppSettings
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.GlassQuality
import ir.zamandar.core.domain.model.ThemeMode

/**
 * صفحه تنظیمات زمان‌دار ۱.۱.۰ — تب‌بندی‌شده: ظاهر، تقویم، یادآورها، امنیت، پشتیبان و به‌روزرسانی.
 * هر تغییر ظاهری فوراً روی vm.updateSettings اعمال و ذخیره می‌شود. مجوزها و به‌روزرسانی
 * از طریق callbackهای ریشه برنامه مدیریت می‌شوند.
 */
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
    modifier: Modifier = Modifier,
    exactAlarmAllowed: Boolean = true,
    currentVersion: String = "1.1.3",
    onOpenSystemNotificationSettings: (() -> Unit)? = null,
    onRequestExactAlarm: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    val persian = settings.showPersianDigits
    val tabs = listOf("ظاهر", "تقویم", "یادآورها", "امنیت", "پشتیبان", "به‌روزرسانی")
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier.fillMaxSize()) {
        PageHeader(title = "تنظیمات", subtitle = "ظاهر، تقویم، یادآورها، امنیت و پشتیبان", onBack = onBack)
        // نوار تب‌های شیشه‌ای با اسکرول افقی؛ تب فعال با قرص اکسنت مشخص می‌شود
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                val selected = selectedTab == index
                GlassPill(selected = selected, tint = tokens.accent, onClick = { selectedTab = index }) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        when (selectedTab) {
            0 -> AppearanceTab(settings, persian, onUpdate, modifier)
            1 -> CalendarTab(settings, persian, onUpdate, modifier)
            2 -> RemindersTab(settings, notificationsAllowed, exactAlarmAllowed, onUpdate, onRequestNotifications, onOpenSystemNotificationSettings, onRequestExactAlarm, modifier)
            3 -> SecurityTab(vaultUnlocked, onOpenVault, modifier)
            4 -> BackupTab(settings, persian, onUpdate, onOpenBackup, onOpenExport, modifier)
            else -> UpdateTab(currentVersion, onOpenAbout, onOpenGuide, modifier)
        }
    }
}


/* ============================ ظاهر ============================ */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceTab(settings: AppSettings, persian: Boolean, onUpdate: ((AppSettings) -> AppSettings) -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    SettingsList(modifier) {
        item {
            SectionCard("حالت نمایش", ZamanIcons.Palette, "تم و رنگ برنامه را همان‌طور که دوست داری") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        GlassPill(selected = settings.themeMode == mode, tint = tokens.accent, onClick = { onUpdate { it.copy(themeMode = mode) } }) {
                            Text(mode.title, style = MaterialTheme.typography.labelMedium, color = if (settings.themeMode == mode) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Label("رنگ اصلی")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ir.zamandar.core.domain.model.Palette.colors.forEach { hex ->
                        val argb = 0xFF000000L or hex.removePrefix("#").toLong(16)
                        val selected = (settings.accentArgb and 0xFFFFFF) == (argb and 0xFFFFFF)
                        Box(
                            Modifier.size(36.dp).clip(CircleShape)
                                .background(Color(argb))
                                .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable { onUpdate { it.copy(accentArgb = argb) } },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Filled.Check, contentDescription = "انتخاب‌شده", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Label("پس‌زمینه")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("بنفش-آبی", "غروب", "اقیانوس", "زمرد").forEachIndexed { i, name ->
                        GlassPill(selected = settings.backgroundStyle == i, tint = tokens.accent, onClick = { onUpdate { it.copy(backgroundStyle = i) } }) {
                            Text(name, style = MaterialTheme.typography.labelMedium, color = if (settings.backgroundStyle == i) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                SliderRow("شفافیت شیشه", settings.glassAlpha, 0.25f..0.90f, persian, onPercent = { v -> onUpdate { it.copy(glassAlpha = v) } })
                SliderRow("گردی گوشه‌ها", settings.cornerRadiusDp, 8f..36f, persian, onPercent = { v -> onUpdate { it.copy(cornerRadiusDp = v) } }, showPercent = false)
                SliderRow("بزرگی فونت", settings.fontScale, 0.85f..1.25f, persian, onPercent = { v -> onUpdate { it.copy(fontScale = v) } }, showPercent = false)
            }
        }
        item {
            SectionCard("فونت فارسی", ZamanIcons.Notebook, "فونتی که متن‌های برنامه با آن نمایش داده می‌شود") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFontOptions.forEach { (id, title) ->
                        val selected = settings.persianFont == id
                        GlassPill(selected = selected, tint = tokens.accent, onClick = { onUpdate { it.copy(persianFont = id) } }) {
                            Text(title, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SwitchRow("اعداد فارسی", "نمایش ۱۲۳ به‌جای 123", settings.showPersianDigits) { v -> onUpdate { it.copy(showPersianDigits = v) } }
            }
        }
        item {
            SectionCard("زبان", ZamanIcons.Translate, "زبان رابط کاربری") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        GlassPill(selected = settings.language == lang, tint = tokens.accent, onClick = { onUpdate { it.copy(language = lang) } }) {
                            Text(lang.title, style = MaterialTheme.typography.labelMedium, color = if (settings.language == lang) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("تغییر زبان جهت چیدمان (راست‌به‌چپ/چپ‌به‌راست) را عوض می‌کند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            SectionCard("انیمیشن و حرکت", ZamanIcons.Hourglass, "سرعت و میزان حرکت رابط") {
                SliderRow("سرعت انیمیشن", settings.animationSpeed, 0.5f..2.0f, persian, onPercent = { v -> onUpdate { it.copy(animationSpeed = v) } }, showPercent = false)
                SwitchRow("کاهش حرکت", "انیمیشن‌ها را برای دسترس‌پذیری کم کن", settings.reduceMotion) { v -> onUpdate { it.copy(reduceMotion = v) } }
            }
        }
    }
}

/* ============================ تقویم ============================ */
@Composable
private fun CalendarTab(settings: AppSettings, persian: Boolean, onUpdate: ((AppSettings) -> AppSettings) -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    SettingsList(modifier) {
        item {
            SectionCard("تقویم", ZamanIcons.Clock, "نمایش تاریخ‌ها") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalendarSystem.entries.forEach { c ->
                        val label = if (c == CalendarSystem.JALALI) "شمسی (جلالی)" else "میلادی"
                        GlassPill(selected = settings.calendarSystem == c, tint = tokens.accent, onClick = { onUpdate { it.copy(calendarSystem = c) } }) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (settings.calendarSystem == c) Color.White else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(if (settings.calendarSystem == CalendarSystem.JALALI) "تقویم شمسی: سال، ماه و روز جلالی؛ تعطیلات و مناسبت‌ها با نشانگر نمایش داده می‌شوند." else "تقویم میلادی: نمایش روز و ماه میلادی با اعداد انتخابی تو.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                SwitchRow("ساعت ۲۴ ساعته", "نمایش ۲۳:۴۵ به‌جای ۱۱:۴۵ ب.ظ", settings.timeFormat24h) { v -> onUpdate { it.copy(timeFormat24h = v) } }
            }
        }
        item {
            SectionCard("اعداد و قالب نمایش", ZamanIcons.Translate, "عددها و زمان‌ها چطور نشان داده شوند") {
                SwitchRow("اعداد فارسی", "نمایش ۱۲۳ به‌جای 123", settings.showPersianDigits) { v -> onUpdate { it.copy(showPersianDigits = v) } }
                val sampleDate = if (settings.calendarSystem == CalendarSystem.JALALI) "۱۴۰۵/۰۹/۲۸" else "2026/12/19"
                val sampleTime = if (settings.timeFormat24h) "۲۳:۴۵" else "۱۱:۴۵ ب.ظ"
                GlassCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), cornerRadius = 18.dp, alpha = 0.35f, tint = tokens.accent) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("پیش‌نمایش", style = MaterialTheme.typography.labelSmall, color = tokens.accent, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(Formatters.digits(sampleDate + "  ·  " + sampleTime, settings.showPersianDigits), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

/* ============================ یادآورها ============================ */
@Composable
private fun RemindersTab(
    settings: AppSettings,
    notificationsAllowed: Boolean,
    exactAlarmAllowed: Boolean,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenSystemNotificationSettings: (() -> Unit)?,
    onRequestExactAlarm: (() -> Unit)?,
    modifier: Modifier
) {
    val tokens = LocalGlassTokens.current
    SettingsList(modifier) {
        item {
            SectionCard("اعلان‌ها", ZamanIcons.Cloud, "اجازه نمایش اعلان‌های یادآور") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(if (notificationsAllowed) "اعلان‌ها فعال است" else "اعلان‌ها خاموش است", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (notificationsAllowed) tokens.accent else MaterialTheme.colorScheme.error)
                        Text(if (notificationsAllowed) "زمان‌دار می‌تواند زنگ یادآورها را نشان دهد." else "برای رسیدن زنگ یادآورها باید اعلان‌ها را روشن کنی.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // روشن‌کردن: پنجره مجوز را باز کن؛ خاموش‌کردن از داخل برنامه ممکن نیست و باید از تنظیمات سیستم انجام شود.
                    Switch(checked = notificationsAllowed, onCheckedChange = { wantOn ->
                        if (wantOn) {
                            onRequestNotifications()
                        } else if (onOpenSystemNotificationSettings != null) {
                            onOpenSystemNotificationSettings()
                        } else {
                            onRequestNotifications()
                        }
                    })
                }
                Spacer(Modifier.height(6.dp))
                if (onOpenSystemNotificationSettings != null) {
                    SettingsActionRow("باز کردن تنظیمات اعلان‌های سیستم", "اگر اعلان‌ها مسدود شده‌اند از این‌جا روشن کن") { onOpenSystemNotificationSettings() }
                }
            }
        }
        item {
            SectionCard("زنگ دقیق", ZamanIcons.Hourglass, "رسیدن زنگ در دقیقه مقرر، حتی در حالت خواب") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(if (exactAlarmAllowed) "زنگ دقیق مجاز است" else "زنگ دقیق نیاز به اجازه دارد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (exactAlarmAllowed) tokens.accent else MaterialTheme.colorScheme.error)
                        Text(if (exactAlarmAllowed) "برای یادآورها از AlarmManager.setExactAndAllowWhileIdle استفاده می‌شود." else "بدون این اجازه زنگ‌ها ممکن است با تأخیر چند دقیقه‌ای برسند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // زنگ دقیق فقط با مجوز سیستم قابل تغییر است؛ هر دو حالت پنجره مجوز/تنظیمات را باز می‌کنند.
                    Switch(checked = exactAlarmAllowed, onCheckedChange = { _ -> onRequestExactAlarm?.invoke() })
                }
                if (!exactAlarmAllowed) {
                    Spacer(Modifier.height(6.dp))
                    SettingsActionRow("درخواست اجازه زنگ دقیق", "باز کردن صفحه «زنگ‌ها و یادآورها» اندروید") { onRequestExactAlarm?.invoke() }
                }
                Spacer(Modifier.height(6.dp))
                Text("با ساختن یا ویرایش هر یادآور، زنگ دقیق یا تقریبی خودکار تنظیم می‌شود و پس از راه‌اندازی مجدد گوشی دوباره چیده می‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SectionCard("رفتار یادآور", ZamanIcons.Notebook, "چند تنظیم عمومی") {
                SwitchRow("لرزش و صدا", "با زنگ یادآور، گوشی بلرزد", settings.hapticEnabled) { v -> onUpdate { it.copy(hapticEnabled = v) } }
                Spacer(Modifier.height(4.dp))
                Text("یادآورهای تکرارشونده (روزانه، هفتگی، ماهانه، سالانه) بعد از هر زنگ خودکار برای دفعه بعد تنظیم می‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/* ============================ امنیت ============================ */
@Composable
private fun SecurityTab(vaultUnlocked: Boolean, onOpenVault: () -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    SettingsList(modifier) {
        item {
            SectionCard("گاوصندوق رمزها", ZamanIcons.Vault, "محل امن رمزها و اطلاعات حساس، جدا از زمان‌دارها") {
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
                    Text("باز کردن", style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("برای دیدن رمزها با اثر انگشت، چهره یا رمز قفل گوشی هویتت را تأیید کن. می‌توانی برای هر آیتم رمز، عکس یا فیلم هم پیوست کنی.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SectionCard("رمزنگاری داده‌ها", ZamanIcons.Shield, "حفاظت از زمان‌دارها") {
                Text("داده‌های زمان‌دارها در پایگاه داده محلی رمزنگاری‌شده گوشی ذخیره می‌شوند و از گوشی بیرون نمی‌روند. پشتیبان‌گیری با رمز دلخواه تو و الگوریتم AES-256-GCM انجام می‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/* ============================ پشتیبان ============================ */
@Composable
private fun BackupTab(
    settings: AppSettings,
    persian: Boolean,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier
) {
    val tokens = LocalGlassTokens.current
    SettingsList(modifier) {
        item {
            SectionCard("پشتیبان و خروجی", ZamanIcons.Cloud, "از داده‌هایت نسخه پشتیبان امن بگیر یا خروجی واقعی بساز") {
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
                Spacer(Modifier.height(8.dp))
                Text("پشتیبان کامل به‌صورت فایل رمزنگاری‌شده .zdb در محلی که خودت با پنجره انتخاب فایل اندروید انتخاب می‌کنی ذخیره می‌شود؛ می‌توانی در دانلود، درایو یا حافظه جانبی نگهداری‌اش کنی.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                SwitchRow("پشتیبان خودکار", "یادآوری دوره‌ای پشتیبان‌گیری", settings.autoBackup) { v -> onUpdate { it.copy(autoBackup = v) } }
            }
        }
        item {
            SectionCard("خروجی‌ها", ZamanIcons.Table, "فایل‌های واقعی برای نگه‌داری طولانی‌مدت") {
                Text("اکسل چندشیتی (.xlsx)، ورد (.docx) و CSV؛ همه بدون وابستگی به سرویس‌های بیرونی ساخته می‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/* ============================ به‌روزرسانی ============================ */
@Composable
private fun UpdateTab(currentVersion: String, onOpenAbout: () -> Unit, onOpenGuide: () -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf<AppUpdater.ReleaseInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var startingDownload by remember { mutableStateOf(false) }
    // وضعیت واقعی دانلود/نصب از روی حافظه و بسته دانلودشده خوانده می‌شود تا پس از بستن و باز کردن برنامه هم درست بماند
    var download by remember { mutableStateOf<AppUpdater.UpdateDownload>(AppUpdater.downloadStatus(context, currentVersion)) }
    var installAllowed by remember { mutableStateOf(AppUpdater.canRequestPackageInstalls(context)) }

    fun refreshDownloadState() {
        download = AppUpdater.downloadStatus(context, currentVersion)
        installAllowed = AppUpdater.canRequestPackageInstalls(context)
        if (download !is AppUpdater.UpdateDownload.Running) startingDownload = false
    }

    // با برگشت از صفحه «نصب برنامه‌های ناشناس» یا پنجره نصب، وضعیت دکمه‌ها تازه می‌شود
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, currentVersion) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refreshDownloadState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // تا وقتی دانلود در جریان است، درصد پیشرفت از DownloadManager خوانده می‌شود
    val watched = download
    androidx.compose.runtime.LaunchedEffect(watched, currentVersion) {
        if (watched is AppUpdater.UpdateDownload.Running) {
            while (true) {
                kotlinx.coroutines.delay(450)
                val next = withContext(kotlinx.coroutines.Dispatchers.IO) { AppUpdater.downloadStatus(context, currentVersion) }
                download = next
                if (next !is AppUpdater.UpdateDownload.Running) break
            }
        }
    }

    fun checkUpdate() {
        checking = true; errorMsg = null; actionError = null; updateInfo = null
        scope.launch {
            val result = withContext(kotlinx.coroutines.Dispatchers.IO) { AppUpdater.fetchLatestRelease() }
            checking = false
            result.onSuccess { info ->
                updateInfo = info
                if (info == null) errorMsg = "هنوز نسخه‌ای در گیت‌هاب منتشر نشده است."
                else if (!AppUpdater.isNewerVersion(info.version, currentVersion)) errorMsg = "برنامه به‌روز است؛ نسخه جدیدی موجود نیست."
            }.onFailure { errorMsg = "بررسی ناموفق بود: " + (it.message ?: "اتصال اینترنت یا محدودیت GitHub") }
            refreshDownloadState()
        }
    }

    fun beginDownload(version: String, apkUrl: String, sha256: String?, size: Long?) {
        if (startingDownload) return
        startingDownload = true; actionError = null
        scope.launch {
            val result = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { AppUpdater.startDownload(context, version, apkUrl, sha256, size) }
            }
            startingDownload = false
            result.onFailure { actionError = it.message ?: "شروع دانلود ممکن نشد" }
            refreshDownloadState()
        }
    }

    fun retryDownload() {
        val url = updateInfo?.apkUrl ?: AppUpdater.pendingUrl(context)
        val version = (download as? AppUpdater.UpdateDownload.Problem)?.version ?: updateInfo?.version
        val sha = updateInfo?.apkSha256 ?: AppUpdater.pendingSha256(context)
        val size = updateInfo?.apkSize ?: AppUpdater.pendingSize(context)
        if (url.isNullOrBlank() || version.isNullOrBlank()) {
            actionError = "آدرس دانلود در دسترس نیست؛ ابتدا «بررسی به‌روزرسانی» را بزن."
        } else beginDownload(version, url, sha, size)
    }

    // دانلود فقط وقتی شروع می‌شود که اثر انگشت SHA-256 رسمی فایل در دسترس باشد.
    val infoNow = updateInfo
    val canVerifyDownload = infoNow != null && UpdateIntegrity.normalizeSha256(infoNow.apkSha256) != null

    val busy = startingDownload || download is AppUpdater.UpdateDownload.Running

    SettingsList(modifier) {
        item {
            SectionCard("نسخه برنامه", ZamanIcons.Sparkle, "بررسی به‌روزرسانی از GitHub") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Clock, tint = tokens.accent, size = 40.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("زمان‌دار", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("نسخه " + Formatters.digits(currentVersion, false), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("نسخه جدید از صفحه رسمی GitHub پروژه (kamimohamdi/ZamanDar) بررسی می‌شود؛ اگر نسخه‌ای تازه‌تر بود، فایل APK داخل خود برنامه دانلود می‌شود. پس از پایان دانلود، حجم و اثر انگشت SHA-256 فایل با فایل رسمی گیت‌هاب مقایسه می‌شود و فقط اگر کامل و سالم بود، پنجره نصب اندروید باز می‌شود. داده‌ها و یادآورها حذف نمی‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = { if (!checking) checkUpdate() }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        if (checking) androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = tokens.accent)
                        if (checking) Spacer(Modifier.width(8.dp))
                        Text(if (checking) "در حال بررسی…" else "بررسی به‌روزرسانی", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    }
                }
                errorMsg?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                updateInfo?.let { info ->
                    val newer = AppUpdater.isNewerVersion(info.version, currentVersion)
                    if (newer) {
                        Spacer(Modifier.height(10.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, alpha = 0.35f, tint = tokens.accent) {
                            Column(Modifier.fillMaxWidth()) {
                                Text("نسخه جدید " + Formatters.digits(info.version, false) + " موجود است", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.accent)
                                if (info.notes.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(info.notes.take(1200), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 16, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(10.dp))
                                val plainDownload = download !is AppUpdater.UpdateDownload.Running && download !is AppUpdater.UpdateDownload.Ready
                                if (plainDownload) {
                                    if (info.apkUrl != null && canVerifyDownload) {
                                        GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = { if (!busy) beginDownload(info.version, info.apkUrl, info.apkSha256, info.apkSize) }) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                                if (busy) androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = tokens.accent)
                                                else Icon(ZamanIcons.Download, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    when {
                                                        busy -> "در حال شروع دانلود…"
                                                        download is AppUpdater.UpdateDownload.Problem -> "تلاش دوباره برای دانلود (" + Formatters.digits(info.version, false) + ")"
                                                        else -> "دانلود به‌روزرسانی (" + Formatters.digits(info.version, false) + ")"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    } else if (info.apkUrl != null) {
                                        Text("اثر انگشت SHA-256 این انتشار از گیت‌هاب دریافت نشد؛ برای اینکه فایل ناقص یا دست‌کاری‌شده نصب نشود، دانلود داخلی انجام نمی‌شود. از لینک پایین فایل را از صفحه رسمی گیت‌هاب دانلود کن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        Text("برای این انتشار فایل APK جداگانه‌ای قرار داده نشده؛ از صفحه انتشارها دانلودش کن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("مشاهده این انتشار در گیت‌هاب", style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { AppUpdater.openInBrowser(context, info.htmlUrl.ifBlank { AppUpdater.RELEASES_URL }) })
                            }
                        }
                    }
                }
                actionError?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                }
            }
        }
        item {
            when (val state = download) {
                is AppUpdater.UpdateDownload.Ready -> {
                    SectionCard("نصب به‌روزرسانی", ZamanIcons.Sparkle, "نسخه " + Formatters.digits(state.version, false) + " دانلود شد و آماده نصب است") {
                        Text(
                            (if (state.hashVerified) "سلامت فایل نسخه " + Formatters.digits(state.version, false) + " تأیید شد (حجم و SHA-256 با فایل رسمی گیت‌هاب یکی است) و امضای آن با برنامه روی گوشی هم‌خوان است. " else "فایل نسخه " + Formatters.digits(state.version, false) + " آماده است. ") +
                                (if (installAllowed) "با زدن دکمه، پنجره نصب اندروید باز می‌شود؛ روی «به‌روزرسانی» بزن. داده‌ها، تسک‌ها و یادآورها حفظ می‌شوند."
                                else "اندروید برای نصب، اجازه «نصب برنامه‌های ناشناس» برای زمان‌دار را می‌خواهد. با زدن دکمه به همان صفحه می‌روی؛ کلید را روشن کن و برگرد تا دکمه نصب فعال شود."),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = {
                            AppUpdater.openInstaller(context)
                            refreshDownloadState()
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                Icon(if (installAllowed) ZamanIcons.Download else Icons.Filled.Lock, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (installAllowed) "نصب به‌روزرسانی " + Formatters.digits(state.version, false) else "اجازه نصب را فعال کن",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("اگر پنجره نصب باز نشد یا خطای «برنامه نصب نشد» دیدی، پیام خطا را برایم بفرست؛ از بخش «پشتیبان» هم می‌توانی قبل از نصب نسخه پشتیبان بگیری.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                is AppUpdater.UpdateDownload.Running -> {
                    val percent = state.percent
                    SectionCard("در حال دانلود", ZamanIcons.Download, "نسخه " + Formatters.digits(state.version, false) + (if (percent != null) " · " + Formatters.digits(percent.toString(), false) + "٪" else "")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = tokens.accent)
                            Spacer(Modifier.width(10.dp))
                            Text("دانلود نسخه " + Formatters.digits(state.version, false) + " در پس‌زمینه ادامه دارد و در نوار اعلان هم دیده می‌شود. پس از پایان، همین‌جا دکمه «نصب به‌روزرسانی» ظاهر می‌شود؛ لازم نیست برنامه را باز نگه داری.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("لغو دانلود", style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            scope.launch {
                                withContext(kotlinx.coroutines.Dispatchers.IO) { AppUpdater.cancelDownload(context) }
                                actionError = null
                                refreshDownloadState()
                            }
                        })
                    }
                }
                is AppUpdater.UpdateDownload.Problem -> {
                    SectionCard("نصب به‌روزرسانی انجام نشد", ZamanIcons.Download, "نسخه " + Formatters.digits(state.version ?: "", false)) {
                        Text(state.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (state.kind == AppUpdater.ProblemKind.RETRY) {
                            val retryUrl = updateInfo?.apkUrl ?: AppUpdater.pendingUrl(context)
                            if (retryUrl.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text("برای تلاش دوباره اول «بررسی به‌روزرسانی» را بزن تا اطلاعات رسمی فایل (SHA-256) از گیت‌هاب گرفته شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(10.dp))
                            GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = { if (!busy) retryDownload() }) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                    Icon(ZamanIcons.Download, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تلاش دوباره برای دانلود", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Spacer(Modifier.height(10.dp))
                            Text("اگر نسخه‌ای که روی گوشی داری نسخه آزمایشی (debug) قدیمی است، اول از بخش «پشتیبان» فایل پشتیبان بگیر، بعد آن را حذف کن و نسخه رسمی را از صفحه انتشارها نصب کن. نسخه‌های رسمی ۱.۱.۱ به بعد با یک کلید یکسان امضا شده‌اند و روی هم به‌روزرسانی می‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = { AppUpdater.openInBrowser(context, updateInfo?.htmlUrl?.ifBlank { AppUpdater.RELEASES_URL } ?: AppUpdater.RELEASES_URL) }) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                    Icon(ZamanIcons.Book, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("باز کردن صفحه انتشارها در گیت‌هاب", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
        item {
            SectionCard("راهنما و درباره", ZamanIcons.Book, "آموزش و اطلاعات برنامه") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassPill(modifier = Modifier.weight(1f), onClick = onOpenGuide) { Text("راهنمای استفاده", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface) }
                    GlassPill(modifier = Modifier.weight(1f), onClick = onOpenAbout) { Text("درباره زمان‌دار", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface) }
                }
                Spacer(Modifier.height(8.dp))
                Text("صفحه انتشارها در گیت‌هاب (برای دانلود دستی APK)", style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { AppUpdater.openInBrowser(context, AppUpdater.RELEASES_URL) })
            }
        }
        item {
            Text(
                text = "زمان‌دار · نسخه " + Formatters.digits(currentVersion, false) + " · ساخته‌شده برای نگه‌داشتن روزهای خوب",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}


@Composable
private fun SettingsList(modifier: Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

@Composable
private fun SettingsActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    val tokens = LocalGlassTokens.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.accent)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("‹", style = MaterialTheme.typography.titleLarge, color = tokens.accent)
    }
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
