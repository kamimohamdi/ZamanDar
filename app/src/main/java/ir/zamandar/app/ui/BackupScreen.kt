package ir.zamandar.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.zamandar.app.ZamanViewModel
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.GradientButton
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.PageHeader
import ir.zamandar.core.designsystem.component.TagChip
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.crypto.BackupCrypto
import ir.zamandar.core.domain.excel.DocxWriter
import ir.zamandar.core.domain.excel.XlsxReader
import ir.zamandar.core.domain.excel.XlsxWriter
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.BackupPayload
import ir.zamandar.core.domain.model.CalendarSystem
import ir.zamandar.core.domain.model.Entry
import ir.zamandar.core.domain.model.EntryFormat
import ir.zamandar.core.domain.model.Template
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface BackupMode {
    data object Backup : BackupMode
    data object Export : BackupMode
}

private val prettyJson = Json { prettyPrint = true; encodeDefaults = true; ignoreUnknownKeys = true }

/**
 * صفحه پشتیبان‌گیری رمزنگاری‌شده (ZDB1) و خروجی واقعی Excel/Word.
 * فایل‌ها در پوشه exports برنامه ساخته می‌شوند و با اشتراک‌گذاری امن FileProvider
 * به هر برنامه‌ای (فایلمنگر، تلگرام، ایمیل، درایو...) فرستاده می‌شوند.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupScreen(
    vm: ZamanViewModel,
    mode: BackupMode,
    onBack: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val entries by vm.entries.collectAsStateWithLifecycleCompat()
    val templates by vm.templates.collectAsStateWithLifecycleCompat()
    val settings by vm.settings.collectAsStateWithLifecycleCompat()
    val persian = settings.showPersianDigits

    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var lastFile by remember { mutableStateOf<File?>(null) }
    var pendingRestore by remember { mutableStateOf<Pair<String, String>?>(null) }
    var exportScope by remember { mutableStateOf("all") }

    val passwordOk = password.length >= 6
    fun report(text: String, error: Boolean = false) { message = text; messageIsError = error; busy = false }

    // خواننده فایل پشتیبان (بدون افشای متن رمزنگاری‌شده در گزارش خطا)
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true; message = null
            try {
                val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("فایل قابل خواندن نیست") }
                val name = withContext(Dispatchers.IO) { displayName(context, uri) }
                pendingRestore = name to text
                messageIsError = false
                report("فایل «$name» آماده بازیابی است. رمز پشتیبان را وارد کن و «بازیابی» را بزن.")
            } catch (t: Throwable) {
                report("خواندن فایل ناموفق بود: ${t.message ?: "خطای ناشناخته"}", true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item("header") { PageHeader(title = if (mode == BackupMode.Backup) "پشتیبان و بازیابی" else "خروجی اکسل و ورد", subtitle = "داده‌هایت همیشه در دست خودت است", onBack = onBack) }

        if (message != null) {
            item("msg") {
                GlassCard(cornerRadius = 20.dp, tint = if (messageIsError) Color(0xFFD9534F) else tokens.accent, alpha = 0.34f, borderColor = if (messageIsError) Color(0xFFD9534F).copy(alpha = 0.4f) else tokens.accent.copy(alpha = 0.4f)) {
                    Text(message!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (mode == BackupMode.Backup) {
            item("stats") {
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(icon = ZamanIcons.Shield, tint = tokens.accent, size = 42.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("پشتیبان رمزنگاری‌شده ZDB1", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("AES-256-GCM با کلید مشتق‌شده از رمز تو (PBKDF2). رمز را گم نکنی، فایل باز نمی‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TagChip("${Formatters.digits(entries.size.toString(), persian)} زمان‌دار", tint = tokens.accent)
                        TagChip("${Formatters.digits(templates.size.toString(), persian)} دفتر", tint = tokens.accent)
                        TagChip("تنظیمات برنامه", tint = tokens.accent)
                    }
                }
            }
            item("password") {
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("رمز پشتیبان (حداقل ۶ کاراکتر)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                        SecretField(password, { password = it }, "رمزی که فقط خودت بدانی")
                        Spacer(Modifier.height(8.dp))
                        Text("تکرار رمز", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                        SecretField(confirm, { confirm = it }, "دوباره همان رمز")
                    }
                }
            }
            item("actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton(
                        text = if (busy) "در حال ساخت پشتیبان…" else "ساخت و اشتراک فایل پشتیبان",
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        onClick = {
                            if (!passwordOk) { report("رمز باید حداقل ۶ کاراکتر باشد.", true); return@GradientButton }
                            if (password != confirm) { report("رمز و تکرارش یکی نیستند.", true); return@GradientButton }
                            busy = true; message = null
                            scope.launch {
                                val result = runCatching {
                                    withContext(Dispatchers.Default) {
                                        val payload = BackupPayload(
                                            exportedAtMillis = System.currentTimeMillis(),
                                            entries = entries,
                                            templates = templates,
                                            settings = settings
                                        )
                                        val plain = prettyJson.encodeToString(BackupPayload.serializer(), payload)
                                        val cipher = BackupCrypto.encrypt(plain, password.toCharArray())
                                        val file = File(exportDir(context), "ZamanDar-backup-${stamp()}.zdb")
                                        file.writeText(cipher, Charsets.UTF_8)
                                        file
                                    }
                                }
                                result.onSuccess { file ->
                                    lastFile = file
                                    report("پشتیبان ساخته شد (${Formatters.formatNumber(file.length() / 1024.0, persian)} کیلوبایت). در پنجره باز‌شده، محل ذخیره یا برنامه مقصد را انتخاب کن.")
                                    shareFile(context, file, "application/octet-stream")
                                }.onFailure { report("ساخت پشتیبان ناموفق بود: ${it.message ?: "خطا"}", true) }
                            }
                        }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill(modifier = Modifier.weight(1f), tint = tokens.accent, onClick = {
                            if (busy) return@GlassPill
                            openBackup.launch(arrayOf("*/*"))
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(ZamanIcons.Upload, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("انتخاب فایل پشتیبان", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        if (lastFile != null) {
                            GlassPill(tint = tokens.accent, onClick = { lastFile?.let { shareFile(context, it, "application/octet-stream") } }) {
                                Text("اشتراک دوباره", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
            item("restore") {
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("بازیابی از فایل پشتیبان", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("فایل .zdb را انتخاب کن، رمز پشتیبان را بنویس و بازیابی را بزن. زمان‌دارها و دفترهای فعلی با محتوای پشتیبان جایگزین می‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        pendingRestore?.let { (name, _) ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(name, style = MaterialTheme.typography.labelMedium, color = tokens.accent, maxLines = 1)
                            }
                        }
                        Text("رمز فایل پشتیبان", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
                        SecretField(password, { password = it }, "رمزی که هنگام پشتیبان‌گیری گذاشتی")
                        Spacer(Modifier.height(10.dp))
                        GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = {
                            val pending = pendingRestore
                            if (busy) return@GlassPill
                            if (pending == null) { report("اول با «انتخاب فایل پشتیبان» فایل .zdb را انتخاب کن.", true); return@GlassPill }
                            if (password.isEmpty()) { report("رمز فایل پشتیبان را وارد کن.", true); return@GlassPill }
                            busy = true; message = null
                            scope.launch {
                                val result = runCatching {
                                    withContext(Dispatchers.Default) {
                                        val plain = BackupCrypto.decrypt(pending.second, password.toCharArray())
                                        val payload = prettyJson.decodeFromString(BackupPayload.serializer(), plain)
                                        Triple(payload, payload.entries, payload.templates)
                                    }
                                }
                                result.onSuccess { (payload, restoredEntries, restoredTemplates) ->
                                    vm.replaceEntries(restoredEntries)
                                    vm.replaceTemplates(restoredTemplates)
                                    if (payload.settings.firstRunCompleted) vm.updateSettings { payload.settings }
                                    pendingRestore = null
                                    report("بازیابی کامل شد: ${Formatters.digits(restoredEntries.size.toString(), persian)} زمان‌دار و ${Formatters.digits(restoredTemplates.size.toString(), persian)} دفتر برگشتند.")
                                }.onFailure {
                                    report("بازیابی ناموفق بود. رمز را بررسی کن و مطمئن شو فایل پشتیبان دست‌کاری نشده است.", true)
                                }
                            }
                        }) {
                            Text("بازیابی از فایل پشتیبان", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("پشتیبان خودکار: ${if (settings.autoBackup) "روشن" else "خاموش"} — با روشن‌کردن آن از تنظیمات، یادآوری می‌کنیم نسخه پشتیبان امن بگیر. پشتیبان کامل زنده در Google Drive نیازمند ورود به حساب گوگل و سرویس آنلاین است؛ در نسخه آفلاین، فایل رمزنگاری‌شده را می‌توانی در پوشه Drive گوشی یا برنامه Drive به‌صورت دستی بگذاری.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            item("export-scope") {
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("چه چیزی خروجی گرفته شود؟", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("all" to "همه رکوردها", "range" to "ماه جاری", "pinned" to "سنجاق‌شده‌ها").forEach { (key, label) ->
                                GlassPill(selected = exportScope == key, tint = tokens.accent, onClick = { exportScope = key }) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (exportScope == key) Color.White else MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("خروجی‌ها واقعی و استاندارد هستند: .xlsx با چند شیت (فهرست رکوردها + یک شیت مجزا برای هر دفتر)، .docx با متون کامل و راست‌به‌چپ، و .csv برای ورود به اکسل. خروجی گرفتن به رمز نیاز ندارد.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item("export-actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportAction(icon = ZamanIcons.Table, title = "خروجی Excel (.xlsx)", subtitle = "فهرست همه زمان‌دارها + شیت جدا برای هر دفتر", tint = Color(0xFF1E8E5A), enabled = !busy, onClick = {
                        busy = true; message = null
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    val list = pickEntries(entries, exportScope)
                                    val file = File(exportDir(context), "ZamanDar-${stamp()}.xlsx")
                                    val sheets = mutableListOf<Pair<String, Pair<List<XlsxWriter.Column>, List<List<String>>>>>()
                                    sheets += "زمان‌دارها" to XlsxWriter.entryRows(list)
                                    templates.forEach { t ->
                                        val rows = list.filter { it.templateId == t.id }
                                        if (rows.isNotEmpty()) sheets += safeSheetName(t.name) to XlsxWriter.templateRows(t, rows)
                                    }
                                    FileOutputStream(file).use { out -> XlsxWriter.writeWorkbook(out, sheets) }
                                    file
                                }
                            }.onSuccess { file ->
                                report("فایل اکسل ساخته شد: ${file.name} (${Formatters.formatNumber(file.length() / 1024.0, persian)} کیلوبایت)")
                                shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                            }.onFailure { report("ساخت فایل اکسل ناموفق بود: ${it.message ?: "خطا"}", true) }
                        }
                    })
                    ExportAction(icon = ZamanIcons.Notebook, title = "خروجی Word (.docx)", subtitle = "هر زمان‌دار یک سند راست‌به‌چپ با عنوان، تاریخ و متن", tint = Color(0xFF2B579A), enabled = !busy, onClick = {
                        busy = true; message = null
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    val list = pickEntries(entries, exportScope)
                                    if (list.isEmpty()) error("هیچ زمان‌داری برای خروجی وجود ندارد")
                                    val file = File(exportDir(context), "ZamanDar-${stamp()}.docx")
                                    val html = buildString {
                                        list.forEach { e ->
                                            append("<h2>${escapeHtml(e.title)}</h2>")
                                            val date = Formatters.formatDate(e.dateEpochDay, settings.calendarSystem, false)
                                            append("<p><i>${escapeHtml(date)}${if (e.category.isNotBlank()) " — ${escapeHtml(e.category)}" else ""}</i></p>")
                                            if (e.shortText.isNotBlank()) append("<p>${escapeHtml(e.shortText)}</p>")
                                            e.amount?.let { amount -> append("<p><b>${escapeHtml(Formatters.formatMoney(amount, e.unit, false))}</b></p>") }
                                            if (e.richText.isNotBlank()) append(e.richText)
                                            if (e.checklist.isNotEmpty()) append("<p>" + e.checklist.joinToString("<br/>") { (if (it.done) "☑ " else "☐ ") + escapeHtml(it.text) } + "</p>")
                                            if (e.tags.isNotEmpty()) append("<p>${escapeHtml(e.tags.joinToString(" ") { "#$it" })}</p>")
                                            append("<p>— — —</p>")
                                        }
                                    }
                                    FileOutputStream(file).use { out ->
                                        DocxWriter.write(out, "زمان‌دارها", "${Formatters.digits(list.size.toString(), persian)} زمان‌دار", emptyList(), html)
                                    }
                                    file
                                }
                            }.onSuccess { file ->
                                report("فایل ورد ساخته شد: ${file.name} (${Formatters.formatNumber(file.length() / 1024.0, persian)} کیلوبایت)")
                                shareFile(context, file, "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                            }.onFailure { report("ساخت فایل ورد ناموفق بود: ${it.message ?: "خطا"}", true) }
                        }
                    })
                    ExportAction(icon = ZamanIcons.Download, title = "خروجی CSV", subtitle = "سازگار با اکسل و گوگل‌شیتس، با کدگذاری UTF-8 و BOM", tint = Color(0xFFE0A128), enabled = !busy, onClick = {
                        busy = true; message = null
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    val list = pickEntries(entries, exportScope)
                                    val (cols, rows) = XlsxWriter.entryRows(list)
                                    val file = File(exportDir(context), "ZamanDar-${stamp()}.csv")
                                    val sb = StringBuilder("\uFEFF")
                                    sb.append(cols.filter { !it.hidden }.joinToString(",") { csv(it.title) }).append("\r\n")
                                    val visible = cols.indices.filter { !cols[it].hidden }
                                    rows.forEach { r -> sb.append(visible.joinToString(",") { csv(r[it]) }).append("\r\n") }
                                    file.writeText(sb.toString(), Charsets.UTF_8)
                                    file
                                }
                            }.onSuccess { file ->
                                report("فایل CSV ساخته شد: ${file.name}")
                                shareFile(context, file, "text/csv")
                            }.onFailure { report("ساخت فایل CSV ناموفق بود: ${it.message ?: "خطا"}", true) }
                        }
                    })
                }
            }
        }
        item("foot") {
            Text("فایل‌ها در پوشه اختصاصی «زمان‌دار» روی گوشی ساخته می‌شوند و فقط با اجازه خودت از طریق پنجره اشتراک‌گذاری از برنامه خارج می‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun ExportAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, contentPadding = PaddingValues(12.dp), onClick = { if (enabled) onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconBubble(icon = icon, tint = tint, size = 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(ZamanIcons.Download, contentDescription = "ساخت خروجی", tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SecretField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val tokens = LocalGlassTokens.current
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (tokens.isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.6f)).padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(tokens.accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/* --------------------------- ابزارهای خالص --------------------------- */

private fun pickEntries(entries: List<Entry>, scopeKey: String): List<Entry> = when (scopeKey) {
    "range" -> {
        val (jy, jm, _) = PersianCalendar.epochDayToJalali(PersianCalendar.todayEpochDay())
        val a = PersianCalendar.jalaliToEpochDay(jy, jm, 1)
        val b = PersianCalendar.jalaliToEpochDay(jy, jm, PersianCalendar.jalaliMonthLength(jy, jm))
        entries.filter { it.dateEpochDay in a..b }
    }
    "pinned" -> entries.filter { it.pinned }
    else -> entries
}

private fun safeSheetName(raw: String): String {
    val clean = raw.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().ifBlank { "دفتر" }
    return clean.take(31)
}

private fun csv(value: String): String {
    val needsQuote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
    return if (needsQuote) "\"" + value.replace("\"", "\"\"") + "\"" else value
}

private fun escapeHtml(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun exportDir(context: Context): File {
    val base = context.getExternalFilesDir(null) ?: context.filesDir
    return File(base, "exports").apply { mkdirs() }
}

private fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

private fun displayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: "backup.zdb"
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "backup.zdb"
}

private fun shareFile(context: Context, file: File, mime: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(send, "اشتراک یا ذخیره فایل").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
private fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsStateWithLifecycleCompat() = this.collectAsStateWithLifecycle()
