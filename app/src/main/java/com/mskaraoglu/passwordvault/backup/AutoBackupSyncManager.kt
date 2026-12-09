package com.mskaraoglu.passwordvault.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.utils.VaultFileStorage
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sıfır İnternet İzni ile Otomatik Bulut Dosyası Senkronizasyon Yöneticisi.
 *
 * Kullanıcının Android SAF (Storage Access Framework) ile kendi Google Drive, OneDrive
 * veya yerel klasöründe bağladığı `.pvault.json` dosyasını her kasa değişikliğinde
 * arka planda PBKDF2 + AES-256-GCM ile şifreleyerek otomatik günceller.
 *
 * Ağ yüklemesi Android'in Drive/OneDrive belge sağlayıcısı tarafından yapıldığı için
 * Password Vault uygulamasının `INTERNET` iznine ihtiyacı olmaz.
 */
@Singleton
class AutoBackupSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupManager: Lazy<BackupManager>,
    private val vaultPreferences: VaultPreferences,
    private val cryptoManager: CryptoManager
) {

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var debounceJob: Job? = null

    /**
     * Kullanıcının seçtiği Google Drive / OneDrive / yerel dosya URI'sini kalıcı olarak bağlar
     * ve ilk şifreli eşitlemeyi hemen gerçekleştirir.
     */
    suspend fun configureSyncTarget(
        uri: Uri,
        backupPassword: String,
        includeMedia: Boolean
    ): Result<String> = runCatching {
        require(backupPassword.length >= 6) { "Yedekleme parolası en az 6 karakter olmalıdır" }

        // Kalıcı okuma/yazma izni al (yeniden başlatmalardan sonra da çalışması için)
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }

        val displayName = VaultFileStorage.resolveDisplayName(context, uri)
        val wrappedPassword = cryptoManager.encrypt(backupPassword)

        vaultPreferences.saveSyncConfig(
            uri = uri.toString(),
            displayName = displayName,
            encryptedPassword = wrappedPassword,
            includeMedia = includeMedia
        )

        // İlk eşitlemeyi hemen yap
        syncNow().getOrThrow()
        displayName
    }

    /**
     * Bağlı hedef dosyaya şifreli yedeği hemen yazar.
     */
    suspend fun syncNow(): Result<Long> = runCatching {
        val settings = vaultPreferences.getSettingsOnce()
        val uriString = settings.syncFileUri
        require(settings.autoSyncEnabled && !uriString.isNullOrBlank()) {
            "Otomatik eşitleme bağlı değil"
        }

        val encryptedPw = vaultPreferences.getEncryptedSyncPassword()
            ?: throw IllegalStateException("Eşitleme parolası bulunamadı")
        val backupPassword = cryptoManager.decrypt(encryptedPw)
        require(backupPassword.isNotBlank()) { "Eşitleme parolası çözülemedi" }

        val targetUri = Uri.parse(uriString)
        backupManager.get()
            .exportEncryptedJson(
                password = backupPassword,
                targetUri = targetUri,
                includeMedia = settings.syncIncludeMedia
            )
            .getOrThrow()

        val now = System.currentTimeMillis()
        vaultPreferences.updateLastSyncTime(now)
        now
    }

    /**
     * Kasa verisi her değiştiğinde çağrılır; ardışık değişiklikleri 1.5 sn birleştirip
     * arka planda sessizce bağlı Drive/OneDrive dosyasını günceller.
     */
    fun triggerBackgroundSync() {
        debounceJob?.cancel()
        debounceJob = syncScope.launch {
            delay(1500L)
            val settings = vaultPreferences.getSettingsOnce()
            if (settings.autoSyncEnabled && !settings.syncFileUri.isNullOrBlank()) {
                runCatching { syncNow() }
            }
        }
    }

    suspend fun setIncludeMedia(includeMedia: Boolean) {
        vaultPreferences.setSyncIncludeMedia(includeMedia)
        triggerBackgroundSync()
    }

    /**
     * Bağlı bulut dosyası eşitlemesini kaldırır ve kalıcı URI iznini serbest bırakır.
     */
    suspend fun unlinkSync() {
        debounceJob?.cancel()
        val existingUri = vaultPreferences.getSettingsOnce().syncFileUri
        if (!existingUri.isNullOrBlank()) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.releasePersistableUriPermission(Uri.parse(existingUri), flags)
            }
        }
        vaultPreferences.clearSyncConfig()
    }
}
