package com.mskaraoglu.passwordvault.data.database.dao

import androidx.room.*
import com.mskaraoglu.passwordvault.data.database.entity.ImageEntity
import com.mskaraoglu.passwordvault.data.database.entity.AttachmentEntity
import com.mskaraoglu.passwordvault.data.database.entity.CategoryEntity
import com.mskaraoglu.passwordvault.data.database.entity.RecentAccessEntity
import com.mskaraoglu.passwordvault.data.database.entity.RecycleBinEntity
import kotlinx.coroutines.flow.Flow

// ──────────────────────────────────────────
// Image DAO
// ──────────────────────────────────────────

@Dao
interface ImageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImage(image: ImageEntity): Long

    @Delete
    suspend fun deleteImage(image: ImageEntity)

    @Query("DELETE FROM images WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM images WHERE platform_id = :platformId ORDER BY created_at DESC")
    fun getImagesForPlatform(platformId: Long): Flow<List<ImageEntity>>

    @Query("SELECT * FROM images WHERE platform_id = :platformId ORDER BY created_at DESC")
    suspend fun getImagesForPlatformOnce(platformId: Long): List<ImageEntity>

    @Query("DELETE FROM images WHERE platform_id = :platformId")
    suspend fun deleteAllForPlatform(platformId: Long)

    @Query("SELECT COUNT(*) FROM images WHERE platform_id = :platformId")
    fun getImageCountForPlatform(platformId: Long): Flow<Int>
}

// ──────────────────────────────────────────
// Attachment DAO
// ──────────────────────────────────────────

@Dao
interface AttachmentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: AttachmentEntity): Long

    @Delete
    suspend fun deleteAttachment(attachment: AttachmentEntity)

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM attachments WHERE platform_id = :platformId ORDER BY created_at DESC")
    fun getAttachmentsForPlatform(platformId: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE platform_id = :platformId ORDER BY created_at DESC")
    suspend fun getAttachmentsForPlatformOnce(platformId: Long): List<AttachmentEntity>

    @Query("DELETE FROM attachments WHERE platform_id = :platformId")
    suspend fun deleteAllForPlatform(platformId: Long)

    @Query("SELECT COUNT(*) FROM attachments WHERE platform_id = :platformId")
    fun getAttachmentCountForPlatform(platformId: Long): Flow<Int>
}

// ──────────────────────────────────────────
// Category DAO
// ──────────────────────────────────────────

@Dao
interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id AND is_default = 0")
    suspend fun deleteCustomCategory(id: Long): Int

    @Query("SELECT * FROM categories ORDER BY sort_order ASC, name ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sort_order ASC, name ASC")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM platforms WHERE category_id = :categoryId AND is_deleted = 0")
    fun getPlatformCountForCategory(categoryId: Long): Flow<Int>
}

// ──────────────────────────────────────────
// Recent Access DAO
// ──────────────────────────────────────────

@Dao
interface RecentAccessDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentAccess(recentAccess: RecentAccessEntity): Long

    /** Belirli bir platform için en son erişimi günceller veya yeni ekler */
    @Query("DELETE FROM recent_access WHERE platform_id = :platformId")
    suspend fun deleteForPlatform(platformId: Long)

    /** Son 10 erişimi getirir */
    @Query("""
        SELECT * FROM recent_access 
        ORDER BY accessed_at DESC 
        LIMIT 10
    """)
    fun getRecentAccess(): Flow<List<RecentAccessEntity>>

    @Query("SELECT COUNT(*) FROM recent_access")
    suspend fun getCount(): Int

    /** 10'dan fazlası varsa eski olanları temizler */
    @Query("""
        DELETE FROM recent_access 
        WHERE id NOT IN (
            SELECT id FROM recent_access ORDER BY accessed_at DESC LIMIT 10
        )
    """)
    suspend fun trimOldEntries()

    @Query("DELETE FROM recent_access")
    suspend fun clearAll()
}

// ──────────────────────────────────────────
// Recycle Bin DAO
// ──────────────────────────────────────────

@Dao
interface RecycleBinDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertToRecycleBin(recycleBinEntity: RecycleBinEntity): Long

    @Delete
    suspend fun deleteFromRecycleBin(recycleBinEntity: RecycleBinEntity)

    @Query("DELETE FROM recycle_bin WHERE platform_id = :platformId")
    suspend fun deleteByPlatformId(platformId: Long)

    @Query("SELECT * FROM recycle_bin ORDER BY deleted_at DESC")
    fun getRecycleBinItems(): Flow<List<RecycleBinEntity>>

    @Query("SELECT * FROM recycle_bin WHERE auto_delete_at < :now")
    suspend fun getExpiredItems(now: Long = System.currentTimeMillis()): List<RecycleBinEntity>

    @Query("DELETE FROM recycle_bin WHERE auto_delete_at < :now")
    suspend fun deleteExpiredItems(now: Long = System.currentTimeMillis()): Int

    @Query("DELETE FROM recycle_bin")
    suspend fun emptyRecycleBin()

    @Query("SELECT COUNT(*) FROM recycle_bin")
    fun getRecycleBinCount(): Flow<Int>
}
