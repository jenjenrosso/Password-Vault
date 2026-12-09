package com.mskaraoglu.passwordvault.ui.screens.addentry

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.mskaraoglu.passwordvault.data.mapper.PasswordStrengthCalculatorMapper
import com.mskaraoglu.passwordvault.domain.model.*
import com.mskaraoglu.passwordvault.domain.usecase.*
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.TotpGenerator
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.utils.PasswordStrengthCalculator
import com.mskaraoglu.passwordvault.utils.VaultFileStorage
import com.mskaraoglu.passwordvault.worker.PasswordReminderWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddEditUiState(
    val platformName: String = "",
    val username: String = "",
    val email: String = "",
    val website: String = "",
    val selectedCategoryId: Long = 9L,
    val notes: String = "",
    val totpSecret: String = "",
    val totpError: String? = null,
    val totpPreviewCode: String? = null,
    val recoveryCodes: String = "",
    val password: String = "",
    val logoPath: String? = null,
    val iconName: String = "lock",
    val logoType: String = "ICON",
    val categories: List<Category> = emptyList(),
    val passwordStrengthScore: Int = 0,
    val passwordStrength: PasswordStrength = PasswordStrength.VERY_WEAK,
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null,
    val isEditMode: Boolean = false,
    val platformNameError: String? = null,
    val passwordError: String? = null,
    val hasManualCategoryOrIcon: Boolean = false
)

@HiltViewModel
class AddEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val getPlatformByIdUseCase: GetPlatformByIdUseCase,
    private val addPlatformUseCase: AddPlatformUseCase,
    private val updatePlatformUseCase: UpdatePlatformUseCase,
    private val getCategoriesUseCase: GetCategoriesUseCase,
    private val addCategoryUseCase: AddCategoryUseCase,
    private val cryptoManager: CryptoManager,
    private val vaultPreferences: VaultPreferences
) : ViewModel() {

    private val platformId: Long? = savedStateHandle.get<Long>("platformId")?.takeIf { it > 0 }
    private val _uiState = MutableStateFlow(AddEditUiState(isEditMode = platformId != null))
    val uiState: StateFlow<AddEditUiState> = _uiState.asStateFlow()

    init {
        loadCategories()
        platformId?.let { loadPlatform(it) }
    }

    private fun loadCategories() {
        viewModelScope.launch {
            getCategoriesUseCase().collect { categories ->
                _uiState.update { it.copy(categories = categories) }
            }
        }
    }

    private fun loadPlatform(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val platform = getPlatformByIdUseCase.once(id)
            platform?.let { p ->
                _uiState.update {
                    it.copy(
                        platformName = p.platformName,
                        username = p.username,
                        email = p.email,
                        website = p.website,
                        selectedCategoryId = p.categoryId,
                        notes = p.notes,
                        totpSecret = p.totpSecret,
                        totpPreviewCode = if (p.totpSecret.isNotBlank()) TotpGenerator.generate(p.totpSecret)?.formattedCode else null,
                        recoveryCodes = p.recoveryCodes,
                        password = p.currentPassword,
                        logoPath = p.logoPath,
                        iconName = p.iconName,
                        logoType = p.logoType,
                        isLoading = false,
                        hasManualCategoryOrIcon = true
                    )
                }
            } ?: _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun onPlatformNameChanged(value: String) {
        _uiState.update { current ->
            val suggestion = if (!current.hasManualCategoryOrIcon) suggestDefaultsForName(value) else null
            current.copy(
                platformName = value,
                platformNameError = if (value.isBlank()) "Platform adı gerekli" else null,
                selectedCategoryId = suggestion?.first ?: current.selectedCategoryId,
                iconName = suggestion?.second ?: current.iconName
            )
        }
    }

    fun onUsernameChanged(value: String) = _uiState.update { it.copy(username = value) }
    fun onEmailChanged(value: String) = _uiState.update { it.copy(email = value) }
    fun onWebsiteChanged(value: String) = _uiState.update { it.copy(website = value) }
    fun onNotesChanged(value: String) = _uiState.update { it.copy(notes = value) }
    fun onRecoveryCodesChanged(value: String) = _uiState.update { it.copy(recoveryCodes = value) }

    fun onTotpSecretChanged(value: String) {
        val trimmed = value.trim()
        val generated = if (trimmed.isNotEmpty()) TotpGenerator.generate(trimmed) else null
        _uiState.update {
            it.copy(
                totpSecret = value,
                totpPreviewCode = generated?.formattedCode,
                totpError = if (trimmed.isNotEmpty() && generated == null) {
                    "Geçersiz Base32 anahtarı veya otpauth:// URI"
                } else null
            )
        }
    }

    fun onCategoryChanged(categoryId: Long) {
        _uiState.update { it.copy(selectedCategoryId = categoryId, hasManualCategoryOrIcon = true) }
    }

    fun onIconSelected(iconName: String) {
        _uiState.update {
            it.copy(logoPath = null, logoType = "ICON", iconName = iconName, hasManualCategoryOrIcon = true)
        }
    }

    fun onLogoFromGallery(uri: Uri) {
        viewModelScope.launch {
            val stored = VaultFileStorage.copyImageToInternalStorage(context, uri, isLogo = true)
            if (stored != null) {
                _uiState.update {
                    it.copy(logoPath = stored.filePath, logoType = "GALLERY", hasManualCategoryOrIcon = true)
                }
            } else {
                _uiState.update { it.copy(error = "Logo seçilemedi") }
            }
        }
    }

    fun onLogoFromCamera(filePath: String) {
        _uiState.update {
            it.copy(logoPath = filePath, logoType = "CAMERA", hasManualCategoryOrIcon = true)
        }
    }

    fun createCustomCategory(name: String, colorHex: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            addCategoryUseCase(
                Category(
                    name = name.trim(),
                    iconName = "folder",
                    colorHex = colorHex,
                    isDefault = false,
                    sortOrder = _uiState.value.categories.size + 1
                )
            ).onSuccess { newId ->
                _uiState.update { it.copy(selectedCategoryId = newId, hasManualCategoryOrIcon = true) }
            }.onFailure { e ->
                _uiState.update { it.copy(error = e.message) }
            }
        }
    }

    fun generateSecurePassword(
        length: Int,
        useUppercase: Boolean,
        useLowercase: Boolean,
        useNumbers: Boolean,
        useSpecial: Boolean,
        excludeAmbiguous: Boolean
    ): String = cryptoManager.generateSecurePassword(
        length = length,
        useUppercase = useUppercase,
        useLowercase = useLowercase,
        useNumbers = useNumbers,
        useSpecial = useSpecial,
        excludeAmbiguous = excludeAmbiguous
    )

    fun onPasswordChanged(value: String) {
        val score = PasswordStrengthCalculator.calculateScore(value)
        _uiState.update {
            it.copy(
                password = value,
                passwordStrengthScore = score,
                passwordStrength = PasswordStrengthCalculatorMapper.fromScore(score),
                passwordError = if (value.isBlank() && !it.isEditMode) "Şifre gerekli" else null
            )
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.platformName.isBlank()) {
            _uiState.update { it.copy(platformNameError = "Platform adı gerekli") }
            return
        }
        if (!state.isEditMode && state.password.isBlank()) {
            _uiState.update { it.copy(passwordError = "Şifre gerekli") }
            return
        }
        if (state.totpSecret.isNotBlank() && !TotpGenerator.isValidSecret(state.totpSecret)) {
            _uiState.update { it.copy(totpError = "Geçersiz Base32 anahtarı veya otpauth:// URI") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            val platform = Platform(
                id = platformId ?: 0,
                platformName = state.platformName.trim(),
                username = state.username.trim(),
                email = state.email.trim(),
                website = state.website.trim(),
                categoryId = state.selectedCategoryId,
                notes = state.notes.trim(),
                totpSecret = state.totpSecret.trim(),
                recoveryCodes = state.recoveryCodes.trim(),
                logoPath = state.logoPath,
                logoType = state.logoType,
                iconName = state.iconName
            )

            if (state.isEditMode && platformId != null) {
                updatePlatformUseCase(platform)
                    .onSuccess { _uiState.update { it.copy(isSaved = true) } }
                    .onFailure { e -> _uiState.update { it.copy(error = e.message, isLoading = false) } }
            } else {
                addPlatformUseCase(platform, state.password)
                    .onSuccess { createdId ->
                        val settings = vaultPreferences.getSettingsOnce()
                        if (settings.passwordReminderDays > 0) {
                            PasswordReminderWorker.scheduleForPlatform(
                                workManager = WorkManager.getInstance(context),
                                platformId = createdId,
                                platformName = platform.platformName,
                                daysDelay = settings.passwordReminderDays
                            )
                        }
                        _uiState.update { it.copy(isSaved = true) }
                    }
                    .onFailure { e -> _uiState.update { it.copy(error = e.message, isLoading = false) } }
            }
        }
    }

    fun dismissError() = _uiState.update { it.copy(error = null) }

    /**
     * Yaygın platform isimleri için otomatik kategori ve ikon önerisi.
     */
    private fun suggestDefaultsForName(name: String): Pair<Long, String>? {
        val lower = name.lowercase()
        return when {
            listOf("garanti", "ziraat", "akbank", "iş bank", "isbank", "yapı kredi", "yapikredi", "qnb", "enpara", "vakıf", "halkbank", "papara", "denizbank", "ing", "bank").any { lower.contains(it) } ->
                1L to "account_balance"
            listOf("instagram", "facebook", "twitter", "linkedin", "tiktok", "reddit", "discord", "telegram", "whatsapp", "youtube").any { lower.contains(it) } ->
                2L to "people"
            listOf("slack", "jira", "teams", "zoom", "notion", "trello", "figma", "office").any { lower.contains(it) } ->
                3L to "business"
            listOf("github", "gitlab", "bitbucket", "npm", "docker", "vercel", "firebase", "jetbrains").any { lower.contains(it) } ->
                4L to "code"
            listOf("gmail", "outlook", "hotmail", "icloud", "proton", "yahoo", "yandex", "mail").any { lower.contains(it) } ->
                5L to "email"
            listOf("binance", "coinbase", "btcturk", "paribu", "metamask", "kraken", "okx", "kripto").any { lower.contains(it) } ->
                6L to "currency_bitcoin"
            listOf("steam", "epic", "playstation", "xbox", "riot", "valorant", "ea", "ubisoft").any { lower.contains(it) } ->
                7L to "sports_esports"
            listOf("aws", "azure", "gcp", "digitalocean", "hetzner", "cloudflare", "ssh", "vps", "server", "sunucu").any { lower.contains(it) } ->
                8L to "dns"
            else -> null
        }
    }
}
