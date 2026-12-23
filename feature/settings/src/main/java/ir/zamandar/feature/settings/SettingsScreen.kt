package ir.zamandar.feature.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.AppFontOptions
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.ZamanPalette
import ir.zamandar.core.designsystem.theme.backgroundGradient
import ir.zamandar.core.designsystem.theme.harmonizedAccent
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.calendar.PrayerTimes
import ir.zamandar.core.domain.model.AppLanguage
import ir.zamandar.core.domain.model.AppSettings
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.GlassQuality
import ir.zamandar.core.domain.model.ThemeMode
import ir.zamandar.core.domain.model.TodayStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * صفحه تنظیمات زمان‌دار ۱.۲.۰ — منوی اصلی دسته‌بندی‌شده (سبک تنظیمات تلگرام):
 * هر ردیف یک زیرصفحه مستقل با هدر و بازگشت باز می‌کند. همه اجزا با یک تم شیشه‌ای
 * و پالت بنفش هماهنگ طراحی شده‌اند؛ هیچ رنگ تند یا کنترل ناهماهنگی در ظاهر وجود ندارد.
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
    currentVersion: String = "1.2.0",
    onOpenSystemNotificationSettings: (() -> Unit)? = null,
    onRequestExactAlarm: (() -> Unit)? = null
) {
    val persian = settings.showPersianDigits
    // null یعنی منوی اصلی؛ هر مقدار دیگر یعنی زیرصفحه باز است.
    var section by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = section != null) { section = null }

    val open = { id: String -> section = id }
    val current = section
    if (current == null) {
        SettingsHome(
            settings = settings,
            dark = dark,
            notificationsAllowed = notificationsAllowed,
            exactAlarmAllowed = exactAlarmAllowed,
            currentVersion = currentVersion,
            onBack = onBack,
            onOpen = open,
            modifier = modifier
        )
        return
    }

    val back: () -> Unit = { section = null }
    when (current) {
        S_APPEARANCE -> AppearancePage(settings, onUpdate, back, modifier)
        S_FONT -> FontPage(settings, onUpdate, back, modifier)
        S_CALENDAR -> CalendarPage(settings, onUpdate, back, modifier)
        S_REMINDERS -> RemindersPage(settings, notificationsAllowed, exactAlarmAllowed, onUpdate, onRequestNotifications, onOpenSystemNotificationSettings, onRequestExactAlarm, back, modifier)
        S_SECURITY -> SecurityPage(vaultUnlocked, onOpenVault, back, modifier)
        S_BACKUP -> BackupPage(settings, onUpdate, onOpenBackup, onOpenExport, back, modifier)
        S_UPDATE -> UpdatePage(currentVersion, onOpenAbout, onOpenGuide, back, modifier)
        else -> AboutPage(currentVersion, persian, onOpenGuide, onOpenAbout, back, modifier)
    }
}

private const val S_APPEARANCE = "appearance"
private const val S_FONT = "font"
private const val S_CALENDAR = "calendar"
private const val S_REMINDERS = "reminders"
private const val S_SECURITY = "security"
private const val S_BACKUP = "backup"
private const val S_UPDATE = "update"
private const val S_ABOUT = "about"

/* ============================ منوی اصلی ============================ */

@Composable
private fun SettingsHome(
    settings: AppSettings,
    dark: Boolean,
    notificationsAllowed: Boolean,
    exactAlarmAllowed: Boolean,
    currentVersion: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier
) {
    val tokens = LocalGlassTokens.current
    val accent = tokens.accent
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item("header") {
            PageHeader(title = "تنظیمات", subtitle = "زمان‌دار · نسخه " + Formatters.digits(currentVersion, false), onBack = onBack)
        }
        // کارت معرفی کوچک با هویت برنامه
        item("hero") {
            GlassCard(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), cornerRadius = 26.dp, contentPadding = PaddingValues(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Hourglass, tint = accent, size = 54.dp, iconSize = 28.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("تنظیمات زمان‌دار", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("ظاهر، نوشتار، تقویم، یادآورها، امنیت و پشتیبان را از این‌جا شخصی‌سازی کن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item("g-appearance-title") { GroupTitle("ظاهر و شخصی‌سازی") }
        item("g-appearance") {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, contentPadding = PaddingValues(vertical = 4.dp)) {
                Column(Modifier.fillMaxWidth()) {
                    MenuRow(ZamanIcons.Palette, "ظاهر و تم", "تم روشن/تیره، رنگ اصلی، پس‌زمینه و انیمیشن", accent) { onOpen(S_APPEARANCE) }
                    MenuDivider()
                    MenuRow(ZamanIcons.Notebook, "فونت و زبان", "فونت فارسی، اعداد فارسی و زبان رابط", accent) { onOpen(S_FONT) }
                }
            }
        }

        item("g-general-title") { GroupTitle("عمومی") }
        item("g-general") {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, contentPadding = PaddingValues(vertical = 4.dp)) {
                Column(Modifier.fillMaxWidth()) {
                    MenuRow(ZamanIcons.Clock, "تقویم و نمایش", if (settings.calendarSystem == CalendarSystem.JALALI) "تقویم شمسی · " + (if (settings.timeFormat24h) "ساعت ۲۴ ساعته" else "ساعت ۱۲ ساعته") else "تقویم میلادی · " + (if (settings.timeFormat24h) "ساعت ۲۴ ساعته" else "ساعت ۱۲ ساعته"), accent) { onOpen(S_CALENDAR) }
                    MenuDivider()
                    MenuRow(ZamanIcons.Cloud, "یادآورها و اعلان‌ها", if (notificationsAllowed) "اعلان‌ها فعال است" + (if (exactAlarmAllowed) " · زنگ دقیق مجاز" else " · زنگ دقیق نیاز به اجازه دارد") else "اعلان‌ها خاموش است؛ برای یادآورها روشنش کن", accent) { onOpen(S_REMINDERS) }
                }
            }
        }

        item("g-data-title") { GroupTitle("امنیت و داده‌ها") }
        item("g-data") {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, contentPadding = PaddingValues(vertical = 4.dp)) {
                Column(Modifier.fillMaxWidth()) {
                    MenuRow(ZamanIcons.Shield, "امنیت و گاوصندوق", "ورود به گاوصندوق رمزها و توضیح رمزنگاری", accent) { onOpen(S_SECURITY) }
                    MenuDivider()
                    MenuRow(ZamanIcons.Cloud, "پشتیبان و خروجی", "پشتیبان رمزنگاری‌شده .zdb و خروجی اکسل، ورد و CSV", accent) { onOpen(S_BACKUP) }
                }
            }
        }

        item("g-app-title") { GroupTitle("برنامه") }
        item("g-app") {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, contentPadding = PaddingValues(vertical = 4.dp)) {
                Column(Modifier.fillMaxWidth()) {
    MenuRow(ZamanIcons.Sparkle, "به‌روزرسانی", "دریافت مستقیم نسخه جدید در برنامه · نسخه فعلی " + Formatters.digits(currentVersion, false), accent) { onOpen(S_UPDATE) }
                    MenuDivider()
                    MenuRow(ZamanIcons.Book, "راهنما و درباره", "آموزش استفاده و اطلاعات برنامه", accent) { onOpen(S_ABOUT) }
                }
            }
        }

        item("footer") {
            Text(
                "زمان‌دار · ساخته‌شده برای نگه‌داشتن روزهای خوب",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun MenuDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 70.dp, end = 12.dp).height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)))
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, subtitle: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(icon = icon, tint = tint, size = 42.dp, iconSize = 21.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
    }
}

/* ============================ ظاهر و تم ============================ */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearancePage(settings: AppSettings, onUpdate: ((AppSettings) -> AppSettings) -> Unit, onBack: () -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    val persian = settings.showPersianDigits
    val accent = tokens.accent
    PageScaffold(title = "ظاهر و تم", subtitle = "تم، رنگ، پس‌زمینه و حرکت برنامه را همان‌طور که دوست داری تنظیم کن", onBack = onBack, modifier = modifier) {
        item {
            SectionCard("حالت نمایش", ZamanIcons.Palette, "روشن، تیره یا هماهنگ با تنظیمات گوشی") {
                ThemeMode.entries.forEach { mode ->
                    RadioRow(
                        title = mode.title,
                        selected = settings.themeMode == mode,
                        onClick = { onUpdate { it.copy(themeMode = mode) } }
                    )
                }
            }
        }
        item {
            SectionCard("رنگ اصلی", ZamanIcons.Sparkle, "پالت هماهنگ بنفش زمان‌دار؛ همه اجزا از همین رنگ استفاده می‌کنند") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val current = harmonizedAccent(settings.accentArgb)
                    ZamanPalette.forEach { argb ->
                        val selected = (current and 0xFFFFFFL) == (argb and 0xFFFFFFL)
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (selected) 2.dp else 0.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                    .clickable { onUpdate { it.copy(accentArgb = argb) } },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) Icon(Icons.Filled.Check, contentDescription = "رنگ انتخاب‌شده", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionCard("پس‌زمینه", ZamanIcons.Layers, "طیف آرام و هماهنگ با تم برنامه") {
                val names = listOf("بنفش-آبی", "شبدری", "نیلی", "ارغوانی")
                names.forEachIndexed { i, name ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onUpdate { it.copy(backgroundStyle = i) } }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(backgroundGradient(i, tokens.isDark)))
                                .border(if (settings.backgroundStyle == i) 2.dp else 1.dp, if (settings.backgroundStyle == i) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        RadioDot(selected = settings.backgroundStyle == i)
                    }
                }
            }
        }
        item {
            SectionCard("شیشه و گردی", ZamanIcons.Sparkle, "شفافیت کارت‌ها و گردی گوشه‌ها") {
                SliderRow("شفافیت شیشه", settings.glassAlpha, 0.25f..0.90f, persian, { v -> onUpdate { it.copy(glassAlpha = v) } }) { v -> Formatters.digits(((v - 0.25f) / 0.65f * 100).toInt().coerceIn(0, 100).toString(), persian) + "٪" }
                Spacer(Modifier.height(4.dp))
                SliderRow("گردی گوشه‌ها", settings.cornerRadiusDp, 8f..36f, persian, { v -> onUpdate { it.copy(cornerRadiusDp = v) } }) { v -> Formatters.digits(v.toInt().toString(), persian) + " dp" }
            }
        }
        item {
            SectionCard("انیمیشن و حرکت", ZamanIcons.Hourglass, "سرعت و میزان حرکت رابط") {
                SliderRow("سرعت انیمیشن", settings.animationSpeed, 0.5f..2.0f, persian, { v -> onUpdate { it.copy(animationSpeed = v) } }) { v -> Formatters.digits(String.format(Locale.US, "%.2f", v), persian) + "×" }
                SwitchRow("کاهش حرکت", "انیمیشن‌ها را برای دسترس‌پذیری کم کن", settings.reduceMotion) { v -> onUpdate { it.copy(reduceMotion = v) } }
            }
        }
    }
}

/* ============================ فونت و زبان ============================ */

@Composable
private fun FontPage(settings: AppSettings, onUpdate: ((AppSettings) -> AppSettings) -> Unit, onBack: () -> Unit, modifier: Modifier) {
    PageScaffold(title = "فونت و زبان", subtitle = "فونت فارسی، اعداد و زبان رابط کاربری", onBack = onBack, modifier = modifier) {
        item {
            SectionCard("فونت فارسی", ZamanIcons.Notebook, "فونتی که متن‌های برنامه با آن نمایش داده می‌شود") {
                AppFontOptions.forEach { (id, title) ->
                    RadioRow(title = title, selected = settings.persianFont == id, onClick = { onUpdate { it.copy(persianFont = id) } })
                }
                GlassCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), cornerRadius = 18.dp, alpha = 0.35f, tint = LocalGlassTokens.current.accent) {
                    Text("پیش‌نمایش فونت: زمان‌دار، نگهبان روزهای خوب توست.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        item {
            SectionCard("اعداد و بزرگ‌نمایی", ZamanIcons.Translate, "خوانایی متن‌ها و شکل نمایش عددها") {
                SliderRow("بزرگی فونت", settings.fontScale, 0.85f..1.25f, settings.showPersianDigits, { v -> onUpdate { it.copy(fontScale = v) } }) { v -> Formatters.digits(String.format(Locale.US, "%.2f", v), settings.showPersianDigits) + "×" }
                SwitchRow("اعداد فارسی", "نمایش ۱۲۳ به‌جای 123", settings.showPersianDigits) { v -> onUpdate { it.copy(showPersianDigits = v) } }
            }
        }
        item {
            SectionCard("زبان", ZamanIcons.Translate, "زبان رابط کاربری") {
                AppLanguage.entries.forEach { lang ->
                    RadioRow(title = lang.title, selected = settings.language == lang, onClick = { onUpdate { it.copy(language = lang) } })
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
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).clickable { onUpdate { it.copy(glassQuality = q) } }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioDot(selected = selected)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(q.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text(q.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                SwitchRow("کاهش شفافیت", "برای خوانایی بیشتر یا گوشی‌های ضعیف", settings.reduceTransparency) { v -> onUpdate { it.copy(reduceTransparency = v) } }
            }
        }
    }
}

/* ============================ تقویم و نمایش ============================ */

@Composable
private fun CalendarPage(settings: AppSettings, onUpdate: ((AppSettings) -> AppSettings) -> Unit, onBack: () -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    PageScaffold(title = "تقویم و نمایش", subtitle = "نوع تقویم، اوقات شرعی، ساعت و قالب نمایش تاریخ و زمان", onBack = onBack, modifier = modifier) {
        item {
            PrayerCitySettingsCard(settings, onUpdate)
        }
        item {
            SectionCard("تقویم", ZamanIcons.Clock, "نمایش تاریخ‌ها") {
                CalendarSystem.entries.forEach { c ->
                    val label = if (c == CalendarSystem.JALALI) "شمسی (جلالی)" else "میلادی"
                    RadioRow(title = label, subtitle = if (c == CalendarSystem.JALALI) "سال، ماه و روز جلالی؛ مناسبت‌ها و تعطیلات رسمی با نشانگر" else "روز و ماه میلادی با نام ماه‌های گریگوری", selected = settings.calendarSystem == c, onClick = { onUpdate { it.copy(calendarSystem = c) } })
                }
            }
        }
        item {
            SectionCard("زمان و قالب", ZamanIcons.Translate, "عددها و زمان‌ها چطور نشان داده شوند") {
                SwitchRow("ساعت ۲۴ ساعته", "نمایش ۲۳:۴۵ به‌جای ۱۱:۴۵ ب.ظ", settings.timeFormat24h) { v -> onUpdate { it.copy(timeFormat24h = v) } }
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

/* ============================ اوقات شرعی: انتخاب شهر ============================ */

/** نام را برای جست‌وجو یکسان می‌کند: حذف نیم‌فاصله/فاصله و تفاوت‌های «ی/ک/آ/ه» فارسی و عربی. */
private fun normalizeCitySearch(input: String): String {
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

/** کارت تنظیمات اوقات شرعی: شهر فعلی، توضیح مختصات و باز کردن فهرست کامل شهرهای ایران. */
@Composable
private fun PrayerCitySettingsCard(settings: AppSettings, onUpdate: ((AppSettings) -> AppSettings) -> Unit) {
    val tokens = LocalGlassTokens.current
    val accent = tokens.accent
    val persian = settings.showPersianDigits
    val city = PrayerTimes.locationFor(settings.prayerCity)
    var showPicker by rememberSaveable { mutableStateOf(false) }
    SectionCard("اوقات شرعی", ZamanIcons.Clock, "شهر خود را انتخاب کنید تا اذان‌ها و اوقات شرعی بر اساس موقعیت همان شهر محاسبه شود") {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(accent.copy(alpha = 0.10f)).clickable { showPicker = true }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("شهر انتخاب‌شده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
                Text(city.name + " · " + city.province, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
            }
            Spacer(Modifier.width(8.dp))
            Text("تغییر شهر", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
        }
        Spacer(Modifier.height(8.dp))
        val lat = Formatters.digits(String.format(Locale.US, "%.2f", city.latitude), persian).replace(".", "٫")
        val lon = Formatters.digits(String.format(Locale.US, "%.2f", city.longitude), persian).replace(".", "٫")
        Text(
            "عرض جغرافیایی $lat درجه شمالی · طول جغرافیایی $lon درجه شرقی",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "بیش از ۱۳۰۰ شهر ایران، از مرکز استان‌ها تا شهرهای کوچک؛ نام شهر یا استان را جست‌وجو کنید. اوقات با محاسبهٔ نجومی مستقل به‌دست می‌آید.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (showPicker) {
        PrayerCityPickerSheet(
            current = city,
            persianDigits = persian,
            accent = accent,
            onPick = { key -> showPicker = false; onUpdate { it.copy(prayerCity = key) } },
            onDismiss = { showPicker = false }
        )
    }
}

/** پنجرهٔ تمام‌عرض انتخاب شهر با جست‌وجوی زنده؛ ۱۳۰۰+ شهر ایران، هر شهر با نام استان. */
@Composable
private fun PrayerCityPickerSheet(current: PrayerTimes.City, persianDigits: Boolean, accent: Color, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = normalizeCitySearch(query)
        if (q.isEmpty()) PrayerTimes.cities
        else PrayerTimes.cities.filter { normalizeCitySearch(it.name).contains(q) || normalizeCitySearch(it.province).contains(q) }
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(query) { listState.scrollToItem(0) }
    androidx.activity.compose.BackHandler(enabled = true) { onDismiss() }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)).padding(horizontal = 10.dp, vertical = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth().fillMaxSize(),
                cornerRadius = 28.dp,
                alpha = 1f,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("انتخاب شهر اوقات شرعی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(Formatters.digits("${PrayerTimes.cities.size} شهر در سراسر ایران", persianDigits), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(
                            Modifier.size(46.dp).clip(CircleShape).background(accent.copy(alpha = 0.14f)).clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) { Text("✕", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent) }
                    }
                    Spacer(Modifier.height(12.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = MaterialTheme.typography.bodyMedium.fontFamily, fontSize = MaterialTheme.typography.bodyMedium.fontSize, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box(
                                Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(18.dp)).background(accent.copy(alpha = 0.09f)).padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (query.isEmpty()) Text("جست‌وجو: نام شهر یا استان…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                inner()
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (query.isBlank()) Formatters.digits("همهٔ شهرها", persianDigits) else Formatters.digits("${filtered.size} نتیجه", persianDigits),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f).padding(24.dp), contentAlignment = Alignment.Center) {
                            Text("شهری با این نام پیدا نشد؛ املای دیگری را امتحان کنید.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    } else {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f)) {
                            items(filtered, key = { it.province + "|" + it.name }) { c ->
                                val selected = c.name == current.name && c.province == current.province
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp)).background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent).clickable { onPick(PrayerTimes.cityKey(c)) }.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, color = if (selected) accent else MaterialTheme.colorScheme.onSurface)
                                        Text(c.province, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (selected) Text("✓ انتخاب فعلی", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ============================ یادآورها ============================ */

@Composable
private fun RemindersPage(
    settings: AppSettings,
    notificationsAllowed: Boolean,
    exactAlarmAllowed: Boolean,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenSystemNotificationSettings: (() -> Unit)?,
    onRequestExactAlarm: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier
) {
    val tokens = LocalGlassTokens.current
    val accent = tokens.accent
    PageScaffold(title = "یادآورها و اعلان‌ها", subtitle = "مجوزها، زنگ دقیق و رفتار یادآورها", onBack = onBack, modifier = modifier) {
        item {
            SectionCard("اعلان‌ها", ZamanIcons.Cloud, "اجازه نمایش اعلان‌های یادآور و تاریخ دائمی") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(if (notificationsAllowed) "اعلان‌ها فعال است" else "اعلان‌ها خاموش است", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (notificationsAllowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                        Text(if (notificationsAllowed) "زمان‌دار می‌تواند زنگ یادآورها و تاریخ دائمی را نشان دهد." else "برای رسیدن زنگ یادآورها و نمایش تاریخ دائمی، اعلان‌ها را روشن کن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    SettingsSwitch(notificationsAllowed) { wantOn ->
                        if (wantOn) onRequestNotifications()
                        else if (onOpenSystemNotificationSettings != null) onOpenSystemNotificationSettings()
                        else onRequestNotifications()
                    }
                }
                if (onOpenSystemNotificationSettings != null) {
                    Spacer(Modifier.height(6.dp))
                    SettingsActionRow("باز کردن تنظیمات اعلان‌های سیستم", "اگر اعلان‌ها مسدود شده‌اند از این‌جا روشن کن") { onOpenSystemNotificationSettings() }
                }
            }
        }
        item {
            SectionCard("زنگ دقیق", ZamanIcons.Hourglass, "رسیدن زنگ در دقیقه مقرر، حتی در حالت خواب") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(if (exactAlarmAllowed) "زنگ دقیق مجاز است" else "زنگ دقیق نیاز به اجازه دارد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (exactAlarmAllowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                        Text(if (exactAlarmAllowed) "برای یادآورها از AlarmManager.setExactAndAllowWhileIdle استفاده می‌شود." else "بدون این اجازه زنگ‌ها ممکن است با تأخیر چند دقیقه‌ای برسند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    SettingsSwitch(exactAlarmAllowed) { _ -> onRequestExactAlarm?.invoke() }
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
            SectionCard("یادآورها | صدا و نمایش", ZamanIcons.Clock, "چطور خبرت کنیم وقتی وقت یک یادآور رسید") {
                SwitchRow("صدای اعلان یادآور", "با رسیدن وقت، صدای اعلان پخش شود", settings.reminderSound) { v -> onUpdate { it.copy(reminderSound = v) } }
                SwitchRow("لرزش", "گوشی با رسیدن یادآور بلرزد", settings.reminderVibration) { v -> onUpdate { it.copy(reminderVibration = v) } }
                SwitchRow("نمایش بنر در بالای صفحه", "یادآور روی صفحه فعلی ظاهر شود (Heads-up)", settings.reminderHeadsUp) { v -> onUpdate { it.copy(reminderHeadsUp = v) } }
                SwitchRow("نمایش روی صفحه قفل", "جزئیات یادآور روی صفحه قفل دیده شود", settings.reminderLockScreen) { v -> onUpdate { it.copy(reminderLockScreen = v) } }
                SwitchRow("نمایش عنوان یادآور در اعلان", "اگر خاموش باشد، متن خصوصی و بی‌جزئیات نمایش داده می‌شود", settings.reminderShowPreview) { v -> onUpdate { it.copy(reminderShowPreview = v) } }
                Spacer(Modifier.height(4.dp))
                Text("مدت تعویق (Snooze)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 30, 60).forEach { minutes ->
                        val selected = settings.snoozeMinutes == minutes
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(if (selected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                .clickable { onUpdate { it.copy(snoozeMinutes = minutes) } }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                "‏" + Formatters.digits(minutes.toString(), settings.showPersianDigits) + " دقیقه",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("یادآورهای تکرارشونده (روزانه، هفتگی، ماهانه، سالانه) بعد از هر زنگ خودکار برای دفعه بعد تنظیم می‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SectionCard("اعلان دائمی امروز", ZamanIcons.Notebook, "تاریخ، مناسبت و خلاصه یادآورها همیشه در دسترس") {
                SwitchRow("نمایش اعلان دائمی", "اگر خاموش باشد، اعلان دائمی از نوار اعلان‌ها حذف می‌شود", settings.todayEnabled) { v -> onUpdate { it.copy(todayEnabled = v) } }
                if (settings.todayEnabled) {
                    Spacer(Modifier.height(4.dp))
                    Text("سبک نمایش", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(2.dp))
                    TodayStyle.entries.forEach { style ->
                        RadioRow(style.title, settings.todayStyle == style, { onUpdate { it.copy(todayStyle = style) } })
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("جزئیات نمایش", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    SwitchRow("تاریخ میلادی", "نمایش خط دوم تاریخ میلادی", settings.todayShowGregorian) { v -> onUpdate { it.copy(todayShowGregorian = v) } }
                    if (settings.todayStyle != TodayStyle.DATE_ONLY) {
                        SwitchRow("مناسبت‌ها و تعطیلات", "نمایش مناسبت‌های امروز", settings.todayShowOccasions) { v -> onUpdate { it.copy(todayShowOccasions = v) } }
                    }
                    if (settings.todayStyle == TodayStyle.FULL) {
                        SwitchRow("خلاصه یادآورهای امروز", "تعداد و نزدیک‌ترین یادآور امروز", settings.todayShowReminders) { v -> onUpdate { it.copy(todayShowReminders = v) } }
                    }
                    Spacer(Modifier.height(4.dp))
                    SwitchRow("نشان دایره‌ای تاریخ در نوار وضعیت", "عدد روز با دایرهٔ رنگی کنار ساعت و تاریخ سیستم", settings.todayStatusDate) { v -> onUpdate { it.copy(todayStatusDate = v) } }
                    Text("رنگ اعلان‌ها با رنگ اصلی برنامه هماهنگ می‌شود و در تم تیره، پس‌زمینهٔ تیره و متن روشن دارد.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), cornerRadius = 24.dp, tint = accent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Sparkle, tint = accent, size = 38.dp, iconSize = 19.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("اندروید اجازه تغییر صدای یک کانال اعلان ساخته‌شده را نمی‌دهد؛ به همین دلیل برای هر ترکیب صدا، لرزش و بنر یک کانال جدا کنار «زمان‌دارهای زمان‌دار» ساخته می‌شود. اگر گوشی اجازه اعلان‌ها را نداده باشد، هیچ‌کدام نمایش داده نمی‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/* ============================ امنیت ============================ */

@Composable
private fun SecurityPage(vaultUnlocked: Boolean, onOpenVault: () -> Unit, onBack: () -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    PageScaffold(title = "امنیت و گاوصندوق", subtitle = "محل امن رمزها و اطلاعات حساس، جدا از زمان‌دارها", onBack = onBack, modifier = modifier) {
        item {
            SectionCard("گاوصندوق رمزها", ZamanIcons.Vault, "محل امن رمزها و اطلاعات حساس، جدا از زمان‌دارها") {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpenVault).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBubble(icon = ZamanIcons.Vault, tint = tokens.accent, size = 40.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (vaultUnlocked) "ورود به گاوصندوق" else "گاوصندوق قفل است", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text("رمزها با کلید گوشی (Keystore) و AES-256 رمزنگاری می‌شوند", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("باز کردن", style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("برای دیدن رمزها با اثر انگشت، چهره یا رمز قفل گوشی هویتت را تأیید کن. می‌توانی برای هر آیتم رمز، عکس، فیلم یا فایل هم پیوست کنی.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SectionCard("رمزنگاری داده‌ها", ZamanIcons.Shield, "حفاظت از زمان‌دارها") {
                Text("داده‌های زمان‌دارها در پایگاه داده محلی رمزنگاری‌شده گوشی ذخیره می‌شوند و از گوشی بیرون نمی‌روند. پشتیبان‌گیری با رمز دلخواه تو و الگوریتم AES-256-GCM انجام می‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/* ============================ پشتیبان و خروجی ============================ */

@Composable
private fun BackupPage(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenExport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier
) {
    val accent = LocalGlassTokens.current.accent
    PageScaffold(title = "پشتیبان و خروجی", subtitle = "از داده‌هایت نسخه پشتیبان امن بگیر یا خروجی واقعی بساز", onBack = onBack, modifier = modifier) {
        item {
            SectionCard("پشتیبان و خروجی", ZamanIcons.Cloud, "فایل‌ها در محلی که خودت انتخاب می‌کنی ذخیره می‌شوند") {
                MenuRow(ZamanIcons.Cloud, "پشتیبان رمزنگاری‌شده", "گرفتن فایل .zdb و بازیابی از آن", accent, onOpenBackup)
                MenuDivider()
                MenuRow(ZamanIcons.Table, "خروجی اکسل، ورد و CSV", "ساخت فایل واقعی از زمان‌دارها برای نگه‌داری طولانی", accent, onOpenExport)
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
private fun UpdatePage(currentVersion: String, onOpenAbout: () -> Unit, onOpenGuide: () -> Unit, onBack: () -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    Column(modifier.fillMaxSize()) {
        PageHeader(title = "به‌روزرسانی", subtitle = "بررسی و نصب مستقیم نسخه جدید، بدون رفتن به گیت‌هاب", onBack = onBack)
        UpdateTab(currentVersion, onOpenAbout, onOpenGuide, Modifier.weight(1f))
    }
}

@Composable
private fun UpdateTab(currentVersion: String, onOpenAbout: () -> Unit, onOpenGuide: () -> Unit, modifier: Modifier) {
    val tokens = LocalGlassTokens.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf<AppUpdater.ReleaseInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var startingDownload by remember { mutableStateOf(false) }
    var download by remember { mutableStateOf<AppUpdater.UpdateDownload>(AppUpdater.downloadStatus(context, currentVersion)) }
    var installAllowed by remember { mutableStateOf(AppUpdater.canRequestPackageInstalls(context)) }
    // جریان مستقیم: پس از «آماده بودن» فایل، نصب‌کنندهٔ سیستم یک بار خودکار باز می‌شود.
    // اگر مجوز نصب نباشد، ابتدا یک بار صفحهٔ مجوز همین برنامه باز می‌شود و پس از برگشت و روشن‌کردن آن، نصب ادامه می‌یابد.
    var installerLaunchedFor by remember { mutableStateOf<String?>(null) }
    var permissionRequestedFor by remember { mutableStateOf<String?>(null) }

    fun refreshDownloadState() {
        download = AppUpdater.downloadStatus(context, currentVersion)
        installAllowed = AppUpdater.canRequestPackageInstalls(context)
        if (download !is AppUpdater.UpdateDownload.Running) startingDownload = false
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, currentVersion) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refreshDownloadState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val watched = download
    LaunchedEffect(watched, currentVersion) {
        if (watched is AppUpdater.UpdateDownload.Running) {
            while (true) {
                delay(450)
                val next = withContext(kotlinx.coroutines.Dispatchers.IO) { AppUpdater.downloadStatus(context, currentVersion) }
                download = next
                if (next !is AppUpdater.UpdateDownload.Running) break
            }
        }
    }

    fun beginDownload(version: String, apkUrl: String, sha256: String?, size: Long?) {
        if (startingDownload) return
        startingDownload = true; actionError = null
        installerLaunchedFor = null; permissionRequestedFor = null
        scope.launch {
            val result = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { AppUpdater.startDownload(context, version, apkUrl, sha256, size) }
            }
            startingDownload = false
            result.onFailure { actionError = it.message ?: "شروع دانلود ممکن نشد" }
            refreshDownloadState()
        }
    }

    fun checkUpdate() {
        checking = true; errorMsg = null; actionError = null; updateInfo = null
        scope.launch {
            val result = withContext(kotlinx.coroutines.Dispatchers.IO) { AppUpdater.fetchLatestRelease() }
            checking = false
            result.onSuccess { info ->
                updateInfo = info
                when {
                    info == null -> errorMsg = "هنوز نسخه‌ای برای به‌روزرسانی منتشر نشده است."
                    !AppUpdater.isNewerVersion(info.version, currentVersion) -> errorMsg = "برنامه به‌روز است؛ نسخه جدیدی موجود نیست."
                    info.apkUrl.isNullOrBlank() -> actionError = "برای این انتشار فایل نصب قابل دریافت در برنامه قرار داده نشده است؛ به‌روزرسانی مستقیم انجام نشد."
                    UpdateIntegrity.normalizeSha256(info.apkSha256) == null -> actionError = "اطلاعات صحت‌سنجی این نسخه کامل نیست؛ برای امنیت، دانلود خودکار انجام نشد. کمی بعد دوباره بررسی کن."
                    // نسخه جدید معتبر پیدا شد: دانلود مستقیم همین‌جا و بدون رفتن به مرورگر آغاز می‌شود.
                    else -> beginDownload(info.version, info.apkUrl, info.apkSha256, info.apkSize)
                }
            }.onFailure { errorMsg = "بررسی ناموفق بود: " + (it.message ?: "اتصال اینترنت یا محدودیت GitHub") }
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

    val infoNow = updateInfo
    val canVerifyDownload = infoNow != null && UpdateIntegrity.normalizeSha256(infoNow.apkSha256) != null
    val busy = startingDownload || download is AppUpdater.UpdateDownload.Running
    val readyState = download as? AppUpdater.UpdateDownload.Ready

    // پس از پایان دانلود و تأیید فایل: نصب مستقیم از داخل برنامه.
    LaunchedEffect(readyState?.version, installAllowed, installerLaunchedFor) {
        val ready = readyState ?: return@LaunchedEffect
        if (installerLaunchedFor == ready.version) return@LaunchedEffect
        if (installAllowed) {
            if (AppUpdater.openInstaller(context)) {
                installerLaunchedFor = ready.version
                actionError = null
            } else {
                actionError = "باز کردن پنجره نصب سیستم ممکن نشد؛ کمی بعد دکمه زیر را دوباره بزن."
            }
        } else if (permissionRequestedFor != ready.version) {
            permissionRequestedFor = ready.version
            AppUpdater.openInstallPermissionSettings(context)
        }
    }

    SettingsList(modifier) {
        item {
            SectionCard("نسخه برنامه", ZamanIcons.Sparkle, "بررسی، دانلود و نصب مستقیم در برنامه") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = ZamanIcons.Clock, tint = tokens.accent, size = 40.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("زمان‌دار", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("نسخه " + Formatters.digits(currentVersion, false), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("با زدن دکمه زیر، نسخه جدید از مخزن رسمی برنامه بررسی می‌شود و اگر تازه‌تر باشد، همان‌جا داخل برنامه دانلود می‌شود؛ لازم نیست به گیت‌هاب یا مرورگر بروی. پس از پایان دانلود، حجم، اثر انگشت SHA-256 و امضای فایل بررسی می‌شود و فقط اگر کامل، سالم و هم‌امضا بود، پنجره نصب اندروید مستقیم از داخل برنامه باز می‌شود. تأیید نهایی نصب با خود اندروید است و داده‌ها و یادآورها حذف نمی‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = { if (!checking && !busy) checkUpdate() }) {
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
                                    Text(info.notes.take(1200), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 16, overflow = TextOverflow.Ellipsis)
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
                                        Text("اثر انگشت SHA-256 این انتشار دریافت نشد؛ برای اینکه فایل ناقص یا دست‌کاری‌شده نصب نشود، دانلود مستقیم انجام نمی‌شود. کمی بعد دوباره «بررسی به‌روزرسانی» را بزن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        Text("برای این انتشار فایل نصب قابل دریافت در برنامه قرار داده نشده است؛ به‌روزرسانی مستقیم انجام نشد.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                actionError?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item {
            when (val state = download) {
                is AppUpdater.UpdateDownload.Ready -> {
                    SectionCard("نصب به‌روزرسانی", ZamanIcons.Sparkle, "نسخه " + Formatters.digits(state.version, false) + " دانلود شد و آماده نصب است") {
                        Text(
                            (if (state.hashVerified) "سلامت فایل نسخه " + Formatters.digits(state.version, false) + " تأیید شد (حجم و SHA-256 با فایل رسمی انتشار یکی است) و امضای آن با برنامه روی گوشی هم‌خوان است. " else "فایل نسخه " + Formatters.digits(state.version, false) + " آماده است. ") +
                                (if (installAllowed) "پنجره نصب اندروید مستقیم از داخل برنامه باز می‌شود؛ روی «به‌روزرسانی» بزن. اگر پنجره را بستی، دکمه زیر آن را دوباره باز می‌کند. داده‌ها، تسک‌ها و یادآورها حفظ می‌شوند."
                                else "اندروید برای نصب، اجازه «نصب برنامه‌های ناشناس» برای زمان‌دار را می‌خواهد. صفحه مربوط به همین مجوز مستقیم باز می‌شود؛ کلید را روشن کن و برگرد تا پنجره نصب خودکار باز شود."),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = {
                            if (AppUpdater.openInstaller(context)) installerLaunchedFor = state.version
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
                                installerLaunchedFor = null; permissionRequestedFor = null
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
                                Text("برای تلاش دوباره اول «بررسی به‌روزرسانی» را بزن تا اطلاعات رسمی فایل (SHA-256) دوباره دریافت شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text("این فایل قابل نصب خودکار روی نسخه فعلی نیست؛ برای جلوگیری از خطر، نصب متوقف شد. اگر روی گوشی نسخه آزمایشی (debug) قدیمی داری، اول از بخش «پشتیبان» فایل پشتیبان بگیر، سپس آن نسخه را حذف کن و نسخه رسمی منتشرشده را از همان محل انتشار رسمی برنامه نصب کن. نسخه‌های رسمی ۱.۱.۱ به بعد با یک کلید یکسان امضا شده‌اند و مستقیم روی هم به‌روزرسانی می‌شوند. هیچ داده‌ای بدون اطلاع تو حذف نمی‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                else -> Unit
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

/* ============================ راهنما و درباره ============================ */

@Composable
private fun AboutPage(currentVersion: String, persian: Boolean, onOpenGuide: () -> Unit, onOpenAbout: () -> Unit, onBack: () -> Unit, modifier: Modifier) {
    val accent = LocalGlassTokens.current.accent
    val context = androidx.compose.ui.platform.LocalContext.current
    PageScaffold(title = "راهنما و درباره", subtitle = "آموزش استفاده و اطلاعات برنامه", onBack = onBack, modifier = modifier) {
        item {
            SectionCard("راهنما و درباره", ZamanIcons.Book, "آموزش و اطلاعات برنامه") {
                MenuRow(ZamanIcons.Book, "راهنمای استفاده", "آموزش بخش‌های زمان‌دار", accent, onOpenGuide)
                MenuDivider()
                MenuRow(ZamanIcons.Shield, "درباره زمان‌دار", "اطلاعات و فلسفه برنامه", accent, onOpenAbout)
                MenuDivider()
                MenuRow(ZamanIcons.Cloud, "صفحه انتشارها در گیت‌هاب", "برای دانلود دستی APK", accent) { AppUpdater.openInBrowser(context, AppUpdater.RELEASES_URL) }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), cornerRadius = 24.dp, tint = accent) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    IconBubble(icon = ZamanIcons.Hourglass, tint = accent, size = 52.dp, iconSize = 26.dp)
                    Spacer(Modifier.height(8.dp))
                    Text("زمان‌دار · نسخه " + Formatters.digits(currentVersion, false), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("ساخته‌شده برای نگه‌داشتن روزهای خوب", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/* ============================ اجزای مشترک ============================ */

@Composable
private fun PageScaffold(title: String, subtitle: String, onBack: () -> Unit, modifier: Modifier, content: LazyListScope.() -> Unit) {
    Column(modifier.fillMaxSize()) {
        PageHeader(title = title, subtitle = subtitle, onBack = onBack)
        SettingsList(Modifier.weight(1f), content)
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = tokens.accent)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SectionCard(title: String, icon: ImageVector, subtitle: String, content: @Composable () -> Unit) {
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
private fun RadioDot(selected: Boolean) {
    val accent = LocalGlassTokens.current.accent
    Box(
        Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) { if (selected) Box(Modifier.size(11.dp).clip(CircleShape).background(accent)) }
}

@Composable
private fun RadioRow(title: String, selected: Boolean, onClick: () -> Unit, subtitle: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioDot(selected)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val accent = LocalGlassTokens.current.accent
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = accent,
            checkedBorderColor = accent,
            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            uncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
            uncheckedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
        )
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        SettingsSwitch(checked, onChange)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, persian: Boolean, onPercent: (Float) -> Unit, valueLabel: (Float) -> String) {
    val tokens = LocalGlassTokens.current
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text(valueLabel(value), style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = { onPercent(it) },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
    }
}
