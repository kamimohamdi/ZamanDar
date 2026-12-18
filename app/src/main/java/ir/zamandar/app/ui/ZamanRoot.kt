package ir.zamandar.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.zamandar.app.ZamanViewModel
import ir.zamandar.core.designsystem.component.GlassBackground
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.ZamanDarTheme
import ir.zamandar.core.designsystem.theme.backgroundGradient
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.Template
import ir.zamandar.core.domain.model.ThemeMode
import ir.zamandar.feature.calendar.CalendarScreen
import ir.zamandar.feature.composer.ComposerSheet
import ir.zamandar.feature.composer.ComposerState
import ir.zamandar.feature.home.DateFilter
import ir.zamandar.feature.home.HomeScreen
import ir.zamandar.feature.home.HomeUiState
import ir.zamandar.feature.ledgers.LedgerDetailScreen
import ir.zamandar.feature.ledgers.LedgersScreen
import ir.zamandar.feature.reminders.RemindersScreen
import ir.zamandar.feature.settings.SettingsScreen

/** تب‌های اصلی ناوبری پایین */
enum class MainTab(val title: String, val icon: ImageVector) {
    HOME("خانه", Icons.Filled.Home),
    LEDGERS("دفاتر", ZamanIcons.Ledger),
    CALENDAR("تاریخ", Icons.Filled.DateRange),
    REMINDERS("یادآور", Icons.Filled.Notifications)
}

/**
 * ریشه رابط کاربری: تم، پس‌زمینه زنده، محتوای تب فعال، ناوبری شیشه‌ای پایین
 * و شیت ساخت/ویرایش زمان‌دار. جهت کل رابط راست‌به‌چپ است.
 */
@Composable
fun ZamanRoot(vm: ZamanViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val templates by vm.templates.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.initialize() }

    // «حالا» هر ۳۰ ثانیه تازه می‌شود تا متن «تا زنگ» و وضعیت یادآورها زنده بماند
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    // اجازه اعلان‌ها: در اندروید ۱۳+ باید از کاربر پرسیده شود؛ وضعیت روی بازگشت به برنامه دوباره خوانده می‌شود
    var notificationsAllowed by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            else true
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = granted
    }
    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                notificationsAllowed = true
            } else {
                runCatching { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        } else notificationsAllowed = true
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED else true
                nowMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    ZamanDarTheme(
        darkTheme = dark,
        accentArgb = settings.accentArgb,
        glassAlpha = settings.glassAlpha,
        cornerRadiusDp = settings.cornerRadiusDp,
        spacingScale = settings.spacingScale,
        fontScale = settings.fontScale,
        reduceTransparency = settings.reduceTransparency
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            var tabName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
            val tab = MainTab.entries.firstOrNull { it.name == tabName } ?: MainTab.HOME
            var filterName by rememberSaveable { mutableStateOf(DateFilter.TODAY.name) }
            val filter = DateFilter.entries.firstOrNull { it.name == filterName } ?: DateFilter.TODAY
            var query by rememberSaveable { mutableStateOf("") }
            var composer by remember { mutableStateOf<ComposerState?>(null) }
            var showSettings by rememberSaveable { mutableStateOf(false) }
            var showVault by rememberSaveable { mutableStateOf(false) }
            var backupMode by rememberSaveable { mutableStateOf(BackupModeName.NONE.name) }
            var openLedgerId by rememberSaveable { mutableStateOf<String?>(null) }
            var editingTemplateId by rememberSaveable { mutableStateOf<String?>(null) }
            var showTemplateEditor by rememberSaveable { mutableStateOf(false) }
            // «ابتدا در حالت ویرایش قالب خالی»: برای ساخت دفتر جدید
            var templateEditorNew by rememberSaveable { mutableStateOf(false) }
            var showGuide by rememberSaveable { mutableStateOf(false) }
            var showAbout by rememberSaveable { mutableStateOf(false) }

            val openLedger = templates.firstOrNull { it.id == openLedgerId }
            val editingTemplate = templates.firstOrNull { it.id == editingTemplateId }
            val anyOverlay = composer != null || showSettings || showVault || backupMode != BackupModeName.NONE.name || showTemplateEditor || showGuide || showAbout

            BackHandler(enabled = composer != null) { composer = null }
            BackHandler(enabled = composer == null && showSettings) { showSettings = false }
            BackHandler(enabled = composer == null && !showSettings && showVault) { showVault = false }
            BackHandler(enabled = composer == null && !showSettings && !showVault && backupMode != BackupModeName.NONE.name) { backupMode = BackupModeName.NONE.name }
            BackHandler(enabled = composer == null && !showSettings && !showVault && backupMode == BackupModeName.NONE.name && showTemplateEditor) { showTemplateEditor = false }
            BackHandler(enabled = composer == null && openLedger != null && !showSettings && !showVault && backupMode == BackupModeName.NONE.name && !showTemplateEditor) { openLedgerId = null }

            GlassBackground(colors = backgroundGradient(settings.backgroundStyle, dark)) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().statusBarsPadding()) {
                        when {
                            showSettings -> SettingsScreen(
                                settings = settings,
                                dark = dark,
                                notificationsAllowed = notificationsAllowed,
                                vaultUnlocked = true,
                                onBack = { showSettings = false },
                                onUpdate = { transform -> vm.updateSettings(transform) },
                                onRequestNotifications = { requestNotifications() },
                                onOpenVault = { showSettings = false; showVault = true },
                                onOpenBackup = { showSettings = false; backupMode = BackupModeName.BACKUP.name },
                                onOpenExport = { showSettings = false; backupMode = BackupModeName.EXPORT.name },
                                onOpenGuide = { showSettings = false; showGuide = true },
                                onOpenAbout = { showSettings = false; showAbout = true }
                            )
                            showVault -> VaultScreen(vm = vm, onBack = { showVault = false })
                            backupMode == BackupModeName.BACKUP.name -> BackupScreen(vm = vm, mode = BackupMode.Backup, onBack = { backupMode = BackupModeName.NONE.name })
                            backupMode == BackupModeName.EXPORT.name -> BackupScreen(vm = vm, mode = BackupMode.Export, onBack = { backupMode = BackupModeName.NONE.name })
                            showTemplateEditor -> TemplateEditorScreen(
                                initial = editingTemplate,
                                settings = settings,
                                existingCount = templates.count { !it.isBuiltIn },
                                onBack = { showTemplateEditor = false },
                                onSave = { t -> vm.saveTemplate(t); showTemplateEditor = false }
                            )
                            showGuide -> GuideScreen(onBack = { showGuide = false })
                            showAbout -> AboutScreen(onBack = { showAbout = false })
                            openLedger != null -> LedgerDetailScreen(
                                template = openLedger,
                                entries = entries,
                                persianDigits = settings.showPersianDigits,
                                calendarSystem = settings.calendarSystem,
                                onBack = { openLedgerId = null },
                                onAddEntry = { composer = ComposerState.forTemplate(openLedger).copy(dateEpochDay = PersianCalendar.todayEpochDay()) },
                                onOpenEntry = { composer = ComposerState.from(it) },
                                onToggleDone = { vm.toggleDone(it) },
                                onDeleteTemplate = { vm.deleteTemplate(openLedger.id); openLedgerId = null },
                                onEditTemplate = { editingTemplateId = openLedger.id; showTemplateEditor = true }
                            )
                            tab == MainTab.HOME -> {
                                val homeState = HomeUiState(
                                    entries = entries,
                                    templates = templates,
                                    settings = settings,
                                    filter = filter,
                                    searchQuery = query,
                                    loading = false
                                )
                                HomeScreen(
                                    state = homeState,
                                    onFilterChange = { filterName = it.name },
                                    onSearchChange = { query = it },
                                    onCreateEntry = { composer = ComposerState() },
                                    onOpenEntry = { composer = ComposerState.from(it) },
                                    onOpenSettings = { showSettings = true },
                                    onTogglePin = { vm.togglePin(it) },
                                    onToggleDone = { vm.toggleDone(it) }
                                )
                            }
                            tab == MainTab.LEDGERS -> LedgersScreen(
                                templates = templates.sortedBy { it.sortOrder },
                                entries = entries,
                                today = PersianCalendar.todayEpochDay(),
                                persianDigits = settings.showPersianDigits,
                                onOpenLedger = { openLedgerId = it.id },
                                onNewLedger = { editingTemplateId = null; showTemplateEditor = true },
                                onOpenEntry = { composer = ComposerState.from(it) },
                                onEditLedger = { editingTemplateId = it.id; showTemplateEditor = true }
                            )
                            tab == MainTab.CALENDAR -> CalendarScreen(
                                entries = entries,
                                today = PersianCalendar.todayEpochDay(),
                                persianDigits = settings.showPersianDigits,
                                calendarSystem = settings.calendarSystem,
                                onOpenEntry = { composer = ComposerState.from(it) },
                                onCreateOnDay = { epochDay -> composer = ComposerState(dateEpochDay = epochDay) }
                            )
                            else -> RemindersScreen(
                                entries = entries,
                                nowMillis = nowMillis,
                                persianDigits = settings.showPersianDigits,
                                is24h = settings.timeFormat24h,
                                calendarSystem = settings.calendarSystem,
                                notificationsAllowed = notificationsAllowed,
                                onOpenEntry = { composer = ComposerState.from(it) },
                                onCreateReminder = { composer = ComposerState(sections = ir.zamandar.feature.composer.ComposerSections(reminder = true), reminderAtMillis = null) },
                                onToggleDone = { vm.markReminderDone(it) },
                                onSnooze = { entry, delay -> vm.snoozeReminder(entry, delay) },
                                onEnableNotifications = { requestNotifications() }
                            )
                        }
                    }

                    if (!anyOverlay && openLedger == null) {
                        BottomNav(
                            current = tab,
                            onSelect = { tabName = it.name; openLedgerId = null },
                            onCreate = { composer = ComposerState() },
                            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                val editing = composer
                if (editing != null) {
                    ComposerSheet(
                        state = editing,
                        onChange = { composer = it },
                        onSave = {
                            if (editing.canSave) {
                                val now = System.currentTimeMillis()
                                val entry = editing.toEntry().let { e ->
                                    e.copy(
                                        createdMillis = if (e.createdMillis == 0L) now else e.createdMillis,
                                        updatedMillis = now
                                    )
                                }
                                vm.saveEntry(entry)
                                composer = null
                            }
                        },
                        onDismiss = { composer = null },
                        templates = templates.sortedBy { it.sortOrder },
                        onPickTemplate = { t ->
                            composer = ComposerState.forTemplate(t).copy(
                                title = editing.title,
                                dateEpochDay = editing.dateEpochDay
                            )
                        },
                        persianDigits = settings.showPersianDigits
                    )
                }
            }
        }
    }
}

private enum class BackupModeName { NONE, BACKUP, EXPORT }

/** ناوبری پایین شیشه‌ای با دکمه برجسته ساخت در وسط */
@Composable
private fun BottomNav(current: MainTab, onSelect: (MainTab) -> Unit, onCreate: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 30.dp,
        alpha = if (tokens.isDark) 0.88f else 0.86f,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            NavItem(MainTab.HOME, current == MainTab.HOME, { onSelect(MainTab.HOME) }, Modifier.weight(1f))
            NavItem(MainTab.LEDGERS, current == MainTab.LEDGERS, { onSelect(MainTab.LEDGERS) }, Modifier.weight(1f))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(tokens.accent, tokens.accent.copy(alpha = 0.72f))))
                        .clickable(onClick = onCreate),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "ساخت زمان‌دار جدید", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
            NavItem(MainTab.CALENDAR, current == MainTab.CALENDAR, { onSelect(MainTab.CALENDAR) }, Modifier.weight(1f))
            NavItem(MainTab.REMINDERS, current == MainTab.REMINDERS, { onSelect(MainTab.REMINDERS) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun NavItem(tab: MainTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    val tint = if (selected) tokens.accent else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(tab.icon, contentDescription = tab.title, tint = tint, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            text = tab.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = tint
        )
    }
}

/** راهنمای کوتاه سه‌گامی استفاده از برنامه */
@Composable
private fun GuideScreen(onBack: () -> Unit) {
    val tokens = LocalGlassTokens.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        PageHeader(title = "راهنمای زمان‌دار", subtitle = "در چند دقیقه یاد بگیر چطور از برنامه استفاده کنی", onBack = onBack)
        val steps = listOf(
            Triple("۱", "ساخت زمان‌دار", "از دکمه + وسط نوار پایین استفاده کن. فقط نام، آیکون، رنگ و تاریخ اجباری‌اند؛ متن کوتاه، متن بلند، مبلغ، چک‌لیست، جدول، پیوست، برچسب و یادآور را هر کدام خواستی با سوییچ روشن کن."),
            Triple("۲", "دفترهای تخصصی", "در تب «دفاتر» قالب‌های آماده هزینه، درآمد، منابع درآمد و سرویس خودرو را می‌بینی. با دکمه + می‌توانی دفتر سفارشی با فیلدهای دلخواهت (متن، عدد، مبلغ، درصد، تاریخ، بله/خیر، انتخاب، فرمول) بسازی و هر ثبت را به دفترش وصل کنی."),
            Triple("۳", "تقویم و یادآور", "تب «تاریخ» ثبت‌های هر روز را روی تقویم شمسی یا میلادی نشان می‌دهد. در تب «یادآور» زنگ‌های پیش‌رو را می‌بینی، انجام‌شده علامت می‌زنی یا به عقب می‌اندازی. یادآورهای تکرارشونده (روزانه، هفتگی، ماهانه، سالانه) بعد از هر زنگ خودکار برای دفعه بعد تنظیم می‌شوند."),
            Triple("۴", "تنظیمات و ظاهر", "از چرخ‌دنده بالای خانه به تنظیمات برو: تم روشن/تیره، رنگ اصلی، پس‌زمینه، شفافیت شیشه، گردی گوشه‌ها، بزرگی فونت، کیفیت شیشه، تقویم شمسی/میلادی، اعداد فارسی و ساعت ۲۴ ساعته."),
            Triple("۵", "گاوصندوق", "در تنظیمات گاوصندوق را باز کن. برای دیدن رمزها با اثر انگشت، چهره یا رمز قفل گوشی هویتت را تأیید کن. رمزها با کلید سخت‌افزاری/نرم‌افزاری Keystore و AES-256-GCM رمزنگاری می‌شوند و جدا از زمان‌دارها ذخیره می‌شوند."),
            Triple("۶", "پشتیبان و خروجی", "از تنظیمات بخش پشتیبان، یک فایل .zdb رمزنگاری‌شده با رمز دلخواهت بساز و با هر برنامه‌ای (فایلمنگر، ایمیل، درایو...) ذخیره یا ارسال کن. فایل‌های واقعی اکسل (.xlsx چندشیتی)، ورد (.docx) و CSV هم از بخش خروجی ساخته می‌شوند.")
        )
        steps.forEach { (n, title, body) ->
            GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), cornerRadius = 24.dp, contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(tokens.accent), contentAlignment = Alignment.Center) {
                        Text(n, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(3.dp))
                        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** صفحه درباره برنامه */
@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val tokens = LocalGlassTokens.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        PageHeader(title = "درباره زمان‌دار", subtitle = "نسخه ۱.۰.۰", onBack = onBack)
        GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), cornerRadius = 26.dp, contentPadding = PaddingValues(18.dp), tint = tokens.accent, alpha = 0.30f) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("زمان‌دار", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text("هر لحظه را ثبت کن؛ آینده را برنامه‌ریزی کن.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val rows = listOf(
            "موتور مشترک زمان‌دارها" to "همه چیز از هزینه و درآمد تا یادداشت، سفر و عادت روزانه روی یک موتور قالب مشترک ساخته می‌شود؛ یک بار قالب بساز و ده‌ها ثبت داشته باش.",
            "حریم خصوصی" to "داده‌های زمان‌دارها در پایگاه داده محلی رمزنگاری‌شده گوشی ذخیره می‌شود. برنامه برای کار کردن به اینترنت نیازی ندارد.",
            "ظاهر Liquid Glass" to "سه سطح کیفیت شیشه (کامل با AGSL در اندروید ۱۳+، متعادل و سبک) تا روی همه گوشی‌ها روان بماند.",
            "تقویم" to "پشتیبانی کامل از تقویم شمسی و میلادی و نمایش اعداد فارسی یا لاتین به انتخاب تو.",
            "خروجی‌ها" to "فایل‌های واقعی Excel و Word و CSV بدون وابستگی به سرویس‌های بیرونی. پشتیبان کامل با رمزنگاری AES-256-GCM.",
            "سازنده" to "ساخته‌شده با ❤️ برای فارسی‌زبان‌ها."
        )
        rows.forEach { (title, body) ->
            GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                Column(Modifier.fillMaxWidth()) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.accent)
                    Spacer(Modifier.height(3.dp))
                    Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
