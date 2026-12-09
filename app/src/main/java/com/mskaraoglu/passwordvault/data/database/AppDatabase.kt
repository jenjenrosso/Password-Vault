package com.mskaraoglu.passwordvault.data.database

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import com.mskaraoglu.passwordvault.data.database.converter.Converters
import com.mskaraoglu.passwordvault.data.database.dao.*
import com.mskaraoglu.passwordvault.data.database.entity.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory

/**
 * Ana Room Veritabanı.
 *
 * SQLCipher ile şifrelenmiştir. Şifreleme anahtarı Android Keystore'dan gelir.
 * Bu sınıf Singleton pattern ile yönetilir; DI üzerinden sağlanır.
 *
 * Versiyon geçmişi:
 * - v1: İlk sürüm
 * - v2: 2FA/TOTP şifreli gizli anahtar ve kurtarma kodları alanları eklendi
 */
@Database(
    entities = [
        PlatformEntity::class,
        PasswordHistoryEntity::class,
        ImageEntity::class,
        AttachmentEntity::class,
        CategoryEntity::class,
        RecentAccessEntity::class,
        RecycleBinEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun platformDao(): PlatformDao
    abstract fun passwordHistoryDao(): PasswordHistoryDao
    abstract fun imageDao(): ImageDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun categoryDao(): CategoryDao
    abstract fun recentAccessDao(): RecentAccessDao
    abstract fun recycleBinDao(): RecycleBinDao

    companion object {
        const val DATABASE_NAME = "password_vault.db"

        /**
         * SQLCipher ile şifreli Room veritabanı oluşturur.
         * @param passphrase Android Keystore'dan gelen şifreleme anahtarı
         */
        fun create(context: Context, passphrase: ByteArray): AppDatabase {
            val factory = SupportFactory(passphrase)

            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2)
                .addCallback(DatabaseCallback())
                .build()
        }

        /**
         * v1 -> v2 Migration: 2FA/TOTP ve kurtarma kodları sütunlarını veri kaybı olmadan ekler.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE platforms ADD COLUMN totp_secret_encrypted TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE platforms ADD COLUMN recovery_codes_encrypted TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    /**
     * Veritabanı ilk oluşturulduğunda varsayılan kategorileri ekler.
     */
    private class DatabaseCallback : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            // Varsayılan kategoriler SQL ile eklenir (Hilt hazır olmadan önce çağrılabileceği için)
            DefaultCategories.getDefaultCategories().forEach { category ->
                db.execSQL(
                    """INSERT OR IGNORE INTO categories 
                       (id, name, icon_name, color_hex, is_default, sort_order, created_at) 
                       VALUES (${category.id}, '${category.name}', '${category.iconName}', 
                               '${category.colorHex}', ${if (category.isDefault) 1 else 0}, 
                               ${category.sortOrder}, ${category.createdAt})"""
                )
            }
        }
    }
}
