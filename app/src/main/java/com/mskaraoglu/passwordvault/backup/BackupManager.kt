package com.mskaraoglu.passwordvault.backup

import android.content.Context
import android.net.Uri
import com.mskaraoglu.passwordvault.domain.model.Attachment
import com.mskaraoglu.passwordvault.domain.model.Category
import com.mskaraoglu.passwordvault.domain.model.Platform
import com.mskaraoglu.passwordvault.domain.model.VaultImage
import com.mskaraoglu.passwordvault.domain.repository.AttachmentRepository
import com.mskaraoglu.passwordvault.domain.repository.CategoryRepository
import com.mskaraoglu.passwordvault.domain.repository.ImageRepository
import com.mskaraoglu.passwordvault.domain.repository.PasswordHistoryRepository
import com.mskaraoglu.passwordvault.domain.repository.PlatformRepository
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.utils.VaultFileStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed class BackupImportOutcome {
    data class Success(
        val importedPlatforms: Int,
        val importedPasswords: Int,
        val importedMedia: Int
    ) : BackupImportOutcome()

    data object PasswordRequired : BackupImportOutcome()
}

data class BackupVerificationSummary(
    val isEncrypted: Boolean,
    val exportDate: Long,
    val platformCount: Int,
    val totalPasswordEntries: Int,
    val customCategoryCount: Int,
    val imageCount: Int = 0,
    val attachmentCount: Int = 0
)

/**
 * Taşınabilir & Tam Paket Yedekleme Yöneticisi.
 *
 * - Kullanıcı parolasından PBKDF2-HMAC-SHA256 (210.000 tur) ile anahtar türeterek AES-256-GCM şifreler.
 * - Görsel ve dosya ekleri (PDF, Word, Excel, TXT) dahil edildiğinde GZIP sıkıştırması uygular.
 * - Tek dokunuşla yeni telefona aktarım (Android Share Sheet / Quick Share / Drive) için
 *   FileProvider paylaşım URI'si üretebilir.
 * - v1, v2 ve v3 yedek formatlarıyla geriye dönük tam uyumludur.
 */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val platformRepository: PlatformRepository,
    private val passwordHistoryRepository: PasswordHistoryRepository,
    private val categoryRepository: CategoryRepository,
    private val imageRepository: ImageRepository,
    private val attachmentRepository: AttachmentRepository,
    private val cryptoManager: CryptoManager
) {

    companion object {
        private const val BACKUP_FORMAT_VERSION = 3
        private const val ENCRYPTED_FORMAT_ID = "password_vault_encrypted_v3"
        private const val COMPRESSION_GZIP = "gzip"
        private const val TRANSFER_CACHE_DIR = "transfer_backups"

        private val json = Json {
            prettyPrint = false
            ignoreUnknownKeys = true
        }
        private val prettyJson = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
        }
    }

    /**
     * Şifreli yedek oluşturur ve hedef URI'ye (veya uygulama dizinine) kaydeder.
     */
    suspend fun exportEncryptedJson(
        password: String,
        targetUri: Uri? = null,
        includeMedia: Boolean = true
    ): Result<String> = runCatching {
        require(password.length >= 6) { "Yedekleme parolası en az 6 karakter olmalıdır" }
        val outputText = buildEncryptedBackupString(password, includeMedia)
        writeOutput(outputText, targetUri, isEncrypted = true)
    }

    /**
     * Tek dokunuşla "Yeni Telefona Aktar" (Quick Share / Drive / Mail / Bluetooth) için
     * önbellekte şifreli yedek dosyası oluşturur ve güvenli FileProvider URI döner.
     */
    suspend fun createShareableEncryptedBackup(
        password: String,
        includeMedia: Boolean = true
    ): Result<Uri> = runCatching {
        require(password.length >= 6) { "Yedekleme parolası en az 6 karakter olmalıdır" }
        val outputText = buildEncryptedBackupString(password, includeMedia)

        val dir = File(context.cacheDir, TRANSFER_CACHE_DIR).apply {
            if (exists()) listFiles()?.forEach { it.delete() }
            mkdirs()
        }
        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        val transferFile = File(dir, "PasswordVault_Transfer_$ts.pvault.json")
        transferFile.writeText(outputText, Charsets.UTF_8)

        VaultFileStorage.getShareableUri(context, transferFile.absolutePath)
            ?: throw IllegalStateException("Paylaşım dosyası hazırlanamadı")
    }

    /**
     * Düz JSON olarak dışa aktarır (medyasız metin formatı).
     */
    suspend fun exportJson(targetUri: Uri? = null): Result<String> = runCatching {
        val backupData = createBackupData(includeMedia = false)
        val jsonString = prettyJson.encodeToString(backupData)
        writeOutput(jsonString, targetUri, isEncrypted = false)
    }

    suspend fun isEncryptedBackup(uri: Uri): Result<Boolean> = runCatching {
        val content = readTextFromUri(uri)
        isEncryptedContent(content)
    }

    suspend fun verifyBackup(uri: Uri, password: String? = null): Result<BackupVerificationSummary> = runCatching {
        val content = readTextFromUri(uri)
        val isEncrypted = isEncryptedContent(content)
        val backupData = parseBackupData(content, password)

        BackupVerificationSummary(
            isEncrypted = isEncrypted,
            exportDate = backupData.exportDate,
            platformCount = backupData.platforms.size,
            totalPasswordEntries = backupData.platforms.sumOf { it.passwordHistory.size },
            customCategoryCount = backupData.customCategories.size,
            imageCount = backupData.platforms.sumOf { it.images.size },
            attachmentCount = backupData.platforms.sumOf { it.attachments.size }
        )
    }

    suspend fun importBackup(uri: Uri, password: String? = null): Result<BackupImportOutcome> = runCatching {
        val content = readTextFromUri(uri)
        if (isEncryptedContent(content) && password.isNullOrBlank()) {
            return@runCatching BackupImportOutcome.PasswordRequired
        }

        val backupData = parseBackupData(content, password)
        val (platformsCount, passwordsCount, mediaCount) = importBackupData(backupData)
        BackupImportOutcome.Success(platformsCount, passwordsCount, mediaCount)
    }

    private suspend fun buildEncryptedBackupString(password: String, includeMedia: Boolean): String {
        val backupData = createBackupData(includeMedia = includeMedia)
        val rawJson = json.encodeToString(backupData)

        // GZIP ile sıkıştır, sonra PBKDF2 + AES-256-GCM ile şifrele
        val compressedBase64 = compressToBase64(rawJson)
        val encryptedPayload = cryptoManager.encryptWithPassword(compressedBase64, password)

        val envelope = EncryptedBackupEnvelope(
            format = ENCRYPTED_FORMAT_ID,
            encrypted = true,
            kdf = "PBKDF2WithHmacSHA256-210000",
            cipher = "AES-256-GCM",
            compression = COMPRESSION_GZIP,
            includesMedia = includeMedia,
            exportDate = backupData.exportDate,
            data = encryptedPayload
        )
        return prettyJson.encodeToString(envelope)
    }

    private fun isEncryptedContent(content: String): Boolean {
        return content.contains("\"encrypted\": true") ||
            content.contains("\"encrypted\":true") ||
            content.contains("password_vault_encrypted_")
    }

    private fun parseBackupData(content: String, password: String?): BackupData {
        return if (isEncryptedContent(content)) {
            val pw = password?.takeIf { it.isNotEmpty() }
                ?: throw IllegalArgumentException("Şifreli yedek için parola gereklidir")
            val envelope = json.decodeFromString<EncryptedBackupEnvelope>(content)
            val decryptedPayload = cryptoManager.decryptWithPassword(envelope.data, pw)
            val rawJson = if (envelope.compression.equals(COMPRESSION_GZIP, ignoreCase = true)) {
                decompressFromBase64(decryptedPayload)
            } else {
                decryptedPayload
            }
            json.decodeFromString<BackupData>(rawJson)
        } else {
            json.decodeFromString<BackupData>(content)
        }
    }

    private fun compressToBase64(text: String): String {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { gzip ->
            gzip.write(text.toByteArray(Charsets.UTF_8))
        }
        return Base64.getEncoder().encodeToString(out.toByteArray())
    }

    private fun decompressFromBase64(base64Gzip: String): String {
        val bytes = Base64.getDecoder().decode(base64Gzip)
        return GZIPInputStream(ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
    }

    private fun readTextFromUri(uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: throw IllegalStateException("Dosya okunamadı")
    }

    private fun writeOutput(content: String, targetUri: Uri?, isEncrypted: Boolean): String {
        if (targetUri != null) {
            // "wt" modu üzerine yazarken eski fazlalık baytların kalmasını önler
            val stream = context.contentResolver.openOutputStream(targetUri, "wt")
                ?: context.contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Hedef dosyaya yazılamadı")
            stream.bufferedWriter(Charsets.UTF_8).use { it.write(content) }
            return VaultFileStorage.resolveDisplayName(context, targetUri)
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val prefix = if (isEncrypted) "password_vault_encrypted" else "password_vault_plain"
        val ext = if (isEncrypted) "pvault.json" else "json"
        val file = File(context.getExternalFilesDir(null), "${prefix}_$timestamp.$ext")
        file.writeText(content, Charsets.UTF_8)
        return file.name
    }

    private suspend fun createBackupData(includeMedia: Boolean): BackupData {
        val platforms = platformRepository.getAllPlatforms().first()
        val categories = categoryRepository.getAllCategoriesOnce()

        val platformBackups = platforms.map { platform ->
            val history = passwordHistoryRepository.getPasswordHistory(platform.id).first()

            val logoBase64 = if (includeMedia && !platform.logoPath.isNullOrBlank()) {
                readFileAsBase64(platform.logoPath)
            } else null

            val imageBackups = if (includeMedia) {
                imageRepository.getImages(platform.id).first().mapNotNull { img ->
                    val b64 = readFileAsBase64(img.filePath) ?: return@mapNotNull null
                    MediaFileBackup(
                        fileName = img.fileName,
                        imageType = img.imageType,
                        description = img.description,
                        createdAt = img.createdAt,
                        dataBase64 = b64
                    )
                }
            } else emptyList()

            val attachmentBackups = if (includeMedia) {
                attachmentRepository.getAttachments(platform.id).first().mapNotNull { att ->
                    val b64 = readFileAsBase64(att.filePath) ?: return@mapNotNull null
                    AttachmentFileBackup(
                        fileName = att.fileName,
                        fileType = att.fileType,
                        mimeType = att.mimeType,
                        description = att.description,
                        createdAt = att.createdAt,
                        dataBase64 = b64
                    )
                }
            } else emptyList()

            PlatformBackup(
                id = platform.id,
                platformName = platform.platformName,
                username = platform.username,
                email = platform.email,
                website = platform.website,
                categoryName = platform.categoryName,
                notes = platform.notes,
                totpSecret = platform.totpSecret,
                recoveryCodes = platform.recoveryCodes,
                iconName = platform.iconName,
                logoType = platform.logoType,
                logoBase64 = logoBase64,
                isFavorite = platform.isFavorite,
                createdAt = platform.createdAt,
                passwordHistory = history.map { h ->
                    PasswordBackup(
                        password = h.password,
                        description = h.description,
                        isCurrent = h.isCurrent,
                        strengthScore = h.strengthScore,
                        createdAt = h.createdAt
                    )
                },
                images = imageBackups,
                attachments = attachmentBackups
            )
        }

        return BackupData(
            version = BACKUP_FORMAT_VERSION,
            exportDate = System.currentTimeMillis(),
            platforms = platformBackups,
            customCategories = categories
                .filter { !it.isDefault }
                .map { CategoryBackup(it.name, it.iconName, it.colorHex) }
        )
    }

    private suspend fun importBackupData(data: BackupData): Triple<Int, Int, Int> {
        val existingCategories = categoryRepository.getAllCategoriesOnce()
            .associateBy { it.name.lowercase() }
            .toMutableMap()

        data.customCategories.forEach { catBackup ->
            if (!existingCategories.containsKey(catBackup.name.lowercase())) {
                val id = categoryRepository.addCategory(
                    Category(
                        name = catBackup.name,
                        iconName = catBackup.iconName,
                        colorHex = catBackup.colorHex,
                        isDefault = false
                    )
                )
                existingCategories[catBackup.name.lowercase()] = Category(
                    id = id,
                    name = catBackup.name,
                    iconName = catBackup.iconName,
                    colorHex = catBackup.colorHex
                )
            }
        }

        var importedPlatforms = 0
        var importedPasswords = 0
        var importedMedia = 0

        data.platforms.forEach { platformBackup ->
            val matchedCategoryId = existingCategories[platformBackup.categoryName.lowercase()]?.id ?: 9L

            // Özel logo varsa dahili depolamaya geri yaz
            val restoredLogoPath = platformBackup.logoBase64?.takeIf { it.isNotBlank() }?.let { b64 ->
                runCatching {
                    val bytes = Base64.getDecoder().decode(b64)
                    VaultFileStorage.writeBytesToInternalDir(
                        context = context,
                        dirName = "vault_logos",
                        originalFileName = "logo_${platformBackup.platformName}.jpg",
                        bytes = bytes
                    ).absolutePath
                }.getOrNull()
            }

            val platformId = platformRepository.addPlatform(
                platform = Platform(
                    platformName = platformBackup.platformName,
                    username = platformBackup.username,
                    email = platformBackup.email,
                    website = platformBackup.website,
                    categoryId = matchedCategoryId,
                    notes = platformBackup.notes,
                    totpSecret = platformBackup.totpSecret,
                    recoveryCodes = platformBackup.recoveryCodes,
                    logoPath = restoredLogoPath,
                    logoType = if (restoredLogoPath != null) platformBackup.logoType else "ICON",
                    iconName = platformBackup.iconName,
                    isFavorite = platformBackup.isFavorite,
                    createdAt = platformBackup.createdAt
                ),
                initialPassword = ""
            )

            // Tüm şifre geçmişini geri yükle
            val sortedHistory = platformBackup.passwordHistory.sortedBy { it.createdAt }
            sortedHistory.forEach { pwEntry ->
                val resolvedPassword = pwEntry.password.ifEmpty {
                    if (pwEntry.encryptedPassword.isNotBlank()) cryptoManager.decrypt(pwEntry.encryptedPassword) else ""
                }
                if (resolvedPassword.isNotEmpty()) {
                    passwordHistoryRepository.restorePasswordEntry(
                        platformId = platformId,
                        password = resolvedPassword,
                        description = pwEntry.description,
                        isCurrent = pwEntry.isCurrent,
                        createdAt = pwEntry.createdAt
                    )
                    importedPasswords++
                }
            }

            // Görselleri geri yükle
            platformBackup.images.forEach { imgBackup ->
                runCatching {
                    val bytes = Base64.getDecoder().decode(imgBackup.dataBase64)
                    val file = VaultFileStorage.writeBytesToInternalDir(
                        context = context,
                        dirName = "vault_images",
                        originalFileName = imgBackup.fileName,
                        bytes = bytes
                    )
                    imageRepository.addImage(
                        VaultImage(
                            platformId = platformId,
                            filePath = file.absolutePath,
                            fileName = imgBackup.fileName,
                            imageType = imgBackup.imageType,
                            fileSize = file.length(),
                            description = imgBackup.description,
                            createdAt = imgBackup.createdAt
                        )
                    )
                    importedMedia++
                }
            }

            // Dosya eklerini geri yükle
            platformBackup.attachments.forEach { attBackup ->
                runCatching {
                    val bytes = Base64.getDecoder().decode(attBackup.dataBase64)
                    val file = VaultFileStorage.writeBytesToInternalDir(
                        context = context,
                        dirName = "vault_attachments",
                        originalFileName = attBackup.fileName,
                        bytes = bytes
                    )
                    attachmentRepository.addAttachment(
                        Attachment(
                            platformId = platformId,
                            filePath = file.absolutePath,
                            fileName = attBackup.fileName,
                            fileType = attBackup.fileType,
                            mimeType = attBackup.mimeType,
                            fileSize = file.length(),
                            description = attBackup.description,
                            createdAt = attBackup.createdAt
                        )
                    )
                    importedMedia++
                }
            }

            importedPlatforms++
        }

        return Triple(importedPlatforms, importedPasswords, importedMedia)
    }

    private fun readFileAsBase64(path: String): String? {
        return runCatching {
            val file = File(path)
            if (!file.exists() || !file.isFile) return null
            Base64.getEncoder().encodeToString(file.readBytes())
        }.getOrNull()
    }
}

// ── Serialization Models ──────────────────────

@Serializable
data class EncryptedBackupEnvelope(
    val format: String = "password_vault_encrypted_v3",
    val encrypted: Boolean = true,
    val kdf: String = "PBKDF2WithHmacSHA256-210000",
    val cipher: String = "AES-256-GCM",
    val compression: String = "none",
    val includesMedia: Boolean = false,
    val exportDate: Long = 0L,
    val data: String
)

@Serializable
data class BackupData(
    val version: Int = 3,
    val exportDate: Long = 0L,
    val platforms: List<PlatformBackup> = emptyList(),
    val customCategories: List<CategoryBackup> = emptyList()
)

@Serializable
data class PlatformBackup(
    val id: Long = 0L,
    val platformName: String,
    val username: String = "",
    val email: String = "",
    val website: String = "",
    val categoryName: String = "Diğer",
    val notes: String = "",
    val totpSecret: String = "",
    val recoveryCodes: String = "",
    val iconName: String = "lock",
    val logoType: String = "ICON",
    val logoBase64: String? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val passwordHistory: List<PasswordBackup> = emptyList(),
    val images: List<MediaFileBackup> = emptyList(),
    val attachments: List<AttachmentFileBackup> = emptyList()
)

@Serializable
data class PasswordBackup(
    val password: String = "",
    val description: String = "",
    val isCurrent: Boolean = false,
    val strengthScore: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val encryptedPassword: String = ""
)

@Serializable
data class MediaFileBackup(
    val fileName: String,
    val imageType: String = "SCREENSHOT",
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val dataBase64: String
)

@Serializable
data class AttachmentFileBackup(
    val fileName: String,
    val fileType: String = "OTHER",
    val mimeType: String = "application/octet-stream",
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val dataBase64: String
)

@Serializable
data class CategoryBackup(
    val name: String,
    val iconName: String = "folder",
    val colorHex: String = "#0EA5A4"
)
