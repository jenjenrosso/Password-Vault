package com.mskaraoglu.passwordvault.ui.screens.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.backup.AutoBackupSyncManager
import com.mskaraoglu.passwordvault.backup.BackupImportOutcome
import com.mskaraoglu.passwordvault.backup.BackupManager
import com.mskaraoglu.passwordvault.backup.BackupVerificationSummary
import com.mskaraoglu.passwordvault.security.VaultPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PendingUriAction {
    NONE,
    IMPORT,
    VERIFY
}

data class BackupUiState(
    val isExporting: Boolean = false,
    val isImporting: Boolean = false,
    val isVerifying: Boolean = false,
    val isSyncing: Boolean = false,
    val autoSyncEnabled: Boolean = false,
    val syncFileDisplayName: String = "",
    val syncIncludeMedia: Boolean = true,
    val lastSyncAtMs: Long = 0L,
    val pendingUri: Uri? = null,
    val pendingAction: PendingUriAction = PendingUriAction.NONE,
    val showPasswordPrompt: Boolean = false,
    val shareableBackupUri: Uri? = null,
    val verificationSummary: BackupVerificationSummary? = null,
    val error: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backupManager: BackupManager,
    private val autoBackupSyncManager: AutoBackupSyncManager,
    private val vaultPreferences: VaultPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            vaultPreferences.settingsFlow.collect { settings ->
                _uiState.update {
                    it.copy(
                        autoSyncEnabled = settings.autoSyncEnabled,
                        syncFileDisplayName = settings.syncFileDisplayName,
                        syncIncludeMedia = settings.syncIncludeMedia,
                        lastSyncAtMs = settings.lastSyncAtMs
                    )
                }
            }
        }
    }

    fun exportEncryptedJson(
        password: String,
        targetUri: Uri? = null,
        includeMedia: Boolean = true
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, error = null, successMessage = null) }
            backupManager.exportEncryptedJson(password, targetUri, includeMedia)
                .onSuccess { target ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            successMessage = "Şifreli yedek oluşturuldu ($target)."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isExporting = false, error = e.message ?: "Yedekleme başarısız") }
                }
        }
    }

    fun prepareTransferShare(password: String, includeMedia: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, error = null, successMessage = null) }
            backupManager.createShareableEncryptedBackup(password, includeMedia)
                .onSuccess { shareUri ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            shareableBackupUri = shareUri,
                            successMessage = "Şifreli aktarım paketi hazırlandı. Yeni telefona göndermek için paylaşım aracını seçin."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isExporting = false, error = e.message ?: "Aktarım paketi hazırlanamadı")
                    }
                }
        }
    }

    fun consumeShareableUri() {
        _uiState.update { it.copy(shareableBackupUri = null) }
    }

    fun configureCloudFileSync(uri: Uri, password: String, includeMedia: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, error = null, successMessage = null) }
            autoBackupSyncManager.configureSyncTarget(uri, password, includeMedia)
                .onSuccess { fileName ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            successMessage = "Otomatik şifreli eşitleme bağlandı ($fileName). Her değişiklikte otomatik güncellenir."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isSyncing = false, error = e.message ?: "Eşitleme bağlanamadı")
                    }
                }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, error = null, successMessage = null) }
            autoBackupSyncManager.syncNow()
                .onSuccess {
                    _uiState.update {
                        it.copy(isSyncing = false, successMessage = "Bağlı bulut dosyası başarıyla güncellendi.")
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isSyncing = false, error = e.message ?: "Eşitleme başarısız")
                    }
                }
        }
    }

    fun toggleSyncIncludeMedia(includeMedia: Boolean) {
        viewModelScope.launch {
            autoBackupSyncManager.setIncludeMedia(includeMedia)
        }
    }

    fun unlinkCloudFileSync() {
        viewModelScope.launch {
            autoBackupSyncManager.unlinkSync()
            _uiState.update { it.copy(successMessage = "Otomatik bulut dosyası bağlantısı kaldırıldı.") }
        }
    }

    fun exportPlainJson(targetUri: Uri? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, error = null, successMessage = null) }
            backupManager.exportJson(targetUri)
                .onSuccess { target ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            successMessage = "Düz JSON yedeği kaydedildi ($target)."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isExporting = false, error = e.message ?: "Yedekleme başarısız") }
                }
        }
    }

    fun onImportFileSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(error = null, successMessage = null, verificationSummary = null) }
            val isEncrypted = backupManager.isEncryptedBackup(uri).getOrDefault(false)
            if (isEncrypted) {
                _uiState.update {
                    it.copy(
                        pendingUri = uri,
                        pendingAction = PendingUriAction.IMPORT,
                        showPasswordPrompt = true
                    )
                }
            } else {
                executeImport(uri, password = null)
            }
        }
    }

    fun onVerifyFileSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(error = null, successMessage = null, verificationSummary = null) }
            val isEncrypted = backupManager.isEncryptedBackup(uri).getOrDefault(false)
            if (isEncrypted) {
                _uiState.update {
                    it.copy(
                        pendingUri = uri,
                        pendingAction = PendingUriAction.VERIFY,
                        showPasswordPrompt = true
                    )
                }
            } else {
                executeVerify(uri, password = null)
            }
        }
    }

    fun submitBackupPassword(password: String) {
        val state = _uiState.value
        val uri = state.pendingUri ?: return
        _uiState.update { it.copy(showPasswordPrompt = false) }

        when (state.pendingAction) {
            PendingUriAction.IMPORT -> executeImport(uri, password)
            PendingUriAction.VERIFY -> executeVerify(uri, password)
            PendingUriAction.NONE -> Unit
        }
    }

    fun dismissPasswordPrompt() {
        _uiState.update {
            it.copy(showPasswordPrompt = false, pendingUri = null, pendingAction = PendingUriAction.NONE)
        }
    }

    private fun executeImport(uri: Uri, password: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, error = null, successMessage = null) }
            backupManager.importBackup(uri, password)
                .onSuccess { outcome ->
                    when (outcome) {
                        is BackupImportOutcome.Success -> {
                            val mediaSuffix = if (outcome.importedMedia > 0) " ve ${outcome.importedMedia} görsel/dosya eki" else ""
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    pendingUri = null,
                                    pendingAction = PendingUriAction.NONE,
                                    successMessage = "${outcome.importedPlatforms} platform, ${outcome.importedPasswords} şifre geçmişi$mediaSuffix başarıyla geri yüklendi."
                                )
                            }
                        }

                        BackupImportOutcome.PasswordRequired -> {
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    pendingUri = uri,
                                    pendingAction = PendingUriAction.IMPORT,
                                    showPasswordPrompt = true
                                )
                            }
                        }
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            error = e.message ?: "İçe aktarma başarısız"
                        )
                    }
                }
        }
    }

    private fun executeVerify(uri: Uri, password: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifying = true, error = null, verificationSummary = null) }
            backupManager.verifyBackup(uri, password)
                .onSuccess { summary ->
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            pendingUri = null,
                            pendingAction = PendingUriAction.NONE,
                            verificationSummary = summary
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            error = e.message ?: "Doğrulama başarısız"
                        )
                    }
                }
        }
    }
}
