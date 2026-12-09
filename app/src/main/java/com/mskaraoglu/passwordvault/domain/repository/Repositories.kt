package com.mskaraoglu.passwordvault.domain.repository

import com.mskaraoglu.passwordvault.domain.model.*
import kotlinx.coroutines.flow.Flow

/**
 * Platform Repository arayüzü.
 * Domain katmanı bu arayüze bağımlıdır; implementation data katmanındadır.
 * Dependency Inversion Principle (SOLID-D) gereği.
 */
interface PlatformRepository {
    fun getAllPlatforms(filter: SearchFilter = SearchFilter()): Flow<List<Platform>>
    fun getPlatformById(id: Long): Flow<Platform?>
    suspend fun getPlatformByIdOnce(id: Long): Platform?
    fun getFavoritePlatforms(): Flow<List<Platform>>
    fun getDeletedPlatforms(): Flow<List<Platform>>
    suspend fun addPlatform(platform: Platform, initialPassword: String): Long
    suspend fun updatePlatform(platform: Platform)
    suspend fun softDeletePlatform(id: Long)
    suspend fun restorePlatform(id: Long)
    suspend fun permanentlyDeletePlatform(id: Long)
    suspend fun toggleFavorite(id: Long, isFavorite: Boolean)
    fun getTotalCount(): Flow<Int>
    fun getFavoritesCount(): Flow<Int>
    suspend fun getOldestPlatform(): Platform?
    suspend fun getNewestPlatform(): Platform?
    suspend fun getLastUpdatedPlatform(): Platform?
}

/**
 * Şifre Geçmişi Repository arayüzü
 */
interface PasswordHistoryRepository {
    fun getPasswordHistory(platformId: Long): Flow<List<PasswordHistory>>
    suspend fun getCurrentPassword(platformId: Long): PasswordHistory?
    suspend fun addPassword(platformId: Long, password: String, description: String = ""): Long
    suspend fun restorePasswordEntry(
        platformId: Long,
        password: String,
        description: String,
        isCurrent: Boolean,
        createdAt: Long
    ): Long
    suspend fun updatePassword(platformId: Long, newPassword: String, description: String = "")
    suspend fun deletePasswordHistory(id: Long)
    suspend fun updateDescription(id: Long, description: String)
    fun getPasswordCount(platformId: Long): Flow<Int>
    fun getOldPasswordCount(platformId: Long): Flow<Int>
    fun getTotalPasswordCount(): Flow<Int>
    fun getTotalOldPasswordCount(): Flow<Int>
    suspend fun getReusedPasswords(): List<ReusedPasswordGroup>
}

/**
 * Görsel Repository arayüzü
 */
interface ImageRepository {
    fun getImages(platformId: Long): Flow<List<VaultImage>>
    suspend fun addImage(image: VaultImage): Long
    suspend fun deleteImage(id: Long)
    suspend fun deleteAllImages(platformId: Long)
    fun getImageCount(platformId: Long): Flow<Int>
}

/**
 * Dosya Ekleri Repository arayüzü
 */
interface AttachmentRepository {
    fun getAttachments(platformId: Long): Flow<List<Attachment>>
    suspend fun addAttachment(attachment: Attachment): Long
    suspend fun deleteAttachment(id: Long)
    suspend fun deleteAllAttachments(platformId: Long)
    fun getAttachmentCount(platformId: Long): Flow<Int>
}

/**
 * Kategori Repository arayüzü
 */
interface CategoryRepository {
    fun getAllCategories(): Flow<List<Category>>
    suspend fun getAllCategoriesOnce(): List<Category>
    suspend fun addCategory(category: Category): Long
    suspend fun updateCategory(category: Category)
    suspend fun deleteCustomCategory(id: Long): Boolean
    suspend fun getCategoryById(id: Long): Category?
}

/**
 * Son Erişim Repository arayüzü
 */
interface RecentAccessRepository {
    fun getRecentAccess(): Flow<List<RecentAccess>>
    suspend fun recordAccess(platformId: Long)
    suspend fun clearRecentAccess()
}

/**
 * Çöp Kutusu Repository arayüzü
 */
interface RecycleBinRepository {
    fun getRecycleBinItems(): Flow<List<Platform>>
    suspend fun cleanupExpired(): Int
    suspend fun emptyRecycleBin()
    fun getRecycleBinCount(): Flow<Int>
}

/**
 * İstatistik Repository arayüzü
 */
interface StatisticsRepository {
    suspend fun getStatistics(): Statistics
}
