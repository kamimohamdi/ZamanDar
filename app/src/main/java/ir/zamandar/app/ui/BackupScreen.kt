package ir.zamandar.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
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
import ir.zamandar.core.designsystem.theme.blendColors
import ir.zamandar.core.domain.calendar.PersianCalendar
import ir.zamandar.core.domain.crypto.BackupCrypto
import ir.zamandar.core.domain.excel.DocxWriter
import ir.zamandar.core.domain.excel.XlsxWriter
import ir.zamandar.core.domain.model.WeatherRecord
import kotlinx.coroutines.runBlocking
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.BackupPayload
import ir.zamandar.core.domain.model.Entry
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

private const val MIME_BACKUP = "application/octet-stream"
private const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
private const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
private const val MIME_CSV = "text/csv"

/** فایلی که ساخته شده و منتظر انتخاب محل ذخیره توسط کاربر است. */
private data class PendingSave(val file: File, val mime: String, val label: String)

/**
 * صفحه پشتیبان‌گیری رمزنگاری‌شده (ZDB1) و خروجی واقعی Excel/Word.
 *
 * فایل‌ها ابتدا در حافظه موقت برنامه ساخته می‌شوند؛ سپس یا با پنجره سیستمی
 * «سند جدید» (ACTION_CREATE_DOCUMENT) در همان محلی که کاربر انتخاب می‌کند
 * (حافظه گوشی، کارت حافظه، Google Drive و...) نوشته می‌شوند، یا با پنجره
 * اشتراک‌گذاری امن FileProvider به برنامه دیگری فرستاده می‌شوند.
 * همچنین کاربر می‌تواند یک پوشه SAF را برای پشتیبان انتخاب کند و پشتیبان را
 * مستقیم در همان پوشه بنویسد.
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
    val scope = rememberCoroutineScope()
    val entries by vm.entries.collectAsStateWithLifecycleCompat()
    val templates by vm.templates.collectAsStateWithLifecycleCompat()
    val settings by vm.settings.collectAsStateWithLifecycleCompat()
    val vaultItems by vm.vaultItems.collectAsStateWithLifecycleCompat()
    val persian = settings.showPersianDigits

    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var lastFile by remember { mutableStateOf<File?>(null) }
    var pendingRestore by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingSave by remember { mutableStateOf<PendingSave?>(null) }
    var exportScope by remember { mutableStateOf("all") }

    val passwordOk = password.length >= 6
    fun report(text: String, error: Boolean = false) { message = text; messageIsError = error; busy = false }
    fun note(text: String) { message = text; messageIsError = false }
    fun validatePassword(): Boolean {
        if (!passwordOk) { report("رمز باید حداقل ۶ کاراکتر باشد.", true); return false }
        if (password != confirm) { report("رمز و تکرارش یکی نیستند.", true); return false }
        return true
    }

    // پوشه پشتیبان انتخاب‌شده (SAF) — فقط خواندن، ذخیره واقعی در پایین انجام می‌شود
    val folderUriString = settings.autoBackupFolderUri
    val folderUri = remember(folderUriString) {
        if (folderUriString.isBlank()) null else runCatching { Uri.parse(folderUriString) }.getOrNull()
    }
    val folderLabel = remember(folderUri) { folderUri?.let { folderDisplayName(it) } ?: "انتخاب نشده" }

    // پنجره سیستمی «ذخیره سند جدید» — یک لانچر برای همه نوع فایل‌ها (mime در Intent تعیین می‌شود)
    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val pending = pendingSave
        pendingSave = null
        val uri = result.data?.data
        if (uri == null || pending == null) {
            report("ذخیره لغو شد.", false)
            return@rememberLauncherForActivityResult
        }
        busy = true
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    writeFileToUri(context, pending.file, uri)
                    displayName(context, uri, pending.file.name)
                }
            }.onSuccess { savedName ->
                report("${pending.label} ذخیره شد: $savedName")
            }.onFailure { t ->
                report("ذخیره فایل ناموفق بود: ${t.message ?: "خطای ناشناخته"}", true)
            }
        }
    }

    // ساخت فایل موقت، سپس باز کردن پنجره انتخاب محل ذخیره
    fun startCreateDocument(file: File, mime: String, label: String) {
        pendingSave = PendingSave(file, mime, label)
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, file.name)
        }
        runCatching { createLauncher.launch(intent) }.onFailure { t ->
            pendingSave = null
            report("باز شدن پنجره ذخیره ممکن نشد: ${t.message ?: "خطا"}", true)
        }
    }

    // خواندن فایل پشتیبان (بدون افشای متن رمزنگاری‌شده در گزارش خطا)
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true; message = null
            try {
                val loaded = withContext(Dispatchers.IO) {
                    // دسترسی ماندگار به فایل انتخاب‌شده؛ اگر سیستم نداد، خواندن یک‌باره انجام می‌شود
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("فایل قابل خواندن نیست")
                    displayName(context, uri, "backup.zdb") to text
                }
                pendingRestore = loaded
                messageIsError = false
                report("فایل «${loaded.first}» آماده بازیابی است. رمز پشتیبان را وارد کن و «بازیابی» را بزن.")
            } catch (t: Throwable) {
                report("خواندن فایل ناموفق بود: ${t.message ?: "خطای ناشناخته"}", true)
            }
        }
    }

    // انتخاب پوشه پشتیبان با SAF و گرفتن دسترسی ماندگار
    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val readWrite = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }.isSuccess
        val readOnly = if (readWrite) true else runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.isSuccess
        val writable = readWrite && runCatching {
            android.provider.DocumentsContract.buildDocumentUriUsingTree(uri, android.provider.DocumentsContract.getTreeDocumentId(uri)).let { doc ->
                context.contentResolver.query(doc, arrayOf(android.provider.DocumentsContract.Document.COLUMN_FLAGS), null, null, null)?.use { c ->
                    if (c.moveToFirst()) (c.getInt(0) and android.provider.DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0 else false
                } ?: false
            }
        }.getOrDefault(readWrite)
        if (writable) {
            vm.updateSettings { it.copy(autoBackupFolderUri = uri.toString()) }
            report("پوشه پشتیبان انتخاب شد: ${folderDisplayName(uri)}. حالا رمز را وارد کن و دکمه «ذخیره پشتیبان در پوشه انتخاب‌شده» را بزن.")
        } else {
            report("این پوشه اجازه ساخت فایل نمی‌دهد (یا فقط خواندنی است). پوشه دیگری مثل Documents یا Download را انتخاب کن.", true)
        }
    }

    /* --------------------------- ساخت فایل‌ها (IO) --------------------------- */

    fun buildBackup(): File {
        val vault = kotlinx.coroutines.runBlocking { vm.vaultSnapshot() }
        val weather = kotlinx.coroutines.runBlocking { kotlinx.coroutines.withContext(Dispatchers.IO) { vm.weatherSnapshot() } }
        val payload = ir.zamandar.app.backup.ZamanBackup.buildPayload(context, entries, templates, settings, vault, weather)
        val plain = prettyJson.encodeToString(BackupPayload.serializer(), payload)
        val cipher = BackupCrypto.encrypt(plain, password.toCharArray())
        val file = File(exportDir(context), "ZamanDar-backup-${stamp()}.zdb")
        file.writeText(cipher, Charsets.UTF_8)
        return file
    }

    fun buildXlsx(): File {
        val list = pickEntries(entries, exportScope)
        val file = File(exportDir(context), "ZamanDar-${stamp()}.xlsx")
        val sheets = mutableListOf<Pair<String, Pair<List<XlsxWriter.Column>, List<List<String>>>>>()
        sheets += "زمان‌دارها" to XlsxWriter.entryRows(list)
        templates.forEach { t ->
            val rows = list.filter { it.templateId == t.id }
            if (rows.isNotEmpty()) sheets += safeSheetName(t.name) to XlsxWriter.templateRows(t, rows)
        }
        FileOutputStream(file).use { out -> XlsxWriter.writeWorkbook(out, sheets) }
        return file
    }

    fun buildDocx(): File {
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
                if (e.richText.isNotBlank()) append("<p>${escapeHtml(e.richText).replace("\n", "<br/>")}</p>")
                if (e.checklist.isNotEmpty()) append("<p>" + e.checklist.joinToString("<br/>") { (if (it.done) "☑ " else "☐ ") + escapeHtml(it.text) } + "</p>")
                if (e.tags.isNotEmpty()) append("<p>${escapeHtml(e.tags.joinToString(" ") { "#$it" })}</p>")
                append("<p>— — —</p>")
            }
        }
        FileOutputStream(file).use { out ->
            DocxWriter.write(out, "زمان‌دارها", "${Formatters.digits(list.size.toString(), persian)} زمان‌دار", emptyList(), html)
        }
        return file
    }

    fun buildCsv(): File {
        val list = pickEntries(entries, exportScope)
        val (cols, rows) = XlsxWriter.entryRows(list)
        val file = File(exportDir(context), "ZamanDar-${stamp()}.csv")
        val sb = StringBuilder("\uFEFF")
        sb.append(cols.filter { !it.hidden }.joinToString(",") { csv(it.title) }).append("\r\n")
        val visible = cols.indices.filter { !cols[it].hidden }
        rows.forEach { r -> sb.append(visible.joinToString(",") { csv(r[it]) }).append("\r\n") }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    /** ساخت فایل و سپس ذخیره در گوشی (toPhone=true) یا اشتراک‌گذاری. */
    fun exportFile(label: String, mime: String, toPhone: Boolean, builder: () -> File) {
        if (busy) return
        busy = true; message = null
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { builder() } }
                .onSuccess { file ->
                    lastFile = file
                    if (toPhone) {
                        note("$label ساخته شد؛ محل ذخیره را انتخاب کن.")
                        startCreateDocument(file, mime, label)
                    } else {
                        val shared = shareFile(context, file, mime)
                        if (shared.isSuccess) report("$label آماده اشتراک‌گذاری است: ${file.name}")
                        else report("اشتراک‌گذاری $label ناموفق بود: ${shared.exceptionOrNull()?.message ?: "برنامه‌ای برای دریافت فایل پیدا نشد"}", true)
                    }
                }
                .onFailure { t ->
                    report("ساخت $label ناموفق بود: ${t.message ?: "خطا"}", true)
                }
        }
    }

    fun saveBackupToPickedLocation() {
        if (!validatePassword()) return
        exportFile("پشتیبان", MIME_BACKUP, true) { buildBackup() }
    }

    fun shareBackup() {
        if (!validatePassword()) return
        exportFile("پشتیبان", MIME_BACKUP, false) { buildBackup() }
    }

    fun saveBackupToFolder() {
        if (!validatePassword()) return
        val tree = folderUri
        if (tree == null) { report("اول پوشه پشتیبان را انتخاب کن.", true); return }
        if (busy) return
        busy = true; message = null
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val vault = vm.vaultSnapshot()
                    val weather = vm.weatherSnapshot()
                    val payload = ir.zamandar.app.backup.ZamanBackup.buildPayload(context, entries, templates, settings, vault, weather)
                    val plain = prettyJson.encodeToString(BackupPayload.serializer(), payload)
                    val cipher = BackupCrypto.encrypt(plain, password.toCharArray())
                    val name = "ZamanDar-backup-${stamp()}.zdb"
                    val resolver = context.contentResolver
                    val parent = DocumentsContract.buildDocumentUriUsingTree(
                        tree,
                        DocumentsContract.getTreeDocumentId(tree)
                    )
                    val target = DocumentsContract.createDocument(resolver, parent, MIME_BACKUP, name)
                        ?: error("ساخت فایل در پوشه ممکن نشد")
                    try {
                        writeBytesToDocument(resolver, target, cipher.toByteArray(Charsets.UTF_8))
                    } catch (t: Throwable) {
                        runCatching { DocumentsContract.deleteDocument(resolver, target) }
                        throw t
                    }
                    name
                }
            }.onSuccess { name ->
                report("پشتیبان در پوشه انتخاب‌شده ذخیره شد: $name")
            }.onFailure { t ->
                val hint = if (t is SecurityException) " دسترسی پوشه را دوباره انتخاب کن." else ""
                report("ذخیره در پوشه ناموفق بود: ${t.message ?: "خطای ناشناخته"}.$hint", true)
            }
        }
    }

    /* ---------------------------------- UI ---------------------------------- */

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 60.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item("header") { PageHeader(title = if (mode == BackupMode.Backup) "پشتیبان و بازیابی" else "خروجی اکسل و ورد", subtitle = "داده‌هایت همیشه در دست خودت است", onBack = onBack) }

        if (message != null) {
            item("msg") {
                GlassCard(cornerRadius = 20.dp, tint = if (messageIsError) Color(0xFFD9534F) else tokens.accent, borderColor = if (messageIsError) Color(0xFFD9534F) else tokens.accent) {
                    Text(message!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (mode == BackupMode.Backup) {
            item("stats") {
                // چیدمان ستونی صریح: هدر بالا، توضیح زیرش، برچسب‌های آماری در یک ردیف مستقل پایین‌تر
                // (قبلاً FlowRow بدون عرض مشخص کنار عنوان می‌نشست و روی متن هدر می‌افتاد).
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            IconBubble(icon = ZamanIcons.Shield, tint = tokens.accent, size = 42.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("پشتیبان رمزنگاری‌شده ZDB1", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text("AES-256-GCM با کلید مشتق‌شده از رمز تو (PBKDF2). رمز را گم نکنی، فایل باز نمی‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TagChip("${Formatters.digits(entries.size.toString(), persian)} زمان‌دار", tint = tokens.accent)
                            TagChip("${Formatters.digits(templates.size.toString(), persian)} دفتر", tint = tokens.accent)
                            TagChip("${Formatters.digits(entries.sumOf { it.attachments.size }.toString(), persian)} پیوست/رسانه", tint = tokens.accent)
                            TagChip("${Formatters.digits(vaultItems.size.toString(), persian)} مورد گاوصندوق", tint = tokens.accent)
                            TagChip("تنظیمات برنامه", tint = tokens.accent)
                        }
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
            item("folder") {
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(icon = ZamanIcons.Cloud, tint = tokens.accent, size = 42.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("پوشه پشتیبان روی گوشی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    if (folderUri != null) "پوشه فعلی: $folderLabel" else "هنوز پوشه‌ای انتخاب نشده",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPill(
                                modifier = Modifier.weight(1f),
                                tint = tokens.accent,
                                onClick = { if (busy) return@GlassPill; treeLauncher.launch(null) }
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Text("انتخاب پوشه", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            if (folderUri != null) {
                                GlassPill(
                                    modifier = Modifier.weight(1f),
                                    tint = Color(0xFFD9534F),
                                    onClick = {
                                        if (busy) return@GlassPill
                                        val old = folderUri ?: return@GlassPill
                                        vm.updateSettings { it.copy(autoBackupFolderUri = "") }
                                        runCatching {
                                            context.contentResolver.releasePersistableUriPermission(
                                                old,
                                                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                            )
                                        }
                                        report("انتخاب پوشه حذف شد.", false)
                                    }
                                ) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                        Text("حذف انتخاب", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "انتخاب پوشه فقط مقصد را ذخیره می‌کند و تا وقتی خودت دکمه «ذخیره پشتیبان در پوشه انتخاب‌شده» را نزنی فایلی ساخته نمی‌شود. برای هر پشتیبان تازه باید رمز را وارد و ذخیره را دوباره بزنی. پوشه‌ای در فضای ابری گوشی هم می‌توانی انتخاب کنی؛ نوشتن فایل در همان محل انتخاب‌شده انجام می‌شود.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item("actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton(
                        text = when {
                            busy -> "در حال ساخت پشتیبان…"
                            folderUri != null -> "ذخیره پشتیبان در پوشه انتخاب‌شده"
                            else -> "ساخت و ذخیره پشتیبان روی گوشی"
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        onClick = {
                            if (folderUri != null) saveBackupToFolder() else saveBackupToPickedLocation()
                        }
                    )
                    GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = {
                        if (busy) return@GlassPill
                        shareBackup()
                    }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(ZamanIcons.Upload, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("اشتراک‌گذاری پشتیبان (ارسال به برنامه‌ها)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    // «انتخاب فایل پشتیبان» همیشه تمام‌عرض می‌ماند تا متنش با دکمه کنارش له نشود.
                    GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = {
                        if (busy) return@GlassPill
                        openBackup.launch(arrayOf("*/*"))
                    }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(ZamanIcons.Upload, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("انتخاب فایل پشتیبان", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        }
                    }
                    if (lastFile != null) {
                        GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = {
                            lastFile?.let { f ->
                                val r = shareFile(context, f, MIME_BACKUP)
                                report(if (r.isSuccess) "پنجره اشتراک‌گذاری باز شد." else "اشتراک‌گذاری ناموفق بود: ${r.exceptionOrNull()?.message ?: "خطا"}", r.isFailure)
                            }
                        }) {
                            Text("اشتراک دوباره فایل ساخته‌شده", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (folderUri != null) {
                        GlassPill(modifier = Modifier.fillMaxWidth(), tint = tokens.accent, onClick = {
                            if (busy) return@GlassPill
                            saveBackupToPickedLocation()
                        }) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Icon(ZamanIcons.Download, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ذخیره در محل دیگر (انتخاب دستی)…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
            item("restore") {
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("بازیابی از فایل پشتیبان", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("فایل .zdb را انتخاب کن، رمز پشتیبان را بنویس و بازیابی را بزن. زمان‌دارها، دفترها، عکس‌ها/پیوست‌ها، هوای ثبت‌شده و گاوصندوق فعلی با محتوای پشتیبان جایگزین می‌شوند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        prettyJson.decodeFromString(BackupPayload.serializer(), plain)
                                    }
                                }
                                result.onSuccess { payload ->
                                    val applied = withContext(Dispatchers.IO) {
                                        runCatching {
                                            // اول فایل‌های پیوست/رسانه در حافظهٔ خصوصی نوشته می‌شوند؛ اگر این مرحله شکست بخورد هیچ داده‌ای عوض نمی‌شود
                                            val restored = ir.zamandar.app.backup.ZamanBackup.restoreFiles(context, payload, vm.vaultRepo)
                                            vm.replaceEntries(restored.entries)
                                            vm.replaceTemplates(payload.templates)
                                            // نسخه‌های قدیمی پشتیبان (پیش از فرمت ۲) گاوصندوق را همراه نداشتند؛
                                            // بازیابی آن‌ها نباید گاوصندوق فعلی را پاک کند.
                                            if (payload.formatVersion >= 2) {
                                                val vaultOk = vm.replaceVault(restored.vaultItems)
                                                if (!vaultOk) error("ذخیرهٔ گاوصندوق ناموفق بود")
                                            }
                                            // هوا از نسخهٔ قالب ۳ در پشتیبان هست؛ پشتیبان‌های قدیمی‌تر هوا را پاک نمی‌کنند.
                                            if (payload.formatVersion >= 3) {
                                                val weatherOk = vm.replaceWeather(payload.weatherDays)
                                                if (!weatherOk) error("ذخیرهٔ هوای روزها ناموفق بود")
                                            }
                                            if (payload.settings.firstRunCompleted) vm.updateSettings { payload.settings }
                                            restored
                                        }
                                    }
                                    busy = false
                                    applied.onSuccess { restored ->
                                        pendingRestore = null
                                        val attached = restored.attachmentCount
                                        val vmCount = restored.vaultMediaCount
                                        val weatherCount = if (payload.formatVersion >= 3) payload.weatherDays.size else 0
                                        val restoredMessage = buildString {
                                            append("بازیابی کامل شد: ${Formatters.digits(payload.entries.size.toString(), persian)} زمان‌دار، ${Formatters.digits(payload.templates.size.toString(), persian)} دفتر، ${Formatters.digits(payload.vaultItems.size.toString(), persian)} مورد گاوصندوق و ${Formatters.digits(attached.toString(), persian)} عکس/پیوست برگشتند.")
                                            if (vmCount > 0) append(" ${Formatters.digits(vmCount.toString(), persian)} رسانهٔ گاوصندوق هم بازیابی شد.")
                                            if (weatherCount > 0) append(" هوای ${Formatters.digits(weatherCount.toString(), persian)} روز هم برگشت.")
                                        }
                                        report(restoredMessage)
                                    }.onFailure {
                                        report("بازیابی ناموفق بود: ${it.message ?: "خطای ناشناخته"}", true)
                                    }
                                }.onFailure {
                                    busy = false
                                    report("بازیابی ناموفق بود. رمز را بررسی کن و مطمئن شو فایل پشتیبان دست‌کاری نشده است.", true)
                                }
                            }
                        }) {
                            Text("بازیابی از فایل پشتیبان", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "پشتیبان‌گیری خودکار، زمان‌بندی‌شده یا در پس‌زمینه در نسخه ۱.۳.۰ وجود ندارد و تنظیم قدیمی «پشتیبان خودکار» اثری نمی‌گذارد. انتخاب پوشه فقط مقصد را نگه می‌دارد؛ با زدن دکمه «ذخیره پشتیبان در پوشه انتخاب‌شده» و پس از وارد کردن رمز، فایل رمزنگاری‌شده همان لحظه در آن پوشه نوشته می‌شود. زمان‌دار همگام‌سازی ابری جداگانه‌ای ندارد؛ اگر خودت پوشه‌ای در فضای ابری انتخاب کنی، فایل در همان محل انتخاب‌شده نوشته می‌شود.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                    ExportAction(
                        icon = ZamanIcons.Table,
                        title = "خروجی Excel (.xlsx)",
                        subtitle = "فهرست همه زمان‌دارها + شیت جدا برای هر دفتر — ذخیره در گوشی یا حافظه ابری",
                        tint = tokens.accent,
                        enabled = !busy,
                        onSave = { exportFile("فایل اکسل", MIME_XLSX, true) { buildXlsx() } },
                        onShare = { exportFile("فایل اکسل", MIME_XLSX, false) { buildXlsx() } }
                    )
                    ExportAction(
                        icon = ZamanIcons.Notebook,
                        title = "خروجی Word (.docx)",
                        subtitle = "هر زمان‌دار یک سند راست‌به‌چپ با عنوان، تاریخ و متن — ذخیره در گوشی یا حافظه ابری",
                        tint = tokens.accent,
                        enabled = !busy,
                        onSave = { exportFile("فایل ورد", MIME_DOCX, true) { buildDocx() } },
                        onShare = { exportFile("فایل ورد", MIME_DOCX, false) { buildDocx() } }
                    )
                    ExportAction(
                        icon = ZamanIcons.Download,
                        title = "خروجی CSV",
                        subtitle = "سازگار با اکسل و گوگل‌شیتس، با کدگذاری UTF-8 و BOM — ذخیره در گوشی یا حافظه ابری",
                        tint = tokens.accent,
                        enabled = !busy,
                        onSave = { exportFile("فایل CSV", MIME_CSV, true) { buildCsv() } },
                        onShare = { exportFile("فایل CSV", MIME_CSV, false) { buildCsv() } }
                    )
                }
            }
        }
        item("foot") {
            Text(
                "فایل‌ها ابتدا در حافظه موقت برنامه ساخته می‌شوند و فقط پس از انتخاب تو در پنجره سیستم، در همان محل (گوشی، کارت حافظه یا حافظه ابری) نوشته می‌شوند. هیچ فایلی بدون انتخاب تو جایی کپی نمی‌شود و اشتراک‌گذاری هم فقط از طریق پنجره انتخاب برنامه انجام می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun ExportAction(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    enabled: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, contentPadding = PaddingValues(12.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconBubble(icon = icon, tint = tint, size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPill(
                    modifier = Modifier.weight(1f),
                    selected = true,
                    tint = tint,
                    onClick = { if (enabled) onSave() }
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(ZamanIcons.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ذخیره در گوشی", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                GlassPill(
                    modifier = Modifier.weight(1f),
                    tint = tint,
                    onClick = { if (enabled) onShare() }
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(ZamanIcons.Upload, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("اشتراک‌گذاری", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun SecretField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val tokens = LocalGlassTokens.current
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (tokens.isDark) blendColors(Color(0xFF171925), Color.White, 0.07f) else blendColors(Color(0xFFFFFEFC), Color(0xFF151225), 0.06f)).padding(horizontal = 14.dp, vertical = 12.dp)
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

/**
 * پوشه موقت ساخت فایل‌ها. باید داخل ریشه‌ای باشد که FileProvider می‌شناسد
 * (res/xml/file_paths.xml → cache-path "exports")، وگرنه اشتراک‌گذاری با خطا متوقف می‌شود.
 */
private fun exportDir(context: Context): File {
    return File(context.cacheDir, "exports").apply { mkdirs() }
}

private fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

/**
 * باز کردن خروجی نوشتن برای یک سند SAF.
 * بعضی providerها (از جمله Files اندروید ۱۳) حالت «wt» را نمی‌پذیرند و بعضی دیگر فقط «rwt» را قبول دارند؛
 * حالت‌ها به ترتیب امتحان می‌شوند تا نوشتن روی حافظه گوشی، کارت حافظه و حافظه ابری تا حد امکان کار کند.
 */
private fun openWriteStream(resolver: android.content.ContentResolver, uri: Uri): java.io.OutputStream {
    var lastError: Throwable? = null
    for (mode in listOf("rwt", "wt", "w")) {
        try {
            val s = resolver.openOutputStream(uri, mode)
            if (s != null) return s
        } catch (t: Throwable) {
            lastError = t
        }
    }
    // آخرین تلاش بدون حالت صریح
    try {
        val s = resolver.openOutputStream(uri)
        if (s != null) return s
    } catch (t: Throwable) {
        lastError = t
    }
    throw (lastError ?: error("نوشتن فایل ممکن نشد"))
}

private fun writeBytesToDocument(resolver: android.content.ContentResolver, uri: Uri, bytes: ByteArray) {
    val out = openWriteStream(resolver, uri) ?: error("نوشتن فایل ممکن نشد")
    out.use { target ->
        target.write(bytes)
        runCatching { target.flush() }
    }
}

/** نوشتن یک فایل موقت داخل مقصد انتخاب‌شده کاربر (SAF). */
private fun writeFileToUri(context: Context, file: File, uri: Uri) {
    val resolver = context.contentResolver
    val out = openWriteStream(resolver, uri)
    out.use { target ->
        file.inputStream().use { source -> source.copyTo(target) }
        runCatching { target.flush() }
    }
}

private fun displayName(context: Context, uri: Uri, fallback: String = "backup.zdb"): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: fallback
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: fallback
}

/** نام نمایشی پوشه انتخاب‌شده SAF (بدون نیاز به دسترسی اضافه). */
private fun folderDisplayName(uri: Uri): String {
    runCatching {
        val decoded = Uri.decode(DocumentsContract.getTreeDocumentId(uri))
        val last = decoded.substringAfterLast('/').substringAfterLast(':')
        if (last.isNotBlank()) return last
        if (decoded.isNotBlank()) return decoded
    }
    runCatching {
        val segment = uri.lastPathSegment
        if (!segment.isNullOrBlank()) {
            val decoded = Uri.decode(segment)
            val last = decoded.substringAfterLast('/').substringAfterLast(':')
            return last.ifBlank { decoded }
        }
    }
    return "پوشه انتخاب‌شده"
}

private fun shareFile(context: Context, file: File, mime: String): Result<Unit> = runCatching {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, file.name)
        clipData = android.content.ClipData.newUri(context.contentResolver, file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(send, "اشتراک یا ذخیره فایل").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
private fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsStateWithLifecycleCompat() = this.collectAsStateWithLifecycle()
