package com.mskaraoglu.passwordvault.ui.screens.addentry

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.mskaraoglu.passwordvault.data.mapper.PasswordStrengthCalculatorMapper
import com.mskaraoglu.passwordvault.domain.model.*
import com.mskaraoglu.passwordvault.ui.components.*
import com.mskaraoglu.passwordvault.utils.PasswordCriteria
import com.mskaraoglu.passwordvault.utils.PasswordStrengthCalculator
import com.mskaraoglu.passwordvault.utils.VaultFileStorage
import java.io.File
import java.security.SecureRandom

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditEntryScreen(
    platformId: Long?,
    onNavigateBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: AddEditViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    var showPasswordGenerator by remember { mutableStateOf(false) }
    var showLogoPicker by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var pendingCameraPath by remember { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.onLogoFromGallery(it) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCameraPath
        pendingCameraPath = null
        if (success && path != null) {
            viewModel.onLogoFromCamera(path)
        }
    }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditMode) "Kaydı Düzenle" else "Yeni Kayıt",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Filled.Close, "Kapat")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.save() },
                        enabled = !uiState.isLoading
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text(
                                text = "Kaydet",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Logo Seçici Kartı
            LogoPreviewCard(
                platformName = uiState.platformName,
                logoPath = uiState.logoPath,
                iconName = uiState.iconName,
                onPickLogo = { showLogoPicker = true }
            )

            // Platform Bilgileri
            FormSection(title = "Platform Bilgileri") {
                VaultTextField(
                    value = uiState.platformName,
                    onValueChange = viewModel::onPlatformNameChanged,
                    label = "Platform Adı *",
                    leadingIcon = Icons.Filled.Business,
                    error = uiState.platformNameError,
                    modifier = Modifier.fillMaxWidth()
                )

                VaultTextField(
                    value = uiState.username,
                    onValueChange = viewModel::onUsernameChanged,
                    label = "Kullanıcı Adı",
                    leadingIcon = Icons.Filled.Person,
                    modifier = Modifier.fillMaxWidth()
                )

                VaultTextField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChanged,
                    label = "Mail Adresi",
                    leadingIcon = Icons.Filled.Email,
                    keyboardType = KeyboardType.Email,
                    modifier = Modifier.fillMaxWidth()
                )

                VaultTextField(
                    value = uiState.website,
                    onValueChange = viewModel::onWebsiteChanged,
                    label = "Website",
                    leadingIcon = Icons.Filled.Language,
                    keyboardType = KeyboardType.Uri,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Kategori
            FormSection(
                title = "Kategori",
                trailingAction = {
                    TextButton(
                        onClick = { showNewCategoryDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Yeni", style = MaterialTheme.typography.labelMedium)
                    }
                }
            ) {
                CategorySelector(
                    categories = uiState.categories,
                    selectedCategoryId = uiState.selectedCategoryId,
                    onCategorySelected = viewModel::onCategoryChanged
                )
            }

            // İlk Şifre
            if (!uiState.isEditMode) {
                FormSection(title = "İlk Şifre") {
                    PasswordField(
                        password = uiState.password,
                        onPasswordChanged = viewModel::onPasswordChanged,
                        strength = uiState.passwordStrength,
                        error = uiState.passwordError,
                        onGenerateClick = { showPasswordGenerator = true }
                    )
                }
            }

            // 2FA (TOTP) & Kurtarma Kodları
            FormSection(title = "2FA (Authenticator) & Kurtarma Kodları") {
                OutlinedTextField(
                    value = uiState.totpSecret,
                    onValueChange = viewModel::onTotpSecretChanged,
                    label = { Text("2FA Gizli Anahtar veya otpauth:// URI") },
                    placeholder = { Text("Örn: JBSWY3DPEHPK3PXP") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.PhonelinkLock,
                            null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        )
                    },
                    isError = uiState.totpError != null,
                    supportingText = {
                        when {
                            uiState.totpError != null -> Text(
                                uiState.totpError!!,
                                color = MaterialTheme.colorScheme.error
                            )
                            uiState.totpPreviewCode != null -> Text(
                                "Doğrulandı • Anlık Kod: ${uiState.totpPreviewCode}",
                                color = com.mskaraoglu.passwordvault.ui.theme.StrengthStrong,
                                fontFamily = FontFamily.Monospace
                            )
                            else -> Text("İsteğe bağlı — 30 saniyelik 6 haneli 2FA kodu üretir")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = uiState.recoveryCodes,
                    onValueChange = viewModel::onRecoveryCodesChanged,
                    label = { Text("Yedek Kurtarma Kodları (isteğe bağlı)") },
                    placeholder = { Text("Her satıra bir kurtarma kodu…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 84.dp),
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            // Notlar
            FormSection(title = "Notlar") {
                OutlinedTextField(
                    value = uiState.notes,
                    onValueChange = viewModel::onNotesChanged,
                    label = { Text("Ek bilgiler, müşteri no veya notlar…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp),
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = { viewModel.save() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                enabled = !uiState.isLoading
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Filled.Save, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (uiState.isEditMode) "Değişiklikleri Kaydet" else "Kayıt Oluştur",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    if (showPasswordGenerator) {
        PasswordGeneratorDialog(
            onGenerate = viewModel::generateSecurePassword,
            onDismiss = { showPasswordGenerator = false },
            onPasswordSelected = { generated ->
                viewModel.onPasswordChanged(generated)
                showPasswordGenerator = false
            }
        )
    }

    if (showLogoPicker) {
        LogoPickerDialog(
            selectedIconName = uiState.iconName,
            onDismiss = { showLogoPicker = false },
            onGalleryClick = {
                showLogoPicker = false
                galleryLauncher.launch("image/*")
            },
            onCameraClick = {
                showLogoPicker = false
                val (file, uri) = VaultFileStorage.createCameraImageFile(context, isLogo = true)
                pendingCameraPath = file.absolutePath
                cameraLauncher.launch(uri)
            },
            onIconSelected = { iconKey ->
                viewModel.onIconSelected(iconKey)
                showLogoPicker = false
            }
        )
    }

    if (showNewCategoryDialog) {
        CreateCategoryDialog(
            onDismiss = { showNewCategoryDialog = false },
            onConfirm = { name, colorHex ->
                viewModel.createCustomCategory(name, colorHex)
                showNewCategoryDialog = false
            }
        )
    }
}

@Composable
private fun LogoPreviewCard(
    platformName: String,
    logoPath: String?,
    iconName: String,
    onPickLogo: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPickLogo),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                if (logoPath != null) {
                    AsyncImage(
                        model = File(logoPath),
                        contentDescription = platformName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val vector = VaultIconCatalog.resolveIcon(iconName) ?: Icons.Filled.Lock
                    Icon(
                        imageVector = vector,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Platform Logosu",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "Galeriden seç, kamerayla çek veya ikon belirle",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                )
            }
            Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun LogoPickerDialog(
    selectedIconName: String,
    onDismiss: () -> Unit,
    onGalleryClick: () -> Unit,
    onCameraClick: () -> Unit,
    onIconSelected: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Logo Seç") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onGalleryClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Galeri")
                    }
                    OutlinedButton(
                        onClick = onCameraClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.PhotoCamera, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kamera")
                    }
                }

                HorizontalDivider()

                Text(
                    "Veya Dahili İkon Seçin",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                )

                VaultIconCatalog.options.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { option ->
                            val isSelected = selectedIconName == option.key
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onIconSelected(option.key) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = option.icon,
                                        contentDescription = option.label,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}

@Composable
private fun CreateCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    val palette = listOf("#0EA5A4", "#2563EB", "#16A34A", "#D97706", "#DC2626", "#7C3AED", "#DB2777")
    var selectedColor by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Kategori Oluştur") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Kategori Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val color = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selectedColor == hex) 3.dp else 0.dp,
                                    color = if (selectedColor == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, selectedColor) },
                enabled = name.isNotBlank()
            ) { Text("Oluştur") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

@Composable
private fun FormSection(
    title: String,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
                trailingAction?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun VaultTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = {
            Icon(leadingIcon, null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f))
        },
        isError = error != null,
        supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun PasswordField(
    password: String,
    onPasswordChanged: (String) -> Unit,
    strength: PasswordStrength,
    error: String?,
    onGenerateClick: () -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChanged,
            label = { Text("Şifre *") },
            leadingIcon = {
                Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f))
            },
            trailingIcon = {
                Row {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Göster/Gizle")
                    }
                    IconButton(onClick = onGenerateClick) {
                        Icon(Icons.Filled.AutoAwesome, "Şifre Üret", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            isError = error != null,
            supportingText = error?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(12.dp)
        )

        if (password.isNotBlank()) {
            StrengthIndicator(strength = strength)
            PasswordCriteriaHints(criteria = PasswordStrengthCalculator.getPasswordCriteria(password))
        }
    }
}

@Composable
private fun PasswordCriteriaHints(criteria: PasswordCriteria) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CriteriaChip("8+ kar.", criteria.hasMinLength)
        CriteriaChip("A-Z", criteria.hasUppercase)
        CriteriaChip("a-z", criteria.hasLowercase)
        CriteriaChip("0-9", criteria.hasDigit)
        CriteriaChip("!@#", criteria.hasSpecialChar)
    }
}

@Composable
private fun CriteriaChip(label: String, met: Boolean) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (met) com.mskaraoglu.passwordvault.ui.theme.StrengthStrong.copy(alpha = 0.15f)
        else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (met) com.mskaraoglu.passwordvault.ui.theme.StrengthStrong
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun CategorySelector(
    categories: List<Category>,
    selectedCategoryId: Long,
    onCategorySelected: (Long) -> Unit
) {
    categories.chunked(3).forEach { rowCats ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            rowCats.forEach { category ->
                FilterChip(
                    selected = selectedCategoryId == category.id,
                    onClick = { onCategorySelected(category.id) },
                    label = {
                        Text(
                            category.name,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            repeat(3 - rowCats.size) {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun PasswordGeneratorDialog(
    onGenerate: (Int, Boolean, Boolean, Boolean, Boolean, Boolean) -> String = ::fallbackSecureGenerate,
    onDismiss: () -> Unit,
    onPasswordSelected: (String) -> Unit
) {
    var length by remember { mutableIntStateOf(16) }
    var useUppercase by remember { mutableStateOf(true) }
    var useLowercase by remember { mutableStateOf(true) }
    var useNumbers by remember { mutableStateOf(true) }
    var useSpecial by remember { mutableStateOf(true) }
    var excludeAmbiguous by remember { mutableStateOf(false) }
    var generatedPassword by remember { mutableStateOf("") }

    fun regenerate() {
        generatedPassword = onGenerate(length, useUppercase, useLowercase, useNumbers, useSpecial, excludeAmbiguous)
    }

    LaunchedEffect(length, useUppercase, useLowercase, useNumbers, useSpecial, excludeAmbiguous) {
        regenerate()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Güvenli Şifre Üretici") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Uzunluk: $length karakter", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = length.toFloat(),
                    onValueChange = { length = it.toInt() },
                    valueRange = 8f..32f,
                    steps = 23
                )

                listOf(
                    "Büyük Harfler (A-Z)" to Pair(useUppercase) { v: Boolean -> useUppercase = v },
                    "Küçük Harfler (a-z)" to Pair(useLowercase) { v: Boolean -> useLowercase = v },
                    "Rakamlar (0-9)" to Pair(useNumbers) { v: Boolean -> useNumbers = v },
                    "Özel Karakterler (!@#)" to Pair(useSpecial) { v: Boolean -> useSpecial = v },
                    "Benzerleri Hariç Tut (0,O,l,1)" to Pair(excludeAmbiguous) { v: Boolean -> excludeAmbiguous = v }
                ).forEach { (label, pair) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.bodySmall)
                        Switch(checked = pair.first, onCheckedChange = pair.second)
                    }
                }

                if (generatedPassword.isNotBlank()) {
                    HorizontalDivider()
                    OutlinedTextField(
                        value = generatedPassword,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Üretilen Şifre") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            IconButton(onClick = { regenerate() }) {
                                Icon(Icons.Filled.Refresh, "Yenile")
                            }
                        }
                    )
                    val score = PasswordStrengthCalculator.calculateScore(generatedPassword)
                    StrengthIndicator(strength = PasswordStrengthCalculatorMapper.fromScore(score))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (generatedPassword.isNotBlank()) onPasswordSelected(generatedPassword) },
                enabled = generatedPassword.isNotBlank()
            ) { Text("Kullan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}

private fun fallbackSecureGenerate(
    length: Int,
    useUppercase: Boolean,
    useLowercase: Boolean,
    useNumbers: Boolean,
    useSpecial: Boolean,
    excludeAmbiguous: Boolean
): String {
    val random = SecureRandom()
    val pools = buildList {
        if (useUppercase) add(if (excludeAmbiguous) "ABCDEFGHJKLMNPQRSTUVWXYZ" else "ABCDEFGHIJKLMNOPQRSTUVWXYZ")
        if (useLowercase) add(if (excludeAmbiguous) "abcdefghijkmnopqrstuvwxyz" else "abcdefghijklmnopqrstuvwxyz")
        if (useNumbers) add(if (excludeAmbiguous) "23456789" else "0123456789")
        if (useSpecial) add("!@#\$%^&*()_+-=[]{}|;:,.<>?")
    }
    if (pools.isEmpty()) return ""
    val safeLen = length.coerceAtLeast(pools.size)
    val all = pools.joinToString("")
    val chars = CharArray(safeLen)
    pools.forEachIndexed { idx, pool -> chars[idx] = pool[random.nextInt(pool.length)] }
    for (i in pools.size until safeLen) chars[i] = all[random.nextInt(all.length)]
    for (i in chars.lastIndex downTo 1) {
        val j = random.nextInt(i + 1)
        val t = chars[i]; chars[i] = chars[j]; chars[j] = t
    }
    return String(chars)
}
