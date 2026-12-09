package com.mskaraoglu.passwordvault.ui.screens.passwordgenerator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.data.mapper.PasswordStrengthCalculatorMapper
import com.mskaraoglu.passwordvault.domain.model.PasswordStrength
import com.mskaraoglu.passwordvault.security.CryptoManager
import com.mskaraoglu.passwordvault.security.SecureClipboardManager
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.ui.components.StrengthIndicator
import com.mskaraoglu.passwordvault.utils.PasswordStrengthCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GeneratorUiState(
    val password: String = "",
    val length: Int = 18,
    val useUppercase: Boolean = true,
    val useLowercase: Boolean = true,
    val useNumbers: Boolean = true,
    val useSpecial: Boolean = true,
    val excludeAmbiguous: Boolean = false,
    val strengthScore: Int = 100,
    val strength: PasswordStrength = PasswordStrength.VERY_STRONG
)

@HiltViewModel
class PasswordGeneratorViewModel @Inject constructor(
    private val cryptoManager: CryptoManager,
    private val secureClipboard: SecureClipboardManager,
    private val vaultPreferences: VaultPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratorUiState())
    val uiState: StateFlow<GeneratorUiState> = _uiState.asStateFlow()

    init {
        regenerate()
    }

    fun updateLength(length: Int) {
        _uiState.update { it.copy(length = length) }
        regenerate()
    }

    fun toggleUppercase(enabled: Boolean) {
        if (!enabled && activePoolCount() <= 1) return
        _uiState.update { it.copy(useUppercase = enabled) }
        regenerate()
    }

    fun toggleLowercase(enabled: Boolean) {
        if (!enabled && activePoolCount() <= 1) return
        _uiState.update { it.copy(useLowercase = enabled) }
        regenerate()
    }

    fun toggleNumbers(enabled: Boolean) {
        if (!enabled && activePoolCount() <= 1) return
        _uiState.update { it.copy(useNumbers = enabled) }
        regenerate()
    }

    fun toggleSpecial(enabled: Boolean) {
        if (!enabled && activePoolCount() <= 1) return
        _uiState.update { it.copy(useSpecial = enabled) }
        regenerate()
    }

    fun toggleExcludeAmbiguous(enabled: Boolean) {
        _uiState.update { it.copy(excludeAmbiguous = enabled) }
        regenerate()
    }

    fun regenerate() {
        val s = _uiState.value
        val generated = cryptoManager.generateSecurePassword(
            length = s.length,
            useUppercase = s.useUppercase,
            useLowercase = s.useLowercase,
            useNumbers = s.useNumbers,
            useSpecial = s.useSpecial,
            excludeAmbiguous = s.excludeAmbiguous
        )
        val score = PasswordStrengthCalculator.calculateScore(generated)
        _uiState.update {
            it.copy(
                password = generated,
                strengthScore = score,
                strength = PasswordStrengthCalculatorMapper.fromScore(score)
            )
        }
    }

    fun copyPassword() {
        val pw = _uiState.value.password
        if (pw.isBlank()) return
        viewModelScope.launch {
            val seconds = vaultPreferences.getSettingsOnce().clipboardClearSeconds
            secureClipboard.copyPassword(
                password = pw,
                clearAfterMs = seconds * 1000L,
                label = "Üretilen şifre"
            )
        }
    }

    private fun activePoolCount(): Int {
        val s = _uiState.value
        return listOf(s.useUppercase, s.useLowercase, s.useNumbers, s.useSpecial).count { it }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordGeneratorScreen(
    viewModel: PasswordGeneratorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Şifre Üretici",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            "Kriptografik SecureRandom motoru",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Üretilen Parola Kartı
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = uiState.password,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )

                    StrengthIndicator(strength = uiState.strength)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.copyPassword() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Kopyala", fontWeight = FontWeight.SemiBold)
                        }
                        FilledTonalButton(
                            onClick = { viewModel.regenerate() },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Yenile")
                            Spacer(Modifier.width(6.dp))
                            Text("Yenile")
                        }
                    }
                }
            }

            // Ayarlar Kartı
            Card(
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
                            "Uzunluk",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${uiState.length} karakter",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Slider(
                        value = uiState.length.toFloat(),
                        onValueChange = { viewModel.updateLength(it.toInt()) },
                        valueRange = 8f..48f,
                        steps = 39
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    GeneratorToggleRow("Büyük Harfler (A-Z)", uiState.useUppercase, viewModel::toggleUppercase)
                    GeneratorToggleRow("Küçük Harfler (a-z)", uiState.useLowercase, viewModel::toggleLowercase)
                    GeneratorToggleRow("Rakamlar (0-9)", uiState.useNumbers, viewModel::toggleNumbers)
                    GeneratorToggleRow("Özel Karakterler (!@#\$%)", uiState.useSpecial, viewModel::toggleSpecial)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    GeneratorToggleRow(
                        "Benzer Karakterleri Hariç Tut (0, O, l, 1, I)",
                        uiState.excludeAmbiguous,
                        viewModel::toggleExcludeAmbiguous
                    )
                }
            }
        }
    }
}

@Composable
private fun GeneratorToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
