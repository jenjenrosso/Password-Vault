package com.mskaraoglu.passwordvault.ui.screens.backup

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mskaraoglu.passwordvault.ui.theme.StrengthStrong
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BackupPasswordDialogMode {
    NONE,
    EXPORT_FILE,
    TRANSFER_SHARE,
    CLOUD_SYNC_SETUP
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    onNavigateBack: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var passwordDialogMode by remember { mutableStateOf(BackupPasswordDialogMode.NONE) }
    var showPlainExportWarning by remember { mutableStateOf(false) }
    var pendingPassword by remember { mutableStateOf<String?>(null) }
    var pendingIncludeMedia by remember { mutableStateOf(true) }

    // Paylaşım paketi hazır olunca Android Share Sheet'i aç (Quick Share / Drive / Mail)
    LaunchedEffect(uiState.shareableBackupUri) {
        val uri = uiState.shareableBackupUri ?: return@LaunchedEffect
        viewModel.consumeShareableUri()
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Password Vault Şifreli Yedek")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Yeni Telefona Aktar"))
        }
    }

    val encryptedSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pw = pendingPassword
        val media = pendingIncludeMedia
        pendingPassword = null
        if (uri != null && !pw.isNullOrBlank()) {
            viewModel.exportEncryptedJson(pw, uri, media)
        }
    }

    val cloudSyncCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pw = pendingPassword
        val media = pendingIncludeMedia
        pendingPassword = null
        if (uri != null && !pw.isNullOrBlank()) {
            viewModel.configureCloudFileSync(uri, pw, media)
        }
    }

    val plainSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportPlainJson(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.onImportFileSelected(it) }
    }

    val verifyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.onVerifyFileSelected(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Yedekleme & Aktarım",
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
            // 1. Yeni Telefona Tek Dokunuşla Aktar
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.PhonelinkSetup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "Yeni Telefona Aktar",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                "Quick Share, Google Drive, Mail veya Bluetooth ile tek dokunuş",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    Text(
                        text = "Tüm şifreleriniz, geçmişiniz, 2FA anahtarlarınız, görselleriniz ve ekleriniz belirlediğiniz parolayla AES-256-GCM şifrelenip paylaşım paketine dönüştürülür.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    Button(
                        onClick = { passwordDialogMode = BackupPasswordDialogMode.TRANSFER_SHARE },
                        enabled = !uiState.isExporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (uiState.isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Şifreli Paket Oluştur ve Gönder", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // 2. Sıfır İnternet İzni ile Otomatik Bulut Dosyası Senkronizasyonu (Google Drive / OneDrive)
            CloudFileSyncCard(
                isEnabled = uiState.autoSyncEnabled,
                fileName = uiState.syncFileDisplayName,
                includeMedia = uiState.syncIncludeMedia,
                lastSyncAtMs = uiState.lastSyncAtMs,
                isSyncing = uiState.isSyncing,
                onConnectClick = { passwordDialogMode = BackupPasswordDialogMode.CLOUD_SYNC_SETUP },
                onSyncNowClick = { viewModel.syncNow() },
                onToggleMedia = viewModel::toggleSyncIncludeMedia,
                onUnlinkClick = { viewModel.unlinkCloudFileSync() }
            )

            // 3. Manuel Dışa Aktarım
            Text(
                "Manuel Yedekleme",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )

            BackupActionCard(
                icon = Icons.Filled.EnhancedEncryption,
                title = "Şifreli Tam Yedek Kaydet",
                subtitle = "Parola korumalı, GZIP sıkıştırmalı .pvault.json dosyası",
                isLoading = uiState.isExporting,
                onClick = { passwordDialogMode = BackupPasswordDialogMode.EXPORT_FILE }
            )

            BackupActionCard(
                icon = Icons.Filled.FileDownload,
                title = "Düz JSON Olarak Dışa Aktar",
                subtitle = "Şifresiz metin dosyası (sadece geçici aktarım için)",
                isLoading = uiState.isExporting,
                onClick = { showPlainExportWarning = true }
            )

            // 4. Geri Yükleme & Doğrulama
            Text(
                "Geri Yükleme & Doğrulama",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )

            BackupActionCard(
                icon = Icons.Filled.FileUpload,
                title = "Yedekten Geri Yükle",
                subtitle = "Tüm şifre geçmişi, 2FA ve medya eklerini bu telefona aktar",
                isLoading = uiState.isImporting,
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
            )

            BackupActionCard(
                icon = Icons.Filled.FactCheck,
                title = "Yedek Dosyasını Doğrula",
                subtitle = "Mevcut kasaya dokunmadan yedeğin açıldığını test et",
                isLoading = uiState.isVerifying,
                onClick = { verifyLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
            )

            // Doğrulama özeti
            uiState.verificationSummary?.let { summary ->
                val dateText = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("tr", "TR"))
                    .format(Date(summary.exportDate))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = StrengthStrong.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, StrengthStrong.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = StrengthStrong)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Yedek Dosyası Doğrulandı",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = StrengthStrong
                                )
                            )
                        }
                        Text(
                            text = "Durum: ${if (summary.isEncrypted) "AES-256-GCM Şifreli" else "Düz JSON"}\n" +
                                "Tarih: $dateText\n" +
                                "İçerik: ${summary.platformCount} platform • ${summary.totalPasswordEntries} şifre kaydı • " +
                                "${summary.imageCount} görsel • ${summary.attachmentCount} dosya eki",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            uiState.successMessage?.let { msg ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = StrengthStrong.copy(alpha = 0.12f))
                ) {
                    Text(msg, modifier = Modifier.padding(16.dp), color = StrengthStrong)
                }
            }

            uiState.error?.let { err ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(err, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // Parola + Medya Dahil Et Dialog (Export, Transfer Share ve Cloud Sync için ortak)
    if (passwordDialogMode != BackupPasswordDialogMode.NONE) {
        var password by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        var includeMedia by remember { mutableStateOf(true) }
        var showPw by remember { mutableStateOf(false) }

        val isValid = password.length >= 6 && password == confirmPassword
        val title = when (passwordDialogMode) {
            BackupPasswordDialogMode.TRANSFER_SHARE -> "Aktarım Parolası Belirle"
            BackupPasswordDialogMode.CLOUD_SYNC_SETUP -> "Bulut Eşitleme Parolası"
            else -> "Yedekleme Parolası Belirle"
        }
        val confirmLabel = when (passwordDialogMode) {
            BackupPasswordDialogMode.TRANSFER_SHARE -> "Paketi Hazırla ve Paylaş"
            BackupPasswordDialogMode.CLOUD_SYNC_SETUP -> "Drive / Dosya Seç"
            else -> "Konum Seç ve Kaydet"
        }
        val helper = when (passwordDialogMode) {
            BackupPasswordDialogMode.CLOUD_SYNC_SETUP ->
                "Bir sonraki adımda Google Drive veya OneDrive klasörünüzde bir dosya oluşturun. Bu parola yeni telefonda dosyayı açmak için gerekir."
            else ->
                "Bu parola yeni telefonda yedeği açmak için gereklidir. Unutursanız dosya çözülemez."
        }

        AlertDialog(
            onDismissRequest = { passwordDialogMode = BackupPasswordDialogMode.NONE },
            icon = { Icon(Icons.Filled.EnhancedEncryption, null) },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(helper, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Parola (en az 6 karakter)") },
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPw = !showPw }) {
                                Icon(if (showPw) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Parolayı Onayla") },
                        visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                        isError = confirmPassword.isNotEmpty() && password != confirmPassword,
                        supportingText = if (confirmPassword.isNotEmpty() && password != confirmPassword) {
                            { Text("Parolalar eşleşmiyor") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Görsel ve dosya eklerini dahil et", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = includeMedia, onCheckedChange = { includeMedia = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mode = passwordDialogMode
                        passwordDialogMode = BackupPasswordDialogMode.NONE
                        when (mode) {
                            BackupPasswordDialogMode.TRANSFER_SHARE -> {
                                viewModel.prepareTransferShare(password, includeMedia)
                            }
                            BackupPasswordDialogMode.CLOUD_SYNC_SETUP -> {
                                pendingPassword = password
                                pendingIncludeMedia = includeMedia
                                cloudSyncCreateLauncher.launch("PasswordVault_AutoSync.pvault.json")
                            }
                            BackupPasswordDialogMode.EXPORT_FILE -> {
                                pendingPassword = password
                                pendingIncludeMedia = includeMedia
                                val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                                encryptedSaveLauncher.launch("PasswordVault_$ts.pvault.json")
                            }
                            BackupPasswordDialogMode.NONE -> Unit
                        }
                    },
                    enabled = isValid
                ) { Text(confirmLabel) }
            },
            dismissButton = {
                TextButton(onClick = { passwordDialogMode = BackupPasswordDialogMode.NONE }) { Text("İptal") }
            }
        )
    }

    if (showPlainExportWarning) {
        AlertDialog(
            onDismissRequest = { showPlainExportWarning = false },
            icon = { Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Şifresiz Dışa Aktarım Uyarısı") },
            text = {
                Text("Düz JSON dosyasındaki şifreler okunabilir metin olarak kaydedilir. Mümkünse şifreli yedekleme kullanın.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPlainExportWarning = false
                        val ts = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        plainSaveLauncher.launch("password_vault_plain_$ts.json")
                    }
                ) { Text("Yine de Kaydet", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showPlainExportWarning = false }) { Text("İptal") }
            }
        )
    }

    if (uiState.showPasswordPrompt) {
        var password by remember { mutableStateOf("") }
        var showPw by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { viewModel.dismissPasswordPrompt() },
            icon = { Icon(Icons.Filled.Key, null) },
            title = {
                Text(
                    if (uiState.pendingAction == PendingUriAction.VERIFY) "Yedeği Doğrulamak İçin Parola"
                    else "Yedek Parolasını Girin"
                )
            },
            text = {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Yedekleme Parolası") },
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPw = !showPw }) {
                            Icon(if (showPw) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.submitBackupPassword(password) },
                    enabled = password.isNotEmpty()
                ) {
                    Text(if (uiState.pendingAction == PendingUriAction.VERIFY) "Doğrula" else "Geri Yükle")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPasswordPrompt() }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun CloudFileSyncCard(
    isEnabled: Boolean,
    fileName: String,
    includeMedia: Boolean,
    lastSyncAtMs: Long,
    isSyncing: Boolean,
    onConnectClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onToggleMedia: (Boolean) -> Unit,
    onUnlinkClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isEnabled) StrengthStrong.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isEnabled) Icons.Filled.CloudDone else Icons.Filled.CloudSync,
                    contentDescription = null,
                    tint = if (isEnabled) StrengthStrong else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Otomatik Bulut Dosyası Eşitleme",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Google Drive / OneDrive • Sıfır İnternet İzni",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isEnabled) StrengthStrong else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            if (!isEnabled) {
                Text(
                    text = "Kendi Google Drive veya OneDrive klasörünüzde bir şifreli yedek dosyası bağlayın. Her değişiklikte otomatik güncellenir; telefonunuz bozulsa bile yeni cihazda geri yükleyebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                OutlinedButton(
                    onClick = onConnectClick,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.AddToDrive, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Google Drive / Bulut Dosyası Bağla")
                }
            } else {
                val lastSyncText = if (lastSyncAtMs > 0L) {
                    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("tr", "TR")).format(Date(lastSyncAtMs))
                } else "Henüz eşitlenmedi"

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StrengthStrong.copy(alpha = 0.08f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Bağlı Dosya: $fileName",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Son Eşitleme: $lastSyncText",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Görselleri ve dosya eklerini eşitle", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = includeMedia, onCheckedChange = onToggleMedia)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onSyncNowClick,
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Sync, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Şimdi Eşitle")
                        }
                    }
                    OutlinedButton(
                        onClick = onUnlinkClick,
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Bağlantıyı Kaldır", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.ChevronRight, null)
            }
        }
    }
}
