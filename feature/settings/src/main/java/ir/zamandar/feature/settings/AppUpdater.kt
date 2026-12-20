package ir.zamandar.feature.settings

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * به‌روزرسان داخلی زمان‌دار.
 *
 * جریان کار: بررسی انتشار عمومی گیت‌هاب → دانلود APK با DownloadManager در پوشه اختصاصی برنامه →
 * بررسی اندازه و اثر انگشت SHA-256 فایل در برابر فایل رسمی انتشار، سپس بررسی امضا و نسخه →
 * باز کردن نصب‌کننده بسته اندروید با FileProvider.
 * اگر کاربر اجازه «نصب برنامه‌های ناشناس» را نداده باشد، ابتدا به صفحه تنظیمات همان مجوز هدایت می‌شود.
 */
object AppUpdater {
    /** مخزن عمومی برنامه؛ در تنظیمات به‌عنوان منبع به‌روزرسانی نمایش داده می‌شود. */
    const val REPO_URL = "https://github.com/kamimohamdi/ZamanDar"
    const val RELEASES_URL = "$REPO_URL/releases"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/kamimohamdi/ZamanDar/releases/latest"

    /** اثر انگشت SHA-256 کلید دیباگ اندروید که نسخه آزمایشی ۱.۰.۰ با آن امضا شده بود. */
    const val LEGACY_DEBUG_SHA256 = "94c9150259e718cb2674a622a534994f0511a49781598548638e30f7c82fd7a8"

    private const val PREFS = "zamandar_updater"
    private const val KEY_ID = "download_id"
    private const val KEY_VERSION = "download_version"
    private const val KEY_URL = "download_url"
    private const val KEY_SHA256 = "download_sha256"
    private const val KEY_SIZE = "download_size"
    private const val APK_FILE_NAME = "ZamanDar-update.apk"
    private const val APK_MIME = "application/vnd.android.package-archive"

    /**
     * اطلاعات آخرین انتشار. apkSha256 همان فیلد digest رسمی asset در گیت‌هاب است (۶۴ رقم هگز)
     * و apkSize اندازه رسمی فایل به بایت؛ هر دو برای تشخیص دانلود ناقص/خراب پس از پایان دانلود به کار می‌روند.
     */
    data class ReleaseInfo(
        val version: String,
        val apkUrl: String?,
        val notes: String,
        val htmlUrl: String,
        val apkSha256: String? = null,
        val apkSize: Long? = null,
    )

    /** نوع مشکل: RETRY یعنی دانلود دوباره ممکن است حلش کند؛ SIGNATURE یعنی مشکل امضا/نسخه و دانلود مجدد فایده ندارد. */
    enum class ProblemKind { RETRY, SIGNATURE }

    /** وضعیت دانلود به‌روزرسانی؛ از روی DownloadManager و فایل واقعی روی حافظه گزارش می‌شود. */
    sealed class UpdateDownload {
        object None : UpdateDownload()
        data class Running(val version: String, val percent: Int?) : UpdateDownload()
        /** hashVerified یعنی فایل دریافتی با اثر انگشت SHA-256 انتشار رسمی هم‌خوان بوده است. */
        data class Ready(val version: String, val hashVerified: Boolean = false) : UpdateDownload()
        data class Problem(val version: String?, val message: String, val kind: ProblemKind = ProblemKind.RETRY) : UpdateDownload()
    }

    /** فایل APK دانلودشده در پوشه اختصاصی برنامه (هم‌خوان با external-files-path در file_paths.xml). */
    fun apkFile(context: Context): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "updates").apply { mkdirs() }
        return File(dir, APK_FILE_NAME)
    }

    /** مقایسه نسخه‌های semver به‌صورت عددی؛ true یعنی candidate تازه‌تر از current است. */
    fun isNewerVersion(candidate: String, current: String): Boolean = UpdateIntegrity.isNewerVersion(candidate, current)

    /**
     * آخرین انتشار عمومی مخزن را می‌خواند. خروجی موفق با مقدار null یعنی هنوز انتشاری منتشر نشده.
     * asset ترجیحی، APK اصلی است (نام بدون legacy/debug)؛ اگر فقط یک APK باشد همان انتخاب می‌شود.
     */
    fun fetchLatestRelease(): Result<ReleaseInfo?> = runCatching {
        val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 10000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "ZamanDar-App")
        }
        try {
            val code = conn.responseCode
            if (code == 404) return@runCatching null
            if (code != 200) throw IOException("پاسخ سرور گیت‌هاب: " + code)
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = org.json.JSONObject(body)
            val tag = json.optString("tag_name", "").trim().removePrefix("v").removePrefix("V")
            if (tag.isBlank()) return@runCatching null
            val notes = json.optString("body", "")
            val html = json.optString("html_url", RELEASES_URL).ifBlank { RELEASES_URL }
            val assets = json.optJSONArray("assets")
            val candidates = ArrayList<ReleaseInfo>()
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name: String = a.optString("name", "")
                    val downloadUrl: String = a.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                        val sha = UpdateIntegrity.normalizeSha256(a.optString("digest", ""))
                        val size = a.optLong("size", -1L).takeIf { it > 0L }
                        candidates.add(ReleaseInfo(tag, downloadUrl, notes, html, sha, size))
                    }
                }
            }
            candidates.firstOrNull { c ->
                val name = c.apkUrl.orEmpty().substringAfterLast('/')
                !name.contains("legacy", ignoreCase = true) && !name.contains("debug", ignoreCase = true)
            } ?: candidates.firstOrNull() ?: ReleaseInfo(tag, null, notes, html)
        } finally {
            conn.disconnect()
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** نسخه‌ای که دانلود آن شروع شده (حتی اگر برنامه بسته و باز شده باشد). */
    fun pendingVersion(context: Context): String? {
        val p = prefs(context)
        return if (p.getLong(KEY_ID, -1L) > 0L) p.getString(KEY_VERSION, null) else null
    }

    /** آدرس دانلودی که قبلاً شروع شده (برای تلاش دوباره حتی پس از بستن برنامه). */
    fun pendingUrl(context: Context): String? {
        val p = prefs(context)
        return if (p.getLong(KEY_ID, -1L) > 0L) p.getString(KEY_URL, null) else null
    }

    /** اثر انگشت SHA-256 رسمی برای دانلودی که قبلاً شروع شده (۶۴ رقم هگز کوچک یا null). */
    fun pendingSha256(context: Context): String? {
        val p = prefs(context)
        return if (p.getLong(KEY_ID, -1L) > 0L) UpdateIntegrity.normalizeSha256(p.getString(KEY_SHA256, null)) else null
    }

    /** اندازه رسمی فایل برای دانلودی که قبلاً شروع شده (بایت) یا null. */
    fun pendingSize(context: Context): Long? {
        val p = prefs(context)
        if (p.getLong(KEY_ID, -1L) <= 0L) return null
        val size = p.getLong(KEY_SIZE, -1L)
        return size.takeIf { it > 0L }
    }

    private fun clearDownload(context: Context) {
        val p = prefs(context)
        val id = p.getLong(KEY_ID, -1L)
        if (id > 0L) runCatching { (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(id) }
        p.edit().clear().apply()
        runCatching { apkFile(context).delete() }
        cachedKey = null
        cachedResult = null
    }

    /** لغو دانلود جاری و پاک کردن فایل نیمه‌کاره. */
    fun cancelDownload(context: Context) = clearDownload(context)

    /**
     * شروع دانلود APK با DownloadManager. در صورت خطا در صف‌گذاری، IOException پرتاب می‌شود.
     * دانلود در پوشه دانلودهای اختصاصی برنامه ذخیره می‌شود تا FileProvider بتواند آن را با نصب‌کننده به اشتراک بگذارد.
     */
    @Throws(IOException::class)
    fun startDownload(context: Context, version: String, apkUrl: String, expectedSha256: String? = null, expectedSize: Long? = null) {
        // بدون اثر انگشت رسمی، سلامت فایل قابل تأیید نیست؛ دانلود بدون آن شروع نمی‌شود.
        val expectedSha = UpdateIntegrity.normalizeSha256(expectedSha256)
            ?: throw IOException("اطلاعات صحت‌سنجی (SHA-256) این انتشار در دسترس نیست؛ فایل را از صفحه رسمی گیت‌هاب دانلود کن.")
        clearDownload(context)
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(apkUrl))
            .setTitle("به‌روزرسانی زمان‌دار")
            .setDescription("در حال دریافت نسخه " + version)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setMimeType(APK_MIME)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, APK_FILE_NAME)
        val id = try {
            dm.enqueue(request)
        } catch (e: Exception) {
            throw IOException(e.message ?: "شروع دانلود ممکن نشد", e)
        }
        if (id <= 0L) throw IOException("شروع دانلود ممکن نشد")
        prefs(context).edit()
            .putLong(KEY_ID, id)
            .putString(KEY_VERSION, version)
            .putString(KEY_URL, apkUrl)
            .putString(KEY_SHA256, expectedSha)
            .putLong(KEY_SIZE, expectedSize ?: -1L)
            .apply()
        cachedKey = null
        cachedResult = null
    }

    private fun failureMessage(reason: Int): String = when (reason) {
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "حافظه گوشی برای ذخیره فایل نصب کافی نیست؛ کمی حافظه خالی کن و دوباره تلاش کن."
        DownloadManager.ERROR_DEVICE_NOT_FOUND -> "حافظه ذخیره‌سازی پیدا نشد؛ دوباره تلاش کن."
        DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "سرور گیت‌هاب فایل را نداد (احتمالاً موقت است)؛ اتصال اینترنت را بررسی کن و دوباره تلاش کن."
        DownloadManager.ERROR_HTTP_DATA_ERROR -> "دریافت فایل از سرور وسط راه قطع شد؛ اتصال اینترنت را بررسی کن و دوباره تلاش کن."
        DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "فایل قبلی هنوز پاک نشده؛ یک لحظه بعد دوباره تلاش کن."
        DownloadManager.ERROR_CANNOT_RESUME -> "دانلود قبلی از سر گرفته نشد؛ دوباره تلاش کن."
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "سرور گیت‌هاب مسیر دانلود را بیش از حد تغییر داد؛ کمی بعد یا با اتصال اینترنت دیگر دوباره تلاش کن."
        DownloadManager.ERROR_UNKNOWN -> "دانلود ناموفق بود (خطای نامشخص DownloadManager)؛ دوباره تلاش کن و اگر تکرار شد از صفحه رسمی گیت‌هاب با مرورگر دانلود کن."
        else -> "دانلود ناموفق بود (کد " + reason + ")؛ اتصال اینترنت را بررسی کن و دوباره تلاش کن."
    }

    @Volatile private var cachedKey: String? = null
    @Volatile private var cachedResult: UpdateDownload? = null

    /**
     * وضعیت فعلی به‌روزرسانی را برمی‌گرداند. اگر فایل دانلود شده باشد، پیش از اعلام آمادگی،
     * بسته بودن، نام بسته، تازه‌تر بودن نسخه و هم‌امضا بودن با برنامه نصب‌شده بررسی می‌شود.
     */
    fun downloadStatus(context: Context, currentVersion: String): UpdateDownload {
        val p = prefs(context)
        val id = p.getLong(KEY_ID, -1L)
        val version = p.getString(KEY_VERSION, null)
        if (id <= 0L || version.isNullOrBlank()) return UpdateDownload.None
        // دانلودهایی که با نسخه قبلی برنامه (بدون بررسی SHA-256) شروع شده‌اند قابل تأیید نیستند؛ باید دوباره دانلود شوند.
        val expectedSha = UpdateIntegrity.normalizeSha256(p.getString(KEY_SHA256, null))
        if (expectedSha == null) {
            clearDownload(context)
            return UpdateDownload.None
        }
        val expectedSize = p.getLong(KEY_SIZE, -1L).takeIf { it > 0L }
        // فایل مربوط به نسخه‌ای است که دیگر جدیدتر نیست (مثلاً برنامه به‌روز شده)؛ پاک‌سازی شود.
        if (!isNewerVersion(version, currentVersion)) {
            clearDownload(context)
            return UpdateDownload.None
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor = try { dm.query(DownloadManager.Query().setFilterById(id)) } catch (e: Exception) { null }
        if (cursor == null) return UpdateDownload.Problem(version, "وضعیت دانلود از سیستم قابل خواندن نیست؛ یک لحظه بعد دوباره تلاش کن و اگر باز هم تکرار شد برنامه را ببند و باز کن.")
        try {
            if (!cursor.moveToFirst()) {
                clearDownload(context)
                return UpdateDownload.None
            }
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val file = apkFile(context)
                    if (!file.isFile || file.length() == 0L) UpdateDownload.Problem(version, "فایل دانلودشده پیدا نشد یا خالی است؛ دوباره تلاش کن.")
                    else verifyDownloadedApk(context, file, version, currentVersion, expectedSha, expectedSize)
                }
                DownloadManager.STATUS_FAILED -> {
                    val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    UpdateDownload.Problem(version, failureMessage(reason))
                }
                else -> {
                    val soFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val percent = if (total > 0L && soFar >= 0L) ((soFar * 100L) / total).toInt().coerceIn(0, 99) else null
                    UpdateDownload.Running(version, percent)
                }
            }
        } finally {
            cursor.close()
        }
    }

    private fun verifyDownloadedApk(
        context: Context,
        file: File,
        version: String,
        currentVersion: String,
        expectedSha: String,
        expectedSize: Long?,
    ): UpdateDownload {
        val key = file.absolutePath + ":" + file.length() + ":" + file.lastModified() + ":" + version + ":" + currentVersion + ":" + expectedSha + ":" + (expectedSize ?: -1L)
        if (cachedKey == key) cachedResult?.let { return it }
        val result = computeVerify(context, file, version, currentVersion, expectedSha, expectedSize)
        cachedKey = key
        cachedResult = result
        return result
    }

    private fun computeVerify(
        context: Context,
        file: File,
        version: String,
        currentVersion: String,
        expectedSha: String,
        expectedSize: Long?,
    ): UpdateDownload {
        // ۱) اندازه واقعی فایل باید با اندازه رسمی asset در گیت‌هاب یکی باشد.
        if (expectedSize != null && file.length() != expectedSize) {
            return UpdateDownload.Problem(
                version,
                "فایل دانلودشده کامل نیست؛ حجم آن (" + formatMegabytes(file.length()) + " مگابایت) با فایل رسمی گیت‌هاب (" + formatMegabytes(expectedSize) + " مگابایت) نمی‌خواند. فایل ناقص قابل نصب نیست؛ دوباره دانلودش کن.",
            )
        }
        // ۲) اثر انگشت SHA-256 کل فایل روی گوشی باید دقیقاً با digest رسمی انتشار یکی باشد.
        val actualSha = try { UpdateIntegrity.sha256Hex(file) } catch (e: Exception) { null }
            ?: return UpdateDownload.Problem(version, "خواندن فایل دانلودشده ممکن نشد؛ حافظه را بررسی کن و دوباره دانلود کن.")
        if (actualSha != expectedSha) {
            return UpdateDownload.Problem(
                version,
                "فایل دانلودشده با فایل رسمی گیت‌هاب یکسان نیست (اثر انگشت SHA-256 آن نمی‌خواند)؛ احتمالاً دانلود ناقص یا خراب بوده. دوباره دانلودش کن؛ اگر باز هم تکرار شد از صفحه انتشارها با مرورگر دانلود کن.",
            )
        }
        // ۳) حالا که سلامت فایل تأیید شد، بسته بودن، امضا و نسخه هم بررسی می‌شود.
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val parsed: PackageInfo? = try { pm.getPackageArchiveInfo(file.absolutePath, flags) } catch (e: Exception) { null }
        val archive: PackageInfo = parsed ?: return UpdateDownload.Problem(version, "فایل دانلودشده یک بسته نصبی معتبر نیست؛ احتمالاً فایل خراب است. دوباره دانلودش کن؛ اگر باز هم تکرار شد از صفحه انتشارها با مرورگر دانلود کن.")
        if (archive.packageName != context.packageName) {
            return UpdateDownload.Problem(version, "این فایل مربوط به برنامه زمان‌دار نیست؛ آن را نصب نکن.", ProblemKind.SIGNATURE)
        }
        val archiveSigner = signerDigest(archive)
        val installedSigner = installedSignerDigest(context)
        if (archiveSigner == null || installedSigner == null) {
            return UpdateDownload.Problem(version, "امضای فایل نصب قابل بررسی نیست؛ فایل را دوباره دانلود کن.", ProblemKind.RETRY)
        }
        if (archiveSigner != installedSigner) {
            // نسخه رسمی روی نسخه آزمایشی قدیمی نصب نمی‌شود چون کلید امضای این دو یکی نیست؛ پیام دقیق‌تر به کاربر نشان داده می‌شود.
            val message = if (installedSigner == LEGACY_DEBUG_SHA256) {
                "نسخه‌ای که الان روی گوشی داری، نسخه آزمایشی (دیباگ) قدیمی است و با نسخه رسمی هم‌امضا نیست؛ به همین دلیل اندروید اجازه نصب روی آن را نمی‌دهد. پیام پایین را بخوان."
            } else {
                "فایل دانلودشده با برنامه نصب‌شده روی گوشی هم‌امضا نیست؛ نصب روی نسخه فعلی ممکن نیست. اول از داده‌ها پشتیبان بگیر، بعد نسخه قبلی را حذف کن و این نسخه را نصب کن."
            }
            return UpdateDownload.Problem(version, message, ProblemKind.SIGNATURE)
        }
        val archiveVersion = archive.versionName ?: ""
        if (!isNewerVersion(version, currentVersion) || (archiveVersion.isNotBlank() && !isNewerVersion(archiveVersion, currentVersion))) {
            return UpdateDownload.Problem(version, "این فایل نسخه جدیدتری نسبت به نسخه فعلی نیست؛ نیازی به نصبش نیست.", ProblemKind.SIGNATURE)
        }
        return UpdateDownload.Ready(version, hashVerified = true)
    }

    private fun formatMegabytes(bytes: Long): String = String.format(java.util.Locale.US, "%.2f", bytes / (1024.0 * 1024.0))

    private fun signerDigest(info: PackageInfo): String? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signers = info.signingInfo?.apkContentsSigners
            if (signers != null && signers.isNotEmpty()) sha256(signers[0].toByteArray())
            else @Suppress("DEPRECATION") info.signatures?.firstOrNull()?.let { sha256(it.toByteArray()) }
        } else {
            @Suppress("DEPRECATION") info.signatures?.firstOrNull()?.let { sha256(it.toByteArray()) }
        }
    }

    /** اثر انگشت SHA-256 گواهی امضای برنامه‌ای که همین حالا در حال اجراست. */
    fun installedSignerDigest(context: Context): String? = runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION") pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }
        signerDigest(info)
    }.getOrNull()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** اجازه نصب برنامه‌های ناشناس برای همین برنامه (اندروید ۸+) */
    fun canRequestPackageInstalls(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** باز کردن صفحه «نصب برنامه‌های ناشناس» برای زمان‌دار؛ در صورت نبودن، صفحه اطلاعات برنامه. */
    fun openInstallPermissionSettings(context: Context) {
        val opened = runCatching {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!opened) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    /** باز کردن لینک در مرورگر یا اپ مربوطه. */
    fun openInBrowser(context: Context, url: String): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    /**
     * باز کردن نصب‌کننده سیستم برای فایل دانلودشده با FileProvider.
     * اگر اجازه نصب نباشد، به صفحه مجوز هدایت می‌کند و false برمی‌گرداند.
     * @return true اگر صفحه نصب باز شد.
     */
    fun openInstaller(context: Context): Boolean {
        val file = apkFile(context)
        if (!file.isFile || file.length() == 0L) return false
        if (!canRequestPackageInstalls(context)) {
            openInstallPermissionSettings(context)
            return false
        }
        val uri = try {
            FileProvider.getUriForFile(context, context.packageName + ".files", file)
        } catch (e: Exception) {
            return false
        }
        val primary = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            clipData = ClipData.newRawUri("update", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(primary)
            true
        } catch (e: ActivityNotFoundException) {
            // برخی ROMها فقط ACTION_INSTALL_PACKAGE را می‌شناسند
            runCatching {
                val fallback = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                    data = uri
                    clipData = ClipData.newRawUri("update", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        } catch (e: Exception) {
            false
        }
    }
}
