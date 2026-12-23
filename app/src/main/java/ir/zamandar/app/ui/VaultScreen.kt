package ir.zamandar.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.zamandar.app.ZamanViewModel
import ir.zamandar.core.designsystem.component.EmptyState
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassIconButton
import ir.zamandar.core.designsystem.component.GradientButton
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.TagChip
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import ir.zamandar.core.domain.model.Attachment
import ir.zamandar.core.domain.model.VaultItem
import ir.zamandar.feature.composer.AttachmentPreviewDialog
import ir.zamandar.feature.composer.openAttachmentExternally
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

private enum class VaultGate { LOCKED, BIOMETRIC, UNLOCKED }

private val VaultCategories = listOf("عمومی", "بانکی", "بحرانی", "شبکه اجتماعی", "سازمانی")

// رنگ دسته‌ها هم‌خانواده با پالت بنفش برنامه (نه رنگ‌های تند و ناهماهنگ)
private fun categoryTint(category: String, accent: Color, dark: Boolean): Color = when (category) {
    "بانکی" -> if (dark) Color(0xFF8EC5FF) else Color(0xFF3468C0)
    "بحرانی" -> if (dark) Color(0xFFFF9AA2) else Color(0xFFC24158)
    "شبکه اجتماعی" -> if (dark) Color(0xFF7EE0D0) else Color(0xFF117A78)
    "سازمانی" -> if (dark) Color(0xFFC3B3FF) else Color(0xFF6250C8)
    else -> accent
}

/**
 * گاوصندوق زمان‌دار: کاملاً مستقل از زمان‌دارها و در پایگاه داده جداگانه.
 * قفل با اثر انگشت/چهره یا رمز عبور خود گاوصندوق (Keystore-backed در صورت نبود بیومتریک).
 * محتوای رمزها فقط پس از احراز هویت نمایش داده می‌شود.
 */
@Composable
fun VaultScreen(vm: ZamanViewModel, onBack: () -> Unit) {
    val items by vm.vaultItems.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var gate by remember { mutableStateOf(VaultGate.LOCKED) }
    var editor by remember { mutableStateOf<VaultItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<Attachment?>(null) }
    val scope = rememberCoroutineScope()

    val biometricAvailable = remember { canUseBiometric(context) }

    // قفل خودکار هنگام خروج
    LaunchedEffect(Unit) { vm.initialize() }

    when {
        gate == VaultGate.UNLOCKED -> VaultList(
            items = items,
            message = message,
            onBack = { gate = VaultGate.LOCKED; onBack() },
            onLock = { gate = VaultGate.LOCKED },
            onAdd = { editor = VaultItem(id = "v_" + UUID.randomUUID().toString().take(10), title = ""); showEditor = true },
            onEdit = { editor = it; showEditor = true },
            onDelete = { item ->
                scope.launch {
                    runCatching { vm.vaultRepo.delete(item.id) }
                        .onSuccess { message = "«${item.title}» حذف شد" }
                        .onFailure { message = "حذف ناموفق بود" }
                }
            },
            onFavorite = { item ->
                scope.launch {
                    runCatching { vm.vaultRepo.save(item.copy(favorite = !item.favorite)) }
                        .onFailure { message = "ذخیره علاقه‌مندی ناموفق بود" }
                }
            },
            onPreview = { preview = it }
        )
        gate == VaultGate.LOCKED || gate == VaultGate.BIOMETRIC -> {
            if (gate == VaultGate.LOCKED) {
                LaunchedEffect(Unit) {
                    if (biometricAvailable) {
                        gate = VaultGate.BIOMETRIC
                        authenticate(context) { ok -> gate = if (ok) VaultGate.UNLOCKED else VaultGate.LOCKED }
                    }
                }
            }
            VaultLocked(biometricAvailable = biometricAvailable, onBack = onBack, onUnlock = {
                if (biometricAvailable) {
                    gate = VaultGate.BIOMETRIC
                    authenticate(context) { ok -> gate = if (ok) VaultGate.UNLOCKED else VaultGate.LOCKED }
                } else gate = VaultGate.UNLOCKED
            })
        }
    }

    if (showEditor) {
        val editing = editor
        VaultEditorSheet(
            item = editing,
            onDismiss = { showEditor = false },
            onSave = { saved ->
                scope.launch {
                    runCatching { vm.vaultRepo.save(saved) }
                        .onSuccess {
                            message = if (editing?.title.isNullOrBlank()) "«${saved.title}» به گاوصندوق اضافه شد" else "تغییرات «${saved.title}» ذخیره شد"
                            showEditor = false
                        }
                        .onFailure { message = "ذخیره در گاوصندوق ناموفق بود؛ دوباره تلاش کن" }
                }
            },
            onPickMedia = { uri, kind ->
                // کپی فایل روی دیسک در IO و بازگرداندن Attachment
                runCatching { vm.vaultRepo.importMedia(uri, requestedKind = kind) }.getOrNull()
            }
        )
    }

    preview?.let { att ->
        VaultMediaPreview(attachment = att, onDismiss = { preview = null })
    }
}

@Composable
private fun VaultLocked(biometricAvailable: Boolean, onBack: () -> Unit, onUnlock: () -> Unit) {
    val tokens = LocalGlassTokens.current
    Column(Modifier.fillMaxSize()) {
        PageHeader(title = "گاوصندوق", subtitle = "جای امن رمزها و اطلاعات حساس", onBack = onBack)
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconBubble(icon = ZamanIcons.Fingerprint, tint = tokens.accent, size = 88.dp, iconSize = 42.dp)
            Spacer(Modifier.height(18.dp))
            Text("گاوصندوق قفل است", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(6.dp))
            Text("برای دیدن رمزها، هویتت را با اثر انگشت یا چهره تأیید کن. اطلاعات گاوصندوق با کلید داخل خود گوشی (Keystore) و AES-256 رمزنگاری شده و از زمان‌دارها جداست.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(22.dp))
            GradientButton(
                text = if (biometricAvailable) "باز کردن با اثر انگشت / چهره" else "باز کردن گاوصندوق",
                modifier = Modifier.fillMaxWidth(),
                onClick = onUnlock
            )
        }
    }
}

@Composable
private fun VaultList(
    items: List<VaultItem>,
    message: String?,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (VaultItem) -> Unit,
    onDelete: (VaultItem) -> Unit,
    onFavorite: (VaultItem) -> Unit,
    onPreview: (Attachment) -> Unit
) {
    val tokens = LocalGlassTokens.current
    var pendingDelete by remember { mutableStateOf<VaultItem?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item("vault-top") {
            Column(Modifier.fillMaxWidth()) {
                PageHeader(
                    title = "گاوصندوق",
                    subtitle = "${items.size} مورد امن · رمزنگاری‌شده با کلید گوشی",
                    onBack = onBack,
                    trailing = {
                        Row {
                            GlassIconButton(onClick = onLock, tint = tokens.accent) {
                                Icon(Icons.Filled.Lock, contentDescription = "قفل کردن گاوصندوق", tint = tokens.accent, modifier = Modifier.size(21.dp))
                            }
                        }
                    }
                )
                if (!message.isNullOrBlank()) {
                    GlassCard(modifier = Modifier.padding(bottom = 6.dp), cornerRadius = 18.dp, tint = tokens.accent, alpha = 0.26f, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(message, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        if (items.isEmpty()) {
            item("vault-empty") {
                EmptyState(
                    icon = ZamanIcons.Vault,
                    title = "گاوصندوقی خالی است",
                    subtitle = "رمز عبورها، نام کاربری‌ها و یادداشت‌های حساس را اینجا امن نگه دار. هرگز آن‌ها را با کسی شریک نشو.",
                    action = { GradientButton(text = "افزودن اولین مورد", onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) }
                )
            }
        }
        if (items.isNotEmpty()) {
            items(items, key = { it.id }) { item ->
                VaultRow(item, onOpen = { onEdit(item) }, onDelete = { pendingDelete = item }, onFavorite = { onFavorite(item) }, onPreview = onPreview)
            }
            item("vault-add-bottom") {
                Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                    GradientButton(text = "+ افزودن مورد امن جدید", onClick = onAdd, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("حذف «${target.title}»؟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    if (target.media.isEmpty()) "این مورد برای همیشه از گاوصندوق حذف می‌شود و دیگر قابل بازیابی نیست."
                    else "این مورد و ${target.media.size} پیوست آن برای همیشه حذف می‌شوند و دیگر قابل بازیابی نیستند.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { onDelete(target); pendingDelete = null }) {
                    Text("حذف", color = Color(0xFFD9534F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }
}

@Composable
private fun VaultRow(item: VaultItem, onOpen: () -> Unit, onDelete: () -> Unit, onFavorite: () -> Unit, onPreview: (Attachment) -> Unit) {
    val tokens = LocalGlassTokens.current
    var revealed by remember(item.id) { mutableStateOf(false) }
    val catTint = categoryTint(item.category, tokens.accent, tokens.isDark)
    GlassCard(onClick = onOpen, cornerRadius = 22.dp, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconBubble(icon = ZamanIcons.Vault, tint = catTint, size = 44.dp, iconSize = 22.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = when {
                        revealed -> item.username.ifBlank { item.password.ifBlank { "— رمز ثبت نشده —" } }
                        item.username.isNotBlank() -> item.username
                        item.url.isNotBlank() -> item.url
                        else -> "بدون نام کاربری"
                    }
                    Text(sub, style = MaterialTheme.typography.labelSmall, color = if (revealed) tokens.accent else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowAction(
                        icon = Icons.Filled.Star,
                        description = if (item.favorite) "برداشتن از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",
                        tint = if (item.favorite) tokens.accent else MaterialTheme.colorScheme.outline,
                        onClick = onFavorite
                    )
                    RowAction(Icons.Filled.Edit, "ویرایش مورد", tokens.accent, onOpen)
                    RowAction(Icons.Filled.Delete, "حذف مورد", Color(0xFFD9534F), onDelete)
                }
            }
            if (revealed || item.category.isNotBlank() || item.media.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item.category.isNotBlank()) TagChip(item.category, tint = catTint)
                    if (item.media.isNotEmpty()) TagChip("${item.media.size} پیوست", tint = tokens.accent)
                    Spacer(Modifier.weight(1f))
                    if (revealed) {
                        Text(item.password.ifBlank { "—" }, style = MaterialTheme.typography.labelMedium, color = tokens.accent, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    }
                    if (revealed) {
                        RowAction(icon = Icons.Filled.Lock, description = "نمایش رمز", tint = tokens.accent, onClick = { revealed = false })
                    }
                }
                if (!revealed) {
                    TextButton(onClick = { revealed = true }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp), modifier = Modifier.height(30.dp)) {
                        Text("نمایش رمز", style = MaterialTheme.typography.labelSmall, color = tokens.accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val readable = readableTint(tint, tokens.isDark)
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(tintedSurface(readable, tokens.isDark, 1.4f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = readable, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun VaultMediaPreview(attachment: Attachment, onDismiss: () -> Unit) {
    // همان نمایشگر کامل پیوست‌ها (عکس با بزرگ‌نمایی و باز کردن در گالری، ویس با پخش داخلی، ویدیو/فایل با برنامه گوشی)
    AttachmentPreviewDialog(attachment = attachment, onDismiss = onDismiss)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun VaultEditorSheet(
    item: VaultItem?,
    onDismiss: () -> Unit,
    onSave: (VaultItem) -> Unit,
    onPickMedia: suspend (Uri, String) -> Attachment?
) {
    if (item == null) return
    val tokens = LocalGlassTokens.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var title by remember(item.id) { mutableStateOf(item.title) }
    var username by remember(item.id) { mutableStateOf(item.username) }
    var password by remember(item.id) { mutableStateOf(item.password) }
    var url by remember(item.id) { mutableStateOf(item.url) }
    var notes by remember(item.id) { mutableStateOf(item.notes) }
    var category by remember(item.id) { mutableStateOf(item.category) }
    var showPassword by remember(item.id) { mutableStateOf(false) }
    var savingMedia by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var mediaPreview by remember { mutableStateOf<Attachment?>(null) }
    val media = remember(item.id) { mutableStateListOf<Attachment>().also { it.addAll(item.media) } }

    // انتخابگرهای عکس، ویدیو و فایل با GetContent؛ فایل‌ها قبل از ذخیره در حافظه خصوصی گاوصندوق کپی می‌شوند.
    val pickImage = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            savingMedia = true; mediaError = null
            val att = onPickMedia(uri, "image")
            if (att != null) media.add(att) else mediaError = "خواندن عکس انتخاب‌شده ممکن نشد"
            savingMedia = false
        }
    }
    val pickVideo = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            savingMedia = true; mediaError = null
            val att = onPickMedia(uri, "video")
            if (att != null) media.add(att) else mediaError = "خواندن ویدیو انتخاب‌شده ممکن نشد"
            savingMedia = false
        }
    }
    val pickFile = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            savingMedia = true; mediaError = null
            val att = onPickMedia(uri, "file")
            if (att != null) media.add(att) else mediaError = "خواندن فایل انتخاب‌شده ممکن نشد"
            savingMedia = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) }
    ) {
        val vaultScroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(vaultScroll)
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (item.title.isBlank()) "افزودن مورد امن" else "ویرایش مورد امن", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                GlassIconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "بستن", tint = MaterialTheme.colorScheme.onSurface) }
            }
            Spacer(Modifier.height(8.dp))
            VaultLabel("عنوان")
            VaultField(title, { title = it }, "مثلاً رمز اینترنت بانک")
            Spacer(Modifier.height(12.dp))
            VaultLabel("دسته‌بندی")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VaultCategories.forEach { c ->
                    val selected = category == c
                    val cTint = categoryTint(c, tokens.accent, tokens.isDark)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) tintedSurface(cTint, tokens.isDark, 1.8f) else MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, if (selected) cTint else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .clickable { category = c }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (selected) cTint else Color.Transparent))
                        if (selected) Spacer(Modifier.width(6.dp))
                        Text(c, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) cTint else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            VaultLabel("نام کاربری")
            VaultField(username, { username = it }, "نام کاربری یا ایمیل")
            Spacer(Modifier.height(12.dp))
            VaultLabel("رمز عبور")
            Row(verticalAlignment = Alignment.CenterVertically) {
                VaultField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "رمز را اینجا بنویس",
                    modifier = Modifier.weight(1f),
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation()
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.height(46.dp).clip(RoundedCornerShape(15.dp)).background(tintedSurface(tokens.accent, tokens.isDark, 1.8f)).clickable { showPassword = !showPassword }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) { Text(if (showPassword) "پنهان" else "نمایش", style = MaterialTheme.typography.labelMedium, color = readableTint(tokens.accent, tokens.isDark)) }
            }
            Spacer(Modifier.height(12.dp))
            VaultLabel("نشانی وب‌سایت (اختیاری)")
            VaultField(url, { url = it }, "https://…")
            Spacer(Modifier.height(12.dp))
            VaultLabel("یادداشت (اختیاری)")
            VaultField(notes, { notes = it }, "سؤال امنیتی، نکته یا توضیح", singleLine = false)
            Spacer(Modifier.height(16.dp))
            VaultLabel("پیوست‌ها (اختیاری)")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MediaAddButton(text = "عکس", icon = ZamanIcons.Palette, enabled = !savingMedia, modifier = Modifier.weight(1f)) { pickImage.launch("image/*") }
                MediaAddButton(text = "ویدیو", icon = ZamanIcons.Cloud, enabled = !savingMedia, modifier = Modifier.weight(1f)) { pickVideo.launch("video/*") }
                MediaAddButton(text = "فایل", icon = ZamanIcons.Paperclip, enabled = !savingMedia, modifier = Modifier.weight(1f)) { pickFile.launch("*/*") }
            }
            if (savingMedia) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(16.dp), color = tokens.accent, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("در حال افزودن پیوست…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            mediaError?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Color(0xFFD9534F), modifier = Modifier.padding(top = 8.dp))
            }
            if (media.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "برای دیدن یا باز کردن پیوست، روی آن بزن.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    media.forEach { att ->
                        VaultMediaEditRow(att, onRemove = { media.remove(att); mediaError = null }, onOpen = { mediaPreview = att })
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            GradientButton(
                text = if (item.title.isBlank()) "ذخیره در گاوصندوق" else "ذخیره تغییرات",
                modifier = Modifier.fillMaxWidth(),
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(item.copy(title = title.trim(), username = username.trim(), password = password, url = url.trim(), notes = notes.trim(), category = category, createdMillis = if (item.createdMillis == 0L) now else item.createdMillis, updatedMillis = now, media = media.toList()))
                }
            )
            if (title.isBlank()) Text("برای ذخیره، عنوان لازم است", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(6.dp))
        }
    }

    mediaPreview?.let { att ->
        AttachmentPreviewDialog(attachment = att, persianDigits = false, onDismiss = { mediaPreview = null })
    }
}

@Composable
private fun MediaAddButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val accent = readableTint(tokens.accent, tokens.isDark)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(if (enabled) tintedSurface(tokens.accent, tokens.isDark, 1.6f) else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, if (enabled) tokens.accent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(15.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun VaultMediaEditRow(att: Attachment, onRemove: () -> Unit, onOpen: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val context = LocalContext.current
    val isImage = att.kind == "image"
    val thumb by produceState<android.graphics.Bitmap?>(initialValue = null, att.storedPath) {
        if (isImage) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val o = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeFile(att.storedPath, o)
                }.getOrNull()
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (tokens.isDark) Color(0xFF202331) else Color(0xFFF1EDF4)).clickable(onClick = onOpen).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(tintedSurface(tokens.accent, tokens.isDark, 1.8f)), contentAlignment = Alignment.Center) {
            if (isImage && thumb != null) {
                Image(bitmap = thumb!!.asImageBitmap(), contentDescription = att.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(if (att.kind == "video") ZamanIcons.Cloud else ZamanIcons.Paperclip, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(att.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val size = runCatching { java.io.File(att.storedPath).length() }.getOrDefault(0L)
            Text(vaultSizeLabel(size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RowAction(Icons.Filled.Delete, "حذف پیوست", Color(0xFFD9534F), onRemove)
    }
}

private fun vaultSizeLabel(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 -> "$bytes بایت"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f کیلوبایت", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f مگابایت", bytes / (1024.0 * 1024.0))
}

@Composable
private fun VaultLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 5.dp))
}

@Composable
private fun VaultField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (tokens.isDark) Color(0xFF202331) else Color(0xFFF1EDF4))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 14.dp, vertical = if (singleLine) 13.dp else 12.dp)
    ) {
        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (singleLine) 1 else 2)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(tokens.accent),
            modifier = Modifier.fillMaxWidth().then(if (singleLine) Modifier else Modifier.height(84.dp)) // ارتفاع ثابت برای یادداشت چندخطی
        )
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun canUseBiometric(context: Context): Boolean {
    val manager = BiometricManager.from(context)
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val result = manager.canAuthenticate(authenticators)
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

private fun authenticate(context: Context, onResult: (Boolean) -> Unit) {
    val activity = context.findActivity() as? FragmentActivity
    if (activity == null) { onResult(false); return }
    val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
    val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onResult(true) }
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { onResult(false) }
    })
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("باز کردن گاوصندوق زمان‌دار")
        .setSubtitle("هویت خود را تأیید کنید")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        .build()
    try { prompt.authenticate(info) } catch (_: Throwable) { onResult(false) }
}
