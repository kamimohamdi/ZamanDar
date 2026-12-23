package ir.zamandar.feature.composer

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.OpenableColumns
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import ir.zamandar.core.designsystem.component.GlassCard
import ir.zamandar.core.designsystem.component.GlassIconButton
import ir.zamandar.core.designsystem.component.GlassPill
import ir.zamandar.core.designsystem.component.IconBubble
import ir.zamandar.core.designsystem.component.ZamanIcons
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.blendColors
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import ir.zamandar.core.domain.format.Formatters
import ir.zamandar.core.domain.model.Attachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

/* --------------------------- ذخیره‌سازی پیوست --------------------------- */

/** پوشه اختصاصی پیوست‌ها در فضای برنامه (بدون نیاز به مجوز حافظه) */
private fun attachmentsDir(context: Context): File = File(context.filesDir, "attachments").also { it.mkdirs() }

/** پسوند فایل را از نام یا نوع MIME حدس می‌زند */
private fun guessExtension(displayName: String?, mime: String?): String {
    val fromName = displayName?.substringAfterLast('.', "")?.trim()?.lowercase().orEmpty()
    if (fromName.length in 1..6 && fromName.all { it.isLetterOrDigit() }) return fromName
    return when {
        mime == null -> "bin"
        mime.startsWith("image/") -> mime.removePrefix("image/").substringBefore('+').ifBlank { "jpg" }
        mime.startsWith("video/") -> mime.removePrefix("video/").substringBefore('+').ifBlank { "mp4" }
        mime.startsWith("audio/") -> mime.removePrefix("audio/").substringBefore('+').ifBlank { "m4a" }
        mime.contains("pdf") -> "pdf"
        mime.startsWith("text/") -> "txt"
        else -> "bin"
    }
}

/** نوع پیوست برای نمایش و پخش */
private fun kindOf(mime: String): String = when {
    mime.startsWith("image/") -> "image"
    mime.startsWith("video/") -> "video"
    mime.startsWith("audio/") -> "voice"
    else -> "file"
}

/**
 * فایل انتخاب‌شده از گالری/فایل‌منیجر را در حافظه برنامه کپی می‌کند و مدل پیوست می‌سازد.
 * ورودی از ContentResolver خوانده می‌شود، بنابراین پیوند فایل پایدار می‌ماند و به عمر
 * Uri سیستم یا مجوز دسترسی به حافظه وابسته نیست.
 */
fun importToAppStorage(context: Context, uri: Uri): Attachment? {
    var displayName: String? = null
    return runCatching {
        val resolver = context.contentResolver
        var mime: String? = resolver.getType(uri)
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) displayName = c.getString(nameIndex)
                }
            }
        }
        if (mime.isNullOrBlank()) mime = "application/octet-stream"
        val ext = guessExtension(displayName, mime)
        val target = File(attachmentsDir(context), "att_${UUID.randomUUID().toString().take(12)}.$ext")
        resolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
        } ?: return null
        val name = displayName?.takeIf { it.isNotBlank() } ?: target.name
        Attachment(name = name, storedPath = target.absolutePath, mime = mime ?: "application/octet-stream", kind = kindOf(mime ?: ""))
    }.getOrNull()
}

/** بندانگشتی سبک برای عکس‌ها؛ در صورت خطا null برمی‌گردد */
private fun decodeThumbnail(path: String, maxPx: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxPx && bounds.outHeight / (sample * 2) >= maxPx) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

/** رمزگشایی نسخهٔ نمایشی عکس با کاهش مقیاس تا ضلع بزرگ‌تر از [maxPx] بیشتر نشود (برای پیش‌نمایش تمام‌صفحه) */
private fun decodeForPreview(path: String, maxPx: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (longest / (sample * 2) >= maxPx) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

/** حجم خوانا برای نمایش کنار نام فایل */
private fun readableSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes < 1024 -> "$bytes بایت"
    bytes < 1024 * 1024 -> "${bytes / 1024} کیلوبایت"
    else -> String.format(Locale.US, "%.1f", bytes / (1024.0 * 1024.0)) + " مگابایت"
}

private fun kindLabel(kind: String): String = when (kind) {
    "image" -> "عکس"
    "video" -> "ویدیو"
    "voice" -> "ویس"
    else -> "فایل"
}

/* ------------------------------ ضبط صدا ------------------------------ */

/** ضبط صدای ساده با MediaRecorder در قالب m4a/AAC */
class VoiceRecorder {
    private var recorder: MediaRecorder? = null
    var outputPath: String? = null
        private set

    val isRecording: Boolean get() = recorder != null

    /** شروع ضبط؛ مسیر فایل خروجی را برمی‌گرداند */
    @Suppress("DEPRECATION")
    fun start(dir: File): Result<String> {
        outputPath?.let { if (recorder != null) return Result.success(it) }
        dir.mkdirs()
        val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
        var created: MediaRecorder? = null
        return runCatching {
            // سازنده Context دار از API 31 اضافه شده؛ برای minSdk 26 از سازنده بدون آرگومان استفاده می‌شود
            val r = MediaRecorder()
            created = r
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            outputPath = file.absolutePath
            file.absolutePath
        }.onFailure {
            runCatching { created?.release() }
            recorder = null
            outputPath = null
            runCatching { file.delete() }
        }
    }

    /** توقف ضبط؛ مسیر فایل سالم را برمی‌گرداند (null یعنی چیزی ضبط نشده بود) */
    fun stop(): Result<String?> {
        val r = recorder ?: return Result.success(null)
        recorder = null
        val path = outputPath
        outputPath = null
        var failed = false
        runCatching { r.stop() }.onFailure { failed = true }
        runCatching { r.release() }
        if (failed) {
            path?.let { runCatching { File(it).delete() } }
            return Result.failure(IllegalStateException("recorder stop failed"))
        }
        return Result.success(path)
    }

    /** رهاسازی بدون ذخیره؛ برای بستن شیت در میانه ضبط */
    fun release() {
        val r = recorder ?: return
        recorder = null
        runCatching { r.stop() }
        runCatching { r.release() }
        outputPath?.let { runCatching { File(it).delete() } }
        outputPath = null
    }
}

/* ----------------------------- پخش صدا ----------------------------- */

/** پخش‌کننده تک‌فایلی برای پیوست‌های صوتی */
class VoicePlayer {
    private var player: MediaPlayer? = null

    val isPlaying: Boolean get() = player != null

    /** شروع پخش؛ true یعنی پخش آغاز شد */
    fun play(path: String): Boolean {
        release()
        return runCatching {
            val p = MediaPlayer()
            p.setDataSource(path)
            p.setOnCompletionListener { release() }
            p.setOnErrorListener { _, _, _ -> release(); true }
            p.prepare()
            p.start()
            player = p
            true
        }.getOrDefault(false)
    }

    fun release() {
        val p = player ?: return
        player = null
        runCatching { p.stop() }
        runCatching { p.release() }
    }
}

/* --------------------------- نمایش و باز کردن پیوست --------------------------- */

/**
 * پیوست را با اجازه موقت خواندن از طریق FileProvider به برنامه مناسب گوشی می‌سپارد.
 * هرگز استثنا پرتاب نمی‌کند؛ null یعنی با موفقیت به برنامه بیرونی سپرده شد و در غیر این صورت
 * متن خطای مناسب برای نمایش به کاربر برمی‌گردد. در گاوصندوق هم از همین تابع استفاده می‌شود.
 */
fun openAttachmentExternally(context: Context, attachment: Attachment): String? = openFailureMessage(tryOpenAttachmentExternally(context, attachment))

/** نتیجه تلاش برای باز کردن پیوست با برنامه بیرونی */
private sealed interface OpenAttachmentResult {
    object Opened : OpenAttachmentResult
    object Missing : OpenAttachmentResult
    object NoApp : OpenAttachmentResult
    object Failed : OpenAttachmentResult
}

private fun tryOpenAttachmentExternally(context: Context, attachment: Attachment): OpenAttachmentResult {
    val file = File(attachment.storedPath)
    if (!file.exists()) return OpenAttachmentResult.Missing
    val mime = attachment.mime.ifBlank { "application/octet-stream" }
    return try {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            clipData = ClipData.newRawUri(attachment.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(view, "باز کردن «${attachment.name}»").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        OpenAttachmentResult.Opened
    } catch (_: android.content.ActivityNotFoundException) {
        OpenAttachmentResult.NoApp
    } catch (_: Throwable) {
        OpenAttachmentResult.Failed
    }
}

private fun openFailureMessage(result: OpenAttachmentResult): String? = when (result) {
    OpenAttachmentResult.Opened -> null
    OpenAttachmentResult.Missing -> "فایل این پیوست روی حافظه پیدا نشد؛ شاید حذف شده باشد."
    OpenAttachmentResult.NoApp -> "برنامه‌ای برای باز کردن این نوع فایل روی گوشی نصب نیست."
    OpenAttachmentResult.Failed -> "باز کردن این پیوست ممکن نشد."
}

private sealed interface PhotoLoad {
    object Loading : PhotoLoad
    data class Ready(val bitmap: Bitmap) : PhotoLoad
    object Failed : PhotoLoad
}

/**
 * نمایشگر تمام‌صفحه پیوست؛ مشترک بین شیت زمان‌دار و گاوصندوق.
 * عکس: داخل خود برنامه با بزرگ‌نمایی دو انگشتی/دوبار ضربه و امکان باز کردن در گالری.
 * ویس: پخش داخلی. ویدیو و فایل: سپردن به برنامه‌های گوشی با پیام خطای شفاف.
 */
@Composable
fun AttachmentPreviewDialog(
    attachment: Attachment,
    persianDigits: Boolean = true,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val isImage = attachment.kind == "image" || attachment.mime.startsWith("image/")
    val isVideo = attachment.kind == "video" || attachment.mime.startsWith("video/")
    val isAudio = attachment.kind == "voice" || attachment.mime.startsWith("audio/")
    val sizeText = remember(attachment.storedPath) {
        readableSize(runCatching { File(attachment.storedPath).length() }.getOrDefault(0L))
    }

    val photo by produceState<PhotoLoad>(initialValue = PhotoLoad.Loading, key1 = attachment.storedPath, key2 = isImage) {
        value = if (!isImage) PhotoLoad.Loading else withContext(Dispatchers.IO) {
            val decoded = runCatching { decodeForPreview(attachment.storedPath, 1600) }.getOrNull()
            if (decoded != null) PhotoLoad.Ready(decoded) else PhotoLoad.Failed
        }
    }
    var scale by remember(attachment.storedPath) { mutableFloatStateOf(1f) }
    var offset by remember(attachment.storedPath) { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 5f)
        scale = next
        offset = if (next <= 1.001f) Offset.Zero else {
            val maxX = boxSize.width * (next - 1f) / 2f
            val maxY = boxSize.height * (next - 1f) / 2f
            Offset(
                (offset.x + panChange.x).coerceIn(-maxX, maxX),
                (offset.y + panChange.y).coerceIn(-maxY, maxY)
            )
        }
    }

    val player = remember { VoicePlayer() }
    var playing by remember(attachment.storedPath) { mutableStateOf(false) }
    var actionError by remember(attachment.storedPath) { mutableStateOf<String?>(null) }
    LaunchedEffect(playing) {
        while (playing) {
            delay(250)
            if (!player.isPlaying) playing = false
        }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF080A10))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(top = 22.dp, bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            attachment.name,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = buildList {
                            add(kindLabel(attachment.kind))
                            if (sizeText.isNotBlank()) add(Formatters.digits(sizeText, persianDigits))
                        }.joinToString(" · ")
                        Text(sub, color = blendColors(Color(0xFF080A10), Color.White, 0.72f), style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.width(10.dp))
                    GlassIconButton(onClick = onDismiss, tint = Color.White) {
                        Icon(Icons.Filled.Close, contentDescription = "بستن پیش‌نمایش", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))

                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    if (isImage) {
                        when (val state = photo) {
                            is PhotoLoad.Ready -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color.Black)
                                        .onSizeChanged { boxSize = it }
                                        .pointerInput(attachment.storedPath) {
                                            detectTapGestures(onDoubleTap = {
                                                if (scale > 1.05f) {
                                                    scale = 1f
                                                    offset = Offset.Zero
                                                } else {
                                                    scale = 2.5f
                                                }
                                            })
                                        }
                                        .transformable(state = transformState, lockRotationOnZoomPan = true),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = state.bitmap.asImageBitmap(),
                                        contentDescription = attachment.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            translationX = offset.x
                                            translationY = offset.y
                                        }
                                    )
                                }
                            }
                            PhotoLoad.Loading -> CircularProgressIndicator(color = readableTint(tokens.accent, tokens.isDark))
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconBubble(icon = ZamanIcons.Sparkle, tint = readableTint(tokens.accent, tokens.isDark), size = 84.dp, iconSize = 38.dp)
                                Spacer(Modifier.height(14.dp))
                                Text("این عکس باز نمی‌شود", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (File(attachment.storedPath).exists()) "شاید فایل آسیب دیده یا قالب آن پشتیبانی نمی‌شود." else "فایل این عکس روی حافظه پیدا نشد؛ شاید حذف شده باشد.",
                                    color = blendColors(Color(0xFF080A10), Color.White, 0.74f),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            IconBubble(
                                icon = when {
                                    isAudio -> Icons.Filled.PlayArrow
                                    isVideo -> ZamanIcons.Cloud
                                    else -> ZamanIcons.Paperclip
                                },
                                tint = readableTint(tokens.accent, tokens.isDark),
                                size = 92.dp,
                                iconSize = 42.dp
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                when {
                                    isAudio -> "پیام صوتی"
                                    isVideo -> "ویدیو"
                                    else -> "فایل پیوست"
                                },
                                color = blendColors(Color(0xFF080A10), Color.White, 0.74f),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                attachment.name,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (playing) {
                                Spacer(Modifier.height(12.dp))
                                Text("در حال پخش…", color = readableTint(tokens.accent, tokens.isDark), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (isImage && photo is PhotoLoad.Ready) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (scale > 1.05f) "بزرگ‌نمایی فعال است؛ با کشیدن جابه‌جا کن و برای برگشت دو بار بزن." else "برای بزرگ‌نمایی، دو انگشت را باز کن یا دو بار بزن.",
                        color = blendColors(Color(0xFF080A10), Color.White, 0.70f),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isAudio) {
                        PreviewActionButton(
                            text = if (playing) "توقف پخش" else "پخش ویس",
                            icon = if (playing) Icons.Filled.Close else Icons.Filled.PlayArrow,
                            primary = true,
                            onClick = {
                                actionError = null
                                if (playing) {
                                    player.release()
                                    playing = false
                                } else {
                                    playing = player.play(attachment.storedPath)
                                    if (!playing) actionError = "پخش این فایل صوتی ممکن نشد."
                                }
                            }
                        )
                    }
                    PreviewActionButton(
                        text = when {
                            isImage -> "باز کردن در گالری"
                            isVideo -> "پخش ویدیو"
                            isAudio -> "پخش با برنامهٔ دیگر"
                            else -> "باز کردن فایل"
                        },
                        icon = if (isImage) null else ZamanIcons.Cloud,
                        primary = !isAudio,
                        onClick = {
                            actionError = openAttachmentExternally(context, attachment)
                        }
                    )
                }
                actionError?.let { msg ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        msg,
                        color = Color(0xFFFF8A80),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewActionButton(text: String, icon: ImageVector?, primary: Boolean, onClick: () -> Unit) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(20.dp)
    val bg = if (primary) blendColors(tokens.accent, Color(0xFF5B8DEF), 0.22f) else blendColors(Color(0xFF202331), Color.White, 0.14f)
    Row(
        modifier = Modifier.clip(shape).background(bg).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/* -------------------------- تشخیص گفتار (زنده) -------------------------- */

/**
 * تبدیل گفتار به متن با موتور تشخیص گفتار گوشی.
 * توجه: SpeechRecognizer فقط صدای زنده میکروفون را می‌شنود و نمی‌تواند فایل ضبط‌شده را
 * به متن تبدیل کند؛ بنابراین این قابلیت «دیکته زنده» است.
 */
class SpeechListener(
    private val onText: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit
) : RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    var isListening: Boolean = false
        private set

    fun start(context: Context): Boolean {
        if (isListening) return true
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("موتور تشخیص گفتار روی این گوشی در دسترس نیست.")
            return false
        }
        val r = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (r == null) {
            onError("موتور تشخیص گفتار روی این گوشی در دسترس نیست.")
            return false
        }
        recognizer = r
        r.setRecognitionListener(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        return runCatching {
            r.startListening(intent)
            isListening = true
            onListeningChanged(true)
            true
        }.getOrElse {
            destroy()
            onError("شروع تشخیص گفتار ممکن نشد.")
            false
        }
    }

    fun stop() {
        if (!isListening) return
        runCatching { recognizer?.stopListening() }
        isListening = false
        onListeningChanged(false)
    }

    fun destroy() {
        isListening = false
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
        onListeningChanged(false)
    }

    private fun finish() {
        isListening = false
        onListeningChanged(false)
    }

    private fun errorText(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "چیزی شنیده نشد؛ دوباره امتحان کن."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "اجازه میکروفون داده نشده است."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "موتور تشخیص گفتار به اینترنت نیاز دارد و شبکه در دسترس نیست."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "موتور تشخیص گفتار مشغول است؛ چند لحظه بعد دوباره امتحان کن."
        SpeechRecognizer.ERROR_CLIENT -> "درخواست تشخیص گفتار نامعتبر بود."
        SpeechRecognizer.ERROR_SERVER -> "خطای سرور تشخیص گفتار."
        SpeechRecognizer.ERROR_AUDIO -> "خطای ضبط صدا."
        12 -> "زبان فارسی روی موتور تشخیص گفتار نصب نیست." // ERROR_LANGUAGE_NOT_SUPPORTED (API 33)
        13 -> "زبان فارسی روی موتور تشخیص گفتار در دسترس نیست." // ERROR_LANGUAGE_UNAVAILABLE (API 33)
        else -> "تشخیص گفتار ناموفق بود."
    }

    private fun bestResult(results: Bundle?): String =
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onError(error: Int) {
        finish()
        onError(errorText(error))
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    override fun onResults(results: Bundle?) {
        finish()
        val text = bestResult(results)
        if (text.isNotBlank()) onText(text) else onError("چیزی شنیده نشد؛ دوباره امتحان کن.")
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val text = bestResult(partialResults)
        if (text.isNotBlank()) onText(text)
    }
}

/* --------------------------- ویرایشگر پیوست --------------------------- */

/**
 * ویرایشگر پیوست‌ها: عکس، ویدیو، فایل، ضبط ویس و پخش آن، و دیکته زنده به متن.
 * همه فایل‌ها در حافظه اختصاصی برنامه کپی می‌شوند تا پیوندشان پایدار بماند.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttachmentsEditor(
    state: ComposerState,
    onChange: (ComposerState) -> Unit,
    persianDigits: Boolean
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val scope = rememberCoroutineScope()
    val latestState by rememberUpdatedState(state)
    val latestOnChange by rememberUpdatedState(onChange)

    var message by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Attachment?>(null) }

    val recorder = remember { VoiceRecorder() }
    val player = remember { VoicePlayer() }
    var recording by remember { mutableStateOf(false) }
    var recordingSince by remember { mutableStateOf(0L) }
    var elapsedSeconds by remember { mutableStateOf(0L) }
    var playingPath by remember { mutableStateOf<String?>(null) }

    val speechHolder = remember { arrayOfNulls<SpeechListener>(1) }
    var listening by remember { mutableStateOf(false) }
    var speechBase by remember { mutableStateOf("") }

    fun addAttachment(attachment: Attachment) {
        val current = latestState
        val next = current.attachments + attachment
        latestOnChange(
            current.copy(
                attachments = next,
                sections = current.sections.copy(attachments = true)
            )
        )
    }

    fun importUri(uri: Uri) {
        importing = true
        message = null
        scope.launch {
            val attachment = withContext(Dispatchers.IO) { importToAppStorage(context, uri) }
            importing = false
            if (attachment == null) message = "خواندن فایل انتخابی ممکن نشد." else addAttachment(attachment)
        }
    }

    fun startRecording() {
        message = null
        try {
            val result = recorder.start(attachmentsDir(context))
            result.onSuccess {
                recording = true
                recordingSince = SystemClock.elapsedRealtime()
                elapsedSeconds = 0
            }.onFailure { message = "شروع ضبط صدا ممکن نشد. میکروفون در اختیار برنامه دیگری است؟" }
        } catch (t: Throwable) {
            message = "شروع ضبط صدا ممکن نشد. میکروفون در اختیار برنامه دیگری است؟"
        }
    }

    fun stopRecording() {
        try {
            val result = recorder.stop()
            result.onSuccess { path ->
                recording = false
                if (path == null) {
                    message = "چیزی ضبط نشد."
                } else {
                    val now = java.time.Instant.ofEpochMilli(System.currentTimeMillis()).atZone(java.time.ZoneId.systemDefault())
                    val label = Formatters.formatTime(now.hour, now.minute, true, persianDigits)
                    addAttachment(
                        Attachment(
                            name = "ویس $label",
                            storedPath = path,
                            mime = "audio/mp4",
                            kind = "voice"
                        )
                    )
                }
            }.onFailure {
                recording = false
                message = "ذخیره ضبط ممکن نشد؛ دوباره امتحان کن."
            }
        } catch (t: Throwable) {
            recording = false
            message = "ذخیره ضبط ممکن نشد؛ دوباره امتحان کن."
        }
    }

    fun startDictation() {
        message = null
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            message = "موتور تشخیص گفتار روی این گوشی در دسترس نیست."
            return
        }
        speechBase = latestState.richText
        val listener = SpeechListener(
            onText = { text ->
                val base = speechBase
                val joined = if (base.isBlank()) text else base.trimEnd() + " " + text
                val current = latestState
                latestOnChange(current.copy(richText = joined, sections = current.sections.copy(richText = true)))
            },
            onError = { err -> message = err },
            onListeningChanged = { listening = it }
        )
        speechHolder[0] = listener
        if (listener.start(context)) listening = true else message = message ?: "شروع تشخیص گفتار ممکن نشد."
    }

    fun stopDictation() {
        speechHolder[0]?.stop()
        speechHolder[0]?.destroy()
        speechHolder[0] = null
        listening = false
    }

    // OpenDocument با مجوز موقت خواندن URI کار می‌کند (برخلاف GetContent که در برخی گوشی‌ها
    // پس از بازگشت از انتخابگر مجوز را قطع می‌کند و کپی فایل شکست می‌خورد).
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri(uri)
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri(uri)
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri(uri)
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else message = "برای ضبط ویس اجازه میکروفون لازم است."
    }

    val speechPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startDictation() else message = "برای تبدیل گفتار به متن اجازه میکروفون لازم است."
    }

    // شمارنده زمان ضبط
    LaunchedEffect(recording) {
        if (!recording) return@LaunchedEffect
        while (true) {
            elapsedSeconds = (SystemClock.elapsedRealtime() - recordingSince) / 1000
            delay(500)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.release()
            player.release()
            speechHolder[0]?.destroy()
            speechHolder[0] = null
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            "پیوست‌ها",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        if (state.attachments.isEmpty()) {
            Text(
                "هنوز پیوستی اضافه نشده است. عکس، ویدیو، فایل یا ویس اضافه کن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        } else {
            Text(
                "برای دیدن یا باز کردن پیوست، روی آن بزن.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.attachments.forEach { attachment ->
                    AttachmentRow(
                        attachment = attachment,
                        persianDigits = persianDigits,
                        playing = playingPath == attachment.storedPath,
                        onOpen = { preview = attachment },
                        onTogglePlay = {
                            val path = attachment.storedPath
                            if (playingPath == path) {
                                player.release()
                                playingPath = null
                            } else if (player.play(path)) {
                                playingPath = path
                                message = null
                            } else {
                                playingPath = null
                                message = "پخش این فایل ممکن نشد."
                            }
                        },
                        onRemove = {
                            if (playingPath == attachment.storedPath) {
                                player.release()
                                playingPath = null
                            }
                            val current = latestState
                            latestOnChange(
                                current.copy(
                                    attachments = current.attachments - attachment,
                                    sections = current.sections.copy(attachments = (current.attachments - attachment).isNotEmpty())
                                )
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MediaPill("افزودن عکس", ZamanIcons.Sparkle, readableTint(tokens.accent, tokens.isDark)) { pickImage.launch(arrayOf("image/*")) }
            MediaPill("افزودن ویدیو", Icons.Filled.PlayArrow, readableTint(tokens.accent, tokens.isDark)) { pickVideo.launch(arrayOf("video/*")) }
            MediaPill("افزودن فایل", ZamanIcons.Paperclip, readableTint(tokens.accent, tokens.isDark)) { pickFile.launch(arrayOf("*/*")) }

            if (recording) {
                MediaPill("توقف ضبط", Icons.Filled.Close, MaterialTheme.colorScheme.error) { stopRecording() }
            } else {
                MediaPill("ضبط ویس", ZamanIcons.Clock, readableTint(tokens.accent, tokens.isDark)) {
                    if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startRecording()
                    } else {
                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }

            if (listening) {
                MediaPill("پایان دیکته", Icons.Filled.Close, MaterialTheme.colorScheme.error) { stopDictation() }
            } else {
                MediaPill("تبدیل گفتار به متن", ZamanIcons.Translate, readableTint(tokens.accent, tokens.isDark)) {
                    if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startDictation()
                    } else {
                        speechPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        }

        if (recording) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
                Spacer(Modifier.width(6.dp))
                Text(
                    "در حال ضبط… " + Formatters.digits("%02d:%02d".format(elapsedSeconds / 60, elapsedSeconds % 60), persianDigits),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (listening) {
            Spacer(Modifier.height(8.dp))
            Text(
                "در حال گوش دادن… دوباره ضربه بزن تا تمام شود.",
                style = MaterialTheme.typography.labelMedium,
                color = readableTint(tokens.accent, tokens.isDark),
                fontWeight = FontWeight.SemiBold
            )
        }
        if (importing) {
            Spacer(Modifier.height(8.dp))
            Text("در حال افزودن پیوست…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        message?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "ضبط ویس به‌صورت فایل صوتی به زمان‌دار پیوست می‌شود. «تبدیل گفتار به متن» به‌صورت زنده و با موتور تشخیص گفتار گوشی انجام می‌شود، فایل ضبط‌شده را به متن تبدیل نمی‌کند و ممکن است به اینترنت نیاز داشته باشد.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    preview?.let { attachment ->
        AttachmentPreviewDialog(attachment = attachment, persianDigits = persianDigits, onDismiss = { preview = null })
    }
}

@Composable
private fun MediaPill(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    GlassPill(onClick = onClick, tint = tint, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun AttachmentRow(
    attachment: Attachment,
    persianDigits: Boolean,
    playing: Boolean,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onRemove: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val isAudio = attachment.kind == "voice" || attachment.mime.startsWith("audio/")
    val sizeText = remember(attachment.storedPath) {
        readableSize(runCatching { File(attachment.storedPath).length() }.getOrDefault(0L))
    }
    GlassCard(onClick = onOpen, cornerRadius = 16.dp, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (attachment.kind == "image") {
                val thumb by produceState<Bitmap?>(initialValue = null, key1 = attachment.storedPath) {
                    value = withContext(Dispatchers.IO) { decodeThumbnail(attachment.storedPath, 160) }
                }
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = attachment.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    IconBubble(icon = ZamanIcons.Sparkle, tint = readableTint(tokens.accent, tokens.isDark), size = 38.dp, iconSize = 18.dp)
                }
            } else {
                IconBubble(
                    icon = if (isAudio || attachment.kind == "video") Icons.Filled.PlayArrow else ZamanIcons.Paperclip,
                    tint = readableTint(tokens.accent, tokens.isDark),
                    size = 38.dp,
                    iconSize = 18.dp
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    attachment.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = buildList {
                    add(kindLabel(attachment.kind))
                    if (sizeText.isNotBlank()) add(Formatters.digits(sizeText, persianDigits))
                }.joinToString(" · ")
                Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            if (isAudio) {
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(tintedSurface(tokens.accent, tokens.isDark, 1.8f)).clickable(onClick = onTogglePlay),
                    contentAlignment = Alignment.Center
                ) {
                    if (playing) {
                        Icon(Icons.Filled.Close, contentDescription = "توقف پخش", tint = readableTint(tokens.accent, tokens.isDark), modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "پخش ویس", tint = readableTint(tokens.accent, tokens.isDark), modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف پیوست", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}
