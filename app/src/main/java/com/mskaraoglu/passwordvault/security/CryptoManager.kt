package com.mskaraoglu.passwordvault.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Şifreleme yöneticisi.
 *
 * 1. Cihaz içi alan bazlı şifreleme: Android Keystore destekli AES-256-GCM
 * 2. Taşınabilir yedek şifreleme: PBKDF2WithHmacSHA256 (210.000 iterasyon) + AES-256-GCM
 * 3. Master PIN doğrulama: Tuzlu (salted) PBKDF2WithHmacSHA256 + sabit zamanlı karşılaştırma
 * 4. Kriptografik parola üretimi: SecureRandom + tüm seçili karakter sınıflarını garanti eder
 */
@Singleton
class CryptoManager @Inject constructor(
    private val keystoreManager: KeystoreManager
) {

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val TAG_LENGTH = 128
        private const val SALT_LENGTH = 16
        private const val KEY_LENGTH_BITS = 256
        private const val SHA256 = "SHA-256"
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val BACKUP_PBKDF2_ITERATIONS = 210_000
        private const val PIN_PBKDF2_ITERATIONS = 120_000
        private const val PBE_FORMAT_PREFIX = "v2"

        private const val UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        private const val UPPERCASE_NO_AMBIGUOUS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        private const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
        private const val LOWERCASE_NO_AMBIGUOUS = "abcdefghijkmnopqrstuvwxyz"
        private const val DIGITS = "0123456789"
        private const val DIGITS_NO_AMBIGUOUS = "23456789"
        private const val SPECIAL = "!@#\$%^&*()_+-=[]{}|;:,.<>?"
    }

    private val secureRandom = SecureRandom()

    /**
     * Cihaz içi şifrelemeyi Android Keystore AES-256-GCM ile yapar.
     * Format: Base64(IV || CipherText || AuthTag)
     */
    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""

        val secretKey: SecretKey = keystoreManager.getCryptoKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)

        val iv = cipher.iv
        val encryptedBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val combined = ByteArray(iv.size + encryptedBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encryptedBytes, 0, combined, iv.size, encryptedBytes.size)

        return Base64.getEncoder().encodeToString(combined)
    }

    /**
     * Cihaz içi AES-256-GCM şifreli metni çözer.
     */
    fun decrypt(ciphertext: String): String {
        if (ciphertext.isEmpty()) return ""

        return try {
            val secretKey: SecretKey = keystoreManager.getCryptoKey()
            val combined = Base64.getDecoder().decode(ciphertext)
            if (combined.size <= IV_LENGTH) return ""

            val iv = combined.copyOfRange(0, IV_LENGTH)
            val encryptedBytes = combined.copyOfRange(IV_LENGTH, combined.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            val parameterSpec = GCMParameterSpec(TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec)

            String(cipher.doFinal(encryptedBytes), Charsets.UTF_8)
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * Kullanıcı parolasından türetilen anahtarla (PBKDF2 + AES-256-GCM) taşınabilir şifreleme yapar.
     * Farklı bir Android cihaza taşındığında aynı parola ile çözülebilir.
     * Format: v2:<saltBase64>:<ivBase64>:<cipherBase64>
     */
    fun encryptWithPassword(plaintext: String, password: String): String {
        require(password.isNotEmpty()) { "Yedekleme parolası boş olamaz" }

        val salt = generateSecureBytes(SALT_LENGTH)
        val iv = generateSecureBytes(IV_LENGTH)
        val secretKey = deriveAesKey(password, salt, BACKUP_PBKDF2_ITERATIONS)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_LENGTH, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val ivB64 = Base64.getEncoder().encodeToString(iv)
        val cipherB64 = Base64.getEncoder().encodeToString(encrypted)
        return "$PBE_FORMAT_PREFIX:$saltB64:$ivB64:$cipherB64"
    }

    /**
     * Parola ile şifrelenmiş taşınabilir veriyi çözer.
     * Yanlış parola veya bozuk veri durumunda IllegalArgumentException fırlatır.
     */
    fun decryptWithPassword(payload: String, password: String): String {
        require(password.isNotEmpty()) { "Parola boş olamaz" }
        val parts = payload.split(":")
        require(parts.size == 4 && parts[0] == PBE_FORMAT_PREFIX) {
            "Geçersiz şifreli yedek formatı"
        }

        val salt = Base64.getDecoder().decode(parts[1])
        val iv = Base64.getDecoder().decode(parts[2])
        val encrypted = Base64.getDecoder().decode(parts[3])

        val secretKey = deriveAesKey(password, salt, BACKUP_PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_LENGTH, iv))

        return try {
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (e: Exception) {
            throw IllegalArgumentException("Parola hatalı veya yedek dosyası bozulmuş", e)
        }
    }

    /**
     * Master PIN değerini tuzlu PBKDF2-HMAC-SHA256 ile özetler.
     * Format: <saltBase64>:<hashBase64>
     */
    fun hashPin(pin: String): String {
        require(pin.length >= 4) { "PIN en az 4 haneli olmalıdır" }
        val salt = generateSecureBytes(SALT_LENGTH)
        val hash = deriveBytes(pin, salt, PIN_PBKDF2_ITERATIONS)
        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val hashB64 = Base64.getEncoder().encodeToString(hash)
        return "$saltB64:$hashB64"
    }

    /**
     * Girilen Master PIN'i sabit zamanlı karşılaştırma ile doğrular.
     */
    fun verifyPin(pin: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 2) return false
        return try {
            val salt = Base64.getDecoder().decode(parts[0])
            val expectedHash = Base64.getDecoder().decode(parts[1])
            val actualHash = deriveBytes(pin, salt, PIN_PBKDF2_ITERATIONS)
            MessageDigest.isEqual(actualHash, expectedHash)
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Şifrenin SHA-256 hash'ini hesaplar (tekrarlanan şifre tespiti için).
     */
    fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance(SHA256)
        val hashBytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    fun isSamePassword(password1: String, password2Hash: String): Boolean {
        return hashPassword(password1) == password2Hash
    }

    fun generateSecureBytes(length: Int): ByteArray {
        val bytes = ByteArray(length)
        secureRandom.nextBytes(bytes)
        return bytes
    }

    /**
     * SecureRandom tabanlı, seçili her karakter grubundan en az 1 karakter garanti eden
     * kriptografik parola üretici.
     */
    fun generateSecurePassword(
        length: Int = 16,
        useUppercase: Boolean = true,
        useLowercase: Boolean = true,
        useNumbers: Boolean = true,
        useSpecial: Boolean = true,
        excludeAmbiguous: Boolean = false
    ): String {
        val pools = mutableListOf<String>()
        if (useUppercase) pools.add(if (excludeAmbiguous) UPPERCASE_NO_AMBIGUOUS else UPPERCASE)
        if (useLowercase) pools.add(if (excludeAmbiguous) LOWERCASE_NO_AMBIGUOUS else LOWERCASE)
        if (useNumbers) pools.add(if (excludeAmbiguous) DIGITS_NO_AMBIGUOUS else DIGITS)
        if (useSpecial) pools.add(SPECIAL)

        if (pools.isEmpty()) return ""

        val safeLength = length.coerceAtLeast(pools.size)
        val allChars = pools.joinToString("")
        val result = CharArray(safeLength)

        // Seçili her havuzdan en az bir karakter garanti et
        pools.forEachIndexed { index, pool ->
            result[index] = pool[secureRandom.nextInt(pool.length)]
        }

        // Kalan karakterleri tüm havuzdan doldur
        for (i in pools.size until safeLength) {
            result[i] = allChars[secureRandom.nextInt(allChars.length)]
        }

        // Fisher-Yates karıştırma (SecureRandom)
        for (i in result.lastIndex downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = result[i]
            result[i] = result[j]
            result[j] = tmp
        }

        return String(result)
    }

    fun getDatabasePassphrase(): ByteArray = keystoreManager.getDatabaseKey()

    fun isHardwareBackedKeystore(): Boolean = keystoreManager.isHardwareBacked()

    private fun deriveAesKey(password: String, salt: ByteArray, iterations: Int): SecretKey {
        return SecretKeySpec(deriveBytes(password, salt, iterations), "AES")
    }

    private fun deriveBytes(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
