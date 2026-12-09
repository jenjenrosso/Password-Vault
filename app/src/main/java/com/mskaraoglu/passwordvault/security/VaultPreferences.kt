package com.mskaraoglu.passwordvault.security

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mskaraoglu.passwordvault.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class VaultSettings(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val dynamicColor: Boolean = false,
    val screenshotProtection: Boolean = true,
    val clipboardClearSeconds: Int = 30,
    val passwordReminderDays: Int = 90,
    val autoLockSeconds: Int = 60, // 0 = hemen, -1 = kapalı
    val biometricEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val hasMasterPin: Boolean = false,
    val autoSyncEnabled: Boolean = false,
    val syncFileUri: String? = null,
    val syncFileDisplayName: String = "",
    val syncIncludeMedia: Boolean = true,
    val lastSyncAtMs: Long = 0L
)

/**
 * Uygulamanın tüm güvenlik ve kullanıcı tercihlerinin tek kaynağı (Single Source of Truth).
 */
@Singleton
class VaultPreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {

    companion object {
        val THEME_KEY = stringPreferencesKey("theme_preference")
        val DYNAMIC_COLOR_KEY = booleanPreferencesKey("dynamic_color")
        val SCREENSHOT_KEY = booleanPreferencesKey("screenshot_protection")
        val CLIPBOARD_CLEAR_KEY = intPreferencesKey("clipboard_clear_seconds")
        val REMINDER_DAYS_KEY = intPreferencesKey("reminder_days")
        val AUTO_LOCK_SECONDS_KEY = intPreferencesKey("auto_lock_seconds")
        val BIOMETRIC_ENABLED_KEY = booleanPreferencesKey("biometric_enabled")
        val ONBOARDING_COMPLETED_KEY = booleanPreferencesKey("onboarding_completed")
        val MASTER_PIN_HASH_KEY = stringPreferencesKey("master_pin_hash")
        val FAILED_PIN_ATTEMPTS_KEY = intPreferencesKey("failed_pin_attempts")
        val LOCKOUT_UNTIL_KEY = longPreferencesKey("lockout_until_ms")
        val AUTO_SYNC_ENABLED_KEY = booleanPreferencesKey("auto_sync_enabled")
        val SYNC_FILE_URI_KEY = stringPreferencesKey("sync_file_uri")
        val SYNC_FILE_NAME_KEY = stringPreferencesKey("sync_file_name")
        val SYNC_PASSWORD_ENC_KEY = stringPreferencesKey("sync_password_enc")
        val SYNC_INCLUDE_MEDIA_KEY = booleanPreferencesKey("sync_include_media")
        val LAST_SYNC_AT_KEY = longPreferencesKey("last_sync_at_ms")
    }

    val settingsFlow: Flow<VaultSettings> = dataStore.data.map { prefs ->
        VaultSettings(
            themePreference = when (prefs[THEME_KEY]) {
                "LIGHT" -> ThemePreference.LIGHT
                "DARK" -> ThemePreference.DARK
                else -> ThemePreference.SYSTEM
            },
            dynamicColor = prefs[DYNAMIC_COLOR_KEY] ?: false,
            screenshotProtection = prefs[SCREENSHOT_KEY] ?: true,
            clipboardClearSeconds = prefs[CLIPBOARD_CLEAR_KEY] ?: 30,
            passwordReminderDays = prefs[REMINDER_DAYS_KEY] ?: 90,
            autoLockSeconds = prefs[AUTO_LOCK_SECONDS_KEY] ?: 60,
            biometricEnabled = prefs[BIOMETRIC_ENABLED_KEY] ?: true,
            onboardingCompleted = prefs[ONBOARDING_COMPLETED_KEY] ?: false,
            hasMasterPin = !prefs[MASTER_PIN_HASH_KEY].isNullOrBlank(),
            autoSyncEnabled = prefs[AUTO_SYNC_ENABLED_KEY] ?: false,
            syncFileUri = prefs[SYNC_FILE_URI_KEY],
            syncFileDisplayName = prefs[SYNC_FILE_NAME_KEY] ?: "",
            syncIncludeMedia = prefs[SYNC_INCLUDE_MEDIA_KEY] ?: true,
            lastSyncAtMs = prefs[LAST_SYNC_AT_KEY] ?: 0L
        )
    }

    suspend fun getSettingsOnce(): VaultSettings = settingsFlow.first()

    suspend fun getMasterPinHash(): String? = dataStore.data.first()[MASTER_PIN_HASH_KEY]

    suspend fun setMasterPinHash(hash: String) {
        dataStore.edit {
            it[MASTER_PIN_HASH_KEY] = hash
            it[ONBOARDING_COMPLETED_KEY] = true
            it[FAILED_PIN_ATTEMPTS_KEY] = 0
            it[LOCKOUT_UNTIL_KEY] = 0L
        }
    }

    suspend fun getFailedPinAttempts(): Int = dataStore.data.first()[FAILED_PIN_ATTEMPTS_KEY] ?: 0

    suspend fun getLockoutUntil(): Long = dataStore.data.first()[LOCKOUT_UNTIL_KEY] ?: 0L

    suspend fun recordFailedPinAttempt(): Pair<Int, Long> {
        var attempts = 0
        var lockoutUntil = 0L
        dataStore.edit { prefs ->
            attempts = (prefs[FAILED_PIN_ATTEMPTS_KEY] ?: 0) + 1
            prefs[FAILED_PIN_ATTEMPTS_KEY] = attempts
            if (attempts >= 5) {
                lockoutUntil = System.currentTimeMillis() + 30_000L
                prefs[LOCKOUT_UNTIL_KEY] = lockoutUntil
                prefs[FAILED_PIN_ATTEMPTS_KEY] = 0
            }
        }
        return attempts to lockoutUntil
    }

    suspend fun resetPinLockout() {
        dataStore.edit {
            it[FAILED_PIN_ATTEMPTS_KEY] = 0
            it[LOCKOUT_UNTIL_KEY] = 0L
        }
    }

    suspend fun setTheme(theme: ThemePreference) {
        dataStore.edit { it[THEME_KEY] = theme.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR_KEY] = enabled }
    }

    suspend fun setScreenshotProtection(enabled: Boolean) {
        dataStore.edit { it[SCREENSHOT_KEY] = enabled }
    }

    suspend fun setClipboardClearSeconds(seconds: Int) {
        dataStore.edit { it[CLIPBOARD_CLEAR_KEY] = seconds }
    }

    suspend fun setReminderDays(days: Int) {
        dataStore.edit { it[REMINDER_DAYS_KEY] = days }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        dataStore.edit { it[AUTO_LOCK_SECONDS_KEY] = seconds }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { it[BIOMETRIC_ENABLED_KEY] = enabled }
    }

    suspend fun saveSyncConfig(
        uri: String,
        displayName: String,
        encryptedPassword: String,
        includeMedia: Boolean
    ) {
        dataStore.edit {
            it[AUTO_SYNC_ENABLED_KEY] = true
            it[SYNC_FILE_URI_KEY] = uri
            it[SYNC_FILE_NAME_KEY] = displayName
            it[SYNC_PASSWORD_ENC_KEY] = encryptedPassword
            it[SYNC_INCLUDE_MEDIA_KEY] = includeMedia
        }
    }

    suspend fun getEncryptedSyncPassword(): String? = dataStore.data.first()[SYNC_PASSWORD_ENC_KEY]

    suspend fun updateLastSyncTime(timestampMs: Long) {
        dataStore.edit { it[LAST_SYNC_AT_KEY] = timestampMs }
    }

    suspend fun setSyncIncludeMedia(includeMedia: Boolean) {
        dataStore.edit { it[SYNC_INCLUDE_MEDIA_KEY] = includeMedia }
    }

    suspend fun clearSyncConfig() {
        dataStore.edit {
            it[AUTO_SYNC_ENABLED_KEY] = false
            it.remove(SYNC_FILE_URI_KEY)
            it.remove(SYNC_FILE_NAME_KEY)
            it.remove(SYNC_PASSWORD_ENC_KEY)
        }
    }
}
