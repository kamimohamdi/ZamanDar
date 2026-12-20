package ir.zamandar.feature.settings

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * توابع خالص و بدون وابستگی به اندروید برای بررسی سلامت فایل به‌روزرسانی و مقایسه نسخه‌ها.
 * جدا نگه داشتن این توابع باعث می‌شود بتوان آن‌ها را با تست JVM سنجید.
 */
object UpdateIntegrity {
    /**
     * اثر انگشت SHA-256 را به شکل استاندارد (۶۴ رقم هگز کوچک) برمی‌گرداند.
     * ورودی می‌تواند با پیشوند «sha256:» یا حروف بزرگ باشد (قالب فیلد digest گیت‌هاب).
     * اگر ورودی یک هش معتبر نباشد null برمی‌گردد تا هرگز بررسی‌ای با مقدار خالی/غلط دور زده نشود.
     */
    fun normalizeSha256(raw: String?): String? {
        if (raw == null) return null
        var value = raw.trim().lowercase()
        if (value.startsWith("sha256:")) value = value.removePrefix("sha256:").trim()
        if (value.length != 64) return null
        return if (value.all { it in '0'..'9' || it in 'a'..'f' }) value else null
    }

    fun sha256Hex(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sha256Hex(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) digest.update(buffer, 0, read)
        }
        return hex(digest.digest())
    }

    fun sha256Hex(file: File): String = file.inputStream().use { sha256Hex(it) }

    private fun hex(bytes: ByteArray): String {
        val digits = "0123456789abcdef"
        val out = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xff
            out.append(digits[v ushr 4]).append(digits[v and 0x0f])
        }
        return out.toString()
    }

    /** مقایسه نسخه‌های semver به‌صورت عددی؛ true یعنی candidate تازه‌تر از current است. */
    fun isNewerVersion(candidate: String, current: String): Boolean {
        fun parts(v: String): List<Int> =
            v.trim().removePrefix("v").removePrefix("V").split(".", "-").mapNotNull { it.toIntOrNull() }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
