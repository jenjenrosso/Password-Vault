package com.mskaraoglu.passwordvault.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordStrengthCalculatorTest {

    @Test
    fun `empty password returns zero`() {
        assertEquals(0, PasswordStrengthCalculator.calculateScore(""))
        assertEquals("Çok Zayıf", PasswordStrengthCalculator.getStrengthLabel(""))
    }

    @Test
    fun `repeated single character returns zero`() {
        assertEquals(0, PasswordStrengthCalculator.calculateScore("aaaaaaaaaaaa"))
    }

    @Test
    fun `common weak password gets low score`() {
        val score = PasswordStrengthCalculator.calculateScore("password123")
        assertTrue("Expected score < 50 but was $score", score < 50)
    }

    @Test
    fun `strong random mixed password scores high`() {
        val score = PasswordStrengthCalculator.calculateScore("K9#mP2!vX7@qL4\$zW8")
        assertTrue("Expected score >= 80 but was $score", score >= 80)
        assertEquals("Çok Güçlü", PasswordStrengthCalculator.getStrengthLabel("K9#mP2!vX7@qL4\$zW8"))
    }

    @Test
    fun `password criteria detects all character classes accurately`() {
        val criteria = PasswordStrengthCalculator.getPasswordCriteria("Abcdef1!")
        assertTrue(criteria.hasMinLength)
        assertTrue(criteria.hasUppercase)
        assertTrue(criteria.hasLowercase)
        assertTrue(criteria.hasDigit)
        assertTrue(criteria.hasSpecialChar)
        assertEquals(8, criteria.length)

        val weakCriteria = PasswordStrengthCalculator.getPasswordCriteria("abc")
        assertFalse(weakCriteria.hasMinLength)
        assertFalse(weakCriteria.hasUppercase)
        assertFalse(weakCriteria.hasDigit)
        assertFalse(weakCriteria.hasSpecialChar)
    }
}
