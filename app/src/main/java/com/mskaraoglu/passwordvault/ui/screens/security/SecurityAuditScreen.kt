package com.mskaraoglu.passwordvault.ui.screens.security

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.domain.model.*
import com.mskaraoglu.passwordvault.domain.usecase.GetSecurityAuditUseCase
import com.mskaraoglu.passwordvault.ui.components.PlatformLogo
import com.mskaraoglu.passwordvault.ui.theme.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SecurityAuditUiState(
    val auditResult: SecurityAuditResult? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class SecurityAuditViewModel @Inject constructor(
    private val getSecurityAuditUseCase: GetSecurityAuditUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SecurityAuditUiState())
    val uiState: StateFlow<SecurityAuditUiState> = _uiState.asStateFlow()

    init {
        loadAudit()
    }

    fun loadAudit() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            getSecurityAuditUseCase()
                .onSuccess { result -> _uiState.update { it.copy(auditResult = result, isLoading = false) } }
                .onFailure { e -> _uiState.update { it.copy(error = e.message, isLoading = false) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityAuditScreen(
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToTrustCenter: () -> Unit,
    viewModel: SecurityAuditViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadAudit()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Güvenlik Denetimi",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.loadAudit() }) {
                        Icon(Icons.Filled.Refresh, "Yeniden Tara")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val audit = uiState.auditResult ?: return@Scaffold

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SecurityScoreCard(score = audit.totalScore)
            }

            // Hızlı Kısayollar: Güven Merkezi + İstatistikler
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickHubCard(
                        icon = Icons.Filled.VerifiedUser,
                        title = "Güven Merkezi",
                        subtitle = "İzin & şifreleme kanıtı",
                        onClick = onNavigateToTrustCenter,
                        modifier = Modifier.weight(1f)
                    )
                    QuickHubCard(
                        icon = Icons.Filled.BarChart,
                        title = "İstatistikler",
                        subtitle = "Kategori & dağılımlar",
                        onClick = onNavigateToStatistics,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Tekrarlanan şifreler
            if (audit.reusedPasswords.isNotEmpty()) {
                item {
                    AuditSectionHeader(
                        icon = Icons.Filled.Warning,
                        tint = StrengthWeak,
                        title = "Tekrarlanan Şifreler (${audit.reusedPasswords.size})"
                    )
                }
                items(audit.reusedPasswords) { group ->
                    ReusedPasswordCard(
                        group = group,
                        onPlatformClick = onNavigateToDetail
                    )
                }
            }

            // Zayıf şifreler
            if (audit.weakPasswords.isNotEmpty()) {
                item {
                    AuditSectionHeader(
                        icon = Icons.Filled.LockOpen,
                        tint = StrengthVeryWeak,
                        title = "Zayıf Şifreler (${audit.weakPasswords.size})"
                    )
                }
                items(audit.weakPasswords) { entry ->
                    WeakPasswordCard(
                        entry = entry,
                        onPlatformClick = onNavigateToDetail
                    )
                }
            }

            if (audit.reusedPasswords.isEmpty() && audit.weakPasswords.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = StrengthStrong.copy(alpha = 0.12f)),
                        border = BorderStroke(1.dp, StrengthStrong.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Shield, null, tint = StrengthStrong, modifier = Modifier.size(46.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Tüm Şifreleriniz Güvende",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = StrengthStrong
                                )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tekrarlanan veya zayıf şifre tespit edilmedi.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickHubCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun AuditSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    title: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
private fun SecurityScoreCard(score: Int) {
    val color = when {
        score >= 80 -> StrengthStrong
        score >= 60 -> StrengthMedium
        score >= 40 -> StrengthWeak
        else -> StrengthVeryWeak
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { score / 100f },
                    modifier = Modifier.size(72.dp),
                    color = color,
                    trackColor = color.copy(alpha = 0.2f),
                    strokeWidth = 6.dp
                )
                Text(
                    text = "$score",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        color = color
                    )
                )
            }
            Spacer(Modifier.width(20.dp))
            Column {
                Text(
                    "Kasa Güvenlik Skoru",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        score >= 80 -> "Harika! Şifre hijyeniniz çok iyi durumda."
                        score >= 60 -> "İyi, birkaç şifreyi güçlendirerek 100 puana ulaşabilirsiniz."
                        score >= 40 -> "Orta seviye — zayıf veya tekrarlanan şifreleri güncelleyin."
                        else -> "Yüksek risk — tekrarlanan ve zayıf şifreleri hemen değiştirin."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@Composable
private fun ReusedPasswordCard(group: ReusedPasswordGroup, onPlatformClick: (Long) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = StrengthWeak.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, StrengthWeak.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, null, tint = StrengthWeak, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "${group.usageCount} platformda aynı şifre kullanılıyor",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = StrengthWeak
                    )
                )
            }
            Spacer(Modifier.height(8.dp))
            group.platforms.forEach { platform ->
                ListItem(
                    headlineContent = { Text(platform.platformName, fontWeight = FontWeight.Medium) },
                    leadingContent = { PlatformLogo(platform = platform, modifier = Modifier.size(36.dp)) },
                    trailingContent = { Icon(Icons.Filled.ChevronRight, null) },
                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onPlatformClick(platform.id) }
                )
            }
        }
    }
}

@Composable
private fun WeakPasswordCard(entry: WeakPasswordEntry, onPlatformClick: (Long) -> Unit) {
    val platform = entry.platform
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        ListItem(
            headlineContent = { Text(platform.platformName, fontWeight = FontWeight.SemiBold) },
            supportingContent = { Text("${entry.strength.label} (${entry.score}/100)") },
            leadingContent = { PlatformLogo(platform = platform, modifier = Modifier.size(40.dp)) },
            trailingContent = { Icon(Icons.Filled.ChevronRight, null) },
            modifier = Modifier.clickable { onPlatformClick(platform.id) }
        )
    }
}
