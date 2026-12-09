package com.mskaraoglu.passwordvault.data.database.dao

import androidx.room.*
import com.mskaraoglu.passwordvault.data.database.entity.PasswordHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PasswordHistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPasswordHistory(passwordHistory: PasswordHistoryEntity): Long

    @Update
    suspend fun updatePasswordHistory(passwordHistory: PasswordHistoryEntity)

    @Delete
    suspend fun deletePasswordHistory(passwordHistory: PasswordHistoryEntity)

    @Query("DELETE FROM password_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Belirli bir platform için tüm şifre geçmişini getirir – en yeniden eskiye */
    @Query("SELECT * FROM password_history WHERE platform_id = :platformId ORDER BY created_at DESC")
    fun getPasswordHistoryForPlatform(platformId: Long): Flow<List<PasswordHistoryEntity>>

    @Query("SELECT * FROM password_history WHERE platform_id = :platformId ORDER BY created_at DESC")
    suspend fun getPasswordHistoryForPlatformOnce(platformId: Long): List<PasswordHistoryEntity>

    /** Güncel şifreyi getirir */
    @Query("SELECT * FROM password_history WHERE platform_id = :platformId AND is_current = 1 LIMIT 1")
    fun getCurrentPassword(platformId: Long): Flow<PasswordHistoryEntity?>

    @Query("SELECT * FROM password_history WHERE platform_id = :platformId AND is_current = 1 LIMIT 1")
    suspend fun getCurrentPasswordOnce(platformId: Long): PasswordHistoryEntity?

    /** Mevcut güncel şifrenin işaretini kaldırır (yeni şifre eklenirken çağrılır) */
    @Query("UPDATE password_history SET is_current = 0 WHERE platform_id = :platformId")
    suspend fun markAllAsOld(platformId: Long)

    /** Şifre sayısını döndürür */
    @Query("SELECT COUNT(*) FROM password_history WHERE platform_id = :platformId")
    fun getPasswordCountForPlatform(platformId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM password_history WHERE platform_id = :platformId AND is_current = 0")
    fun getOldPasswordCountForPlatform(platformId: Long): Flow<Int>

    /** Toplam şifre sayısı (istatistik için) */
    @Query("SELECT COUNT(*) FROM password_history")
    fun getTotalPasswordCount(): Flow<Int>

    /** Toplam eski şifre sayısı */
    @Query("SELECT COUNT(*) FROM password_history WHERE is_current = 0")
    fun getTotalOldPasswordCount(): Flow<Int>

    /**
     * Güvenlik denetimi: Aynı hash'e sahip şifreler – farklı platformlarda tekrarlanan şifre tespiti.
     * GROUP BY password_hash ile aynı şifreyi kullanan platform ID'lerini bulur.
     */
    @Query("""
        SELECT password_hash, GROUP_CONCAT(platform_id) as platform_ids, COUNT(DISTINCT platform_id) as usage_count
        FROM password_history
        WHERE is_current = 1
        GROUP BY password_hash
        HAVING COUNT(DISTINCT platform_id) > 1
    """)
    suspend fun getReusedPasswordHashes(): List<ReusedPasswordResult>

    /** Şifre açıklamasını günceller */
    @Query("UPDATE password_history SET description = :description WHERE id = :id")
    suspend fun updateDescription(id: Long, description: String)

    /** Son değiştirilen şifreyi getirir (istatistik için) */
    @Query("SELECT * FROM password_history WHERE is_current = 1 ORDER BY created_at DESC LIMIT 1")
    suspend fun getLastChangedPassword(): PasswordHistoryEntity?
}

/** Tekrarlanan şifre sonucu için veri sınıfı */
data class ReusedPasswordResult(
    val password_hash: String,
    val platform_ids: String?,
    val usage_count: Int
)
