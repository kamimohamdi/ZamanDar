package ir.zamandar.core.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * نگهدارنده کلیدهای برنامه در Android Keystore.
 * کلید اصلی پایگاه داده و کلید گاوصندوق به صورت تصادفی ساخته می‌شوند و نسخه پیچیده‌شده آن‌ها
 * (AES-256-GCM با کلیدی که هرگز از سخت‌افزار/Keystore خارج نمی‌شود) در SharedPreferences خصوصی می‌ماند.
 */
object SecureKeyStore {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val PREFS = "zd_secure_prefs"
    private const val DB_KEY_ALIAS = "zamandar_db_wrap_v1"
    private const val VAULT_KEY_ALIAS = "zamandar_vault_wrap_v1"
    private const val DB_PASS = "db_pass_v1"
    private const val VAULT_PASS = "vault_data_key_v1"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun getOrCreateAesKey(alias: String): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    private fun wrap(alias: String, raw: ByteArray): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey(alias))
        val iv = cipher.iv
        val ct = cipher.doFinal(raw)
        return Base64.encodeToString(byteArrayOf(iv.size.toByte()) + iv + ct, Base64.NO_WRAP)
    }

    private fun unwrap(alias: String, stored: String): ByteArray {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val ivLen = bytes[0].toInt()
        val iv = bytes.copyOfRange(1, 1 + ivLen)
        val ct = bytes.copyOfRange(1 + ivLen, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(alias), GCMParameterSpec(128, iv))
        return cipher.doFinal(ct)
    }

    private fun getOrCreateRandom(context: Context, alias: String, prefKey: String): ByteArray {
        val p = prefs(context)
        val stored = p.getString(prefKey, null)
        if (stored != null) return unwrap(alias, stored)
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        p.edit().putString(prefKey, wrap(alias, raw)).apply()
        return raw
    }

    /** کلید ۳۲ بایتی پایگاه داده؛ در اولین اجرا ساخته می‌شود */
    fun databasePassphrase(context: Context): ByteArray = getOrCreateRandom(context, DB_KEY_ALIAS, DB_PASS)

    /** کلید ۳۲ بایتی داده‌های گاوصندوق (رمزها با این کلید رمز می‌شوند) */
    fun vaultDataKey(context: Context): ByteArray = getOrCreateRandom(context, VAULT_KEY_ALIAS, VAULT_PASS)

    /**
     * نسخه جایگزین برای بازیابی/انتقال گاوصندوق: کلید داده را با کلید مشتق از رمز اصلی گاوصندوق می‌پیچد.
     * (برای پشتیبان امن گاوصندوق استفاده می‌شود.)
     */
    fun resetAll(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
