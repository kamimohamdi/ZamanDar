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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.zamandar.app.ZamanViewModel
import ir.zamandar.app.weather.DeviceLocation
import ir.zamandar.core.domain.model.WeatherRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import ir.zamandar.app.BuildConfig
import ir.zamandar.app.notifications.ReminderNotifier
import ir.zamandar.app.weather.WeatherUnavailable
import ir.zamandar.core.designsystem.component.GlassBackground
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.LocalMotion
import ir.zamandar.core.designsystem.theme.ZamanDarTheme
import ir.zamandar.core.designsystem.theme.backgroundGradient
import ir.zamandar.core.designsystem.theme.blendColors
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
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
 * ریشه رابط کاربری: تم، پس‌زمینهٔ مات با نقش‌های هندسی، محتوای تب فعال، ناوبری پایین
 * و شیت ساخت/ویرایش زمان‌دار. جهت کل رابط راست‌به‌چپ است.
 * جابه‌جایی بین چهار تب اصلی با سوئیپ چپ/راست ممکن است و یک BackHandler واحد
 * همه لایه‌ها را به ترتیب اولویت می‌بندد.
 */
@Composable
fun ZamanRoot(vm: ZamanViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val entries by vm.entries.collectAsStateWithLifecycle()
    val templates by vm.templates.collectAsStateWithLifecycle()
    val weatherRecords by vm.weatherRecords.collectAsStateWithLifecycle()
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

            // هوا فقط با درخواست کاربر و برای روز انتخاب‌شده دریافت و پس از موفقیت ذخیره می‌شود.
            var weatherBusy by remember { mutableStateOf(false) }
            var weatherMessage by remember { mutableStateOf<String?>(null) }
            var pendingWeatherEpoch by remember { mutableStateOf<Long?>(null) }

            fun reportWeatherFailure(error: Throwable?) {
                weatherMessage = when (error) {
                    is WeatherUnavailable -> error.message
                    else -> "دریافت هوا ناموفق بود؛ اتصال اینترنت را بررسی کن یا کمی بعد دوباره تلاش کن."
                }?.takeIf { it.isNotBlank() } ?: "دریافت هوا ناموفق بود؛ دوباره تلاش کن."
            }

            suspend fun fetchWeatherFromCurrentLocation(epochDay: Long) {
                try {
                    val point = withContext(Dispatchers.IO) { DeviceLocation.current(context) }.getOrElse { error ->
                        reportWeatherFailure(error)
                        return
                    }
                    val label = withContext(Dispatchers.Default) {
                        DeviceLocation.nearestCityName(point.latitude, point.longitude)
                    }
                    val result = vm.fetchAndSaveWeather(
                        latitude = point.latitude,
                        longitude = point.longitude,
                        locationName = label,
                        epochDay = epochDay,
                        manual = false
                    )
                    val saved = result.getOrNull()
                    if (saved != null) {
                        val dayLabel = if (epochDay == PersianCalendar.todayEpochDay()) "امروز" else "این روز"
                        weatherMessage = if (saved.isArchive) "هوای این روز از آرشیو دریافت شد و روی همین دستگاه ذخیره ماند."
                        else "هوای «${saved.locationName}» برای $dayLabel ثبت و روی همین دستگاه ذخیره شد."
                    } else reportWeatherFailure(result.exceptionOrNull())
                } catch (cancel: kotlinx.coroutines.CancellationException) {
                    throw cancel
                } catch (error: Throwable) {
                    reportWeatherFailure(error)
                } finally {
                    weatherBusy = false
                }
            }

            fun requestWeatherAt(
                epochDay: Long,
                latitude: Double,
                longitude: Double,
                name: String,
                manual: Boolean
            ) {
                if (weatherBusy) return
                if (epochDay > PersianCalendar.todayEpochDay()) {
                    weatherMessage = "هوای روزهای آینده هنوز ثبت نمی‌شود؛ فقط امروز و گذشته را می‌توانی دریافت کنی."
                    return
                }
                weatherBusy = true
                weatherMessage = null
                scope.launch {
                    try {
                        val result = vm.fetchAndSaveWeather(
                            latitude = latitude,
                            longitude = longitude,
                            locationName = name,
                            epochDay = epochDay,
                            manual = manual
                        )
                        val saved = result.getOrNull()
                        if (saved != null) {
                            weatherMessage = if (manual) "هوای «${saved.locationName}» ثبت و روی همین دستگاه برای این روز ذخیره شد."
                            else "هوای «${saved.locationName}» به‌روزرسانی و ذخیره شد."
                        } else reportWeatherFailure(result.exceptionOrNull())
                    } catch (cancel: kotlinx.coroutines.CancellationException) {
                        throw cancel
                    } catch (error: Throwable) {
                        reportWeatherFailure(error)
                    } finally {
                        weatherBusy = false
                    }
                }
            }

            val weatherLocationLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { grants ->
                val epochDay = pendingWeatherEpoch
                pendingWeatherEpoch = null
                if (epochDay == null) {
                    weatherBusy = false
                } else {
                    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        scope.launch { fetchWeatherFromCurrentLocation(epochDay) }
                    } else {
                        weatherBusy = false
                        weatherMessage = "اجازهٔ موقعیت داده نشد؛ می‌توانی شهر را دستی انتخاب کنی."
                    }
                }
            }

            fun requestWeatherFromLocation(epochDay: Long) {
                if (weatherBusy) return
                if (epochDay > PersianCalendar.todayEpochDay()) {
                    weatherMessage = "هوای روزهای آینده هنوز ثبت نمی‌شود؛ فقط امروز و گذشته را می‌توانی دریافت کنی."
                    return
                }
                val granted = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    weatherBusy = true
                    weatherMessage = null
                    scope.launch { fetchWeatherFromCurrentLocation(epochDay) }
                } else {
                    pendingWeatherEpoch = epochDay
                    weatherBusy = true
                    weatherMessage = null
                    try {
                        weatherLocationLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    } catch (_: Exception) {
                        pendingWeatherEpoch = null
                        weatherBusy = false
                        weatherMessage = "درخواست مجوز موقعیت ممکن نشد؛ می‌توانی شهر را دستی انتخاب کنی."
                    }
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
                                // فقط اندازهٔ صفحه کمی تغییر می‌کند؛ آلفا ثابت می‌ماند تا سطح مات نیمه‌شفاف نشود.
                                val shrink = if (motion.reduced) 1f else 1f - 0.025f * pageOffset
                                Box(Modifier.fillMaxSize().graphicsLayer { scaleX = shrink; scaleY = shrink }) {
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
                                            onPrayerCityChange = { name -> vm.updateSettings { it.copy(prayerCity = name) } },
                                            weatherRecords = weatherRecords,
                                            weatherBusy = weatherBusy,
                                            weatherMessage = weatherMessage,
                                            onWeatherUseLocation = { day -> requestWeatherFromLocation(day) },
                                            onWeatherManualCity = { day, lat, lon, name -> requestWeatherAt(day, lat, lon, name, manual = true) },
                                            onWeatherMessageClear = { if (!weatherBusy) weatherMessage = null }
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
 * ناوبری پایین مات و آرام: چهار تب + دکمهٔ ساخت در میانه. زمینهٔ کاغذی/سرمه‌ای یکدست است و
 * تب فعال فقط با زمینهٔ رنگی ملایم و برچسب پررنگ مشخص می‌شود؛ بدون شیشهٔ شفاف، گرادیان یا هاله.
 */
@Composable
private fun BottomNav(current: MainTab, onSelect: (MainTab) -> Unit, onCreate: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    val haptics = LocalHapticFeedback.current
    val dark = tokens.isDark
    val accent = tokens.accent.copy(alpha = 1f)
    val barColor = if (dark) Color(0xFF171925) else Color(0xFFFFFEFC)
    val barBorder = if (dark) Color(0xFF2B2E40) else Color(0xFFE5E0EB)
    val shape = RoundedCornerShape(28.dp)
    val createInteraction = remember { MutableInteractionSource() }
    val createPressed by createInteraction.collectIsPressedAsState()
    val createColor by animateColorAsState(
        targetValue = if (createPressed) blendColors(accent, Color.Black, 0.16f) else accent,
        label = "createColor"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(shape)
            .background(barColor)
            .border(1.dp, barBorder, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val items: List<MainTab?> = listOf(MainTab.HOME, MainTab.LEDGERS, null, MainTab.CALENDAR, MainTab.REMINDERS)
            items.forEach { tabOrNull ->
                if (tabOrNull == null) {
                    Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(createColor)
                                .clickable(interactionSource = createInteraction, indication = null, onClick = onCreate),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "ساخت زمان‌دار جدید", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                } else {
                    NavItem(
                        tab = tabOrNull,
                        selected = current == tabOrNull,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(tabOrNull)
                        },
                        modifier = Modifier.weight(1f).fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItem(tab: MainTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = LocalGlassTokens.current
    val dark = tokens.isDark
    val accent = tokens.accent.copy(alpha = 1f)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val selectedBg = tintedSurface(accent, dark, 1.8f)
    val normalBg = if (selected) selectedBg else Color.Transparent
    val pressedBg = if (dark) blendColors(normalBg, Color.White, 0.07f) else blendColors(normalBg, accent, 0.10f)
    val bg by animateColorAsState(if (pressed) pressedBg else normalBg, label = "navBg")
    val tint = if (selected) readableTint(accent, dark) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = if (selected) tab.title + "، انتخاب‌شده" else tab.title },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            text = tab.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = tint,
            maxLines = 1
        )
    }
}

/** یک ردیف راهنما با شماره یا آیکون روی سطح مات؛ رنگ نشان از لهجهٔ خوانا در هر دو تم می‌آید. */
@Composable
private fun GuideRow(number: String, title: String, body: String, icon: ImageVector? = null) {
    val tokens = LocalGlassTokens.current
    val badgeBg = tintedSurface(tokens.accent, tokens.isDark, 1.8f)
    val badgeFg = readableTint(tokens.accent, tokens.isDark)
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(badgeBg), contentAlignment = Alignment.Center) {
                if (icon != null) Icon(icon, contentDescription = null, tint = badgeFg, modifier = Modifier.size(19.dp))
                else Text(number, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = badgeFg)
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

/** راهنمای استفاده از برنامه؛ رفتار واقعی هوا، ذخیره‌سازی محلی و انتشار داده را ساده و بی‌اغراق توضیح می‌دهد. */
@Composable
private fun GuideScreen(onBack: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val noticeTitle = readableTint(tokens.accent, tokens.isDark)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(bottom = 40.dp)) {
        PageHeader(title = "راهنمای زمان‌دار", subtitle = "در چند دقیقه یاد بگیر چطور از برنامه استفاده کنی", onBack = onBack)
        GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), cornerRadius = 26.dp, contentPadding = PaddingValues(16.dp), tint = tokens.accent) {
            Column(Modifier.fillMaxWidth()) {
                Text("تازه‌های نسخه ۱.۳.۰", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = noticeTitle)
                Spacer(Modifier.height(4.dp))
                Text("ظاهر برنامه مات و آرام شد: سطوح سرمه‌ای یا کاغذی با گوشه‌های گرد، حاشیه‌های باریک و نقش‌های هندسی کم‌رنگ، بدون شیشهٔ نیمه‌شفاف یا وصله‌های مستطیلی رنگی. کارت «هوای این روز» به تقویم اضافه شد تا فقط با درخواست خودت هوا را ببینی؛ نتیجهٔ موفق روی همین دستگاه ذخیره می‌شود و در پشتیبان هم می‌آید. پشتیبان‌های قدیمی همچنان قابل بازگردانی‌اند.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val steps = listOf(
            Triple("۱", "ساخت زمان‌دار", "از دکمه + وسط نوار پایین یا نوار ساخت بالای خانه استفاده کن. فقط نام، آیکون، رنگ و تاریخ اجباری‌اند؛ متن کوتاه، متن بلند، مبلغ، چک‌لیست، جدول، پیوست، برچسب، لینک و یادآور را هر کدام خواستی با سوییچ روشن کن. با ضربه روی تاریخ، دیالوگ تقویم جلالی باز می‌شود و می‌توانی روز دلخواه را انتخاب کنی."),
            Triple("۲", "دفترهای تخصصی", "در تب «دفاتر» قالب‌های آماده هزینه، درآمد، منابع درآمد و سرویس خودرو را می‌بینی. با دکمه + می‌توانی دفتر سفارشی با فیلدهای دلخواهت (متن، عدد، مبلغ، درصد، تاریخ، بله/خیر، انتخاب، فرمول) بسازی و هر ثبت را به دفترش وصل کنی. برای حذف یا ویرایش یک دفتر از همان صفحه دفتر استفاده کن."),
            Triple("۳", "تقویم، هوا و یادآور", "تب «تاریخ» ثبت‌های هر روز، مناسبت‌ها و تعطیلات رسمی را نشان می‌دهد؛ با ضربه روی روز، جزئیات مناسبت‌ها و کارت «هوای این روز» را می‌بینی. برای دریافت هوا روی «ثبت هوای امروز» یا «دریافت هوای این روز» بزن؛ یا شهر را دستی انتخاب کن. امروز از پیش‌بینی جاری و گذشته از آرشیو Open-Meteo خوانده می‌شود؛ هوا برای روزهای آینده دریافت نمی‌شود. فقط دریافت موفقِ همان روز روی دستگاه ذخیره و جای رکورد قبلی همان روز را می‌گیرد؛ برنامه در پس‌زمینه هوا جمع نمی‌کند و اگر دریافت ناموفق باشد رکورد قبلی می‌ماند. متن «ذخیره روی دستگاه» به‌معنای همگام‌سازی ابری نیست. در تب «یادآور» زنگ‌های پیش‌رو را می‌بینی، انجام‌شده علامت می‌زنی یا کمی به عقب می‌اندازی. یادآورهای تکرارشونده بعد از هر زنگ برای دفعه بعد تنظیم می‌شوند. برای رسیدن زنگ سر وقت، در تنظیمات بخش یادآورها اجازه زنگ دقیق و اعلان‌ها را بده؛ در بازگشت به برنامه زنگ‌ها هم‌گام می‌شوند."),
            Triple("۴", "ویرایش و حذف", "روی هر کارت در خانه ضربه بزن تا شیت ویرایش باز شود؛ از آیکون‌های روی کارت می‌توانی آن را سنجاق، انجام‌شده یا حذف کنی. در شیت ویرایش هم دکمه حذف وجود دارد. حذف پس از تأیید انجام می‌شود، زنگ یادآور آن لغو می‌شود و پیوست‌های محلی‌اش هم پاک می‌شوند."),
            Triple("۵", "پیوست، عکس و ویس", "در شیت زمان‌دار بخش «پیوست‌ها» را روشن کن و عکس، فیلم یا فایل دلخواه را از گوشی انتخاب کن. فایل‌ها داخل پوشه اختصاصی برنامه کپی می‌شوند تا همیشه در دسترس باشند. برای یادداشت صوتی دکمه ضبط را بزن، صحبت کن و دوباره بزن تا ضبط تمام شود؛ می‌توانی صدای ضبط‌شده را پخش کنی یا با «تبدیل به متن» گفتارت را داخل متن بلند بیاوری."),
            Triple("۶", "تنظیمات، ظاهر و به‌روزرسانی", "از چرخ‌دنده بالای خانه به تنظیمات برو. بخش «ظاهر و تم» تم روشن/تیره، رنگ اصلی، سبک پس‌زمینه، گردی گوشه‌ها و سرعت انیمیشن و کاهش حرکت را تنظیم می‌کند. در «فونت و زبان» فونت فارسی، بزرگی متن، اعداد فارسی و زبان رابط را داری. «تقویم و نمایش» شمسی/میلادی، ساعت ۲۴ ساعته و شهر اوقات شرعی را تنظیم می‌کند و «یادآورها و اعلان‌ها» مجوزها و رفتار زنگ‌ها را نشان می‌دهد. در «به‌روزرسانی» می‌توانی نسخه جدید را از GitHub بررسی و دانلود کنی."),
            Triple("۷", "گاوصندوق", "در تنظیمات گاوصندوق را باز کن. برای دیدن رمزها با اثر انگشت، چهره یا رمز قفل گوشی هویتت را تأیید کن. رمزها با کلید سخت‌افزاری/نرم‌افزاری Keystore و AES-256-GCM رمزنگاری می‌شوند و جدا از زمان‌دارها ذخیره می‌شوند. می‌توانی برای هر آیتم عکس یا فیلم هم پیوست کنی."),
            Triple("۸", "پشتیبان و خروجی", "از تنظیمات بخش پشتیبان، با تعیین رمز، فایل پشتیبان .zdb را در محل دلخواهت ذخیره کن. می‌توانی یک پوشه هم انتخاب کنی؛ این انتخاب فقط مقصد را ذخیره می‌کند و تا وقتی خودت دکمهٔ ذخیره را نزنی فایلی ساخته نمی‌شود. نسخهٔ ۱.۳.۰ پشتیبان‌گیری زمان‌بندی‌شده یا خودکار در پس‌زمینه ندارد و با حساب ابری همگام نمی‌شود. برای نسخهٔ تازه باید دوباره پشتیبان بگیری. خروجی اکسل (.xlsx)، ورد (.docx) و CSV هم به‌صورت دستی ساخته می‌شوند. برای بازگردانی، فایل پشتیبان را از برنامه انتخاب کن."),
            Triple("۹", "اعلان دائمی امروز", "برنامه یک اعلان دائمی و بی‌صدا در نوار اعلان‌ها نشان می‌دهد که تاریخ شمسی و میلادی امروز، مناسبت‌ها و تعطیلات رسمی امروز و خلاصه یادآورهای امروز را دارد. این اعلان با ضربه باز می‌شود و هر نیمه‌شب و با هر تغییر در زمان‌دارها به‌روز می‌شود. نمایش آن در تنظیمات بخش یادآورها قابل خاموش‌کردن است؛ کانال «اعلان دائمی امروز» را در تنظیمات اندروید هم می‌توانی مدیریت کنی."),
            Triple("۱۰", "حریم خصوصی و پرسش‌های رایج", "یادآورها، یادداشت‌ها، گاوصندوق و هوای ذخیره‌شده روی همین دستگاه می‌مانند و در حساب ابری همگام نمی‌شوند. برنامه برای بررسی به‌روزرسانی و دریافت هوا با درخواست خودت به اینترنت وصل می‌شود و در پشتیبان‌گیری یا خروجی، مقصد را خودت انتخاب می‌کنی. هنگام دریافت هوا با موقعیت، مختصات تقریبی (گرد‌شده تا دو رقم اعشار) و نام شهر به Open-Meteo فرستاده می‌شود؛ انتخاب شهر دستی هم همین درخواست را برای شهر انتخابی می‌فرستد. اگر دریافت هوا ناموفق بود، اینترنت، مجوز موقعیت یا انتخاب شهر را بررسی کن. برای اعلان‌ها اجازه اعلان و زنگ دقیق را فعال کن؛ اگر متن کوچک است بزرگی فونت را در تنظیمات بیشتر کن.")
        )
        steps.forEach { (n, title, body) -> GuideRow(n, title, body) }
    }
}

/** صفحه درباره برنامه */
@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val aboutContext = LocalContext.current
    val version = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("1.3.0")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 40.dp)) {
        PageHeader(title = "درباره زمان‌دار", subtitle = "نسخه " + toPersianDigits(version), onBack = onBack)
        GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), cornerRadius = 26.dp, contentPadding = PaddingValues(18.dp), tint = tokens.accent) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(62.dp).clip(CircleShape).background(tintedSurface(tokens.accent, tokens.isDark, 1.8f)), contentAlignment = Alignment.Center) {
                    Icon(ZamanIcons.Clock, contentDescription = null, tint = readableTint(tokens.accent, tokens.isDark), modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text("زمان‌دار", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text("هر لحظه را ثبت کن؛ آینده را برنامه‌ریزی کن.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val rows = listOf(
            "موتور مشترک زمان‌دارها" to "همه چیز از هزینه و درآمد تا یادداشت، سفر و عادت روزانه روی یک موتور قالب مشترک ساخته می‌شود؛ یک بار قالب بساز و ده‌ها ثبت داشته باش.",
            "حریم خصوصی" to "زمان‌دارها، یادآورها، گاوصندوق و هوای ذخیره‌شده در پایگاه دادهٔ محلی رمزنگاری‌شدهٔ همین گوشی می‌مانند و همگام‌سازی ابری ندارند. برنامه برای دریافت هوا با درخواست خودت و بررسی به‌روزرسانی در GitHub از اینترنت استفاده می‌کند؛ نام شهر و مختصات تقریبی (دو رقم اعشار) به Open-Meteo فرستاده می‌شود. ذخیرهٔ پشتیبان و خروجی فقط با اقدام تو و در مقصد انتخابی انجام می‌شود.",
            "ظاهر مات و آرام" to "سطوح تیره/روشن مات و بدون شیشهٔ نیمه‌شفاف یا گرادیان متحرک‌اند؛ نقش‌های هندسی پس‌زمینه ثابت و کم‌رنگ‌اند. در تنظیمات ظاهر می‌توانی تم روشن یا تیره، رنگ اصلی، پس‌زمینه، گردی گوشه‌ها، اندازهٔ فونت، سرعت انیمیشن و کاهش حرکت را تنظیم کنی.",
            "تقویم" to "پشتیبانی کامل از تقویم شمسی و نمایش اعداد فارسی یا لاتین به انتخاب تو.",
            "خروجی‌ها" to "فایل‌های واقعی Excel و Word و CSV بدون وابستگی به سرویس‌های بیرونی. پشتیبان کامل با رمزنگاری AES-256-GCM و ذخیره امن در محل انتخابی تو.",
            "پیوست‌ها و صدا" to "عکس، فیلم و فایل پیوست‌شده در پوشه اختصاصی برنامه نگهداری می‌شود؛ یادداشت صوتی گرفته و گفتار فارسی به متن اضافه می‌شود."
        )
        rows.forEach { (title, body) ->
            GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                Column(Modifier.fillMaxWidth()) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = readableTint(tokens.accent, tokens.isDark))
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
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ساخته شده توسط", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text("کامران محمدی", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = readableTint(accent, LocalGlassTokens.current.isDark))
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
