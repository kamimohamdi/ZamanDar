package ir.zamandar.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import ir.zamandar.app.BuildConfig
import ir.zamandar.app.notifications.ReminderNotifier
import ir.zamandar.app.ZamanViewModel
import ir.zamandar.core.designsystem.component.GlassBackground
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.LocalMotion
import ir.zamandar.core.designsystem.theme.ZamanDarTheme
import ir.zamandar.core.designsystem.theme.backgroundGradient
import ir.zamandar.core.designsystem.theme.fontFamilyFor
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.model.AppLanguage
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
import ir.zamandar.feature.ledgers.LoanDocumentScreen
import ir.zamandar.feature.reminders.RemindersScreen
import ir.zamandar.feature.settings.SettingsScreen
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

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
 * جابه‌جایی بین چهار تب اصلی با سوئیپ چپ/راست ممکن است و یک BackHandler واحد
 * همه لایه‌ها را به ترتیب اولویت می‌بندد.
 */
@Composable
fun ZamanRoot(vm: ZamanViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val templates by vm.templates.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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
    fun openNotificationSettings(context: android.content.Context) {
        runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            }
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                notificationsAllowed = true
                openNotificationSettings(context)
            } else {
                runCatching { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        } else {
            notificationsAllowed = true
            openNotificationSettings(context)
        }
    }
    var exactAlarmAllowed by remember { mutableStateOf(ReminderNotifier.canScheduleExact(context)) }
    fun requestExactAlarm() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ReminderNotifier.canScheduleExact(context)) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED else true
                exactAlarmAllowed = ReminderNotifier.canScheduleExact(context)
                nowMillis = System.currentTimeMillis()
                // پس از بازگشت از تنظیمات یا تغییر ساعت، همه زنگ‌های آینده دوباره دقیق چیده می‌شوند
                runCatching { vm.refreshReminderAlarms() }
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
        reduceTransparency = settings.reduceTransparency,
        fontFamily = fontFamilyFor(settings.persianFont),
        animationSpeed = settings.animationSpeed,
        reduceMotion = settings.reduceMotion
    ) {
        val direction = if (settings.language == AppLanguage.EN) LayoutDirection.Ltr else LayoutDirection.Rtl
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            var tabName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
            val tab = MainTab.entries.firstOrNull { it.name == tabName } ?: MainTab.HOME
            val pagerState = rememberPagerState(initialPage = tab.ordinal.coerceIn(0, MainTab.entries.lastIndex), pageCount = { MainTab.entries.size })
            // صفحه فعال همیشه با Pager هم‌گام است؛ هم با سوئیپ و هم با دکمه‌های پایین
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.currentPage }.collectLatest { page ->
                    val name = MainTab.entries.getOrNull(page)?.name ?: MainTab.HOME.name
                    if (tabName != name) tabName = name
                }
            }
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
            var showGuide by rememberSaveable { mutableStateOf(false) }
            var showAbout by rememberSaveable { mutableStateOf(false) }

            val openLedger = templates.firstOrNull { it.id == openLedgerId }
            val editingTemplate = templates.firstOrNull { it.id == editingTemplateId }
            // یادآور پیش‌فرض داخل سند: ساعت کامل بعدی
            fun nextFullHour(): Long = java.time.ZonedDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0).toInstant().toEpochMilli()
            val anyOverlay = composer != null || showSettings || showVault || backupMode != BackupModeName.NONE.name || showTemplateEditor || showGuide || showAbout

            fun goToTab(target: MainTab) {
                tabName = target.name
                openLedgerId = null
                scope.launch { pagerState.animateScrollToPage(target.ordinal) }
            }

            // یک BackHandler واحد با زنجیره اولویت: شیت → تنظیمات → گاوصندوق → پشتیبان → قالب → راهنما/درباره → دفتر → تب خانه
            BackHandler(enabled = anyOverlay || openLedger != null || tab != MainTab.HOME) {
                when {
                    composer != null -> composer = null
                    showSettings -> showSettings = false
                    showVault -> showVault = false
                    backupMode != BackupModeName.NONE.name -> backupMode = BackupModeName.NONE.name
                    showTemplateEditor -> showTemplateEditor = false
                    showGuide -> showGuide = false
                    showAbout -> showAbout = false
                    openLedger != null -> openLedgerId = null
                    else -> goToTab(MainTab.HOME)
                }
            }

            GlassBackground(colors = backgroundGradient(settings.backgroundStyle, dark)) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().statusBarsPadding()) {
                        when {
                            showSettings -> SettingsScreen(
                                settings = settings,
                                dark = dark,
                                notificationsAllowed = notificationsAllowed,
                                exactAlarmAllowed = exactAlarmAllowed,
                                vaultUnlocked = true,
                                currentVersion = BuildConfig.VERSION_NAME,
                                onBack = { showSettings = false },
                                onUpdate = { transform -> vm.updateSettings(transform) },
                                onRequestNotifications = { requestNotifications() },
                                onOpenSystemNotificationSettings = { openNotificationSettings(context) },
                                onRequestExactAlarm = { requestExactAlarm() },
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
                            openLedger != null && openLedger.kind == "loan" -> LoanDocumentScreen(
                                template = openLedger,
                                entries = entries,
                                persianDigits = settings.showPersianDigits,
                                calendarSystem = settings.calendarSystem,
                                onBack = { openLedgerId = null },
                                onAddEntries = { list -> vm.saveEntries(list) },
                                onSaveEntry = { vm.saveEntry(it) },
                                onDeleteEntry = { vm.deleteEntries(listOf(it)) },
                                onApplyLoanEdit = { saved, removed -> vm.applyLoanEdit(saved, removed) },
                                onDeleteLoan = { rows -> vm.deleteEntries(rows) },
                                onEditTemplate = { editingTemplateId = openLedger.id; showTemplateEditor = true },
                                onOpenEntry = { composer = ComposerState.from(it) },
                                is24h = settings.timeFormat24h,
                                onAddGeneralReminder = {
                                    composer = ComposerState.forTemplate(openLedger).copy(
                                        dateEpochDay = PersianCalendar.todayEpochDay(),
                                        sections = ir.zamandar.feature.composer.ComposerSections(reminder = true),
                                        reminderAtMillis = nextFullHour()
                                    )
                                }
                            )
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
                                onEditTemplate = { editingTemplateId = openLedger.id; showTemplateEditor = true },
                                onAddReminder = {
                                    composer = ComposerState.forTemplate(openLedger).copy(
                                        dateEpochDay = PersianCalendar.todayEpochDay(),
                                        sections = ir.zamandar.feature.composer.ComposerSections(reminder = true),
                                        reminderAtMillis = nextFullHour()
                                    )
                                },
                                onToggleReminderDone = { vm.markReminderDone(it) },
                                onDeleteEntry = { vm.deleteEntry(it.id) },
                                is24h = settings.timeFormat24h
                            )
                            else -> HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                key = { MainTab.entries[it].name }
                            ) { page ->
                                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).let { kotlin.math.abs(it) }.coerceIn(0f, 1f)
                                val motion = LocalMotion.current
                                Box(
                                    Modifier.fillMaxSize().graphicsLayer {
                                        if (motion.reduced) {
                                            alpha = 1f
                                        } else {
                                            // محو شدن نرم صفحه‌های کناری هنگام سوئیپ
                                            alpha = 1f - 0.55f * pageOffset
                                            val shrink = 1f - 0.025f * pageOffset
                                            scaleX = shrink
                                            scaleY = shrink
                                        }
                                    }
                                ) {
                                    when (MainTab.entries.getOrNull(page) ?: MainTab.HOME) {
                                        MainTab.HOME -> {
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
                                                onToggleDone = { vm.toggleDone(it) },
                                                onDeleteEntry = { vm.deleteEntry(it.id) }
                                            )
                                        }
                                        MainTab.LEDGERS -> LedgersScreen(
                                            templates = templates.sortedBy { it.sortOrder },
                                            entries = entries,
                                            today = PersianCalendar.todayEpochDay(),
                                            persianDigits = settings.showPersianDigits,
                                            onOpenLedger = { openLedgerId = it.id },
                                            onNewLedger = { editingTemplateId = null; showTemplateEditor = true },
                                            onOpenEntry = { composer = ComposerState.from(it) },
                                            onEditLedger = { editingTemplateId = it.id; showTemplateEditor = true }
                                        )
                                        MainTab.CALENDAR -> CalendarScreen(
                                            entries = entries,
                                            today = PersianCalendar.todayEpochDay(),
                                            persianDigits = settings.showPersianDigits,
                                            calendarSystem = settings.calendarSystem,
                                            onOpenEntry = { composer = ComposerState.from(it) },
                                            onCreateOnDay = { epochDay -> composer = ComposerState(dateEpochDay = epochDay) },
                                            prayerCity = settings.prayerCity,
                                            onPrayerCityChange = { name -> vm.updateSettings { it.copy(prayerCity = name) } }
                                        )
                                        MainTab.REMINDERS -> RemindersScreen(
                                            entries = entries,
                                            nowMillis = nowMillis,
                                            persianDigits = settings.showPersianDigits,
                                            is24h = settings.timeFormat24h,
                                            calendarSystem = settings.calendarSystem,
                                            notificationsAllowed = notificationsAllowed,
                                            onOpenEntry = { composer = ComposerState.from(it) },
                                            onCreateReminder = { composer = ComposerState(sections = ir.zamandar.feature.composer.ComposerSections(reminder = true), reminderAtMillis = null) },
                                            onToggleDone = { vm.markReminderDone(it) },
                                            onSnooze = { entry, _ -> vm.snoozeReminder(entry, settings.snoozeMinutes.coerceIn(1, 240) * 60_000L) },
                                            onEnableNotifications = { requestNotifications() }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val motion = LocalMotion.current
                    AnimatedVisibility(
                        visible = !anyOverlay && openLedger == null,
                        enter = slideInVertically(motion.page()) { fullHeight -> fullHeight / 2 } + fadeIn(motion.page()),
                        exit = slideOutVertically(motion.page()) { fullHeight -> fullHeight / 2 } + fadeOut(motion.micro()),
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        BottomNav(
                            current = tab,
                            onSelect = { goToTab(it) },
                            onCreate = { composer = ComposerState() },
                            modifier = Modifier.fillMaxWidth()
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
                        persianDigits = settings.showPersianDigits,
                        onDelete = if (editing.isEditing) ({ vm.deleteEntry(editing.id); composer = null }) else null
                    )
                }
            }
        }
    }
}


private enum class BackupModeName { NONE, BACKUP, EXPORT }

/**
 * ناوبری پایین شیشه‌ای: چهار تب + دکمه برجسته ساخت در وسط.
 * تب فعال با قرص رنگی نرم، آیکون بزرگ‌شده و رنگ هم‌آهنگ اکسنت مشخص می‌شود؛ تغییر تب با
 * انیمیشن فنری و بازخورد لمسی همراه است و با کاهش حرکت، همه‌چیز بی‌انیمیشن می‌ماند.
 */
@Composable
private fun BottomNav(current: MainTab, onSelect: (MainTab) -> Unit, onCreate: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    val motion = LocalMotion.current
    val haptics = LocalHapticFeedback.current
    // چهار جایگاه تب (به‌علاوه دکمه + در میانه)؛ ایندکس ۲ جای + است تا حباب از روی آن بپرد.
    val slotCount = 5
    val ltr = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Ltr
    // جایگاه‌ها در مختصات چیدمان (چپ‌به‌راست فیزیکی برای رسم Canvas)
    fun slotOf(tab: MainTab): Int = when (tab) {
        MainTab.HOME -> 0
        MainTab.LEDGERS -> 1
        MainTab.CALENDAR -> 3
        MainTab.REMINDERS -> 4
    }
    // در LTR جایگاه‌ها همان enum هستند؛ در RTL ترتیب آینه می‌شود تا «خانه» در راست باشد.
    fun physicalSlot(tab: MainTab): Int = if (ltr) slotOf(tab) else 4 - slotOf(tab)
    val targetSlot = physicalSlot(current)
    val bubbleSlot = remember { Animatable(targetSlot.toFloat()) }
    LaunchedEffect(targetSlot) {
        if (motion.reduced) bubbleSlot.snapTo(targetSlot.toFloat())
        else bubbleSlot.animateTo(targetSlot.toFloat(), spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
    }
    val createInteraction = remember { MutableInteractionSource() }
    val createPressed by createInteraction.collectIsPressedAsState()
    val createScale by animateFloatAsState(if (createPressed) 0.90f else 1f, motion.springy(), label = "createPress")
    val createPulse by rememberInfiniteTransition(label = "createGlow").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(motion.scaled(2400), easing = LinearEasing), RepeatMode.Reverse),
        label = "createGlowAlpha"
    )
    val glowAlpha = if (motion.reduced) 0.55f else createPulse
    // بال‌ها کوتاه‌تر از دکمهٔ + هستند: ارتفاع بدنه ۶۲dp و دکمه ۷۰dp است تا + از بالا و پایین
    // بیرون بزند و کمان‌های دو طرفش مماس از لبه‌های بالا و پایین دور آن بپیچند.
    val barHeight = 62.dp
    Box(modifier = modifier.fillMaxWidth().height(barHeight)) {
        // ===== بدنه خمیده نوار: دو بال قرینه که لبه‌های بالا و پایین هر دو با خم نرمِ S به سمت
        // دکمهٔ + جمع می‌شوند و دور آن می‌پیچند؛ اتصال خم‌ها به خطوط افقی مماس (G1) است. =====
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val path = navBodyPath()
            // شیشهٔ روشن‌تر و شفاف‌تر: در تم تیره هم زمینهٔ نیمه‌شفاف رنگی با آلفای کمتر
            val baseAlpha = if (tokens.isDark) 0.62f else 0.72f
            val c1 = if (tokens.isDark) Color(0xFF4A476E).copy(alpha = baseAlpha) else Color.White.copy(alpha = baseAlpha)
            val c2 = if (tokens.isDark) Color(0xFF2D2A4A).copy(alpha = baseAlpha + 0.06f) else Color(0xFFE9E5FA).copy(alpha = baseAlpha - 0.06f)
            drawPath(path, Brush.verticalGradient(listOf(c1, c2)), alpha = 1f)
            // برق نرم شیشه از لبهٔ بالا (نوار سفید محو) و حاشیهٔ روشن دور بدنه
            drawPath(
                path,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (tokens.isDark) 0.16f else 0.42f), Color.Transparent, Color.Transparent),
                    startY = 0f, endY = size.height * 0.55f
                ),
                alpha = 1f
            )
            drawPath(path, androidx.compose.ui.graphics.SolidColor(Color.White.copy(alpha = if (tokens.isDark) 0.30f else 0.85f)), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
        }
        // ===== حباب شیشه‌ای تب فعال: دایره‌ای کوچک، کاملاً درون بدنه و دقیقاً پشت آیکون همان تب =====
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val slotW = size.width / slotCount
            val cx = slotW * (bubbleSlot.value + 0.5f)
            // مرکز آیکون در NavItem با ارتفاع ۶۲dp حدود ۲۱٫۵dp از بالای نوار است
            val cy = 21.5.dp.toPx()
            val radius = 20.dp.toPx()
            // نزدیک شدن به دکمهٔ +: حباب کم‌رنگ و سپس محو می‌شود و وارث آن خود + است
            val distance = kotlin.math.abs(bubbleSlot.value - 2f)
            val presence = ((distance - 0.30f) / 0.60f).coerceIn(0f, 1f)
            if (presence > 0f) {
                clipPath(navBodyPath()) {
                    val center = androidx.compose.ui.geometry.Offset(cx, cy)
                    val dark = tokens.isDark
                    // تابش رنگی محدود به همان دایره؛ هیچ هاله‌ای از بدنه بیرون نمی‌زند
                    drawCircle(Brush.radialGradient(listOf(tokens.accent.copy(alpha = 0.42f * presence), Color.Transparent), center = center, radius = radius), radius = radius, center = center)
                    // بدنه شیشه‌ای نیمه‌شفاف
                    drawCircle(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = (if (dark) 0.24f else 0.86f) * presence), tokens.accent.copy(alpha = (if (dark) 0.30f else 0.20f) * presence)),
                            startY = cy - radius, endY = cy + radius
                        ),
                        radius = radius, center = center
                    )
                    // لبه روشن
                    drawCircle(androidx.compose.ui.graphics.SolidColor(Color.White.copy(alpha = (if (dark) 0.46f else 0.95f) * presence)), radius = radius, center = center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx()))
                    // برق شیشه در بالا-چپ
                    drawArc(
                        androidx.compose.ui.graphics.SolidColor(Color.White.copy(alpha = 0.72f * presence)),
                        startAngle = 196f, sweepAngle = 64f, useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(cx - radius * 0.74f, cy - radius * 0.74f),
                        size = androidx.compose.ui.geometry.Size(radius * 1.48f, radius * 1.48f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                    // درخشش کوچک
                    drawCircle(Color.White.copy(alpha = 0.45f * presence), radius * 0.08f, center = androidx.compose.ui.geometry.Offset(cx - radius * 0.48f, cy - radius * 0.42f))
                }
            }
        }
        // ===== محتوای قابل لمس: چهار تب و دکمه + =====
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val items: List<MainTab?> = listOf(MainTab.HOME, MainTab.LEDGERS, null, MainTab.CALENDAR, MainTab.REMINDERS)
            items.forEach { tabOrNull ->
                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (tabOrNull == null) {
                        // دکمه + دقیقاً در مرکز نوار می‌نشیند و دو بال خمیده دور آن را گرفته‌اند
                        Box(
                            Modifier
                                // ۷۰dp بزرگ‌تر از ارتفاع نوار (۶۲dp) است تا از بالا و پایین بیرون بزند
                                .requiredSize(70.dp)
                                .graphicsLayer { this.scaleX = createScale; this.scaleY = createScale }
                                .shadow(16.dp, CircleShape, ambientColor = tokens.accent.copy(alpha = glowAlpha), spotColor = tokens.accent.copy(alpha = glowAlpha))
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(tokens.accent, tokens.accent.copy(alpha = 0.72f))))
                                .clickable(interactionSource = createInteraction, indication = null, onClick = onCreate),
                            contentAlignment = Alignment.Center
                        ) {
                            // درخشش شیشه‌ای روی دکمه
                            Box(Modifier.matchParentSize().clip(CircleShape).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.10f)))))
                            Icon(Icons.Filled.Add, contentDescription = "ساخت زمان‌دار جدید", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    } else {
                        NavItem(tabOrNull, current == tabOrNull, { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(tabOrNull) }, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

/**
 * مسیر بدنهٔ نوار پایین: دو بال قرینه که هر کدام مانند یک کپسول با گوشه‌های گرد از بیرون شروع می‌شوند و
 * لبه‌های بالا و پایینشان با خم‌های S (فیلت مماس) به کمانی از دایرهٔ هم‌مرکز با دکمهٔ + می‌رسند و
 * دور آن می‌پیچند. هر خم در نقطهٔ اتصال هم راستا با خم بعدی است (مماس مشترک/G1) و فاصلهٔ کمان با
 * لبهٔ دکمه ثابت است، پس خطوط از بالا و پایین کامل و مماس به + دیده می‌شوند.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.navBodyPath(): androidx.compose.ui.graphics.Path {
    val w = size.width
    val h = size.height
    val result = androidx.compose.ui.graphics.Path()
    if (w <= 0f || h <= 0f) return result
    val outer = 30.dp.toPx().coerceAtMost(w / 2f)
    val cx = w / 2f
    val cy = h / 2f
    val cradle = 39.dp.toPx() // شعاع کمان دور دکمه؛ ۴dp بیرون‌تر از شعاع ۳۵dp دکمهٔ +
    val fillet = 12.dp.toPx()
    val reach = kotlin.math.sqrt((2f * fillet * (cradle + cy) + cradle * cradle - cy * cy).coerceAtLeast(0f))
    val t = fillet / (fillet + cradle)
    val deg = 180f / kotlin.math.PI.toFloat()
    // نقاط مماس روی حلقهٔ دور دکمه (در مختصات بال چپ)
    val tangentX = cx - reach + t * reach
    val dyTop = fillet + t * (cy - fillet) - cy // منفی
    val dxTop = tangentX - cx // منفی
    for (left in listOf(true, false)) {
        fun mx(x: Float): Float = if (left) x else w - x
        val p = androidx.compose.ui.graphics.Path()
        // لبهٔ بالایی از گوشهٔ گرد بیرونی تا شروع فیلت
        val startX = if (left) outer else w - outer
        val straightTopX = mx(cx - reach)
        p.moveTo(startX, 0f)
        p.lineTo(straightTopX, 0f)
        // فیلت بالایی: دایره‌ای مماس به لبهٔ افقی بالا و مماس بیرونی به کمان دور دکمه
        val ftx = mx(cx - reach)
        val fty = fillet
        val tangentTop = androidx.compose.ui.geometry.Offset(mx(tangentX), cy + dyTop)
        val topRect = androidx.compose.ui.geometry.Rect(ftx - fillet, fty - fillet, ftx + fillet, fty + fillet)
        val topRel = kotlin.math.atan2(tangentTop.y - fty, (if (left) 1f else -1f) * (tangentX - (cx - reach))) * deg
        if (left) p.arcTo(topRect, -90f, 90f + topRel, false)
        else p.arcTo(topRect, -90f, topRel - 270f, false)
        // کمان دور دکمه: از نقطهٔ مماس بالا تا نقطهٔ مماس پایین، از سمت بیرونیِ بال
        val cradleRect = androidx.compose.ui.geometry.Rect(cx - cradle, cy - cradle, cx + cradle, cy + cradle)
        if (left) {
            val start = kotlin.math.atan2(dyTop, dxTop) * deg
            val end = kotlin.math.atan2(-dyTop, dxTop) * deg
            p.arcTo(cradleRect, start, (end - 360f) - start, false)
        } else {
            val start = kotlin.math.atan2(dyTop, -dxTop) * deg
            val end = kotlin.math.atan2(-dyTop, -dxTop) * deg
            p.arcTo(cradleRect, start, end - start, false)
        }
        // فیلت پایینی: قرینهٔ فیلت بالا؛ مماس به کمان دور دکمه و لبهٔ افقی پایین
        val fbx = mx(cx - reach)
        val fby = h - fillet
        val tangentBottomY = cy - dyTop
        val bottomRect = androidx.compose.ui.geometry.Rect(fbx - fillet, fby - fillet, fbx + fillet, fby + fillet)
        val bottomRel = kotlin.math.atan2(tangentBottomY - fby, (if (left) 1f else -1f) * t * reach) * deg
        if (left) p.arcTo(bottomRect, bottomRel, 90f - bottomRel, false)
        else p.arcTo(bottomRect, bottomRel, -270f - bottomRel, false)
        // لبهٔ پایین و گوشه‌های گرد بیرونی
        if (left) {
            p.lineTo(outer, h)
            p.arcTo(androidx.compose.ui.geometry.Rect(0f, h - 2f * outer, 2f * outer, h), 90f, 90f, false)
            p.lineTo(0f, outer)
            p.arcTo(androidx.compose.ui.geometry.Rect(0f, 0f, 2f * outer, 2f * outer), 180f, 90f, false)
        } else {
            p.lineTo(w - outer, h)
            p.arcTo(androidx.compose.ui.geometry.Rect(w - 2f * outer, h - 2f * outer, w, h), 90f, -90f, false)
            p.lineTo(w, outer)
            p.arcTo(androidx.compose.ui.geometry.Rect(w - 2f * outer, 0f, w, 2f * outer), 0f, -90f, false)
        }
        p.close()
        result.addPath(p)
    }
    return result
}

@Composable
private fun NavItem(tab: MainTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    val motion = LocalMotion.current
    val tint by animateColorAsState(
        targetValue = if (selected) tokens.accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = motion.micro(),
        label = "navTint"
    )
    val iconScale by animateFloatAsState(if (selected) motion.navScale else 1f, motion.springy(), label = "navIconScale")
    val iconLift by animateFloatAsState(if (selected) -6f else 0f, motion.springy(), label = "navIconLift")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.90f else 1f, motion.micro(), label = "navPress")
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(top = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            tab.icon,
            contentDescription = if (selected) tab.title + "، انتخاب‌شده" else tab.title,
            tint = tint,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                    translationY = iconLift
                }
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = tab.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = tint,
            modifier = Modifier.graphicsLayer { translationY = if (selected) -4f else 0f }
        )
    }
}

/** یک ردیف راهنما با شماره/آیکون؛ راهنمای کامل همه قابلیت‌های نسخه ۱.۲.۰ */
@Composable
private fun GuideRow(number: String, title: String, body: String, icon: ImageVector? = null) {
    val tokens = LocalGlassTokens.current
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(14.dp),
        liveSheen = true
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(tokens.accent), contentAlignment = Alignment.Center) {
                if (icon != null) Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                else Text(number, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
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

/** راهنمای کامل استفاده از برنامه؛ با بخش‌های تازه در ۱.۲.۰ به‌روز شده است */
@Composable
private fun GuideScreen(onBack: () -> Unit) {
    val tokens = LocalGlassTokens.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        PageHeader(title = "راهنمای زمان‌دار", subtitle = "در چند دقیقه یاد بگیر چطور از برنامه استفاده کنی", onBack = onBack)
        GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), cornerRadius = 26.dp, contentPadding = PaddingValues(16.dp), tint = tokens.accent, alpha = 0.22f) {
            Column(Modifier.fillMaxWidth()) {
                Text("تازه‌های نسخه ۱.۲.۰", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tokens.accent)
                Spacer(Modifier.height(4.dp))
                Text("مناسبت‌ها و تعطیلات رسمی ایران روی تقویم (۱۳۹۹ تا ۱۴۰۸)، پرش سریع به هر ماه و سال، و اعلان دائمی «امروز» با تاریخ، مناسبت‌های روز و خلاصه یادآورهای امروز. علاوه بر این‌ها: تقویم جلالی انتخاب تاریخ، پیوست عکس/فیلم/فایل، ضبط صدا و تبدیل گفتار به متن، حذف زمان‌دار، زنگ دقیق‌تر، تنظیمات تب‌بندی‌شده، پشتیبان واقعی در پوشه دلخواه و بررسی به‌روزرسانی.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val steps = listOf(
            Triple("۱", "ساخت زمان‌دار", "از دکمه + وسط نوار پایین یا نوار ساخت بالای خانه استفاده کن. فقط نام، آیکون، رنگ و تاریخ اجباری‌اند؛ متن کوتاه، متن بلند، مبلغ، چک‌لیست، جدول، پیوست، برچسب، لینک و یادآور را هر کدام خواستی با سوییچ روشن کن. با ضربه روی تاریخ، دیالوگ تقویم جلالی باز می‌شود و می‌توانی روز دلخواه را انتخاب کنی."),
            Triple("۲", "دفترهای تخصصی", "در تب «دفاتر» قالب‌های آماده هزینه، درآمد، منابع درآمد و سرویس خودرو را می‌بینی. با دکمه + می‌توانی دفتر سفارشی با فیلدهای دلخواهت (متن، عدد، مبلغ، درصد، تاریخ، بله/خیر، انتخاب، فرمول) بسازی و هر ثبت را به دفترش وصل کنی. برای حذف یا ویرایش یک دفتر از همان صفحه دفتر استفاده کن."),
            Triple("۳", "تقویم و یادآور", "تب «تاریخ» ثبت‌های هر روز را روی تقویم نشان می‌دهد، مناسبت‌ها و تعطیلات رسمی هر روز را با نشان ✦ و رنگ قرمز مشخص می‌کند و با ضربه روی روز می‌توانی جزئیات مناسبت‌ها را ببینی یا زمان‌دار جدید برای همان روز بسازی. با ضربه روی نام ماه یا سال در بالای تقویم، به هر ماه و سالی از ۱۴۰۳ تا ۱۴۰۸ بپر. راهنمای رنگ‌ها زیر تقویم است: جمعه‌ها و تعطیلات رسمی قرمز، روزهای دارای مناسبت دارای ستاره. در تب «یادآور» زنگ‌های پیش‌رو را می‌بینی، انجام‌شده علامت می‌زنی یا به عقب می‌اندازی. یادآورهای تکرارشونده (روزانه، هفتگی، ماهانه، سالانه) بعد از هر زنگ خودکار برای دفعه بعد تنظیم می‌شوند. برای رسیدن زنگ سر وقت، در تنظیمات بخش یادآورها اجازه زنگ دقیق و اعلان‌ها را بده؛ در بازگشت به برنامه زنگ‌ها خودکار هم‌گام می‌شوند."),
            Triple("۴", "ویرایش و حذف", "روی هر کارت در خانه ضربه بزن تا شیت ویرایش باز شود؛ از آیکون‌های روی کارت می‌توانی آن را سنجاق، انجام‌شده یا حذف کنی. در شیت ویرایش هم دکمه حذف وجود دارد. حذف پس از تأیید انجام می‌شود، زنگ یادآور آن لغو می‌شود و پیوست‌های محلی‌اش هم پاک می‌شوند."),
            Triple("۵", "پیوست، عکس و ویس", "در شیت زمان‌دار بخش «پیوست‌ها» را روشن کن و عکس، فیلم یا فایل دلخواه را از گوشی انتخاب کن. فایل‌ها داخل پوشه اختصاصی برنامه کپی می‌شوند تا همیشه در دسترس باشند. برای یادداشت صوتی دکمه ضبط را بزن، صحبت کن و دوباره بزن تا ضبط تمام شود؛ می‌توانی صدای ضبط‌شده را پخش کنی یا با «تبدیل به متن» گفتارت را داخل متن بلند بیاوری."),
            Triple("۶", "تنظیمات، ظاهر و به‌روزرسانی", "از چرخ‌دنده بالای خانه به تنظیمات برو؛ حالا تب‌بندی‌شده است: ظاهر (تم، رنگ اصلی، پس‌زمینه، شفافیت، گردی گوشه‌ها، بزرگی فونت، فونت فارسی، زبان، کیفیت شیشه، انیمیشن و کاهش حرکت)، تقویم (شمسی/میلادی، اعداد فارسی، ساعت ۲۴ ساعته)، یادآورها (مجوز اعلان و زنگ دقیق)، امنیت، پشتیبان و به‌روزرسانی. در تب «به‌روزرسانی» می‌توانی نسخه جدید را از GitHub بررسی و دانلود کنی."),
            Triple("۷", "گاوصندوق", "در تنظیمات گاوصندوق را باز کن. برای دیدن رمزها با اثر انگشت، چهره یا رمز قفل گوشی هویتت را تأیید کن. رمزها با کلید سخت‌افزاری/نرم‌افزاری Keystore و AES-256-GCM رمزنگاری می‌شوند و جدا از زمان‌دارها ذخیره می‌شوند. می‌توانی برای هر آیتم عکس یا فیلم هم پیوست کنی."),
            Triple("۸", "پشتیبان و خروجی", "از تنظیمات بخش پشتیبان، یک فایل .zdb رمزنگاری‌شده با رمز دلخواهت بساز و با پنجره انتخاب فایل اندروید در جای دلخواه (دانلود، درایو، حافظه جانبی) ذخیره کن. می‌توانی پوشه‌ای برای پشتیبان خودکار انتخاب کنی تا نسخه‌های بعدی همان‌جا بروند. از بخش خروجی هم فایل‌های واقعی اکسل (.xlsx چندشیتی)، ورد (.docx) و CSV ساخته می‌شوند. برای بازگردانی، فایل پشتیبان را از برنامه انتخاب کن."),
            Triple("۹", "اعلان دائمی امروز", "برنامه یک اعلان دائمی و بی‌صدا در نوار اعلان‌ها نشان می‌دهد که تاریخ شمسی و میلادی امروز، مناسبت‌ها و تعطیلات رسمی امروز و خلاصه یادآورهای امروز را دارد. این اعلان با ضربه باز می‌شود و هر نیمه‌شب و با هر تغییر در زمان‌دارها خودکار به‌روز می‌شود. اگر آن را نمی‌خواهی، از تنظیمات اندروید کانال «اعلان دائمی امروز» را خاموش کن."),
            Triple("۱۰", "پرسش‌های رایج", "اگر اعلان‌ها نمی‌آیند، در تنظیمات اندروید اجازه اعلان برنامه و در بخش یادآورهای زمان‌دار زنگ دقیق را فعال کن. اگر متن کوچک است، بزرگی فونت را در بخش ظاهر بیشتر کن. برای عوض کردن تقویم نمایش هم از همان بخش ظاهر گزینه شمسی یا میلادی را انتخاب کن. هیچ داده‌ای از گوشی بیرون نمی‌رود مگر فایل پشتیبان یا خروجی را خودت ارسال کنی.")
        )
        steps.forEach { (n, title, body) -> GuideRow(n, title, body) }
    }
}

/** صفحه درباره برنامه */
@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val aboutContext = LocalContext.current
    val version = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("1.2.0")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        PageHeader(title = "درباره زمان‌دار", subtitle = "نسخه " + toPersianDigits(version), onBack = onBack)
        GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), cornerRadius = 26.dp, contentPadding = PaddingValues(18.dp), tint = tokens.accent, alpha = 0.30f, liveSheen = true) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(62.dp).clip(CircleShape).background(tokens.accent), contentAlignment = Alignment.Center) {
                    Icon(ZamanIcons.Clock, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text("زمان‌دار", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text("هر لحظه را ثبت کن؛ آینده را برنامه‌ریزی کن.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val rows = listOf(
            "موتور مشترک زمان‌دارها" to "همه چیز از هزینه و درآمد تا یادداشت، سفر و عادت روزانه روی یک موتور قالب مشترک ساخته می‌شود؛ یک بار قالب بساز و ده‌ها ثبت داشته باش.",
            "حریم خصوصی" to "داده‌های زمان‌دارها در پایگاه داده محلی رمزنگاری‌شده گوشی ذخیره می‌شود. برنامه برای کار کردن به اینترنت نیازی ندارد؛ تنها برای بررسی به‌روزرسانی در GitHub یا ذخیره پشتیبان با انتخاب خودت از اینترنت استفاده می‌کند.",
            "ظاهر Liquid Glass" to "سه سطح کیفیت شیشه (کامل با AGSL زنده در اندروید ۱۳+، متعادل و سبک) تا روی همه گوشی‌ها روان بماند؛ با احترام به «کاهش حرکت» و «کاهش شفافیت».",
            "تقویم" to "پشتیبانی کامل از تقویم شمسی و نمایش اعداد فارسی یا لاتین به انتخاب تو.",
            "خروجی‌ها" to "فایل‌های واقعی Excel و Word و CSV بدون وابستگی به سرویس‌های بیرونی. پشتیبان کامل با رمزنگاری AES-256-GCM و ذخیره امن در محل انتخابی تو.",
            "پیوست‌ها و صدا" to "عکس، فیلم و فایل پیوست‌شده در پوشه اختصاصی برنامه نگهداری می‌شود؛ یادداشت صوتی گرفته و گفتار فارسی به متن اضافه می‌شود."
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
        CreatorCard(aboutContext, tokens.accent)
    }
}

/** کارت سازنده با نام کامل و راه‌های ارتباطی؛ ضربه روی هر شبکه، پروفایل همان شبکه را در مرورگر/اپ باز می‌کند. */
@Composable
private fun CreatorCard(context: android.content.Context, accent: Color) {
    fun openUrl(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        cornerRadius = 26.dp,
        tint = accent,
        alpha = 0.26f,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ساخته شده توسط", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text("کامران محمدی", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
            Spacer(Modifier.height(4.dp))
            Text("@kamimohamdi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                SocialButton(
                    label = "اینستاگرام",
                    gradient = listOf(Color(0xFFF9CE34), Color(0xFFEE2A7B), Color(0xFF6228D7)),
                    onClick = { openUrl("https://instagram.com/kamimohamdi") }
                ) {
                    Box(
                        Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).border(2.5.dp, Color.White, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(15.dp).clip(CircleShape).border(2.2.dp, Color.White, CircleShape))
                        Box(Modifier.size(3.5.dp).clip(CircleShape).background(Color.White).align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp))
                    }
                }
                SocialButton(
                    label = "تلگرام",
                    gradient = listOf(Color(0xFF2AABEE), Color(0xFF229ED9)),
                    onClick = { openUrl("https://t.me/kamimohamdi") }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                }
            }
        }
    }
}

@Composable
private fun SocialButton(label: String, gradient: List<Color>, onClick: () -> Unit, logo: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(gradient))
                .clickable(onClick = onClick)
                .semantics { contentDescription = "$label: kamimohamdi" },
            contentAlignment = Alignment.Center
        ) { logo() }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** تبدیل رقم‌های لاتین به فارسی برای نمایش نسخه */
private fun toPersianDigits(input: String): String = buildString {
    for (ch in input) append(if (ch in '0'..'9') ('۰' + (ch - '0')) else ch)
}
