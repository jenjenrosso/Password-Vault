package com.mskaraoglu.passwordvault.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.security.BiometricAuthManager
import com.mskaraoglu.passwordvault.security.BiometricAvailability
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.RootDetector
import com.mskaraoglu.passwordvault.security.RootStatus
import com.mskaraoglu.passwordvault.security.VaultPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthStage {
    LOADING,
    ONBOARDING,
    SETUP_PIN,
    CONFIRM_PIN,
    UNLOCK
}

data class AuthUiState(
    val stage: AuthStage = AuthStage.LOADING,
    val enteredPin: String = "",
    val firstPin: String = "",
    val pinLength: Int = 6,
    val isBiometricAvailable: Boolean = false,
    val isBiometricEnabled: Boolean = true,
    val showPinPad: Boolean = false,
    val isAuthenticating: Boolean = false,
    val error: String? = null,
    val lockoutRemainingSeconds: Int = 0,
    val rootStatus: RootStatus = RootStatus(false, emptyList()),
    val isDebugBuild: Boolean = false,
    val isAuthenticated: Boolean = false
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    val biometricAuthManager: BiometricAuthManager,
    private val cryptoManager: CryptoManager,
    private val vaultPreferences: VaultPreferences,
    private val rootDetector: RootDetector
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        initializeAuthState()
    }

    private fun initializeAuthState() {
        viewModelScope.launch {
            val settings = vaultPreferences.getSettingsOnce()
            val availability = biometricAuthManager.canAuthenticate()
            val bioAvailable = availability is BiometricAvailability.Available
            val rootStatus = rootDetector.detectRoot()
            val isDebug = rootDetector.isDebugBuild()

            val initialStage = when {
                !settings.hasMasterPin && !settings.onboardingCompleted -> AuthStage.ONBOARDING
                !settings.hasMasterPin -> AuthStage.SETUP_PIN
                else -> AuthStage.UNLOCK
            }

            _uiState.update {
                it.copy(
                    stage = initialStage,
                    isBiometricAvailable = bioAvailable,
                    isBiometricEnabled = settings.biometricEnabled,
                    showPinPad = !bioAvailable || !settings.biometricEnabled,
                    rootStatus = rootStatus,
                    isDebugBuild = isDebug
                )
            }

            if (initialStage == AuthStage.UNLOCK) {
                checkActiveLockout()
            }
        }
    }

    fun proceedFromOnboardingToPinSetup() {
        _uiState.update {
            it.copy(stage = AuthStage.SETUP_PIN, enteredPin = "", firstPin = "", error = null)
        }
    }

    fun showPinInput() {
        _uiState.update { it.copy(showPinPad = true, error = null) }
    }

    fun setAuthenticating(authenticating: Boolean) {
        _uiState.update { it.copy(isAuthenticating = authenticating) }
    }

    fun setBiometricError(message: String?) {
        _uiState.update { it.copy(error = message, isAuthenticating = false) }
    }

    fun onBiometricSuccess() {
        viewModelScope.launch {
            vaultPreferences.resetPinLockout()
            _uiState.update { it.copy(isAuthenticated = true, isAuthenticating = false, error = null) }
        }
    }

    fun onPinDigit(digit: Char) {
        val state = _uiState.value
        if (state.lockoutRemainingSeconds > 0) return
        if (state.enteredPin.length >= state.pinLength) return

        val updatedPin = state.enteredPin + digit
        _uiState.update { it.copy(enteredPin = updatedPin, error = null) }

        if (updatedPin.length == state.pinLength) {
            handleCompletedPin(updatedPin)
        }
    }

    fun onPinBackspace() {
        _uiState.update { state ->
            if (state.enteredPin.isEmpty()) state
            else state.copy(enteredPin = state.enteredPin.dropLast(1), error = null)
        }
    }

    fun resetPinSetup() {
        _uiState.update {
            it.copy(stage = AuthStage.SETUP_PIN, enteredPin = "", firstPin = "", error = null)
        }
    }

    private fun handleCompletedPin(pin: String) {
        when (_uiState.value.stage) {
            AuthStage.SETUP_PIN -> {
                _uiState.update {
                    it.copy(
                        stage = AuthStage.CONFIRM_PIN,
                        firstPin = pin,
                        enteredPin = "",
                        error = null
                    )
                }
            }

            AuthStage.CONFIRM_PIN -> {
                if (pin == _uiState.value.firstPin) {
                    viewModelScope.launch {
                        val hashed = cryptoManager.hashPin(pin)
                        vaultPreferences.setMasterPinHash(hashed)
                        _uiState.update {
                            it.copy(isAuthenticated = true, enteredPin = "", firstPin = "", error = null)
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            stage = AuthStage.SETUP_PIN,
                            enteredPin = "",
                            firstPin = "",
                            error = "PIN kodları eşleşmedi, lütfen tekrar deneyin."
                        )
                    }
                }
            }

            AuthStage.UNLOCK -> {
                verifyMasterPin(pin)
            }

            else -> Unit
        }
    }

    private fun verifyMasterPin(pin: String) {
        viewModelScope.launch {
            val storedHash = vaultPreferences.getMasterPinHash()
            if (storedHash != null && cryptoManager.verifyPin(pin, storedHash)) {
                vaultPreferences.resetPinLockout()
                _uiState.update { it.copy(isAuthenticated = true, enteredPin = "", error = null) }
            } else {
                val (attempts, lockoutUntil) = vaultPreferences.recordFailedPinAttempt()
                if (lockoutUntil > System.currentTimeMillis()) {
                    _uiState.update {
                        it.copy(
                            enteredPin = "",
                            error = "Çok fazla hatalı deneme. 30 saniye bekleyin."
                        )
                    }
                    startLockoutCountdown(lockoutUntil)
                } else {
                    val left = (5 - attempts).coerceAtLeast(1)
                    _uiState.update {
                        it.copy(
                            enteredPin = "",
                            error = "Hatalı PIN. Kalan deneme: $left"
                        )
                    }
                }
            }
        }
    }

    private suspend fun checkActiveLockout() {
        val lockoutUntil = vaultPreferences.getLockoutUntil()
        if (lockoutUntil > System.currentTimeMillis()) {
            startLockoutCountdown(lockoutUntil)
        }
    }

    private fun startLockoutCountdown(lockoutUntil: Long) {
        viewModelScope.launch {
            while (true) {
                val remainingMs = lockoutUntil - System.currentTimeMillis()
                if (remainingMs <= 0L) {
                    _uiState.update { it.copy(lockoutRemainingSeconds = 0, error = null) }
                    break
                }
                val sec = ((remainingMs + 999L) / 1000L).toInt()
                _uiState.update { it.copy(lockoutRemainingSeconds = sec) }
                delay(500L)
            }
        }
    }
}
