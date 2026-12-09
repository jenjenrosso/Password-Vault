package com.mskaraoglu.passwordvault

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPasteOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.mskaraoglu.passwordvault.security.ClipboardState
import com.mskaraoglu.passwordvault.security.SecureClipboardManager
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.security.VaultSettings
import com.mskaraoglu.passwordvault.ui.navigation.PasswordVaultNavGraph
import com.mskaraoglu.passwordvault.ui.theme.PasswordVaultTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

/**
 * Ana Activity.
 * FragmentActivity'den türer (BiometricPrompt gereksinimi).
 * Otomatik arka plan kilidi, ekran görüntüsü koruması (varsayılan açık) ve
 * global canlı pano geri sayım şeridini yönetir.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var vaultPreferences: VaultPreferences

    @Inject
    lateinit var secureClipboard: SecureClipboardManager

    private val lockTrigger = MutableStateFlow(0L)
    private var backgroundedAtMs: Long? = null
    private var isVaultUnlocked: Boolean = false
    private var currentAutoLockSeconds: Int = 60

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by vaultPreferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = VaultSettings()
            )
            val clipboardState by secureClipboard.clipboardState.collectAsStateWithLifecycle()
            val lockVersion by lockTrigger.collectAsStateWithLifecycle()

            LaunchedEffect(settings.autoLockSeconds) {
                currentAutoLockSeconds = settings.autoLockSeconds
            }

            // Ekran görüntüsü koruması (varsayılan AÇIK)
            LaunchedEffect(settings.screenshotProtection) {
                if (settings.screenshotProtection) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            PasswordVaultTheme(
                themePreference = settings.themePreference,
                dynamicColor = settings.dynamicColor
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    Box(modifier = Modifier.fillMaxSize()) {
                        PasswordVaultNavGraph(
                            navController = navController,
                            lockVersion = lockVersion,
                            onVaultUnlocked = { isVaultUnlocked = true },
                            onVaultLocked = { isVaultUnlocked = false }
                        )

                        // Canlı pano geri sayım bandı
                        AnimatedVisibility(
                            visible = clipboardState.isActive,
                            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            ClipboardCountdownBanner(
                                state = clipboardState,
                                onClearNow = { secureClipboard.clearClipboard() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (isVaultUnlocked) {
            backgroundedAtMs = System.currentTimeMillis()
        }
    }

    override fun onStart() {
        super.onStart()
        val bgAt = backgroundedAtMs
        backgroundedAtMs = null
        if (isVaultUnlocked && bgAt != null && currentAutoLockSeconds >= 0) {
            val elapsedMs = System.currentTimeMillis() - bgAt
            if (elapsedMs >= currentAutoLockSeconds * 1000L) {
                isVaultUnlocked = false
                secureClipboard.clearClipboard()
                lockTrigger.value = System.currentTimeMillis()
            }
        }
    }
}

@Composable
private fun ClipboardCountdownBanner(
    state: ClipboardState,
    onClearNow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.inversePrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${state.label} kopyalandı • ${state.remainingSeconds} sn sonra silinecek",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onClearNow,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPasteOff,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Temizle", style = MaterialTheme.typography.labelMedium)
                }
            }
            LinearProgressIndicator(
                progress = {
                    (state.remainingSeconds.toFloat() / state.totalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.inversePrimary,
                trackColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.15f)
            )
        }
    }
}
