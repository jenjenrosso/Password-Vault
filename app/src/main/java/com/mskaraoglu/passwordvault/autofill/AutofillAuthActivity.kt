package com.mskaraoglu.passwordvault.autofill

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.autofill.Dataset
import android.view.WindowManager
import android.view.autofill.AutofillId
import android.view.autofill.AutofillManager
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.mskaraoglu.passwordvault.R
import com.mskaraoglu.passwordvault.domain.model.Platform
import com.mskaraoglu.passwordvault.domain.repository.PlatformRepository
import com.mskaraoglu.passwordvault.domain.repository.RecentAccessRepository
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.security.VaultSettings
import com.mskaraoglu.passwordvault.ui.components.PlatformLogo
import com.mskaraoglu.passwordvault.ui.screens.auth.AuthScreen
import com.mskaraoglu.passwordvault.ui.theme.PasswordVaultTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Otomatik Doldurma Kimlik Doğrulama ve Seçici Ekranı.
 *
 * Kullanıcı başka bir uygulamada Password Vault önerisine dokunduğunda açılır:
 * 1. Biyometrik veya 6 haneli Ana PIN doğrulaması ister.
 * 2. Doğrulama başarılı olunca tek kayıt seçiliyse doğrudan şifreyi çözer ve doldurur;
 *    "Kasadan Seç…" seçildiyse aranabilir hızlı liste sunar.
 */
@AndroidEntryPoint
class AutofillAuthActivity : FragmentActivity() {

    companion object {
        const val EXTRA_PLATFORM_ID = "extra_platform_id"
        const val EXTRA_USERNAME_ID = "extra_username_id"
        const val EXTRA_PASSWORD_ID = "extra_password_id"
        const val EXTRA_SEARCH_HINT = "extra_search_hint"
        const val PICK_FROM_VAULT_ID = -1L
    }

    @Inject
    lateinit var platformRepository: PlatformRepository

    @Inject
    lateinit var recentAccessRepository: RecentAccessRepository

    @Inject
    lateinit var vaultPreferences: VaultPreferences

    private var usernameId: AutofillId? = null
    private var passwordId: AutofillId? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Otomatik doldurma doğrulamasında ekran görüntüsünü her zaman engelle
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        val targetPlatformId = intent.getLongExtra(EXTRA_PLATFORM_ID, PICK_FROM_VAULT_ID)
        val initialSearch = intent.getStringExtra(EXTRA_SEARCH_HINT).orEmpty()
        usernameId = readParcelableExtra(EXTRA_USERNAME_ID)
        passwordId = readParcelableExtra(EXTRA_PASSWORD_ID)

        setContent {
            val settings by vaultPreferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = VaultSettings()
            )
            var isUnlocked by remember { mutableStateOf(false) }
            var allPlatforms by remember { mutableStateOf<List<Platform>>(emptyList()) }
            var isLoadingList by remember { mutableStateOf(false) }

            LaunchedEffect(isUnlocked) {
                if (isUnlocked) {
                    if (targetPlatformId > 0L) {
                        val platform = platformRepository.getPlatformByIdOnce(targetPlatformId)
                        if (platform != null) {
                            deliverPlatformAndFinish(platform)
                        } else {
                            setResult(Activity.RESULT_CANCELED)
                            finish()
                        }
                    } else {
                        isLoadingList = true
                        allPlatforms = platformRepository.getAllPlatforms().first()
                        isLoadingList = false
                    }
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
                    if (!isUnlocked) {
                        AuthScreen(
                            onAuthSuccess = { isUnlocked = true }
                        )
                    } else if (targetPlatformId <= 0L) {
                        AutofillVaultPicker(
                            platforms = allPlatforms,
                            isLoading = isLoadingList,
                            initialQuery = initialSearch,
                            onSelect = { selected -> deliverPlatformAndFinish(selected) },
                            onCancel = {
                                setResult(Activity.RESULT_CANCELED)
                                finish()
                            }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun deliverPlatformAndFinish(platform: Platform) {
        lifecycleScope.launch {
            runCatching { recentAccessRepository.recordAccess(platform.id) }

            val presentation = RemoteViews(packageName, R.layout.autofill_item).apply {
                setTextViewText(R.id.autofill_title, platform.platformName)
                setTextViewText(R.id.autofill_subtitle, platform.username.ifBlank { platform.email })
            }

            val datasetBuilder = Dataset.Builder(presentation)
            val loginText = platform.username.ifBlank { platform.email }

            usernameId?.let { id ->
                if (loginText.isNotBlank()) {
                    datasetBuilder.setValue(id, AutofillValue.forText(loginText))
                }
            }
            passwordId?.let { id ->
                if (platform.currentPassword.isNotBlank()) {
                    datasetBuilder.setValue(id, AutofillValue.forText(platform.currentPassword))
                }
            }

            val replyIntent = Intent().apply {
                putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, datasetBuilder.build())
            }
            setResult(Activity.RESULT_OK, replyIntent)
            finish()
        }
    }

    @Suppress("DEPRECATION")
    private fun readParcelableExtra(key: String): AutofillId? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(key, AutofillId::class.java)
        } else {
            intent.getParcelableExtra(key)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutofillVaultPicker(
    platforms: List<Platform>,
    isLoading: Boolean,
    initialQuery: String,
    onSelect: (Platform) -> Unit,
    onCancel: () -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    val filtered = remember(platforms, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) platforms
        else platforms.filter {
            it.platformName.lowercase().contains(q) ||
                it.username.lowercase().contains(q) ||
                it.email.lowercase().contains(q) ||
                it.website.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Doldurulacak Kaydı Seçin",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Filled.Close, "İptal")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Platform veya kullanıcı adı ara…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Eşleşen kayıt bulunamadı",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(filtered, key = { it.id }) { platform ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(platform) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlatformLogo(platform = platform, modifier = Modifier.size(42.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = platform.platformName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = platform.username.ifBlank { platform.email }
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
