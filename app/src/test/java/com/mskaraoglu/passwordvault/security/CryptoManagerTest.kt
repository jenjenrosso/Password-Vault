package com.mskaraoglu.passwordvault.security

import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CryptoManagerTest {

    private lateinit var cryptoManager: CryptoManager

    @Before
    fun setUp() {
        val keystoreManager = mockk<KeystoreManager>(relaxed = true)
        cryptoManager = CryptoManager(keystoreManager)
    }

    @Test
    fun `portable password encryption round-trips plaintext accurately`() {
        val original = """{"platforms":[{"name":"Garanti BBVA","password":"SüperGizli!2026"}]}"""
        val encrypted = cryptoManager.encryptWithPassword(original, "MasterBackup#2026")

        assertTrue(encrypted.startsWith("v2:"))
        assertNotEquals(original, encrypted)

        val decrypted = cryptoManager.decryptWithPassword(encrypted, "MasterBackup#2026")
        assertEquals(original, decrypted)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `portable password decryption fails with wrong password`() {
        val encrypted = cryptoManager.encryptWithPassword("secret-data", "RightPass123!")
        cryptoManager.decryptWithPassword(encrypted, "WrongPass123!")
    }

    @Test
    fun `master pin hashing uses random salt and verifies accurately`() {
        val hash1 = cryptoManager.hashPin("482910")
        val hash2 = cryptoManager.hashPin("482910")

        // Aynı PIN farklı salt ile farklı hash üretmeli
        assertNotEquals(hash1, hash2)
        assertTrue(cryptoManager.verifyPin("482910", hash1))
        assertTrue(cryptoManager.verifyPin("482910", hash2))
        assertFalse(cryptoManager.verifyPin("123456", hash1))
    }

    @Test
    fun `secure password generator enforces all selected character pools`() {
        val password = cryptoManager.generateSecurePassword(
            length = 20,
            useUppercase = true,
            useLowercase = true,
            useNumbers = true,
            useSpecial = true,
            excludeAmbiguous = true
        )

        assertEquals(20, password.length)
        assertTrue(password.any { it.isUpperCase() })
        assertTrue(password.any { it.isLowerCase() })
        assertTrue(password.any { it.isDigit() })
        assertTrue(password.any { !it.isLetterOrDigit() })
        assertFalse(password.any { it in setOf('0', 'O', '1', 'l', 'I') })
    }
}
