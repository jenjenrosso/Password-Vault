package com.mskaraoglu.passwordvault.domain.model

/**
 * Domain katmanı model sınıfları.
 * Entity'lerden bağımsız, saf Kotlin sınıfları.
 * UI ve business logic bu modelleri kullanır.
 */

data class Platform(
    val id: Long = 0,
    val platformName: String,
    val username: String = "",
    val email: String = "",
    val website: String = "",
    val categoryId: Long = 9L,
    val categoryName: String = "Diğer",
    val categoryColorHex: String = "#546E7A",
    val categoryIconName: String = "more_horiz",
    val notes: String = "",
    val totpSecret: String = "", // Decrypt edilmiş 2FA gizli anahtarı / otpauth URI
    val recoveryCodes: String = "", // Decrypt edilmiş kurtarma kodları
    val logoPath: String? = null,
    val logoType: String = "ICON",
    val iconName: String = "lock",
    val isFavorite: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val passwordReminderDays: Int = 0,
    val currentPassword: String = "", // Decrypt edilmiş güncel şifre
    val currentPasswordId: Long = 0,
    val passwordStrengthScore: Int = 0,
    val passwordStrength: PasswordStrength = PasswordStrength.WEAK,
    val oldPasswordCount: Int = 0,
    val imageCount: Int = 0,
    val attachmentCount: Int = 0,
    val lastPasswordChangedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class PasswordHistory(
    val id: Long = 0,
    val platformId: Long,
    val password: String, // Decrypt edilmiş
    val encryptedPassword: String = "",
    val passwordHash: String = "",
    val description: String = "",
    val isCurrent: Boolean = false,
    val strengthScore: Int = 0,
    val strength: PasswordStrength = PasswordStrength.WEAK,
    val createdAt: Long = System.currentTimeMillis()
)

data class Category(
    val id: Long = 0,
    val name: String,
    val iconName: String = "folder",
    val colorHex: String = "#6200EE",
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val platformCount: Int = 0
)

data class VaultImage(
    val id: Long = 0,
    val platformId: Long,
    val filePath: String,
    val fileName: String,
    val imageType: String = "SCREENSHOT",
    val fileSize: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class Attachment(
    val id: Long = 0,
    val platformId: Long,
    val filePath: String,
    val fileName: String,
    val fileType: String,
    val mimeType: String,
    val fileSize: Long = 0L,
    val description: String = "",
    val isEncrypted: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class RecentAccess(
    val id: Long = 0,
    val platformId: Long,
    val platformName: String = "",
    val categoryId: Long = 0,
    val logoPath: String? = null,
    val iconName: String = "lock",
    val accessedAt: Long = System.currentTimeMillis()
)

data class SecurityAuditResult(
    val reusedPasswords: List<ReusedPasswordGroup>,
    val weakPasswords: List<WeakPasswordEntry>,
    val totalScore: Int // 0-100
)

data class ReusedPasswordGroup(
    val passwordHash: String,
    val platforms: List<Platform>,
    val usageCount: Int
)

data class WeakPasswordEntry(
    val platform: Platform,
    val strength: PasswordStrength,
    val score: Int
)

data class Statistics(
    val totalPlatforms: Int,
    val totalPasswords: Int,
    val totalOldPasswords: Int,
    val favoritesCount: Int,
    val reusedPasswordsCount: Int,
    val categoryDistribution: Map<String, Int>,
    val strengthDistribution: Map<PasswordStrength, Int>,
    val mostUsedCategory: String,
    val oldestEntryDate: Long?,
    val newestEntryDate: Long?,
    val lastChangedPasswordDate: Long?
)

enum class PasswordStrength(val label: String, val score: Int) {
    VERY_WEAK("Çok Zayıf", 20),
    WEAK("Zayıf", 40),
    MEDIUM("Orta", 60),
    STRONG("Güçlü", 80),
    VERY_STRONG("Çok Güçlü", 100)
}

enum class SortOrder {
    ALPHABETICAL, DATE_MODIFIED, DATE_CREATED, FAVORITES_FIRST, PASSWORD_COUNT
}

enum class FilterType {
    ALL, CATEGORY, FAVORITES, RECENTLY_USED
}

data class SearchFilter(
    val query: String = "",
    val categoryId: Long? = null,
    val showOnlyFavorites: Boolean = false,
    val sortOrder: SortOrder = SortOrder.ALPHABETICAL
)
