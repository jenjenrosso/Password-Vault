package com.mskaraoglu.passwordvault.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.mskaraoglu.passwordvault.security.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Güvenlik katmanı Hilt modülü.
 */
@Module
@InstallIn(SingletonComponent::class)
object SecurityModule {

    @Provides
    @Singleton
    fun provideKeystoreManager(
        @ApplicationContext context: Context
    ): KeystoreManager = KeystoreManager(context)

    @Provides
    @Singleton
    fun provideCryptoManager(
        keystoreManager: KeystoreManager
    ): CryptoManager = CryptoManager(keystoreManager)

    @Provides
    @Singleton
    fun provideBiometricAuthManager(
        @ApplicationContext context: Context
    ): BiometricAuthManager = BiometricAuthManager(context)

    @Provides
    @Singleton
    fun provideRootDetector(
        @ApplicationContext context: Context
    ): RootDetector = RootDetector(context)

    @Provides
    @Singleton
    fun provideSecureClipboardManager(
        @ApplicationContext context: Context
    ): SecureClipboardManager = SecureClipboardManager(context)

    @Provides
    @Singleton
    fun provideVaultPreferences(
        dataStore: DataStore<Preferences>
    ): VaultPreferences = VaultPreferences(dataStore)
}
