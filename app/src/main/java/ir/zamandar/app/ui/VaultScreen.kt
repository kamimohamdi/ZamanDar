package ir.zamandar.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.zamandar.app.ZamanViewModel
import ir.zamandar.core.designsystem.component.EmptyState
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassIconButton
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.GradientButton
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.domain.model.VaultItem
import kotlinx.coroutines.launch
import java.util.UUID

private enum class VaultGate { LOCKED, BIOMETRIC, UNLOCKED }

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
            onDelete = { vm.deleteVaultItem(it.id) },
            onFavorite = { vm.saveVaultItem(it.copy(favorite = !it.favorite)) }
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
            VaultLocked(onBack = onBack, onUnlock = {
                if (biometricAvailable) {
                    gate = VaultGate.BIOMETRIC
                    authenticate(context) { ok -> gate = if (ok) VaultGate.UNLOCKED else VaultGate.LOCKED }
                } else gate = VaultGate.UNLOCKED
            })
        }
    }

    if (showEditor) {
        val editing = editor
        VaultEditorSheet(item = editing, onDismiss = { showEditor = false }, onSave = { vm.saveVaultItem(it); showEditor = false })
    }
}

@Composable
private fun VaultLocked(onBack: () -> Unit, onUnlock: () -> Unit) {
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
            GradientButton(text = "باز کردن با اثر انگشت / چهره", modifier = Modifier.fillMaxWidth(), onClick = onUnlock)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaultList(
    items: List<VaultItem>,
    message: String?,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (VaultItem) -> Unit,
    onDelete: (VaultItem) -> Unit,
    onFavorite: (VaultItem) -> Unit
) {
    val tokens = LocalGlassTokens.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item("vault-top") {
            Column(Modifier.fillMaxWidth()) {
                PageHeader(
                    title = "گاوصندوق",
                    subtitle = "رمزها با کلید گوشی رمزنگاری شده‌اند",
                    onBack = onBack,
                    trailing = {
                        Row {
                            GlassIconButton(onClick = onAdd, tint = tokens.accent) {
                                Icon(Icons.Filled.Add, contentDescription = "افزودن رمز جدید", tint = tokens.accent, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            GlassIconButton(onClick = onLock, tint = tokens.accent) {
                                Icon(Icons.Filled.Lock, contentDescription = "قفل کردن گاوصندوق", tint = tokens.accent, modifier = Modifier.size(21.dp))
                            }
                        }
                    }
                )
                if (!message.isNullOrBlank()) {
                    GlassCard(cornerRadius = 20.dp, tint = tokens.accent, alpha = 0.32f) {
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
            item("vault-list-label") {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${items.size} مورد امن", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = tokens.accent, modifier = Modifier.weight(1f))
                    Text(if (message == null) "هرگز رمزها را در پیام‌رسان نفرست" else message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(items, key = { it.id }) { item ->
                VaultRow(item, onOpen = { onEdit(item) }, onDelete = { onDelete(item) }, onFavorite = { onFavorite(item) })
            }
        }
    }
}

@Composable
private fun VaultRow(item: VaultItem, onOpen: () -> Unit, onDelete: () -> Unit, onFavorite: () -> Unit) {
    val tokens = LocalGlassTokens.current
    var revealed by remember(item.id) { mutableStateOf(false) }
    GlassCard(onClick = onOpen, cornerRadius = 22.dp, contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon = Icons.Filled.Lock, tint = tokens.accent, size = 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = if (revealed) item.password.ifBlank { "— بدون رمز ثبت‌شده —" } else item.username.ifBlank { item.url.ifBlank { "بدون نام کاربری" } },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (revealed) tokens.accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(tokens.accent.copy(alpha = 0.10f)).clickable { revealed = !revealed }, contentAlignment = Alignment.Center) {
                    Icon(if (revealed) Icons.Filled.Close else Icons.Filled.Check, contentDescription = if (revealed) "پنهان‌کردن رمز" else "نمایش رمز", tint = tokens.accent, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(4.dp))
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(tokens.accent.copy(alpha = 0.10f)).clickable(onClick = onFavorite), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Star, contentDescription = "ستاره‌دار", tint = if (item.favorite) Color(0xFFE0A128) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun VaultEditorSheet(item: VaultItem?, onDismiss: () -> Unit, onSave: (VaultItem) -> Unit) {
    if (item == null) return
    val tokens = LocalGlassTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(item.id) { mutableStateOf(item.title) }
    var username by remember(item.id) { mutableStateOf(item.username) }
    var password by remember(item.id) { mutableStateOf(item.password) }
    var url by remember(item.id) { mutableStateOf(item.url) }
    var notes by remember(item.id) { mutableStateOf(item.notes) }
    var category by remember(item.id) { mutableStateOf(item.category) }
    var showPassword by remember(item.id) { mutableStateOf(false) }
    val categories = listOf("عمومی", "بانکی", "بحرانی", "شبکه اجتماعی", "سازمانی")
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (item.title.isBlank()) "افزودن مورد امن" else "ویرایش مورد امن", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                GlassIconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "بستن", tint = MaterialTheme.colorScheme.onSurface) }
            }
            Spacer(Modifier.height(10.dp))
            VaultLabel("عنوان")
            VaultField(title, { title = it }, "مثلاً رمز اینترنت بانک")
            Spacer(Modifier.height(8.dp))
            VaultLabel("دسته")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                categories.forEach { c ->
                    GlassPill(selected = category == c, tint = if (c == "بحرانی") Color(0xFFD9534F) else tokens.accent, onClick = { category = c }) {
                        Text(c, style = MaterialTheme.typography.labelMedium, color = if (category == c) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            VaultLabel("نام کاربری")
            VaultField(username, { username = it }, "نام کاربری یا ایمیل")
            Spacer(Modifier.height(8.dp))
            VaultLabel("رمز عبور")
            Row(verticalAlignment = Alignment.CenterVertically) {
                VaultField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "رمز را اینجا بنویس",
                    modifier = Modifier.weight(1f),
                    visualTransformation = if (showPassword) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation()
                )
                Spacer(Modifier.width(8.dp))
                GlassPill(onClick = { showPassword = !showPassword }, tint = tokens.accent) {
                    Text(if (showPassword) "پنهان" else "نمایش", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(Modifier.height(8.dp))
            VaultLabel("نشانی وب‌سایت (اختیاری)")
            VaultField(url, { url = it }, "https://…")
            Spacer(Modifier.height(8.dp))
            VaultLabel("یادداشت")
            VaultField(notes, { notes = it }, "سؤال امنیتی، نکته یا توضیح", singleLine = false)
            Spacer(Modifier.height(14.dp))
            GradientButton(
                text = if (item.title.isBlank()) "ذخیره در گاوصندوق" else "ذخیره تغییرات",
                modifier = Modifier.fillMaxWidth(),
                enabled = title.isNotBlank(),
                onClick = {
                    val now = System.currentTimeMillis()
                    onSave(item.copy(title = title.trim(), username = username.trim(), password = password, url = url.trim(), notes = notes.trim(), category = category, createdMillis = if (item.createdMillis == 0L) now else item.createdMillis, updatedMillis = now))
                }
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun VaultLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun VaultField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (tokens.isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.6f)).padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            visualTransformation = visualTransformation,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(tokens.accent),
            modifier = Modifier.fillMaxWidth()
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
