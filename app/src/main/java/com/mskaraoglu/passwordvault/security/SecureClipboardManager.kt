package com.mskaraoglu.passwordvault.security

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class ClipboardState(
    val isActive: Boolean = false,
    val label: String = "",
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 30
)

/**
 * Güvenli pano yöneticisi.
 *
 * Şifre kopyalandığında Android 13+ hassas veri işareti (EXTRA_IS_SENSITIVE) ekler,
 * canlı geri sayım StateFlow'u yayınlar ve süre dolunca panoyu otomatik temizler.
 */
@Singleton
class SecureClipboardManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val clipboardManager: ClipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    private var clearJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _clipboardState = MutableStateFlow(ClipboardState())
    val clipboardState: StateFlow<ClipboardState> = _clipboardState.asStateFlow()

    companion object {
        const val DEFAULT_CLEAR_DELAY_MS = 30_000L
        const val LABEL_PASSWORD = "password"
    }

    /**
     * Hassas metni (şifre veya kullanıcı adı) panoya kopyalar ve geri sayım başlatır.
     */
    fun copyPassword(
        password: String,
        clearAfterMs: Long = DEFAULT_CLEAR_DELAY_MS,
        label: String = "Şifre",
        onCleared: (() -> Unit)? = null
    ) {
        if (password.isEmpty()) return
        clearJob?.cancel()

        val clipData = ClipData.newPlainText(LABEL_PASSWORD, password).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        clipboardManager.setPrimaryClip(clipData)

        val totalSeconds = (clearAfterMs / 1000L).toInt().coerceAtLeast(1)
        _clipboardState.value = ClipboardState(
            isActive = true,
            label = label,
            remainingSeconds = totalSeconds,
            totalSeconds = totalSeconds
        )

        clearJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                if (remaining > 0) {
                    _clipboardState.value = _clipboardState.value.copy(remainingSeconds = remaining)
                }
            }
            clearClipboard()
            onCleared?.invoke()
        }
    }

    /**
     * Panoyu anında temizler ve geri sayımı kapatır.
     */
    fun clearClipboard() {
        clearJob?.cancel()
        clearJob = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboardManager.clearPrimaryClip()
        } else {
            val clipData = ClipData.newPlainText("", "")
            clipboardManager.setPrimaryClip(clipData)
        }
        _clipboardState.value = ClipboardState()
    }

    fun cancelTimer() {
        clearJob?.cancel()
        clearJob = null
        _clipboardState.value = ClipboardState()
    }

    fun getRemainingClearTime(): Long {
        val state = _clipboardState.value
        return if (state.isActive) state.remainingSeconds * 1000L else -1L
    }
}
