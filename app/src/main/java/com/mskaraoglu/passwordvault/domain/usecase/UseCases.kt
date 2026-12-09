package com.mskaraoglu.passwordvault.domain.usecase

import com.mskaraoglu.passwordvault.backup.AutoBackupSyncManager
import com.mskaraoglu.passwordvault.domain.model.*
import com.mskaraoglu.passwordvault.domain.repository.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

// ══════════════════════════════════════════════
// PLATFORM USE CASES
// ══════════════════════════════════════════════

class GetAllPlatformsUseCase @Inject constructor(
    private val repository: PlatformRepository
) {
    operator fun invoke(filter: SearchFilter = SearchFilter()): Flow<List<Platform>> =
        repository.getAllPlatforms(filter)
}

class GetPlatformByIdUseCase @Inject constructor(
    private val repository: PlatformRepository
) {
    operator fun invoke(id: Long): Flow<Platform?> = repository.getPlatformById(id)
    suspend fun once(id: Long): Platform? = repository.getPlatformByIdOnce(id)
}

class GetFavoritePlatformsUseCase @Inject constructor(
    private val repository: PlatformRepository
) {
    operator fun invoke(): Flow<List<Platform>> = repository.getFavoritePlatforms()
}

class AddPlatformUseCase @Inject constructor(
    private val repository: PlatformRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(platform: Platform, initialPassword: String): Result<Long> =
        runCatching {
            require(platform.platformName.isNotBlank()) { "Platform adı boş olamaz" }
            require(initialPassword.isNotBlank()) { "Şifre boş olamaz" }
            repository.addPlatform(platform, initialPassword).also {
                autoBackupSyncManager.triggerBackgroundSync()
            }
        }
}

class UpdatePlatformUseCase @Inject constructor(
    private val repository: PlatformRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(platform: Platform): Result<Unit> =
        runCatching {
            require(platform.id > 0) { "Geçersiz platform ID" }
            repository.updatePlatform(platform)
            autoBackupSyncManager.triggerBackgroundSync()
        }
}

class DeletePlatformUseCase @Inject constructor(
    private val repository: PlatformRepository,
    private val recentAccessRepository: RecentAccessRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    /** Soft delete – çöp kutusuna taşır */
    suspend operator fun invoke(id: Long): Result<Unit> =
        runCatching {
            repository.softDeletePlatform(id)
            autoBackupSyncManager.triggerBackgroundSync()
        }
}

class RestorePlatformUseCase @Inject constructor(
    private val repository: PlatformRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(id: Long): Result<Unit> =
        runCatching {
            repository.restorePlatform(id)
            autoBackupSyncManager.triggerBackgroundSync()
        }
}

class PermanentlyDeletePlatformUseCase @Inject constructor(
    private val repository: PlatformRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(id: Long): Result<Unit> =
        runCatching {
            repository.permanentlyDeletePlatform(id)
            autoBackupSyncManager.triggerBackgroundSync()
        }
}

class ToggleFavoriteUseCase @Inject constructor(
    private val repository: PlatformRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(id: Long, isFavorite: Boolean): Result<Unit> =
        runCatching {
            repository.toggleFavorite(id, isFavorite)
            autoBackupSyncManager.triggerBackgroundSync()
        }
}

class GetDeletedPlatformsUseCase @Inject constructor(
    private val repository: PlatformRepository
) {
    operator fun invoke(): Flow<List<Platform>> = repository.getDeletedPlatforms()
}

// ══════════════════════════════════════════════
// PASSWORD HISTORY USE CASES
// ══════════════════════════════════════════════

class GetPasswordHistoryUseCase @Inject constructor(
    private val repository: PasswordHistoryRepository
) {
    operator fun invoke(platformId: Long): Flow<List<PasswordHistory>> =
        repository.getPasswordHistory(platformId)
}

class UpdatePasswordUseCase @Inject constructor(
    private val passwordRepository: PasswordHistoryRepository,
    private val platformRepository: PlatformRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(
        platformId: Long,
        newPassword: String,
        description: String = ""
    ): Result<Unit> = runCatching {
        require(newPassword.isNotBlank()) { "Yeni şifre boş olamaz" }
        passwordRepository.updatePassword(platformId, newPassword, description)
        val platform = platformRepository.getPlatformByIdOnce(platformId)
        platform?.let {
            platformRepository.updatePlatform(
                it.copy(updatedAt = System.currentTimeMillis())
            )
        }
        autoBackupSyncManager.triggerBackgroundSync()
    }
}

class DeletePasswordHistoryUseCase @Inject constructor(
    private val repository: PasswordHistoryRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(id: Long): Result<Unit> =
        runCatching {
            repository.deletePasswordHistory(id)
            autoBackupSyncManager.triggerBackgroundSync()
        }
}

class UpdatePasswordDescriptionUseCase @Inject constructor(
    private val repository: PasswordHistoryRepository
) {
    suspend operator fun invoke(id: Long, description: String): Result<Unit> =
        runCatching { repository.updateDescription(id, description) }
}

// ══════════════════════════════════════════════
// CATEGORY USE CASES
// ══════════════════════════════════════════════

class GetCategoriesUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    operator fun invoke(): Flow<List<Category>> = repository.getAllCategories()
    suspend fun once(): List<Category> = repository.getAllCategoriesOnce()
}

class AddCategoryUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    suspend operator fun invoke(category: Category): Result<Long> =
        runCatching {
            require(category.name.isNotBlank()) { "Kategori adı boş olamaz" }
            repository.addCategory(category)
        }
}

class UpdateCategoryUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    suspend operator fun invoke(category: Category): Result<Unit> =
        runCatching {
            require(!category.isDefault) { "Varsayılan kategoriler düzenlenemez" }
            repository.updateCategory(category)
        }
}

class DeleteCategoryUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    suspend operator fun invoke(id: Long): Result<Boolean> =
        runCatching { repository.deleteCustomCategory(id) }
}

// ══════════════════════════════════════════════
// RECENT ACCESS USE CASES
// ══════════════════════════════════════════════

class GetRecentAccessUseCase @Inject constructor(
    private val repository: RecentAccessRepository
) {
    operator fun invoke(): Flow<List<RecentAccess>> = repository.getRecentAccess()
}

class RecordAccessUseCase @Inject constructor(
    private val repository: RecentAccessRepository
) {
    suspend operator fun invoke(platformId: Long) = repository.recordAccess(platformId)
}

// ══════════════════════════════════════════════
// TRASH USE CASES
// ══════════════════════════════════════════════

class CleanupTrashUseCase @Inject constructor(
    private val repository: RecycleBinRepository
) {
    suspend operator fun invoke(): Result<Int> =
        runCatching { repository.cleanupExpired() }
}

class EmptyTrashUseCase @Inject constructor(
    private val repository: RecycleBinRepository
) {
    suspend operator fun invoke(): Result<Unit> =
        runCatching { repository.emptyRecycleBin() }
}

// ══════════════════════════════════════════════
// IMAGE USE CASES
// ══════════════════════════════════════════════

class GetImagesUseCase @Inject constructor(
    private val repository: ImageRepository
) {
    operator fun invoke(platformId: Long): Flow<List<VaultImage>> =
        repository.getImages(platformId)
}

class AddImageUseCase @Inject constructor(
    private val repository: ImageRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(image: VaultImage): Result<Long> =
        runCatching {
            repository.addImage(image).also { autoBackupSyncManager.triggerBackgroundSync() }
        }
}

class DeleteImageUseCase @Inject constructor(
    private val repository: ImageRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(id: Long): Result<Unit> =
        runCatching {
            repository.deleteImage(id)
            autoBackupSyncManager.triggerBackgroundSync()
        }
}

// ══════════════════════════════════════════════
// ATTACHMENT USE CASES
// ══════════════════════════════════════════════

class GetAttachmentsUseCase @Inject constructor(
    private val repository: AttachmentRepository
) {
    operator fun invoke(platformId: Long): Flow<List<Attachment>> =
        repository.getAttachments(platformId)
}

class AddAttachmentUseCase @Inject constructor(
    private val repository: AttachmentRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(attachment: Attachment): Result<Long> =
        runCatching {
            repository.addAttachment(attachment).also { autoBackupSyncManager.triggerBackgroundSync() }
        }
}

class DeleteAttachmentUseCase @Inject constructor(
    private val repository: AttachmentRepository,
    private val autoBackupSyncManager: AutoBackupSyncManager
) {
    suspend operator fun invoke(id: Long): Result<Unit> =
        runCatching {
            repository.deleteAttachment(id)
            autoBackupSyncManager.triggerBackgroundSync()
        }
}

// ══════════════════════════════════════════════
// STATISTICS USE CASES
// ══════════════════════════════════════════════

class GetStatisticsUseCase @Inject constructor(
    private val repository: StatisticsRepository
) {
    suspend operator fun invoke(): Result<Statistics> =
        runCatching { repository.getStatistics() }
}

// ══════════════════════════════════════════════
// SECURITY AUDIT USE CASES
// ══════════════════════════════════════════════

class GetSecurityAuditUseCase @Inject constructor(
    private val platformRepository: PlatformRepository,
    private val passwordHistoryRepository: PasswordHistoryRepository
) {
    suspend operator fun invoke(): Result<SecurityAuditResult> = runCatching {
        val allPlatforms = platformRepository.getAllPlatforms().first()

        val reusedPasswords = mutableListOf<ReusedPasswordGroup>()
        val weakPasswords = mutableListOf<WeakPasswordEntry>()
        var totalScore = 100

        // Tekrarlanan şifre analizi
        val hashToPlatformMap = mutableMapOf<String, MutableList<Platform>>()

        allPlatforms.forEach { platform ->
            val history = passwordHistoryRepository.getCurrentPassword(platform.id)
            history?.let {
                if (it.passwordHash.isNotBlank()) {
                    hashToPlatformMap.getOrPut(it.passwordHash) { mutableListOf() }.add(platform)
                }
            }

            // Zayıf şifre kontrolü
            if (platform.passwordStrengthScore < 40) {
                weakPasswords.add(
                    WeakPasswordEntry(
                        platform = platform,
                        strength = platform.passwordStrength,
                        score = platform.passwordStrengthScore
                    )
                )
                totalScore -= 10
            }
        }

        hashToPlatformMap.forEach { (hash, platforms) ->
            if (platforms.size > 1) {
                reusedPasswords.add(
                    ReusedPasswordGroup(
                        passwordHash = hash,
                        platforms = platforms,
                        usageCount = platforms.size
                    )
                )
                totalScore -= 15
            }
        }

        SecurityAuditResult(
            reusedPasswords = reusedPasswords,
            weakPasswords = weakPasswords,
            totalScore = totalScore.coerceIn(0, 100)
        )
    }
}
