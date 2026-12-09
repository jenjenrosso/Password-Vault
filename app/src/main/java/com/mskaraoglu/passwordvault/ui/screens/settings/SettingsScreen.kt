package com.mskaraoglu.passwordvault.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.autofill.AutofillManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.security.VaultSettings
import com.mskaraoglu.passwordvault.ui.theme.ThemePreference
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val vaultPreferences: VaultPreferences,
    private val cryptoManager: CryptoManager
) : ViewModel() {

    val uiState: StateFlow<VaultSettings> = vaultPreferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VaultSettings())

    private val _pinMessage = MutableStateFlow<String?>(null)
    val pinMessage: StateFlow<String?> = _pinMessage.asStateFlow()

    fun setTheme(theme: ThemePreference) = viewModelScope.launch { vaultPreferences.setTheme(theme) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { vaultPreferences.setDynamicColor(enabled) }
    fun setScreenshotProtection(enabled: Boolean) = viewModelScope.launch { vaultPreferences.setScreenshotProtection(enabled) }
    fun setClipboardClear(seconds: Int) = viewModelScope.launch { vaultPreferences.setClipboardClearSeconds(seconds) }
    fun setReminderDays(days: Int) = viewModelScope.launch { vaultPreferences.setReminderDays(days) }
    fun setAutoLockSeconds(seconds: Int) = viewModelScope.launch { vaultPreferences.setAutoLockSeconds(seconds) }
    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch { vaultPreferences.setBiometricEnabled(enabled) }

    fun changeMasterPin(currentPin: String, newPin: String) {
        viewModelScope.launch {
            val stored = vaultPreferences.getMasterPinHash()
            if (stored != null && !cryptoManager.verifyPin(currentPin, stored)) {
                _pinMessage.value = "Mevcut PIN hatalı"
                return@launch
            }
            if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
                _pinMessage.value = "Yeni PIN 6 haneli rakam olmalıdır"
                return@launch
            }
            vaultPreferences.setMasterPinHash(cryptoManager.hashPin(newPin))
            _pinMessage.value = "Ana PIN güncellendi"
        }
    }

    fun clearPinMessage() {
        _pinMessage.value = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateToBackup: () -> Unit,
    onNavigateToTrustCenter: () -> Unit,
    onNavigateToTrash: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onLockVaultNow: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pinMessage by viewModel.pinMessage.collectAsStateWithLifecycle()
    var showChangePinDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val autofillManager = remember { context.getSystemService(AutofillManager::class.java) }
    var isAutofillEnabled by remember {
        mutableStateOf(autofillManager?.hasEnabledAutofillServices() == true)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isAutofillEnabled = autofillManager?.hasEnabledAutofillServices() == true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Ayarlar", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                },
                actions = {
                    TextButton(onClick = onLockVaultNow) {
                        Icon(Icons.Filled.Lock, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kilitle")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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
            pinMessage?.let { msg ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { viewModel.clearPinMessage() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, "Kapat", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Güven & Şeffaflık
            SettingsSection("Güven ve Şeffaflık") {
                SettingsItem(
                    icon = Icons.Filled.VerifiedUser,
                    title = "Güven ve Gizlilik Merkezi",
                    subtitle = "Sıfır internet izni ve şifreleme kanıtını görüntüle",
                    onClick = onNavigateToTrustCenter
                )
            }

            // Güvenlik
            SettingsSection("Güvenlik") {
                SettingsSwitch(
                    icon = Icons.Filled.Fingerprint,
                    title = "Biyometrik Kilit Açma",
                    subtitle = "Parmak izi veya yüz tanıma ile hızlı giriş",
                    checked = uiState.biometricEnabled,
                    onCheckedChange = viewModel::setBiometricEnabled
                )

                SettingsSwitch(
                    icon = Icons.Filled.Screenshot,
                    title = "Ekran Görüntüsü Koruması",
                    subtitle = "Ekran görüntüsü ve son uygulamalar önizlemesini engelle",
                    checked = uiState.screenshotProtection,
                    onCheckedChange = viewModel::setScreenshotProtection
                )

                SettingsItem(
                    icon = Icons.Filled.Pin,
                    title = "Ana PIN Kodunu Değiştir",
                    subtitle = "6 haneli kasa erişim PIN'ini güncelle",
                    onClick = { showChangePinDialog = true }
                )

                SettingsItem(
                    icon = Icons.Filled.AutoFixHigh,
                    title = "Android Otomatik Doldurma (Autofill)",
                    subtitle = if (isAutofillEnabled)
                        "Aktif — diğer uygulamalarda ve tarayıcıda otomatik doldurma açık"
                    else
                        "Kapalı — Password Vault'u sistem otomatik doldurma servisi yap",
                    onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                SettingsTitle("Otomatik Arka Plan Kilidi")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(0 to "Hemen", 30 to "30 sn", 60 to "1 dk", 300 to "5 dk", -1 to "Kapalı").forEach { (sec, label) ->
                        FilterChip(
                            selected = uiState.autoLockSeconds == sec,
                            onClick = { viewModel.setAutoLockSeconds(sec) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                SettingsTitle("Pano Otomatik Temizleme Süresi")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15 to "15 sn", 30 to "30 sn", 60 to "1 dk", 120 to "2 dk").forEach { (sec, label) ->
                        FilterChip(
                            selected = uiState.clipboardClearSeconds == sec,
                            onClick = { viewModel.setClipboardClear(sec) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Görünüm
            SettingsSection("Görünüm") {
                SettingsTitle("Tema")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThemePreference.LIGHT to "Açık",
                        ThemePreference.SYSTEM to "Sistem",
                        ThemePreference.DARK to "Koyu"
                    ).forEach { (theme, label) ->
                        FilterChip(
                            selected = uiState.themePreference == theme,
                            onClick = { viewModel.setTheme(theme) },
                            label = { Text(label) }
                        )
                    }
                }

                SettingsSwitch(
                    icon = Icons.Filled.Palette,
                    title = "Material You Dinamik Renk",
                    subtitle = "Duvar kağıdı renklerini kullan (kapalıyken marka paleti aktiftir)",
                    checked = uiState.dynamicColor,
                    onCheckedChange = viewModel::setDynamicColor
                )
            }

            // Bildirimler
            SettingsSection("Bildirimler") {
                SettingsTitle("Şifre Değiştirme Hatırlatıcısı")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30 to "30g", 60 to "60g", 90 to "90g", 180 to "180g", 365 to "365g").forEach { (days, label) ->
                        FilterChip(
                            selected = uiState.passwordReminderDays == days,
                            onClick = { viewModel.setReminderDays(days) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // Veri & Araçlar
            SettingsSection("Veri Yönetimi") {
                SettingsItem(
                    icon = Icons.Filled.Backup,
                    title = "Yedekleme & Kurtarma",
                    subtitle = "Şifreli taşınabilir yedek al, geri yükle veya doğrula",
                    onClick = onNavigateToBackup
                )
                SettingsItem(
                    icon = Icons.Filled.BarChart,
                    title = "İstatistikler",
                    subtitle = "Kasa dağılımı ve şifre analizi",
                    onClick = onNavigateToStatistics
                )
                SettingsItem(
                    icon = Icons.Filled.Delete,
                    title = "Çöp Kutusu",
                    subtitle = "30 gün boyunca geri yüklenebilir silinen kayıtlar",
                    onClick = onNavigateToTrash
                )
            }

            Text(
                text = "Password Vault v1.0.0 • %100 Çevrimdışı & Sıfır İnternet İzni",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )
        }
    }

    if (showChangePinDialog) {
        var currentPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            icon = { Icon(Icons.Filled.Pin, null) },
            title = { Text("Ana PIN Değiştir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) currentPin = it },
                        label = { Text("Mevcut 6 Haneli PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("Yeni 6 Haneli PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showChangePinDialog = false
                        viewModel.changeMasterPin(currentPin, newPin)
                    },
                    enabled = currentPin.length == 6 && newPin.length == 6
                ) { Text("Güncelle") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitch(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsItem(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, fontWeight = FontWeight.Medium) },
        supportingContent = {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.Filled.ChevronRight, null) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun SettingsTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}
