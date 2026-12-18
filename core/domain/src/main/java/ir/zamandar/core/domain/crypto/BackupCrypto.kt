package ir.zamandar.core.domain.crypto

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import java.util.Base64

/**
 * رمزنگاری پشتیبان کامل با AES-256-GCM و کلید مشتق‌شده از عبارت عبور (PBKDF2-HMAC-SHA256).
 * خروجی: «ZDB1» + نمک ۱۶ بایتی + IV ۱۲ بایتی + متن رمزشده؛ همه به Base64.
 * GCM هم محرمانگی و هم صحت داده را تضمین می‌کند؛ رمز اشتباه = خطای احراز اصالت.
 */
object BackupCrypto {
    private const val MAGIC = "ZDB1"
    private const val ITERATIONS = 210_000
    private const val SALT_LEN = 16
    private const val IV_LEN = 12

    fun encrypt(plainText: String, password: CharArray): String {
        val rnd = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(rnd::nextBytes)
        val iv = ByteArray(IV_LEN).also(rnd::nextBytes)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val out = MAGIC.toByteArray(Charsets.US_ASCII) + salt + iv + cipherText
        return Base64.getEncoder().encodeToString(out)
    }

    /** رمزگشایی؛ در صورت رمز اشتباه یا دست‌کاری فایل استثنا پرتاب می‌شود */
    fun decrypt(encoded: String, password: CharArray): String {
        val bytes = Base64.getDecoder().decode(encoded.trim())
        require(bytes.size > MAGIC.length + SALT_LEN + IV_LEN + 16) { "فایل پشتیبان معتبر نیست" }
        val magic = String(bytes, 0, MAGIC.length, Charsets.US_ASCII)
        require(magic == MAGIC) { "نوع فایل پشتیبان پشتیبانی نمی‌شود" }
        val salt = bytes.copyOfRange(MAGIC.length, MAGIC.length + SALT_LEN)
        val iv = bytes.copyOfRange(MAGIC.length + SALT_LEN, MAGIC.length + SALT_LEN + IV_LEN)
        val data = bytes.copyOfRange(MAGIC.length + SALT_LEN + IV_LEN, bytes.size)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(data), Charsets.UTF_8)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val key = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return key
    }
}
