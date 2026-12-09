package com.mskaraoglu.passwordvault.backup

import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.KeystoreManager
import io.mockk.mockk
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

class BackupSerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `v3 backup data with 2FA recovery codes images and attachments survives GZIP plus AES-GCM round-trip`() {
        val crypto = CryptoManager(mockk<KeystoreManager>(relaxed = true))
        val sampleImgBytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val samplePdfBytes = "%PDF-1.7 sample".toByteArray(Charsets.UTF_8)

        val original = BackupData(
            version = 3,
            exportDate = 1765270000000L,
            platforms = listOf(
                PlatformBackup(
                    id = 1L,
                    platformName = "Garanti BBVA",
                    username = "12345678",
                    categoryName = "Bankalar",
                    totpSecret = "JBSWY3DPEHPK3PXP",
                    recoveryCodes = "AAA-111\nBBB-222",
                    passwordHistory = listOf(
                        PasswordBackup(password = "EskiSifre!2024", isCurrent = false, createdAt = 1000L),
                        PasswordBackup(password = "YeniSifre!2026", isCurrent = true, createdAt = 2000L)
                    ),
                    images = listOf(
                        MediaFileBackup(
                            fileName = "kart.jpg",
                            dataBase64 = Base64.getEncoder().encodeToString(sampleImgBytes)
                        )
                    ),
                    attachments = listOf(
                        AttachmentFileBackup(
                            fileName = "kurtarma.pdf",
                            fileType = "PDF",
                            mimeType = "application/pdf",
                            dataBase64 = Base64.getEncoder().encodeToString(samplePdfBytes)
                        )
                    )
                )
            )
        )

        val rawJson = json.encodeToString(original)
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(rawJson.toByteArray(Charsets.UTF_8)) }
        val compressedB64 = Base64.getEncoder().encodeToString(out.toByteArray())

        val encrypted = crypto.encryptWithPassword(compressedB64, "TransferParola#2026")
        val envelopeJson = json.encodeToString(
            EncryptedBackupEnvelope(
                compression = "gzip",
                includesMedia = true,
                exportDate = original.exportDate,
                data = encrypted
            )
        )

        val decodedEnvelope = json.decodeFromString<EncryptedBackupEnvelope>(envelopeJson)
        assertTrue(decodedEnvelope.encrypted)
        assertTrue(decodedEnvelope.includesMedia)
        assertEquals("gzip", decodedEnvelope.compression)

        val decryptedCompressed = crypto.decryptWithPassword(decodedEnvelope.data, "TransferParola#2026")
        val restoredJson = GZIPInputStream(ByteArrayInputStream(Base64.getDecoder().decode(decryptedCompressed)))
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val restored = json.decodeFromString<BackupData>(restoredJson)

        assertEquals(1, restored.platforms.size)
        val p = restored.platforms.first()
        assertEquals("Garanti BBVA", p.platformName)
        assertEquals("JBSWY3DPEHPK3PXP", p.totpSecret)
        assertEquals("AAA-111\nBBB-222", p.recoveryCodes)
        assertEquals(2, p.passwordHistory.size)
        assertEquals(1, p.images.size)
        assertEquals(1, p.attachments.size)
        assertEquals(
            "%PDF-1.7 sample",
            String(Base64.getDecoder().decode(p.attachments.first().dataBase64), Charsets.UTF_8)
        )
    }
}
