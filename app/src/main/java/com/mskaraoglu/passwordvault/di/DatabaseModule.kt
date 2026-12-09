package com.mskaraoglu.passwordvault.di

import android.content.Context
import com.mskaraoglu.passwordvault.data.database.AppDatabase
import com.mskaraoglu.passwordvault.data.database.dao.*
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.KeystoreManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Veritabanı Hilt modülü.
 * AppDatabase ve tüm DAO'ları sağlar.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context,
        cryptoManager: CryptoManager
    ): AppDatabase {
        val passphrase = cryptoManager.getDatabasePassphrase()
        return AppDatabase.create(context, passphrase)
    }

    @Provides
    @Singleton
    fun providePlatformDao(db: AppDatabase): PlatformDao = db.platformDao()

    @Provides
    @Singleton
    fun providePasswordHistoryDao(db: AppDatabase): PasswordHistoryDao = db.passwordHistoryDao()

    @Provides
    @Singleton
    fun provideImageDao(db: AppDatabase): ImageDao = db.imageDao()

    @Provides
    @Singleton
    fun provideAttachmentDao(db: AppDatabase): AttachmentDao = db.attachmentDao()

    @Provides
    @Singleton
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    @Singleton
    fun provideRecentAccessDao(db: AppDatabase): RecentAccessDao = db.recentAccessDao()

    @Provides
    @Singleton
    fun provideRecycleBinDao(db: AppDatabase): RecycleBinDao = db.recycleBinDao()
}
