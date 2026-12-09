package com.mskaraoglu.passwordvault.data.database.dao

import androidx.room.*
import com.mskaraoglu.passwordvault.data.database.entity.PlatformEntity
import com.mskaraoglu.passwordvault.data.database.relation.PlatformWithDetails
import kotlinx.coroutines.flow.Flow

/**
 * Platform DAO.
 * Tüm CRUD işlemleri ve arama/filtreleme sorguları burada tanımlanır.
 */
@Dao
interface PlatformDao {

    // ──────────────────────────────────────────
    // Insert / Update / Delete
    // ──────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlatform(platform: PlatformEntity): Long

    @Update
    suspend fun updatePlatform(platform: PlatformEntity)

    @Delete
    suspend fun deletePlatform(platform: PlatformEntity)

    @Query("UPDATE platforms SET is_deleted = 1, deleted_at = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long = System.currentTimeMillis())

    @Query("UPDATE platforms SET is_deleted = 0, deleted_at = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM platforms WHERE id = :id")
    suspend fun permanentlyDelete(id: Long)

    @Query("DELETE FROM platforms WHERE is_deleted = 1 AND deleted_at < :cutoffTime")
    suspend fun deleteExpiredItems(cutoffTime: Long)

    // ──────────────────────────────────────────
    // Queries – Active Platforms
    // ──────────────────────────────────────────

    @Query("SELECT * FROM platforms WHERE is_deleted = 0 ORDER BY is_favorite DESC, platform_name ASC")
    fun getAllPlatforms(): Flow<List<PlatformEntity>>

    @Query("SELECT * FROM platforms WHERE id = :id AND is_deleted = 0")
    fun getPlatformById(id: Long): Flow<PlatformEntity?>

    @Query("SELECT * FROM platforms WHERE id = :id AND is_deleted = 0")
    suspend fun getPlatformByIdOnce(id: Long): PlatformEntity?

    @Query("""
        SELECT * FROM platforms 
        WHERE is_deleted = 0 
        AND (
            platform_name LIKE '%' || :query || '%'
            OR username LIKE '%' || :query || '%'
            OR email LIKE '%' || :query || '%'
            OR website LIKE '%' || :query || '%'
            OR notes LIKE '%' || :query || '%'
        )
        ORDER BY is_favorite DESC, platform_name ASC
    """)
    fun searchPlatforms(query: String): Flow<List<PlatformEntity>>

    @Query("SELECT * FROM platforms WHERE category_id = :categoryId AND is_deleted = 0 ORDER BY is_favorite DESC, platform_name ASC")
    fun getPlatformsByCategory(categoryId: Long): Flow<List<PlatformEntity>>

    @Query("SELECT * FROM platforms WHERE is_favorite = 1 AND is_deleted = 0 ORDER BY platform_name ASC")
    fun getFavoritePlatforms(): Flow<List<PlatformEntity>>

    // ──────────────────────────────────────────
    // Sorting
    // ──────────────────────────────────────────

    @Query("SELECT * FROM platforms WHERE is_deleted = 0 ORDER BY is_favorite DESC, platform_name ASC")
    fun getAllPlatformsSortedByName(): Flow<List<PlatformEntity>>

    @Query("SELECT * FROM platforms WHERE is_deleted = 0 ORDER BY is_favorite DESC, updated_at DESC")
    fun getAllPlatformsSortedByDate(): Flow<List<PlatformEntity>>

    @Query("SELECT * FROM platforms WHERE is_deleted = 0 ORDER BY is_favorite DESC, created_at DESC")
    fun getAllPlatformsSortedByCreated(): Flow<List<PlatformEntity>>

    // ──────────────────────────────────────────
    // Favorites
    // ──────────────────────────────────────────

    @Query("UPDATE platforms SET is_favorite = :isFavorite WHERE id = :id")
    suspend fun updateFavoriteStatus(id: Long, isFavorite: Boolean)

    // ──────────────────────────────────────────
    // Trash
    // ──────────────────────────────────────────

    @Query("SELECT * FROM platforms WHERE is_deleted = 1 ORDER BY deleted_at DESC")
    fun getDeletedPlatforms(): Flow<List<PlatformEntity>>

    // ──────────────────────────────────────────
    // Statistics
    // ──────────────────────────────────────────

    @Query("SELECT COUNT(*) FROM platforms WHERE is_deleted = 0")
    fun getTotalPlatformCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM platforms WHERE is_favorite = 1 AND is_deleted = 0")
    fun getFavoritesCount(): Flow<Int>

    @Query("SELECT * FROM platforms WHERE is_deleted = 0 ORDER BY created_at ASC LIMIT 1")
    suspend fun getOldestPlatform(): PlatformEntity?

    @Query("SELECT * FROM platforms WHERE is_deleted = 0 ORDER BY created_at DESC LIMIT 1")
    suspend fun getNewestPlatform(): PlatformEntity?

    @Query("SELECT * FROM platforms WHERE is_deleted = 0 ORDER BY updated_at DESC LIMIT 1")
    suspend fun getLastUpdatedPlatform(): PlatformEntity?

    // ──────────────────────────────────────────
    // Relations (with transaction)
    // ──────────────────────────────────────────

    @Transaction
    @Query("SELECT * FROM platforms WHERE id = :id AND is_deleted = 0")
    fun getPlatformWithDetails(id: Long): Flow<PlatformWithDetails?>

    @Transaction
    @Query("SELECT * FROM platforms WHERE is_deleted = 0 ORDER BY is_favorite DESC, platform_name ASC")
    fun getAllPlatformsWithDetails(): Flow<List<PlatformWithDetails>>

    // ──────────────────────────────────────────
    // Reminder
    // ──────────────────────────────────────────

    @Query("UPDATE platforms SET password_reminder_days = :days WHERE id = :id")
    suspend fun updateReminderDays(id: Long, days: Int)

    @Query("SELECT * FROM platforms WHERE password_reminder_days > 0 AND is_deleted = 0")
    suspend fun getPlatformsWithReminder(): List<PlatformEntity>
}
