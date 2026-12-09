package com.mskaraoglu.passwordvault.ui.screens.detail

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.mskaraoglu.passwordvault.domain.model.*
import com.mskaraoglu.passwordvault.domain.usecase.*
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.SecureClipboardManager
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.utils.VaultFileStorage
import com.mskaraoglu.passwordvault.worker.PasswordReminderWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DetailUiState(
    val platform: Platform? = null,
    val passwordHistory: List<PasswordHistory> = emptyList(),
    val images: List<VaultImage> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val showUpdatePasswordDialog: Boolean = false,
    val editingHistoryItem: PasswordHistory? = null,
    val fullscreenImage: VaultImage? = null,
    val isDeleted: Boolean = false
)

@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val getPlatformByIdUseCase: GetPlatformByIdUseCase,
    private val getPasswordHistoryUseCase: GetPasswordHistoryUseCase,
    private val getImagesUseCase: GetImagesUseCase,
    private val getAttachmentsUseCase: GetAttachmentsUseCase,
    private val updatePasswordUseCase: UpdatePasswordUseCase,
    private val updatePasswordDescriptionUseCase: UpdatePasswordDescriptionUseCase,
    private val deletePasswordHistoryUseCase: DeletePasswordHistoryUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val recordAccessUseCase: RecordAccessUseCase,
    private val deletePlatformUseCase: DeletePlatformUseCase,
    private val addImageUseCase: AddImageUseCase,
    private val deleteImageUseCase: DeleteImageUseCase,
    private val addAttachmentUseCase: AddAttachmentUseCase,
    private val deleteAttachmentUseCase: DeleteAttachmentUseCase,
    private val secureClipboard: SecureClipboardManager,
    private val vaultPreferences: VaultPreferences,
    private val cryptoManager: CryptoManager
) : ViewModel() {

    private val platformId: Long = checkNotNull(savedStateHandle["platformId"])
    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    init {
        loadPlatform()
        recordAccess()
    }

    private fun loadPlatform() {
        viewModelScope.launch {
            getPlatformByIdUseCase(platformId).collect { platform ->
                _uiState.update { it.copy(platform = platform, isLoading = false) }
            }
        }

        viewModelScope.launch {
            getPasswordHistoryUseCase(platformId).collect { history ->
                _uiState.update { it.copy(passwordHistory = history) }
            }
        }

        viewModelScope.launch {
            getImagesUseCase(platformId).collect { images ->
                _uiState.update { it.copy(images = images) }
            }
        }

        viewModelScope.launch {
            getAttachmentsUseCase(platformId).collect { attachments ->
                _uiState.update { it.copy(attachments = attachments) }
            }
        }
    }

    private fun recordAccess() {
        viewModelScope.launch {
            recordAccessUseCase(platformId)
        }
    }

    fun generateSecurePassword(
        length: Int = 16,
        useUppercase: Boolean = true,
        useLowercase: Boolean = true,
        useNumbers: Boolean = true,
        useSpecial: Boolean = true,
        excludeAmbiguous: Boolean = false
    ): String = cryptoManager.generateSecurePassword(
        length = length,
        useUppercase = useUppercase,
        useLowercase = useLowercase,
        useNumbers = useNumbers,
        useSpecial = useSpecial,
        excludeAmbiguous = excludeAmbiguous
    )

    fun updatePassword(newPassword: String, description: String) {
        viewModelScope.launch {
            updatePasswordUseCase(platformId, newPassword, description)
                .onSuccess {
                    _uiState.update { it.copy(showUpdatePasswordDialog = false) }
                    val settings = vaultPreferences.getSettingsOnce()
                    val platformName = _uiState.value.platform?.platformName.orEmpty()
                    if (settings.passwordReminderDays > 0 && platformName.isNotBlank()) {
                        PasswordReminderWorker.scheduleForPlatform(
                            workManager = WorkManager.getInstance(context),
                            platformId = platformId,
                            platformName = platformName,
                            daysDelay = settings.passwordReminderDays
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message) }
                }
        }
    }

    fun startEditHistoryDescription(history: PasswordHistory) {
        _uiState.update { it.copy(editingHistoryItem = history) }
    }

    fun dismissEditHistoryDescription() {
        _uiState.update { it.copy(editingHistoryItem = null) }
    }

    fun saveHistoryDescription(historyId: Long, description: String) {
        viewModelScope.launch {
            updatePasswordDescriptionUseCase(historyId, description)
            _uiState.update { it.copy(editingHistoryItem = null) }
        }
    }

    fun deletePasswordHistory(historyId: Long) {
        viewModelScope.launch {
            deletePasswordHistoryUseCase(historyId)
        }
    }

    fun toggleFavorite() {
        val currentPlatform = _uiState.value.platform ?: return
        viewModelScope.launch {
            toggleFavoriteUseCase(platformId, !currentPlatform.isFavorite)
        }
    }

    fun copySensitiveText(value: String, label: String = "Şifre") {
        viewModelScope.launch {
            val seconds = vaultPreferences.getSettingsOnce().clipboardClearSeconds
            secureClipboard.copyPassword(
                password = value,
                clearAfterMs = seconds * 1000L,
                label = label
            )
        }
    }

    fun deletePlatform() {
        viewModelScope.launch {
            deletePlatformUseCase(platformId)
                .onSuccess { _uiState.update { it.copy(isDeleted = true) } }
                .onFailure { e -> _uiState.update { it.copy(error = e.message) } }
        }
    }

    fun addImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val stored = VaultFileStorage.copyImageToInternalStorage(context, uri, isLogo = false)
            if (stored != null) {
                addImageUseCase(
                    VaultImage(
                        platformId = platformId,
                        filePath = stored.filePath,
                        fileName = stored.fileName,
                        fileSize = stored.fileSize
                    )
                )
            } else {
                _uiState.update { it.copy(error = "Görsel eklenemedi") }
            }
        }
    }

    fun deleteImage(imageId: Long) {
        viewModelScope.launch {
            deleteImageUseCase(imageId)
        }
    }

    fun openFullscreenImage(image: VaultImage?) {
        _uiState.update { it.copy(fullscreenImage = image) }
    }

    fun addAttachmentFromUri(uri: Uri) {
        viewModelScope.launch {
            val stored = VaultFileStorage.copyAttachmentToInternalStorage(context, uri)
            if (stored != null) {
                addAttachmentUseCase(
                    Attachment(
                        platformId = platformId,
                        filePath = stored.filePath,
                        fileName = stored.fileName,
                        fileType = VaultFileStorage.resolveAttachmentType(stored.fileName, stored.mimeType),
                        mimeType = stored.mimeType,
                        fileSize = stored.fileSize
                    )
                )
            } else {
                _uiState.update { it.copy(error = "Dosya eklenemedi") }
            }
        }
    }

    fun deleteAttachment(attachmentId: Long) {
        viewModelScope.launch {
            deleteAttachmentUseCase(attachmentId)
        }
    }

    fun showUpdatePasswordDialog(show: Boolean) {
        _uiState.update { it.copy(showUpdatePasswordDialog = show) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }
}
