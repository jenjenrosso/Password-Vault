package com.mskaraoglu.passwordvault.data.repository

import com.mskaraoglu.passwordvault.data.database.dao.*
import com.mskaraoglu.passwordvault.data.database.entity.*
import com.mskaraoglu.passwordvault.data.mapper.*
import com.mskaraoglu.passwordvault.domain.model.*
import com.mskaraoglu.passwordvault.domain.repository.*
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.utils.PasswordStrengthCalculator
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

// ──────────────────────────────────────────
// PasswordHistoryRepositoryImpl
// ──────────────────────────────────────────

@Singleton
class PasswordHistoryRepositoryImpl @Inject constructor(
    private val passwordHistoryDao: PasswordHistoryDao,
    private val cryptoManager: CryptoManager
) : PasswordHistoryRepository {

    override fun getPasswordHistory(platformId: Long): Flow<List<PasswordHistory>> =
        passwordHistoryDao.getPasswordHistoryForPlatform(platformId).map { entities ->
            entities.map { entity ->
                val decrypted = cryptoManager.decrypt(entity.encryptedPassword)
                entity.toDomain(decryptedPassword = decrypted)
            }
        }

    override suspend fun getCurrentPassword(platformId: Long): PasswordHistory? {
        val entity = passwordHistoryDao.getCurrentPasswordOnce(platformId) ?: return null
        val decrypted = cryptoManager.decrypt(entity.encryptedPassword)
        return entity.toDomain(decryptedPassword = decrypted)
    }

    override suspend fun addPassword(platformId: Long, password: String, description: String): Long {
        val encrypted = cryptoManager.encrypt(password)
        val hash = cryptoManager.hashPassword(password)
        val score = PasswordStrengthCalculator.calculateScore(password)

        passwordHistoryDao.markAllAsOld(platformId)

        return passwordHistoryDao.insertPasswordHistory(
            PasswordHistoryEntity(
                platformId = platformId,
                encryptedPassword = encrypted,
                passwordHash = hash,
                description = description,
                isCurrent = true,
                strengthScore = score
            )
        )
    }

    override suspend fun restorePasswordEntry(
        platformId: Long,
        password: String,
        description: String,
        isCurrent: Boolean,
        createdAt: Long
    ): Long {
        val encrypted = cryptoManager.encrypt(password)
        val hash = cryptoManager.hashPassword(password)
        val score = PasswordStrengthCalculator.calculateScore(password)

        if (isCurrent) {
            passwordHistoryDao.markAllAsOld(platformId)
        }

        return passwordHistoryDao.insertPasswordHistory(
            PasswordHistoryEntity(
                platformId = platformId,
                encryptedPassword = encrypted,
                passwordHash = hash,
                description = description,
                isCurrent = isCurrent,
                strengthScore = score,
                createdAt = createdAt
            )
        )
    }

    override suspend fun updatePassword(platformId: Long, newPassword: String, description: String) {
        addPassword(platformId, newPassword, description)
    }

    override suspend fun deletePasswordHistory(id: Long) {
        passwordHistoryDao.deleteById(id)
    }

    override suspend fun updateDescription(id: Long, description: String) {
        passwordHistoryDao.updateDescription(id, description)
    }

    override fun getPasswordCount(platformId: Long): Flow<Int> =
        passwordHistoryDao.getPasswordCountForPlatform(platformId)

    override fun getOldPasswordCount(platformId: Long): Flow<Int> =
        passwordHistoryDao.getOldPasswordCountForPlatform(platformId)

    override fun getTotalPasswordCount(): Flow<Int> =
        passwordHistoryDao.getTotalPasswordCount()

    override fun getTotalOldPasswordCount(): Flow<Int> =
        passwordHistoryDao.getTotalOldPasswordCount()

    override suspend fun getReusedPasswords(): List<ReusedPasswordGroup> = emptyList()
}

// ──────────────────────────────────────────
// ImageRepositoryImpl
// ──────────────────────────────────────────

@Singleton
class ImageRepositoryImpl @Inject constructor(
    private val imageDao: ImageDao
) : ImageRepository {

    override fun getImages(platformId: Long): Flow<List<VaultImage>> =
        imageDao.getImagesForPlatform(platformId).map { it.map { e -> e.toDomain() } }

    override suspend fun addImage(image: VaultImage): Long =
        imageDao.insertImage(image.toEntity())

    override suspend fun deleteImage(id: Long) = imageDao.deleteById(id)

    override suspend fun deleteAllImages(platformId: Long) =
        imageDao.deleteAllForPlatform(platformId)

    override fun getImageCount(platformId: Long): Flow<Int> =
        imageDao.getImageCountForPlatform(platformId)
}

// ──────────────────────────────────────────
// AttachmentRepositoryImpl
// ──────────────────────────────────────────

@Singleton
class AttachmentRepositoryImpl @Inject constructor(
    private val attachmentDao: AttachmentDao
) : AttachmentRepository {

    override fun getAttachments(platformId: Long): Flow<List<Attachment>> =
        attachmentDao.getAttachmentsForPlatform(platformId).map { it.map { e -> e.toDomain() } }

    override suspend fun addAttachment(attachment: Attachment): Long =
        attachmentDao.insertAttachment(attachment.toEntity())

    override suspend fun deleteAttachment(id: Long) = attachmentDao.deleteById(id)

    override suspend fun deleteAllAttachments(platformId: Long) =
        attachmentDao.deleteAllForPlatform(platformId)

    override fun getAttachmentCount(platformId: Long): Flow<Int> =
        attachmentDao.getAttachmentCountForPlatform(platformId)
}

// ──────────────────────────────────────────
// CategoryRepositoryImpl
// ──────────────────────────────────────────

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao
) : CategoryRepository {

    override fun getAllCategories(): Flow<List<Category>> =
        categoryDao.getAllCategories().map { it.map { e -> e.toDomain() } }

    override suspend fun getAllCategoriesOnce(): List<Category> =
        categoryDao.getAllCategoriesOnce().map { it.toDomain() }

    override suspend fun addCategory(category: Category): Long =
        categoryDao.insertCategory(category.toEntity())

    override suspend fun updateCategory(category: Category) =
        categoryDao.updateCategory(category.toEntity())

    override suspend fun deleteCustomCategory(id: Long): Boolean =
        categoryDao.deleteCustomCategory(id) > 0

    override suspend fun getCategoryById(id: Long): Category? =
        categoryDao.getCategoryById(id)?.toDomain()
}

// ──────────────────────────────────────────
// RecentAccessRepositoryImpl
// ──────────────────────────────────────────

@Singleton
class RecentAccessRepositoryImpl @Inject constructor(
    private val recentAccessDao: RecentAccessDao,
    private val platformDao: PlatformDao
) : RecentAccessRepository {

    override fun getRecentAccess(): Flow<List<RecentAccess>> =
        recentAccessDao.getRecentAccess().map { accesses ->
            accesses.mapNotNull { access ->
                val platform = platformDao.getPlatformByIdOnce(access.platformId)
                platform?.let {
                    RecentAccess(
                        id = access.id,
                        platformId = access.platformId,
                        platformName = it.platformName,
                        categoryId = it.categoryId,
                        logoPath = it.logoPath,
                        iconName = it.iconName,
                        accessedAt = access.accessedAt
                    )
                }
            }
        }

    override suspend fun recordAccess(platformId: Long) {
        recentAccessDao.deleteForPlatform(platformId)
        recentAccessDao.insertRecentAccess(
            RecentAccessEntity(platformId = platformId)
        )
        recentAccessDao.trimOldEntries()
    }

    override suspend fun clearRecentAccess() {
        recentAccessDao.clearAll()
    }
}

// ──────────────────────────────────────────
// RecycleBinRepositoryImpl
// ──────────────────────────────────────────

@Singleton
class RecycleBinRepositoryImpl @Inject constructor(
    private val recycleBinDao: RecycleBinDao,
    private val platformDao: PlatformDao
) : RecycleBinRepository {

    override fun getRecycleBinItems(): Flow<List<Platform>> =
        platformDao.getDeletedPlatforms().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun cleanupExpired(): Int {
        val now = System.currentTimeMillis()
        val cutoff = now - (30L * 24 * 60 * 60 * 1000)
        val expired = recycleBinDao.getExpiredItems(now)
        expired.forEach { item ->
            platformDao.permanentlyDelete(item.platformId)
        }
        recycleBinDao.deleteExpiredItems(now)
        // RecycleBin tablosunda olmasa bile 30 günü geçmiş soft-deleted kayıtları temizle
        platformDao.deleteExpiredItems(cutoff)
        return expired.size
    }

    override suspend fun emptyRecycleBin() {
        recycleBinDao.emptyRecycleBin()
        platformDao.deleteExpiredItems(Long.MAX_VALUE)
    }

    override fun getRecycleBinCount(): Flow<Int> =
        platformDao.getDeletedPlatforms().map { it.size }
}

// ──────────────────────────────────────────
// StatisticsRepositoryImpl
// ──────────────────────────────────────────

@Singleton
class StatisticsRepositoryImpl @Inject constructor(
    private val platformDao: PlatformDao,
    private val passwordHistoryDao: PasswordHistoryDao,
    private val categoryDao: CategoryDao
) : StatisticsRepository {

    override suspend fun getStatistics(): Statistics {
        val activePlatforms = platformDao.getAllPlatforms().first()
        val categories = categoryDao.getAllCategoriesOnce()
        val categoryMap = categories.associateBy { it.id }

        val categoryDist = mutableMapOf<String, Int>()
        categories.forEach { cat -> categoryDist[cat.name] = 0 }

        val strengthDist = PasswordStrength.entries.associateWith { 0 }.toMutableMap()
        val activeHashes = mutableMapOf<String, Int>()

        var totalPasswords = 0
        var totalOldPasswords = 0

        activePlatforms.forEach { entity ->
            val catName = categoryMap[entity.categoryId]?.name ?: "Diğer"
            categoryDist[catName] = (categoryDist[catName] ?: 0) + 1

            val history = passwordHistoryDao.getPasswordHistoryForPlatformOnce(entity.id)
            totalPasswords += history.size
            totalOldPasswords += history.count { !it.isCurrent }

            val current = history.firstOrNull { it.isCurrent }
            if (current != null) {
                val strength = PasswordStrengthCalculatorMapper.fromScore(current.strengthScore)
                strengthDist[strength] = (strengthDist[strength] ?: 0) + 1
                if (current.passwordHash.isNotBlank()) {
                    activeHashes[current.passwordHash] = (activeHashes[current.passwordHash] ?: 0) + 1
                }
            }
        }

        val reusedCount = activeHashes.values.count { it > 1 }
        val mostUsed = categoryDist.entries
            .filter { it.value > 0 }
            .maxByOrNull { it.value }
            ?.key ?: ""

        val lastChanged = passwordHistoryDao.getLastChangedPassword()

        return Statistics(
            totalPlatforms = activePlatforms.size,
            totalPasswords = totalPasswords,
            totalOldPasswords = totalOldPasswords,
            favoritesCount = activePlatforms.count { it.isFavorite },
            reusedPasswordsCount = reusedCount,
            categoryDistribution = categoryDist,
            strengthDistribution = strengthDist,
            mostUsedCategory = mostUsed,
            oldestEntryDate = platformDao.getOldestPlatform()?.createdAt,
            newestEntryDate = platformDao.getNewestPlatform()?.createdAt,
            lastChangedPasswordDate = lastChanged?.createdAt
        )
    }
}
