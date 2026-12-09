package com.mskaraoglu.passwordvault.security

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.*
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Biyometrik kimlik doğrulama yöneticisi.
 *
 * Android Biometric API kullanarak parmak izi, yüz tanıma ve PIN doğrulaması yapar.
 * Coroutine tabanlı API ile suspend fonksiyon olarak kullanılır.
 */
@Singleton
class BiometricAuthManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        /**
         * Güçlü biyometrik + PIN kombinasyonu.
         * API 30+ için BIOMETRIC_STRONG | DEVICE_CREDENTIAL
         * API 28-29 için sadece BIOMETRIC_STRONG
         */
        private val AUTHENTICATORS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        } else {
            BIOMETRIC_STRONG
        }
    }

    /**
     * Cihazın biyometrik doğrulamayı destekleyip desteklemediğini kontrol eder.
     */
    fun canAuthenticate(): BiometricAvailability {
        val biometricManager = BiometricManager.from(context)
        return when (biometricManager.canAuthenticate(AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS ->
                BiometricAvailability.Available

            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                BiometricAvailability.NoHardware

            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                BiometricAvailability.HardwareUnavailable

            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                BiometricAvailability.NoneEnrolled

            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                BiometricAvailability.SecurityUpdateRequired

            else -> BiometricAvailability.Unknown
        }
    }

    /**
     * Biyometrik doğrulama dialog'unu gösterir ve sonucu suspend fonksiyon olarak döndürür.
     *
     * @param activity FragmentActivity – BiometricPrompt için gerekli
     * @param title Dialog başlığı
     * @param subtitle Dialog alt başlığı
     * @param description Dialog açıklaması
     * @param negativeButtonText İptal butonu metni (sadece BIOMETRIC_STRONG olmadan)
     */
    suspend fun authenticate(
        activity: FragmentActivity,
        title: String = "Kimlik Doğrulama",
        subtitle: String = "",
        description: String = "",
        negativeButtonText: String = "PIN ile Giriş"
    ): AuthenticationResult = suspendCancellableCoroutine { continuation ->

        val executor = ContextCompat.getMainExecutor(context)

        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (continuation.isActive) {
                        continuation.resume(AuthenticationResult.Success)
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (continuation.isActive) {
                        continuation.resume(
                            AuthenticationResult.Error(errorCode, errString.toString())
                        )
                    }
                }

                override fun onAuthenticationFailed() {
                    // Başarısız deneme – continuation'ı iptal etme, kullanıcı tekrar deneyebilir
                    // BiometricPrompt otomatik olarak yeniden deneme fırsatı verir
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(description)
            .setAllowedAuthenticators(AUTHENTICATORS)
            .apply {
                // DEVICE_CREDENTIAL varsa negativeButton eklenmez
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    setNegativeButtonText(negativeButtonText)
                }
            }
            .build()

        continuation.invokeOnCancellation {
            biometricPrompt.cancelAuthentication()
        }

        biometricPrompt.authenticate(promptInfo)
    }
}

sealed class BiometricAvailability {
    object Available : BiometricAvailability()
    object NoHardware : BiometricAvailability()
    object HardwareUnavailable : BiometricAvailability()
    object NoneEnrolled : BiometricAvailability()
    object SecurityUpdateRequired : BiometricAvailability()
    object Unknown : BiometricAvailability()
}

sealed class AuthenticationResult {
    object Success : AuthenticationResult()
    data class Error(val errorCode: Int, val errorMessage: String) : AuthenticationResult()
}
