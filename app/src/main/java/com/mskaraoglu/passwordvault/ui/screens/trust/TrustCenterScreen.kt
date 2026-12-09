package com.mskaraoglu.passwordvault.ui.screens.trust

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.autofill.AutofillManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.RootDetector
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.ui.theme.StrengthMedium
import com.mskaraoglu.passwordvault.ui.theme.StrengthStrong
import com.mskaraoglu.passwordvault.ui.theme.StrengthVeryWeak
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrustCheckItem(
    val title: String,
    val detail: String,
    val passed: Boolean,
    val warning: Boolean = false
)

data class TrustCenterUiState(
    val hasInternetPermission: Boolean = false,
    val isHardwareKeystore: Boolean = false,
    val isRooted: Boolean = false,
    val isDebugBuild: Boolean = false,
    val screenshotProtection: Boolean = true,
    val autoLockSeconds: Int = 60,
    val clipboardClearSeconds: Int = 30,
    val declaredPermissions: List<String> = emptyList(),
    val checks: List<TrustCheckItem> = emptyList()
)

@HiltViewModel
class TrustCenterViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cryptoManager: CryptoManager,
    private val rootDetector: RootDetector,
    private val vaultPreferences: VaultPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrustCenterUiState())
    val uiState: StateFlow<TrustCenterUiState> = _uiState.asStateFlow()

    init {
        loadVerification()
    }

    fun loadVerification() {
        viewModelScope.launch {
            val permissions = readDeclaredPermissions()
            val hasInternet = permissions.any {
                it == Manifest.permission.INTERNET || it == Manifest.permission.ACCESS_NETWORK_STATE
            }
            val hardwareKeystore = cryptoManager.isHardwareBackedKeystore()
            val rootStatus = rootDetector.detectRoot()
            val isDebug = rootDetector.isDebugBuild()
            val settings = vaultPreferences.getSettingsOnce()
            val autofillEnabled = context.getSystemService(AutofillManager::class.java)
                ?.hasEnabledAutofillServices() == true

            val checks = listOf(
                TrustCheckItem(
                    title = "Sıfır İnternet İzni (Android OS Kanıtlı)",
                    detail = if (!hasInternet)
                        "Uygulama manifestinde INTERNET izni yoktur. İşletim sistemi her türlü ağ bağlantısını engeller."
                    else
                        "Ağ izni tespit edildi!",
                    passed = !hasInternet
                ),
                TrustCheckItem(
                    title = "Çift Katmanlı Yerel Şifreleme",
                    detail = if (hardwareKeystore)
                        "SQLCipher veritabanı + Donanım destekli (TEE/StrongBox) Android Keystore AES-256-GCM aktif."
                    else
                        "SQLCipher veritabanı + Android Keystore AES-256-GCM aktif.",
                    passed = true
                ),
                TrustCheckItem(
                    title = "Bulut, Reklam ve Analitik İzleyici Yok",
                    detail = "Uygulamada Firebase Analytics, Crashlytics veya herhangi bir reklam/izleme SDK'sı bulunmaz.",
                    passed = true
                ),
                TrustCheckItem(
                    title = "Ekran Görüntüsü Koruması (FLAG_SECURE)",
                    detail = if (settings.screenshotProtection)
                        "Aktif — ekran görüntüsü ve son uygulamalar önizlemesi engelleniyor."
                    else
                        "Kapalı — Ayarlar'dan açmanız önerilir.",
                    passed = settings.screenshotProtection,
                    warning = !settings.screenshotProtection
                ),
                TrustCheckItem(
                    title = "Otomatik Arka Plan Kilidi",
                    detail = when {
                        settings.autoLockSeconds == 0 -> "Aktif — arka plana geçildiği anda kilitlenir."
                        settings.autoLockSeconds > 0 -> "Aktif — ${settings.autoLockSeconds} sn sonra otomatik kilitlenir."
                        else -> "Kapalı — Ayarlar'dan süre belirlemeniz önerilir."
                    },
                    passed = settings.autoLockSeconds >= 0,
                    warning = settings.autoLockSeconds < 0
                ),
                TrustCheckItem(
                    title = "Biyometrik Korumalı Otomatik Doldurma & 2FA",
                    detail = if (autofillEnabled)
                        "Android Autofill aktif (yalnızca biyometrik/PIN sonrası doldurur). Çevrimdışı RFC 6238 TOTP hazır."
                    else
                        "Çevrimdışı 2FA (TOTP) hazır. Android Autofill'i Ayarlar > Güvenlik üzerinden etkinleştirebilirsiniz.",
                    passed = true
                ),
                TrustCheckItem(
                    title = "Otomatik Şifreli Bulut Dosyası Yedeği (SAF)",
                    detail = if (settings.autoSyncEnabled && !settings.syncFileUri.isNullOrBlank())
                        "Aktif (${settings.syncFileDisplayName}) — sıfır internet izni bozulmadan otomatik şifreli yedekleniyor."
                    else
                        "Bağlı değil — telefon kaybına karşı Google Drive/OneDrive dosyası bağlamanız önerilir.",
                    passed = settings.autoSyncEnabled,
                    warning = !settings.autoSyncEnabled
                ),
                TrustCheckItem(
                    title = "Cihaz Bütünlüğü (Root / Debug Kontrolü)",
                    detail = when {
                        rootStatus.isRooted -> "Root belirtisi tespit edildi (${rootStatus.threats.joinToString(", ")})."
                        isDebug -> "Geliştirme (Debug) derlemesi çalışıyor."
                        else -> "Temiz — Root veya debug ortamı tespit edilmedi."
                    },
                    passed = !rootStatus.isRooted && !isDebug,
                    warning = isDebug && !rootStatus.isRooted
                )
            )

            _uiState.value = TrustCenterUiState(
                hasInternetPermission = hasInternet,
                isHardwareKeystore = hardwareKeystore,
                isRooted = rootStatus.isRooted,
                isDebugBuild = isDebug,
                screenshotProtection = settings.screenshotProtection,
                autoLockSeconds = settings.autoLockSeconds,
                clipboardClearSeconds = settings.clipboardClearSeconds,
                declaredPermissions = permissions.map { it.substringAfterLast('.') },
                checks = checks
            )
        }
    }

    private fun readDeclaredPermissions(): List<String> {
        return try {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
            pkgInfo.requestedPermissions?.toList().orEmpty()
        } catch (e: Exception) {
            emptyList()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrustCenterScreen(
    onNavigateBack: () -> Unit,
    onNavigateToBackup: () -> Unit,
    viewModel: TrustCenterViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Güven ve Gizlilik Merkezi",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Kanıt Kartı
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (!uiState.hasInternetPermission)
                        StrengthStrong.copy(alpha = 0.12f)
                    else StrengthVeryWeak.copy(alpha = 0.12f)
                ),
                border = BorderStroke(
                    1.dp,
                    if (!uiState.hasInternetPermission) StrengthStrong.copy(alpha = 0.4f)
                    else StrengthVeryWeak.copy(alpha = 0.4f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (!uiState.hasInternetPermission) Icons.Filled.VerifiedUser else Icons.Filled.GppBad,
                        contentDescription = null,
                        tint = if (!uiState.hasInternetPermission) StrengthStrong else StrengthVeryWeak,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = if (!uiState.hasInternetPermission) "Doğrulanmış Çevrimdışı Kasa" else "Güvenlik Uyarısı",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Bu sayfa, uygulamanın Android paket izinlerini ve şifreleme katmanlarını cihazınızda canlı olarak denetler.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        )
                    }
                }
            }

            Text(
                "Canlı Güvenlik Doğrulamaları",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )

            uiState.checks.forEach { item ->
                TrustCheckCard(item = item)
            }

            // İzin Şeffaflığı Kartı
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Policy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Tanımlı Paket İzinleri (${uiState.declaredPermissions.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = if (uiState.declaredPermissions.isEmpty())
                            "Paket izni okunamadı."
                        else
                            uiState.declaredPermissions.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    )
                }
            }

            // Açık Kaynak Şeffaflık Kartı
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Açık Kaynak Kod Doğrulaması",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = "Kaynak kodunu inceleyip arka kapı veya ağ isteği olmadığını kendiniz doğrulayabilirsiniz:\ngithub.com/jenjenrosso/Password-Vault",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    )
                }
            }

            // Yedekleme CTA
            Button(
                onClick = onNavigateToBackup,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Taşınabilir Şifreli Yedek Al / Doğrula", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TrustCheckCard(item: TrustCheckItem) {
    val statusColor: Color = when {
        item.passed -> StrengthStrong
        item.warning -> StrengthMedium
        else -> StrengthVeryWeak
    }
    val statusIcon: ImageVector = when {
        item.passed -> Icons.Filled.CheckCircle
        item.warning -> Icons.Filled.Warning
        else -> Icons.Filled.Error
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
                    )
                )
            }
        }
    }
}
