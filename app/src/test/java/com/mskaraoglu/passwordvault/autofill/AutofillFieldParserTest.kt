package com.mskaraoglu.passwordvault.autofill

import org.junit.Assert.assertEquals
import org.junit.Test

class AutofillFieldParserTest {

    @Test
    fun `extracts clean host token from web domains`() {
        assertEquals(
            "garantibbva",
            AutofillFieldParser.extractSearchToken("https://www.garantibbva.com.tr/giris", "com.android.chrome")
        )
        assertEquals(
            "github",
            AutofillFieldParser.extractSearchToken("github.com", "com.android.chrome")
        )
    }

    @Test
    fun `extracts meaningful token from Android package name when domain is absent`() {
        assertEquals(
            "instagram",
            AutofillFieldParser.extractSearchToken(null, "com.instagram.android")
        )
        assertEquals(
            "cepsubesi",
            AutofillFieldParser.extractSearchToken("", "com.garanti.cepsubesi")
        )
    }
}
