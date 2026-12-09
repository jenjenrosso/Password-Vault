package com.mskaraoglu.passwordvault.ui.screens.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mskaraoglu.passwordvault.security.AuthenticationResult
import com.mskaraoglu.passwordvault.ui.components.VaultBrandLogo
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.isAuthenticated) {
        if (uiState.isAuthenticated) {
            onAuthSuccess()
        }
    }

    fun triggerBiometric() {
        val activity = context as? FragmentActivity ?: run {
            viewModel.showPinInput()
            return
        }
        if (uiState.isAuthenticating || !uiState.isBiometricAvailable) return
        viewModel.setAuthenticating(true)
        scope.launch {
            val result = viewModel.biometricAuthManager.authenticate(
                activity = activity,
                title = "Password Vault",
                subtitle = "Kasanızı açmak için kimliğinizi doğrulayın",
                description = "Parmak izi, yüz tanıma veya cihaz kilidini kullanın",
                negativeButtonText = "PIN ile Giriş"
            )
            when (result) {
                is AuthenticationResult.Success -> viewModel.onBiometricSuccess()
                is AuthenticationResult.Error -> {
                    viewModel.setAuthenticating(false)
                    // Kullanıcı iptal ettiyse veya PIN seçtiyse PIN ekranına geç
                    if (result.errorCode == 10 || result.errorCode == 13) {
                        viewModel.showPinInput()
                    } else {
                        viewModel.setBiometricError(result.errorMessage)
                        viewModel.showPinInput()
                    }
                }
            }
        }
    }

    // Unlock aşamasında biyometrik aktifse ilk açılışta otomatik tetikle
    LaunchedEffect(uiState.stage, uiState.isBiometricAvailable, uiState.isBiometricEnabled) {
        if (uiState.stage == AuthStage.UNLOCK &&
            uiState.isBiometricAvailable &&
            uiState.isBiometricEnabled &&
            !uiState.showPinPad &&
            uiState.lockoutRemainingSeconds == 0
        ) {
            triggerBiometric()
        }
    }

    val pulseAnim = rememberInfiniteTransition(label = "logoPulse")
    val pulseScale by pulseAnim.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E1A2E),
                        Color(0xFF0B1220),
                        Color(0xFF070C16)
                    )
                )
            )
            .systemBarsPadding()
    ) {
        // Dekoratif zümrüt-safir ışık halesi
        Box(
            modifier = Modifier
                .size(340.dp)
                .offset(x = (-90).dp, y = (-120).dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0EA5A4).copy(alpha = 0.16f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Root / Debug Güvenlik Uyarısı
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (uiState.rootStatus.isRooted || uiState.isDebugBuild) {
                    SecurityEnvironmentBanner(
                        isRooted = uiState.rootStatus.isRooted,
                        threats = uiState.rootStatus.threats,
                        isDebug = uiState.isDebugBuild
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }

            // Ana içerik
            AnimatedContent(
                targetState = uiState.stage,
                label = "authStageContent",
                modifier = Modifier.fillMaxWidth()
            ) { stage ->
                when (stage) {
                    AuthStage.LOADING -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color(0xFF0EA5A4))
                        }
                    }

                    AuthStage.ONBOARDING -> {
                        OnboardingContent(
                            pulseScale = pulseScale,
                            onStartClick = { viewModel.proceedFromOnboardingToPinSetup() }
                        )
                    }

                    AuthStage.SETUP_PIN, AuthStage.CONFIRM_PIN -> {
                        PinEntryContent(
                            title = if (stage == AuthStage.SETUP_PIN) "Ana PIN Oluşturun" else "PIN Kodunu Onaylayın",
                            subtitle = if (stage == AuthStage.SETUP_PIN)
                                "Kasanızı korumak için 6 haneli bir PIN belirleyin"
                            else
                                "Doğrulamak için aynı 6 haneli PIN'i tekrar girin",
                            enteredLength = uiState.enteredPin.length,
                            pinLength = uiState.pinLength,
                            error = uiState.error,
                            lockoutSeconds = 0,
                            showBiometricButton = false,
                            onDigit = viewModel::onPinDigit,
                            onBackspace = viewModel::onPinBackspace,
                            onBiometricClick = {},
                            secondaryActionText = if (stage == AuthStage.CONFIRM_PIN) "Baştan Başla" else null,
                            onSecondaryAction = { viewModel.resetPinSetup() }
                        )
                    }

                    AuthStage.UNLOCK -> {
                        if (!uiState.showPinPad && uiState.isBiometricAvailable && uiState.isBiometricEnabled) {
                            BiometricUnlockContent(
                                pulseScale = pulseScale,
                                isAuthenticating = uiState.isAuthenticating,
                                error = uiState.error,
                                onAuthenticate = { triggerBiometric() },
                                onSwitchToPin = { viewModel.showPinInput() }
                            )
                        } else {
                            PinEntryContent(
                                title = "Password Vault",
                                subtitle = "Kasanızı açmak için PIN girin",
                                enteredLength = uiState.enteredPin.length,
                                pinLength = uiState.pinLength,
                                error = uiState.error,
                                lockoutSeconds = uiState.lockoutRemainingSeconds,
                                showBiometricButton = uiState.isBiometricAvailable && uiState.isBiometricEnabled,
                                onDigit = viewModel::onPinDigit,
                                onBackspace = viewModel::onPinBackspace,
                                onBiometricClick = { triggerBiometric() },
                                secondaryActionText = null,
                                onSecondaryAction = {}
                            )
                        }
                    }
                }
            }

            // Alt güven satırı
            Text(
                text = "Sıfır İnternet İzni • AES-256-GCM • SQLCipher • %100 Çevrimdışı",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White.copy(alpha = 0.45f),
                    letterSpacing = 0.3.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun SecurityEnvironmentBanner(
    isRooted: Boolean,
    threats: List<String>,
    isDebug: Boolean
) {
    val containerColor = if (isRooted) Color(0xFFF59E0B).copy(alpha = 0.16f) else Color(0xFF38BDF8).copy(alpha = 0.12f)
    val borderColor = if (isRooted) Color(0xFFF59E0B).copy(alpha = 0.45f) else Color(0xFF38BDF8).copy(alpha = 0.35f)
    val iconColor = if (isRooted) Color(0xFFFBBF24) else Color(0xFF38BDF8)
    val textColor = if (isRooted) Color(0xFFFEF3C7) else Color(0xFFE0F2FE)

    val message = when {
        isRooted && isDebug -> "Root tespit edildi (${threats.joinToString(", ")}) • Debug sürümü."
        isRooted -> "Cihazda Root erişimi tespit edildi (${threats.joinToString(", ")})."
        else -> "Test (Debug) sürümü çalışıyor. Günlük kullanım için Release APK önerilir."
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium.copy(color = textColor)
            )
        }
    }
}

@Composable
private fun OnboardingContent(
    pulseScale: Float,
    onStartClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VaultBrandLogo(
            size = 96.dp,
            modifier = Modifier.scale(pulseScale)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Password Vault",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Black,
                color = Color.White
            )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Güvenli & Çevrimdışı Şifre Geçmişi Kasanız",
            style = MaterialTheme.typography.bodyMedium.copy(
                color = Color.White.copy(alpha = 0.65f)
            ),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))

        TrustHighlightCard(
            icon = Icons.Filled.WifiOff,
            accent = Color(0xFF0EA5A4),
            title = "İnternet İzni Yok",
            description = "Android sistem seviyesinde ağ erişimi kapalıdır. Verileriniz asla sunucuya gitmez."
        )
        Spacer(Modifier.height(12.dp))
        TrustHighlightCard(
            icon = Icons.Filled.EnhancedEncryption,
            accent = Color(0xFF38BDF8),
            title = "Çift Katmanlı Şifreleme",
            description = "SQLCipher veritabanı ve Android Keystore AES-256-GCM koruması birlikte çalışır."
        )
        Spacer(Modifier.height(12.dp))
        TrustHighlightCard(
            icon = Icons.Filled.Backup,
            accent = Color(0xFFF59E0B),
            title = "Taşınabilir Şifreli Yedek",
            description = "Telefon değiştirseniz bile kendi belirlediğiniz parolayla tüm geçmişinizi kurtarın."
        )

        Spacer(Modifier.height(28.dp))

        Button(
            onClick = onStartClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF0EA5A4),
                contentColor = Color(0xFF041318)
            )
        ) {
            Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Ana PIN Belirle ve Başla",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun TrustHighlightCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    description: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color.White.copy(alpha = 0.65f)
                    )
                )
            }
        }
    }
}

@Composable
private fun BiometricUnlockContent(
    pulseScale: Float,
    isAuthenticating: Boolean,
    error: String?,
    onAuthenticate: () -> Unit,
    onSwitchToPin: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VaultBrandLogo(
            size = 104.dp,
            modifier = Modifier.scale(pulseScale)
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Password Vault",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Black,
                color = Color.White
            )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Secure Password History Manager",
            style = MaterialTheme.typography.bodyMedium.copy(
                color = Color.White.copy(alpha = 0.6f)
            )
        )
        Spacer(Modifier.height(48.dp))

        if (isAuthenticating) {
            CircularProgressIndicator(
                color = Color(0xFF0EA5A4),
                strokeWidth = 3.dp,
                modifier = Modifier.size(56.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF0EA5A4), Color(0xFF2563EB))
                        )
                    )
                    .clickable(onClick = onAuthenticate),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Fingerprint,
                    contentDescription = "Biyometrik Giriş",
                    tint = Color.White,
                    modifier = Modifier.size(42.dp)
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = if (isAuthenticating) "Doğrulanıyor…" else "Biyometrik giriş için dokunun",
            style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.75f))
        )

        Spacer(Modifier.height(20.dp))

        OutlinedButton(
            onClick = onSwitchToPin,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("PIN ile Giriş Yap")
        }

        AnimatedVisibility(visible = error != null) {
            error?.let {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFFCA5A5)),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun PinEntryContent(
    title: String,
    subtitle: String,
    enteredLength: Int,
    pinLength: Int,
    error: String?,
    lockoutSeconds: Int,
    showBiometricButton: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onBiometricClick: () -> Unit,
    secondaryActionText: String?,
    onSecondaryAction: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VaultBrandLogo(size = 72.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (lockoutSeconds > 0) "Kilitli: $lockoutSeconds sn bekleyin" else subtitle,
            style = MaterialTheme.typography.bodySmall.copy(
                color = if (lockoutSeconds > 0) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.65f)
            ),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        // 6 haneli PIN noktaları
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(pinLength) { index ->
                val filled = index < enteredLength
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            if (filled) Color(0xFF0EA5A4)
                            else Color.White.copy(alpha = 0.2f)
                        )
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFFCA5A5)),
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Sayısal Tuş Takımı
        val rows = listOf(
            listOf('1', '2', '3'),
            listOf('4', '5', '6'),
            listOf('7', '8', '9')
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { digit ->
                        PinKeypadButton(
                            enabled = lockoutSeconds == 0,
                            onClick = { onDigit(digit) }
                        ) {
                            Text(
                                text = digit.toString(),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }

            // Alt satır: Biyometrik / 0 / Geri Sil
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBiometricButton) {
                    PinKeypadButton(
                        enabled = lockoutSeconds == 0,
                        isAction = true,
                        onClick = onBiometricClick
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = "Biyometrik",
                            tint = Color(0xFF0EA5A4),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    Spacer(Modifier.size(68.dp))
                }

                PinKeypadButton(
                    enabled = lockoutSeconds == 0,
                    onClick = { onDigit('0') }
                ) {
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                PinKeypadButton(
                    enabled = lockoutSeconds == 0,
                    isAction = true,
                    onClick = onBackspace
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Sil",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        if (secondaryActionText != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onSecondaryAction) {
                Text(secondaryActionText, color = Color(0xFF38BDF8))
            }
        }
    }
}

@Composable
private fun PinKeypadButton(
    enabled: Boolean,
    isAction: Boolean = false,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = CircleShape,
        color = if (isAction) Color.Transparent else Color.White.copy(alpha = 0.08f),
        border = if (isAction) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
    ) {
        Box(contentAlignment = Alignment.Center, content = content)
    }
}
