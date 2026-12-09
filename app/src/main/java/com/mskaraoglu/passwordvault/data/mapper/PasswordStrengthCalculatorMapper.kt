package com.mskaraoglu.passwordvault.data.mapper

import com.mskaraoglu.passwordvault.domain.model.PasswordStrength

/**
 * PasswordStrengthCalculator'dan çıkan skor değerini
 * domain PasswordStrength enum'una dönüştürür.
 */
object PasswordStrengthCalculatorMapper {

    fun fromScore(score: Int): PasswordStrength = when (score) {
        in 0..19 -> PasswordStrength.VERY_WEAK
        in 20..39 -> PasswordStrength.WEAK
        in 40..59 -> PasswordStrength.MEDIUM
        in 60..79 -> PasswordStrength.STRONG
        else -> PasswordStrength.VERY_STRONG
    }
}
