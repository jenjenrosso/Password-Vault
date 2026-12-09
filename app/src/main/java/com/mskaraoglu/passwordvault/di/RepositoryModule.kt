package com.mskaraoglu.passwordvault.di

import com.mskaraoglu.passwordvault.data.repository.*
import com.mskaraoglu.passwordvault.domain.repository.*
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Repository Hilt modülü.
 * Interface → Implementation bağlamalarını yapar.
 * Dependency Inversion Principle için kritik.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindPlatformRepository(
        impl: PlatformRepositoryImpl
    ): PlatformRepository

    @Binds
    @Singleton
    abstract fun bindPasswordHistoryRepository(
        impl: PasswordHistoryRepositoryImpl
    ): PasswordHistoryRepository

    @Binds
    @Singleton
    abstract fun bindImageRepository(
        impl: ImageRepositoryImpl
    ): ImageRepository

    @Binds
    @Singleton
    abstract fun bindAttachmentRepository(
        impl: AttachmentRepositoryImpl
    ): AttachmentRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(
        impl: CategoryRepositoryImpl
    ): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindRecentAccessRepository(
        impl: RecentAccessRepositoryImpl
    ): RecentAccessRepository

    @Binds
    @Singleton
    abstract fun bindRecycleBinRepository(
        impl: RecycleBinRepositoryImpl
    ): RecycleBinRepository

    @Binds
    @Singleton
    abstract fun bindStatisticsRepository(
        impl: StatisticsRepositoryImpl
    ): StatisticsRepository
}
