package com.mskaraoglu.passwordvault.utils

/**
 * Şifre güvenlik puanı hesaplayıcı.
 *
 * Şifreyi çeşitli kriterlere göre değerlendirir ve 0-100 arası puan verir.
 * SOLID-S: Tek sorumluluğu şifre gücünü hesaplamaktır.
 *
 * Kriterler:
 * - Uzunluk (maks 30 puan)
 * - Büyük harf (10 puan)
 * - Küçük harf (10 puan)
 * - Rakam (10 puan)
 * - Özel karakter (15 puan)
 * - Karakter çeşitliliği (25 puan)
 */
object PasswordStrengthCalculator {

    private val UPPERCASE_REGEX = Regex("[A-Z]")
    private val LOWERCASE_REGEX = Regex("[a-z]")
    private val DIGIT_REGEX = Regex("[0-9]")
    private val SPECIAL_CHAR_REGEX = Regex("[^A-Za-z0-9]")

    /**
     * Şifrenin güvenlik puanını hesaplar (0-100).
     */
    fun calculateScore(password: String): Int {
        if (password.isEmpty()) return 0

        var score = 0

        // Uzunluk puanı
        score += when {
            password.length >= 20 -> 30
            password.length >= 16 -> 25
            password.length >= 12 -> 20
            password.length >= 8 -> 10
            password.length >= 6 -> 5
            else -> 0
        }

        // Büyük harf
        if (UPPERCASE_REGEX.containsMatchIn(password)) score += 10

        // Küçük harf
        if (LOWERCASE_REGEX.containsMatchIn(password)) score += 10

        // Rakam
        if (DIGIT_REGEX.containsMatchIn(password)) score += 10

        // Özel karakter
        val specialCount = SPECIAL_CHAR_REGEX.findAll(password).count()
        score += when {
            specialCount >= 3 -> 15
            specialCount >= 2 -> 10
            specialCount >= 1 -> 7
            else -> 0
        }

        // Karakter çeşitliliği (unique karakter sayısı)
        val uniqueRatio = password.toSet().size.toDouble() / password.length.toDouble()
        score += (uniqueRatio * 25).toInt()

        // Zayıflıklar için puan kır
        if (hasCommonPatterns(password)) score = (score * 0.7).toInt()
        if (hasSequentialChars(password)) score = (score * 0.8).toInt()
        if (isAllSameChar(password)) score = 0

        return score.coerceIn(0, 100)
    }

    /**
     * Şifre gücünü label olarak döndürür.
     */
    fun getStrengthLabel(password: String): String {
        return when (val score = calculateScore(password)) {
            in 0..19 -> "Çok Zayıf"
            in 20..39 -> "Zayıf"
            in 40..59 -> "Orta"
            in 60..79 -> "Güçlü"
            else -> "Çok Güçlü"
        }
    }

    /**
     * Şifrenin sahip olduğu özellikleri döndürür (kullanıcı geribildirim için).
     */
    fun getPasswordCriteria(password: String): PasswordCriteria {
        return PasswordCriteria(
            hasMinLength = password.length >= 8,
            hasUppercase = UPPERCASE_REGEX.containsMatchIn(password),
            hasLowercase = LOWERCASE_REGEX.containsMatchIn(password),
            hasDigit = DIGIT_REGEX.containsMatchIn(password),
            hasSpecialChar = SPECIAL_CHAR_REGEX.containsMatchIn(password),
            length = password.length
        )
    }

    private fun hasCommonPatterns(password: String): Boolean {
        val commonPatterns = listOf(
            "password", "şifre", "123456", "qwerty", "abc123",
            "letmein", "master", "dragon", "monkey", "shadow"
        )
        val lower = password.lowercase()
        return commonPatterns.any { lower.contains(it) }
    }

    private fun hasSequentialChars(password: String): Boolean {
        var sequentialCount = 0
        for (i in 0 until password.length - 2) {
            if (password[i + 1].code == password[i].code + 1 &&
                password[i + 2].code == password[i].code + 2) {
                sequentialCount++
            }
        }
        return sequentialCount >= 3
    }

    private fun isAllSameChar(password: String): Boolean {
        return password.toSet().size == 1
    }
}

data class PasswordCriteria(
    val hasMinLength: Boolean,
    val hasUppercase: Boolean,
    val hasLowercase: Boolean,
    val hasDigit: Boolean,
    val hasSpecialChar: Boolean,
    val length: Int
)
