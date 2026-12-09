package com.mskaraoglu.passwordvault.data.repository

import com.mskaraoglu.passwordvault.data.database.dao.AttachmentDao
import com.mskaraoglu.passwordvault.data.database.dao.CategoryDao
import com.mskaraoglu.passwordvault.data.database.dao.ImageDao
import com.mskaraoglu.passwordvault.data.database.dao.PasswordHistoryDao
import com.mskaraoglu.passwordvault.data.database.dao.PlatformDao
import com.mskaraoglu.passwordvault.data.database.dao.RecentAccessDao
import com.mskaraoglu.passwordvault.data.database.dao.RecycleBinDao
import com.mskaraoglu.passwordvault.data.database.entity.PasswordHistoryEntity
import com.mskaraoglu.passwordvault.data.database.entity.PlatformEntity
import com.mskaraoglu.passwordvault.data.database.entity.RecycleBinEntity
import com.mskaraoglu.passwordvault.data.mapper.toDomain
import com.mskaraoglu.passwordvault.data.mapper.toEntity
import com.mskaraoglu.passwordvault.domain.model.Platform
import com.mskaraoglu.passwordvault.domain.model.SearchFilter
import com.mskaraoglu.passwordvault.domain.model.SortOrder
import com.mskaraoglu.passwordvault.domain.repository.PlatformRepository
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.utils.PasswordStrengthCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlatformRepositoryImpl @Inject constructor(
    private val platformDao: PlatformDao,
    private val passwordHistoryDao: PasswordHistoryDao,
    private val categoryDao: CategoryDao,
    private val recentAccessDao: RecentAccessDao,
    private val recycleBinDao: RecycleBinDao,
    private val imageDao: ImageDao,
    private val attachmentDao: AttachmentDao,
    private val cryptoManager: CryptoManager
) : PlatformRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getAllPlatforms(filter: SearchFilter): Flow<List<Platform>> {
        return platformDao.getAllPlatforms().flatMapLatest { entities ->
            flow {
                val enriched = enrichPlatforms(entities)
                val query = filter.query.trim().lowercase()

                val filtered = enriched.filter { platform ->
                    val matchesCategory = filter.categoryId == null || platform.categoryId == filter.categoryId
                    val matchesFavorite = !filter.showOnlyFavorites || platform.isFavorite
                    val matchesQuery = query.isEmpty() ||
                        platform.platformName.lowercase().contains(query) ||
                        platform.username.lowercase().contains(query) ||
                        platform.email.lowercase().contains(query) ||
                        platform.website.lowercase().contains(query) ||
                        platform.categoryName.lowercase().contains(query) ||
                        platform.notes.lowercase().contains(query)

                    matchesCategory && matchesFavorite && matchesQuery
                }

                val sorted = when (filter.sortOrder) {
                    SortOrder.ALPHABETICAL -> filtered.sortedWith(
                        compareByDescending<Platform> { it.isFavorite }
                            .thenBy { it.platformName.lowercase() }
                    )
                    SortOrder.DATE_MODIFIED -> filtered.sortedByDescending { it.lastPasswordChangedAt }
                    SortOrder.DATE_CREATED -> filtered.sortedByDescending { it.createdAt }
                    SortOrder.FAVORITES_FIRST -> filtered.sortedWith(
                        compareByDescending<Platform> { it.isFavorite }
                            .thenByDescending { it.updatedAt }
                    )
                    SortOrder.PASSWORD_COUNT -> filtered.sortedWith(
                        compareByDescending<Platform> { it.oldPasswordCount }
                            .thenBy { it.platformName.lowercase() }
                    )
                }

                emit(sorted)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getPlatformById(id: Long): Flow<Platform?> =
        platformDao.getPlatformById(id).flatMapLatest { entity ->
            flow { emit(entity?.let { enrichPlatform(it) }) }
        }

    override suspend fun getPlatformByIdOnce(id: Long): Platform? =
        platformDao.getPlatformByIdOnce(id)?.let { enrichPlatform(it) }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getFavoritePlatforms(): Flow<List<Platform>> =
        platformDao.getFavoritePlatforms().flatMapLatest { entities ->
            flow { emit(enrichPlatforms(entities)) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun getDeletedPlatforms(): Flow<List<Platform>> =
        platformDao.getDeletedPlatforms().flatMapLatest { entities ->
            flow { emit(enrichPlatforms(entities)) }
        }

    override suspend fun addPlatform(platform: Platform, initialPassword: String): Long {
        val encTotp = if (platform.totpSecret.isNotBlank()) cryptoManager.encrypt(platform.totpSecret) else ""
        val encRecovery = if (platform.recoveryCodes.isNotBlank()) cryptoManager.encrypt(platform.recoveryCodes) else ""
        val platformId = platformDao.insertPlatform(
            platform.toEntity(
                encryptedTotpSecret = encTotp,
                encryptedRecoveryCodes = encRecovery
            )
        )

        if (initialPassword.isNotBlank()) {
            val score = PasswordStrengthCalculator.calculateScore(initialPassword)
            val encrypted = cryptoManager.encrypt(initialPassword)
            val hash = cryptoManager.hashPassword(initialPassword)

            passwordHistoryDao.insertPasswordHistory(
                PasswordHistoryEntity(
                    platformId = platformId,
                    encryptedPassword = encrypted,
                    passwordHash = hash,
                    isCurrent = true,
                    strengthScore = score
                )
            )
        }

        return platformId
    }

    override suspend fun updatePlatform(platform: Platform) {
        val encTotp = if (platform.totpSecret.isNotBlank()) cryptoManager.encrypt(platform.totpSecret) else ""
        val encRecovery = if (platform.recoveryCodes.isNotBlank()) cryptoManager.encrypt(platform.recoveryCodes) else ""
        platformDao.updatePlatform(
            platform.toEntity(
                encryptedTotpSecret = encTotp,
                encryptedRecoveryCodes = encRecovery
            ).copy(updatedAt = System.currentTimeMillis())
        )
    }

    override suspend fun softDeletePlatform(id: Long) {
        val now = System.currentTimeMillis()
        val existing = platformDao.getPlatformByIdOnce(id)
        platformDao.softDelete(id, now)
        recentAccessDao.deleteForPlatform(id)
        if (existing != null) {
            recycleBinDao.insertToRecycleBin(
                RecycleBinEntity(
                    platformId = id,
                    platformName = existing.platformName,
                    deletedAt = now,
                    autoDeleteAt = now + (30L * 24 * 60 * 60 * 1000)
                )
            )
        }
    }

    override suspend fun restorePlatform(id: Long) {
        platformDao.restore(id)
        recycleBinDao.deleteByPlatformId(id)
    }

    override suspend fun permanentlyDeletePlatform(id: Long) {
        recycleBinDao.deleteByPlatformId(id)
        platformDao.permanentlyDelete(id)
    }

    override suspend fun toggleFavorite(id: Long, isFavorite: Boolean) {
        platformDao.updateFavoriteStatus(id, isFavorite)
    }

    override fun getTotalCount(): Flow<Int> = platformDao.getTotalPlatformCount()

    override fun getFavoritesCount(): Flow<Int> = platformDao.getFavoritesCount()

    override suspend fun getOldestPlatform(): Platform? =
        platformDao.getOldestPlatform()?.let { enrichPlatform(it) }

    override suspend fun getNewestPlatform(): Platform? =
        platformDao.getNewestPlatform()?.let { enrichPlatform(it) }

    override suspend fun getLastUpdatedPlatform(): Platform? =
        platformDao.getLastUpdatedPlatform()?.let { enrichPlatform(it) }

    private suspend fun enrichPlatforms(entities: List<PlatformEntity>): List<Platform> =
        entities.map { enrichPlatform(it) }

    private suspend fun enrichPlatform(entity: PlatformEntity): Platform {
        val category = categoryDao.getCategoryById(entity.categoryId)
        val currentPwEntry = passwordHistoryDao.getCurrentPasswordOnce(entity.id)
        val decryptedPassword = currentPwEntry?.let { cryptoManager.decrypt(it.encryptedPassword) } ?: ""
        val oldPasswordCount = passwordHistoryDao.getPasswordHistoryForPlatformOnce(entity.id)
            .count { !it.isCurrent }
        val imgCount = imageDao.getImagesForPlatformOnce(entity.id).size
        val attCount = attachmentDao.getAttachmentsForPlatformOnce(entity.id).size

        val decryptedTotp = if (entity.totpSecretEncrypted.isNotBlank()) {
            cryptoManager.decrypt(entity.totpSecretEncrypted)
        } else ""
        val decryptedRecovery = if (entity.recoveryCodesEncrypted.isNotBlank()) {
            cryptoManager.decrypt(entity.recoveryCodesEncrypted)
        } else ""

        return entity.toDomain(
            category = category,
            currentPassword = decryptedPassword,
            currentPasswordId = currentPwEntry?.id ?: 0,
            passwordStrengthScore = currentPwEntry?.strengthScore ?: 0,
            oldPasswordCount = oldPasswordCount,
            imageCount = imgCount,
            attachmentCount = attCount,
            lastPasswordChangedAt = currentPwEntry?.createdAt ?: entity.updatedAt,
            decryptedTotpSecret = decryptedTotp,
            decryptedRecoveryCodes = decryptedRecovery
        )
    }
}
