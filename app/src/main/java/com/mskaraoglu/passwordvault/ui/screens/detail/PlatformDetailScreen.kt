package com.mskaraoglu.passwordvault.ui.screens.detail

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mskaraoglu.passwordvault.domain.model.*
import com.mskaraoglu.passwordvault.security.TotpGenerator
import com.mskaraoglu.passwordvault.ui.components.*
import com.mskaraoglu.passwordvault.ui.theme.*
import com.mskaraoglu.passwordvault.utils.PasswordStrengthCalculator
import com.mskaraoglu.passwordvault.utils.VaultFileStorage
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatformDetailScreen(
    platformId: Long,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val platform = uiState.platform
    val context = LocalContext.current
    var showDeletePlatformDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onNavigateBack()
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.addImageFromUri(it) }
    }

    val attachmentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.addAttachmentFromUri(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = platform?.platformName ?: "Detay",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleFavorite() }) {
                        Icon(
                            imageVector = if (platform?.isFavorite == true)
                                Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = "Favori",
                            tint = if (platform?.isFavorite == true) GoldAccent
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onNavigateToEdit) {
                        Icon(Icons.Filled.Edit, "Düzenle")
                    }
                    IconButton(onClick = { showDeletePlatformDialog = true }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            "Sil",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        platform ?: run {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Kayıt bulunamadı")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                PlatformHeader(platform = platform)
            }

            item {
                PlatformInfoCard(
                    platform = platform,
                    onCopyField = { value, label -> viewModel.copySensitiveText(value, label) }
                )
            }

            item {
                CurrentPasswordSection(
                    platform = platform,
                    onCopyPassword = { viewModel.copySensitiveText(it, "Şifre") },
                    onUpdatePassword = { viewModel.showUpdatePasswordDialog(true) }
                )
            }

            // 2FA (TOTP) Authenticator Kartı
            if (platform.totpSecret.isNotBlank()) {
                item {
                    TotpAuthenticatorCard(
                        totpSecret = platform.totpSecret,
                        onCopyCode = { code -> viewModel.copySensitiveText(code, "2FA Kodu") }
                    )
                }
            }

            // Yedek Kurtarma Kodları Kartı
            if (platform.recoveryCodes.isNotBlank()) {
                item {
                    RecoveryCodesCard(
                        recoveryCodes = platform.recoveryCodes,
                        onCopyAll = { viewModel.copySensitiveText(platform.recoveryCodes, "Kurtarma Kodları") }
                    )
                }
            }

            // Şifre Geçmişi Timeline
            val olderPasswords = uiState.passwordHistory.filter { !it.isCurrent }
            if (olderPasswords.isNotEmpty()) {
                item {
                    SectionTitle(
                        title = "Şifre Geçmişi (${olderPasswords.size})",
                        icon = Icons.Filled.History
                    )
                }
                items(
                    items = olderPasswords,
                    key = { it.id }
                ) { history ->
                    PasswordHistoryItem(
                        history = history,
                        onCopyPassword = { viewModel.copySensitiveText(it, "Eski Şifre") },
                        onEditDescription = { viewModel.startEditHistoryDescription(history) },
                        onDeleteHistory = { viewModel.deletePasswordHistory(it) }
                    )
                }
            }

            // Görseller (her zaman görünür – ekleme yapılabilir)
            item {
                ImageGallerySection(
                    images = uiState.images,
                    onImageClick = { viewModel.openFullscreenImage(it) },
                    onDeleteImage = { viewModel.deleteImage(it) },
                    onAddImage = { imagePickerLauncher.launch("image/*") }
                )
            }

            // Dosya Ekleri (her zaman görünür – ekleme yapılabilir)
            item {
                AttachmentsSection(
                    attachments = uiState.attachments,
                    onOpenAttachment = { attachment ->
                        VaultFileStorage.getShareableUri(context, attachment.filePath)?.let { uri ->
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, attachment.mimeType)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, "Dosyayı Aç")) }
                        }
                    },
                    onDeleteAttachment = { viewModel.deleteAttachment(it) },
                    onAddAttachment = {
                        attachmentPickerLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/msword",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/vnd.ms-excel",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/plain"
                            )
                        )
                    }
                )
            }
        }
    }

    if (uiState.showUpdatePasswordDialog) {
        UpdatePasswordDialog(
            onGeneratePassword = { viewModel.generateSecurePassword() },
            onDismiss = { viewModel.showUpdatePasswordDialog(false) },
            onConfirm = { password, description ->
                viewModel.updatePassword(password, description)
            }
        )
    }

    uiState.editingHistoryItem?.let { item ->
        var desc by remember(item.id) { mutableStateOf(item.description) }
        AlertDialog(
            onDismissRequest = { viewModel.dismissEditHistoryDescription() },
            title = { Text("Açıklamayı Düzenle") },
            text = {
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Açıklama") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.saveHistoryDescription(item.id, desc) }) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissEditHistoryDescription() }) { Text("İptal") }
            }
        )
    }

    uiState.fullscreenImage?.let { image ->
        FullscreenZoomableImageDialog(
            image = image,
            onDismiss = { viewModel.openFullscreenImage(null) }
        )
    }

    if (showDeletePlatformDialog && platform != null) {
        AlertDialog(
            onDismissRequest = { showDeletePlatformDialog = false },
            icon = { Icon(Icons.Filled.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Kaydı Çöp Kutusuna Taşı") },
            text = { Text("\"${platform.platformName}\" kaydı çöp kutusuna taşınacak ve 30 gün boyunca geri yüklenebilir.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeletePlatformDialog = false
                        viewModel.deletePlatform()
                    }
                ) { Text("Taşı", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePlatformDialog = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun PlatformHeader(platform: Platform) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PlatformLogo(
                platform = platform,
                modifier = Modifier.size(80.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = platform.platformName,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(4.dp))
            CategoryChip(platform = platform)
        }
    }
}

@Composable
private fun PlatformInfoCard(
    platform: Platform,
    onCopyField: (String, String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Platform Bilgileri",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Spacer(Modifier.height(10.dp))

            if (platform.username.isNotBlank()) {
                InfoRow(
                    icon = Icons.Filled.Person,
                    label = "Kullanıcı Adı",
                    value = platform.username,
                    onCopy = { onCopyField(platform.username, "Kullanıcı Adı") }
                )
            }
            if (platform.email.isNotBlank()) {
                InfoRow(
                    icon = Icons.Filled.Email,
                    label = "Mail",
                    value = platform.email,
                    onCopy = { onCopyField(platform.email, "Mail Adresi") }
                )
            }
            if (platform.website.isNotBlank()) {
                InfoRow(
                    icon = Icons.Filled.Language,
                    label = "Website",
                    value = platform.website,
                    onCopy = { onCopyField(platform.website, "Website") }
                )
            }
            InfoRow(
                icon = Icons.Filled.Category,
                label = "Kategori",
                value = platform.categoryName,
                onCopy = null
            )
            if (platform.notes.isNotBlank()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Text(
                    text = "Notlar",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(text = platform.notes, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onCopy: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                )
            )
            Text(text = value, style = MaterialTheme.typography.bodyMedium)
        }
        if (onCopy != null) {
            IconButton(onClick = onCopy, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Outlined.ContentCopy,
                    contentDescription = "$label kopyala",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CurrentPasswordSection(
    platform: Platform,
    onCopyPassword: (String) -> Unit,
    onUpdatePassword: () -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Güncel Şifre",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "Güncel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showPassword) platform.currentPassword
                    else "•".repeat(platform.currentPassword.length.coerceIn(6, 16)),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    ),
                    modifier = Modifier.weight(1f)
                )

                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (showPassword) "Gizle" else "Göster"
                    )
                }

                IconButton(onClick = { onCopyPassword(platform.currentPassword) }) {
                    Icon(Icons.Filled.ContentCopy, "Kopyala", tint = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(Modifier.height(8.dp))
            StrengthIndicator(strength = platform.passwordStrength)
            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onUpdatePassword,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Update, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Şifreyi Güncelle")
            }
        }
    }
}

@Composable
private fun PasswordHistoryItem(
    history: PasswordHistory,
    onCopyPassword: (String) -> Unit,
    onEditDescription: () -> Unit,
    onDeleteHistory: (Long) -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(74.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }

        Spacer(Modifier.width(12.dp))

        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDate(history.createdAt),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        )
                    )
                    StrengthIndicator(strength = history.strength, compact = true)
                }

                Spacer(Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (showPassword) history.password
                        else "•".repeat(history.password.length.coerceIn(6, 12)),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(onClick = { showPassword = !showPassword }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "Göster/Gizle",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = { onCopyPassword(history.password) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Filled.ContentCopy, "Kopyala", Modifier.size(16.dp))
                    }
                    IconButton(onClick = onEditDescription, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.Edit, "Düzenle", Modifier.size(16.dp))
                    }
                    IconButton(onClick = { showDeleteDialog = true }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            "Sil",
                            Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
                        )
                    }
                }

                if (history.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = history.description,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Eski Şifre Kaydını Sil") },
            text = { Text("Bu şifre geçmişi kaydı kalıcı olarak silinecek.") },
            confirmButton = {
                TextButton(
                    onClick = { showDeleteDialog = false; onDeleteHistory(history.id) }
                ) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun SectionTitle(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
private fun ImageGallerySection(
    images: List<VaultImage>,
    onImageClick: (VaultImage) -> Unit,
    onDeleteImage: (Long) -> Unit,
    onAddImage: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PhotoLibrary, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Görseller (${images.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                TextButton(onClick = onAddImage) {
                    Icon(Icons.Filled.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ekle")
                }
            }

            if (images.isEmpty()) {
                Text(
                    text = "Ekran görüntüsü, kart fotoğrafı veya QR kod ekleyebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    )
                )
            } else {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(images, key = { it.id }) { image ->
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onImageClick(image) }
                        ) {
                            AsyncImage(
                                model = File(image.filePath),
                                contentDescription = image.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = { onDeleteImage(image.id) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(24.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Icon(Icons.Filled.Close, "Sil", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenZoomableImageDialog(
    image: VaultImage,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = newScale
                        offset = if (newScale > 1f) offset + pan else Offset.Zero
                    }
                }
        ) {
            AsyncImage(
                model = File(image.filePath),
                contentDescription = image.fileName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Filled.Close, "Kapat", tint = Color.White)
            }
        }
    }
}

@Composable
private fun AttachmentsSection(
    attachments: List<Attachment>,
    onOpenAttachment: (Attachment) -> Unit,
    onDeleteAttachment: (Long) -> Unit,
    onAddAttachment: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AttachFile, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Dosya Ekleri (${attachments.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                TextButton(onClick = onAddAttachment) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ekle")
                }
            }

            if (attachments.isEmpty()) {
                Text(
                    text = "PDF, Word, Excel veya TXT kurtarma dosyası ekleyebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    )
                )
            } else {
                attachments.forEach { attachment ->
                    ListItem(
                        headlineContent = {
                            Text(attachment.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(
                                "${attachment.fileType} • ${formatFileSize(attachment.fileSize)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = when (attachment.fileType) {
                                    "PDF" -> Icons.Filled.PictureAsPdf
                                    "EXCEL" -> Icons.Filled.TableChart
                                    else -> Icons.Filled.InsertDriveFile
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = { onDeleteAttachment(attachment.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, "Sil", tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenAttachment(attachment) }
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdatePasswordDialog(
    onGeneratePassword: () -> String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.LockReset, null) },
        title = { Text("Şifreyi Güncelle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("Yeni Şifre") },
                    visualTransformation = if (showPassword)
                        VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    "Göster/Gizle"
                                )
                            }
                            IconButton(onClick = { newPassword = onGeneratePassword() }) {
                                Icon(Icons.Filled.AutoAwesome, "Güçlü Şifre Üret")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (newPassword.isNotBlank()) {
                    val score = PasswordStrengthCalculator.calculateScore(newPassword)
                    val strength = com.mskaraoglu.passwordvault.data.mapper.PasswordStrengthCalculatorMapper.fromScore(score)
                    StrengthIndicator(strength = strength)
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Açıklama (isteğe bağlı)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(newPassword, description) },
                enabled = newPassword.isNotBlank()
            ) {
                Text("Güncelle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

private fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("tr", "TR"))
    return sdf.format(Date(timestamp))
}

private fun formatFileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "${bytes / (1024 * 1024)} MB"
}

@Composable
private fun TotpAuthenticatorCard(
    totpSecret: String,
    onCopyCode: (String) -> Unit
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(totpSecret) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val totp = remember(totpSecret, nowMs) {
        TotpGenerator.generate(totpSecret, nowMs)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.PhonelinkLock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "2FA Doğrulama Kodu",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "TOTP",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (totp == null) {
                Text(
                    text = "2FA anahtarı geçersiz. Kaydı düzenleyerek Base32 anahtarını kontrol edin.",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.error)
                )
            } else {
                val timerColor = if (totp.remainingSeconds <= 5) StrengthVeryWeak else MaterialTheme.colorScheme.primary

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = totp.formattedCode,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = timerColor
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(42.dp)) {
                        CircularProgressIndicator(
                            progress = { totp.progress },
                            modifier = Modifier.size(40.dp),
                            color = timerColor,
                            trackColor = timerColor.copy(alpha = 0.18f),
                            strokeWidth = 3.5.dp
                        )
                        Text(
                            text = "${totp.remainingSeconds}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = timerColor
                            )
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    FilledTonalIconButton(onClick = { onCopyCode(totp.code) }) {
                        Icon(Icons.Filled.ContentCopy, "2FA Kodunu Kopyala")
                    }
                }
            }
        }
    }
}

@Composable
private fun RecoveryCodesCard(
    recoveryCodes: String,
    onCopyAll: () -> Unit
) {
    var revealed by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Yedek Kurtarma Kodları",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Row {
                    IconButton(onClick = { revealed = !revealed }) {
                        Icon(
                            if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (revealed) "Gizle" else "Göster"
                        )
                    }
                    IconButton(onClick = onCopyAll) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Tümünü Kopyala")
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = if (revealed) recoveryCodes else "••••-••••  ••••-••••\nGörmek için göz ikonuna dokunun",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (revealed) FontFamily.Monospace else FontFamily.Default,
                    color = if (revealed) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
