package com.mskaraoglu.passwordvault.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android Keystore yöneticisi.
 *
 * AES-256-GCM anahtarlarını donanım destekli Android Keystore'da güvenle saklar.
 * SQLCipher veritabanı anahtarı rastgele 32 byte üretilir ve Keystore'daki
 * sarma anahtarı (wrap key) ile AES-256-GCM şifrelenerek yerel meta dosyasında tutulur.
 * Böylece:
 * - Keystore anahtarı hiçbir zaman bellekten dışarı çıkmaz (secretKey.encoded kullanılmaz)
 * - Her uygulama açılışında aynı SQLCipher anahtarı güvenle çözülür (veri kaybı yaşanmaz)
 */
@Singleton
class KeystoreManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val DB_WRAP_KEY_ALIAS = "password_vault_db_wrap_key"
        private const val CRYPTO_KEY_ALIAS = "password_vault_crypto_key"
        private const val KEY_SIZE = 256
        private const val DB_KEY_BYTES = 32
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val TAG_LENGTH = 128

        private const val PREFS_NAME = "vault_keystore_meta"
        private const val KEY_WRAPPED_DB_PASSPHRASE = "wrapped_db_passphrase"
    }

    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    }

    private val metaPrefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val lock = Any()

    /**
     * SQLCipher veritabanı şifreleme anahtarını (32 byte) döndürür.
     * İlk çağrıda güvenli rastgele 32 byte üretir, Keystore ile şifreleyip kaydeder.
     * Sonraki tüm açılışlarda aynı 32 byte anahtarı çözerek geri verir.
     */
    fun getDatabaseKey(): ByteArray = synchronized(lock) {
        val wrapped = metaPrefs.getString(KEY_WRAPPED_DB_PASSPHRASE, null)
        if (!wrapped.isNullOrBlank()) {
            unwrapBytes(wrapped)
        } else {
            val rawKey = ByteArray(DB_KEY_BYTES)
            SecureRandom().nextBytes(rawKey)
            val encrypted = wrapBytes(rawKey)
            metaPrefs.edit().putString(KEY_WRAPPED_DB_PASSPHRASE, encrypted).commit()
            rawKey
        }
    }

    /**
     * Alan bazlı veri şifreleme anahtarını döndürür.
     */
    fun getCryptoKey(): SecretKey = synchronized(lock) {
        if (!keyStore.containsAlias(CRYPTO_KEY_ALIAS)) {
            generateKey(CRYPTO_KEY_ALIAS)
        }
        keyStore.getKey(CRYPTO_KEY_ALIAS, null) as SecretKey
    }

    /**
     * Anahtarların donanım destekli (TEE / StrongBox) olup olmadığını kontrol eder.
     * Trust Center ekranında kullanıcıya şeffaf güvenlik bilgisi göstermek için kullanılır.
     */
    fun isHardwareBacked(): Boolean {
        return try {
            val key = getCryptoKey()
            val factory = SecretKeyFactory.getInstance(key.algorithm, KEYSTORE_PROVIDER)
            val keyInfo = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT ||
                    keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX
            } else {
                @Suppress("DEPRECATION")
                keyInfo.isInsideSecureHardware
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Anahtarları tamamen yeniler (sadece fabrika sıfırlama / kasayı silme senaryosunda).
     */
    fun regenerateKeys() = synchronized(lock) {
        if (keyStore.containsAlias(DB_WRAP_KEY_ALIAS)) {
            keyStore.deleteEntry(DB_WRAP_KEY_ALIAS)
        }
        if (keyStore.containsAlias(CRYPTO_KEY_ALIAS)) {
            keyStore.deleteEntry(CRYPTO_KEY_ALIAS)
        }
        metaPrefs.edit().remove(KEY_WRAPPED_DB_PASSPHRASE).commit()
        generateKey(DB_WRAP_KEY_ALIAS)
        generateKey(CRYPTO_KEY_ALIAS)
    }

    fun hasKeys(): Boolean =
        keyStore.containsAlias(DB_WRAP_KEY_ALIAS) && keyStore.containsAlias(CRYPTO_KEY_ALIAS)

    private fun getOrCreateWrapKey(): SecretKey {
        if (!keyStore.containsAlias(DB_WRAP_KEY_ALIAS)) {
            generateKey(DB_WRAP_KEY_ALIAS)
        }
        return keyStore.getKey(DB_WRAP_KEY_ALIAS, null) as SecretKey
    }

    private fun wrapBytes(plainBytes: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateWrapKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainBytes)

        val combined = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
        return Base64.getEncoder().encodeToString(combined)
    }

    private fun unwrapBytes(wrappedBase64: String): ByteArray {
        val combined = Base64.getDecoder().decode(wrappedBase64)
        val iv = combined.copyOfRange(0, IV_LENGTH)
        val encrypted = combined.copyOfRange(IV_LENGTH, combined.size)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateWrapKey(), GCMParameterSpec(TAG_LENGTH, iv))
        return cipher.doFinal(encrypted)
    }

    private fun generateKey(alias: String) {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER
        )
        val keySpec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(KEY_SIZE)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(false)
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(keySpec)
        keyGenerator.generateKey()
    }
}
