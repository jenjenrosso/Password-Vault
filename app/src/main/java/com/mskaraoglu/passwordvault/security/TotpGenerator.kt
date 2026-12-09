package com.mskaraoglu.passwordvault.security

import java.net.URI
import java.net.URLDecoder
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class TotpConfig(
    val secret: String,
    val digits: Int = 6,
    val periodSeconds: Int = 30,
    val algorithm: String = "SHA1",
    val issuer: String = "",
    val accountName: String = ""
)

data class TotpCode(
    val code: String,
    val formattedCode: String,
    val remainingSeconds: Int,
    val periodSeconds: Int,
    val progress: Float
)

/**
 * RFC 4226 / RFC 6238 uyumlu çevrimdışı 2FA (TOTP) üreteci.
 *
 * - Ham Base32 gizli anahtarları (boşluk, tire, küçük harf toleranslı) kabul eder.
 * - Standart `otpauth://totp/...` URI formatını otomatik ayrıştırır.
 * - HmacSHA1, HmacSHA256 ve HmacSHA512 algoritmalarını destekler.
 */
object TotpGenerator {

    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /**
     * Ham Base32 anahtarı veya `otpauth://totp/...` URI'sini ayrıştırır.
     */
    fun parseConfig(rawInput: String): TotpConfig? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("otpauth://", ignoreCase = true)) {
            return parseOtpAuthUri(trimmed)
        }

        val cleanedSecret = normalizeSecret(trimmed)
        val decoded = decodeBase32(cleanedSecret) ?: return null
        if (decoded.isEmpty()) return null

        return TotpConfig(secret = cleanedSecret)
    }

    fun isValidSecret(rawInput: String): Boolean = parseConfig(rawInput) != null

    /**
     * Verilen zaman damgası (epoch ms) için aktif TOTP kodunu ve kalan süreyi üretir.
     */
    fun generate(rawInput: String, nowMs: Long = System.currentTimeMillis()): TotpCode? {
        val config = parseConfig(rawInput) ?: return null
        return generateFromConfig(config, nowMs)
    }

    fun generateFromConfig(config: TotpConfig, nowMs: Long = System.currentTimeMillis()): TotpCode? {
        val keyBytes = decodeBase32(config.secret) ?: return null
        if (keyBytes.isEmpty()) return null

        val period = config.periodSeconds.coerceIn(10, 120)
        val digits = config.digits.coerceIn(6, 8)
        val epochSeconds = nowMs / 1000L
        val counter = epochSeconds / period
        val elapsedInStep = (epochSeconds % period).toInt()
        val remaining = period - elapsedInStep

        val code = generateHotp(
            keyBytes = keyBytes,
            counter = counter,
            digits = digits,
            algorithm = config.algorithm
        )

        val formatted = if (code.length == 6) {
            "${code.substring(0, 3)} ${code.substring(3)}"
        } else if (code.length == 8) {
            "${code.substring(0, 4)} ${code.substring(4)}"
        } else {
            code
        }

        return TotpCode(
            code = code,
            formattedCode = formatted,
            remainingSeconds = remaining,
            periodSeconds = period,
            progress = remaining.toFloat() / period.toFloat()
        )
    }

    internal fun generateHotp(
        keyBytes: ByteArray,
        counter: Long,
        digits: Int = 6,
        algorithm: String = "SHA1"
    ): String {
        val hmacAlgo = when (algorithm.uppercase()) {
            "SHA256", "HMACSHA256" -> "HmacSHA256"
            "SHA512", "HMACSHA512" -> "HmacSHA512"
            else -> "HmacSHA1"
        }

        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance(hmacAlgo)
        mac.init(SecretKeySpec(keyBytes, hmacAlgo))
        val hash = mac.doFinal(counterBytes)

        val offset = hash[hash.lastIndex].toInt() and 0x0F
        val binary =
            ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val modulo = 10.0.pow(digits).toInt()
        val otp = binary % modulo
        return otp.toString().padStart(digits, '0')
    }

    internal fun decodeBase32(input: String): ByteArray? {
        val clean = normalizeSecret(input)
        if (clean.isEmpty()) return null

        val output = ArrayList<Byte>((clean.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0

        for (ch in clean) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) return null
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                output.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return output.toByteArray()
    }

    private fun normalizeSecret(input: String): String {
        return input
            .uppercase()
            .replace(" ", "")
            .replace("-", "")
            .trimEnd('=')
    }

    private fun parseOtpAuthUri(uriString: String): TotpConfig? {
        return try {
            val uri = URI(uriString)
            if (!uri.scheme.equals("otpauth", ignoreCase = true)) return null
            if (!uri.host.equals("totp", ignoreCase = true)) return null

            val params = mutableMapOf<String, String>()
            uri.rawQuery?.split("&")?.forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val key = URLDecoder.decode(pair.substring(0, idx), "UTF-8").lowercase()
                    val value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                    params[key] = value
                }
            }

            val secret = normalizeSecret(params["secret"] ?: return null)
            val decoded = decodeBase32(secret) ?: return null
            if (decoded.isEmpty()) return null

            val digits = params["digits"]?.toIntOrNull()?.coerceIn(6, 8) ?: 6
            val period = params["period"]?.toIntOrNull()?.coerceIn(10, 120) ?: 30
            val algorithm = params["algorithm"]?.uppercase() ?: "SHA1"
            val label = uri.path?.removePrefix("/")?.let { URLDecoder.decode(it, "UTF-8") }.orEmpty()
            val issuer = params["issuer"] ?: label.substringBefore(":", "")
            val accountName = if (label.contains(":")) label.substringAfter(":") else label

            TotpConfig(
                secret = secret,
                digits = digits,
                periodSeconds = period,
                algorithm = algorithm,
                issuer = issuer,
                accountName = accountName
            )
        } catch (e: Exception) {
            null
        }
    }
}
