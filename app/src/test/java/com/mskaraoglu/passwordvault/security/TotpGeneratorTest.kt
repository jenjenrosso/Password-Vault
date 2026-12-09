package com.mskaraoglu.passwordvault.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TotpGeneratorTest {

    // RFC 6238 Appendix B test secret: ASCII "12345678901234567890" -> Base32 "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
    private val rfcSecretBase32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"

    @Test
    fun `matches official RFC 6238 SHA1 test vectors`() {
        // t = 59s -> 8-digit = 94287082, 6-digit = 287082
        val config8 = TotpConfig(secret = rfcSecretBase32, digits = 8, periodSeconds = 30, algorithm = "SHA1")
        val codeAt59 = TotpGenerator.generateFromConfig(config8, nowMs = 59_000L)
        assertNotNull(codeAt59)
        assertEquals("94287082", codeAt59!!.code)
        assertEquals("9428 7082", codeAt59.formattedCode)
        assertEquals(1, codeAt59.remainingSeconds)

        // t = 1111111109s -> 8-digit = 07081804
        val codeAt1111111109 = TotpGenerator.generateFromConfig(config8, nowMs = 1_111_111_109_000L)
        assertEquals("07081804", codeAt1111111109!!.code)

        // 6-digit version at t = 59s -> 287082
        val code6 = TotpGenerator.generate(rfcSecretBase32, nowMs = 59_000L)
        assertEquals("287082", code6!!.code)
        assertEquals("287 082", code6.formattedCode)
    }

    @Test
    fun `tolerates spaces hyphens and lowercase in Base32 secrets`() {
        val messy = "gezd gnbv-gy3t qojq gezd-gnbv gy3t qojq==="
        assertTrue(TotpGenerator.isValidSecret(messy))
        val code = TotpGenerator.generate(messy, nowMs = 59_000L)
        assertEquals("287082", code!!.code)
    }

    @Test
    fun `parses standard otpauth totp URI`() {
        val uri = "otpauth://totp/GitHub:dev@example.com?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=GitHub&digits=6&period=30&algorithm=SHA1"
        val config = TotpGenerator.parseConfig(uri)
        assertNotNull(config)
        assertEquals("GitHub", config!!.issuer)
        assertEquals("dev@example.com", config.accountName)
        assertEquals(6, config.digits)
        assertEquals(30, config.periodSeconds)

        val code = TotpGenerator.generate(uri, nowMs = 59_000L)
        assertEquals("287082", code!!.code)
    }

    @Test
    fun `rejects invalid Base32 characters and blank secrets`() {
        assertFalse(TotpGenerator.isValidSecret(""))
        assertFalse(TotpGenerator.isValidSecret("INVALID!@#0189"))
        assertNull(TotpGenerator.generate("NOT_VALID_BASE32_0189"))
    }
}
