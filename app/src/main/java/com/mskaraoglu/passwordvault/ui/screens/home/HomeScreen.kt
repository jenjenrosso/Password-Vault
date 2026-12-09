package com.mskaraoglu.passwordvault.ui.screens.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mskaraoglu.passwordvault.ui.components.*
import com.mskaraoglu.passwordvault.ui.theme.GoldAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToAddEntry: () -> Unit,
    onNavigateToEdit: (Long) -> Unit,
    onNavigateToTrash: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToTrustCenter: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VaultBrandLogo(size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Password Vault",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            Text(
                                text = "${uiState.platforms.size} kayıt • Çevrimdışı",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToTrustCenter) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "Güven Merkezi",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { viewModel.showSortSheet(true) }) {
                        Icon(Icons.Outlined.Sort, contentDescription = "Sırala")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Daha fazla")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Filtrele") },
                                leadingIcon = { Icon(Icons.Outlined.FilterList, null) },
                                onClick = { showMenu = false; viewModel.showFilterSheet(true) }
                            )
                            DropdownMenuItem(
                                text = { Text("İstatistikler") },
                                leadingIcon = { Icon(Icons.Filled.BarChart, null) },
                                onClick = { showMenu = false; onNavigateToStatistics() }
                            )
                            DropdownMenuItem(
                                text = { Text("Çöp Kutusu") },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                                onClick = { showMenu = false; onNavigateToTrash() }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Güven ve Gizlilik Merkezi") },
                                leadingIcon = { Icon(Icons.Filled.VerifiedUser, null) },
                                onClick = { showMenu = false; onNavigateToTrustCenter() }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateToAddEntry,
                icon = { Icon(Icons.Filled.Add, contentDescription = "Yeni Kayıt") },
                text = { Text("Yeni Kayıt", fontWeight = FontWeight.SemiBold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            SearchBar(
                query = uiState.searchFilter.query,
                onQueryChanged = viewModel::onSearchQueryChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            // Yatay Hızlı Kategori Çipleri
            QuickCategoryRow(
                categories = uiState.categories,
                selectedCategoryId = uiState.searchFilter.categoryId,
                showOnlyFavorites = uiState.searchFilter.showOnlyFavorites,
                onSelectAll = viewModel::clearFilter,
                onToggleFavorites = viewModel::onFavoritesFilterToggled,
                onSelectCategory = { catId ->
                    val next = if (uiState.searchFilter.categoryId == catId) null else catId
                    viewModel.onCategoryFilterChanged(next)
                },
                modifier = Modifier.padding(bottom = 6.dp)
            )

            when {
                uiState.isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                uiState.platforms.isEmpty() -> {
                    EmptyVaultState(
                        hasActiveFilter = uiState.searchFilter.query.isNotBlank() ||
                            uiState.searchFilter.categoryId != null ||
                            uiState.searchFilter.showOnlyFavorites,
                        query = uiState.searchFilter.query,
                        onClearFilter = viewModel::clearFilter,
                        onAddEntry = onNavigateToAddEntry
                    )
                }

                else -> {
                    val hasSearchOrFilter = uiState.searchFilter.query.isNotBlank() ||
                        uiState.searchFilter.categoryId != null ||
                        uiState.searchFilter.showOnlyFavorites

                    val favorites = uiState.platforms.filter { it.isFavorite }
                    val nonFavorites = uiState.platforms.filter { !it.isFavorite }

                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 6.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.recentAccess.isNotEmpty() && !hasSearchOrFilter) {
                            item {
                                RecentlyUsedSection(
                                    recentAccess = uiState.recentAccess,
                                    onItemClick = onNavigateToDetail,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }

                        if (favorites.isNotEmpty() && !hasSearchOrFilter) {
                            item {
                                SectionHeader(
                                    title = "Favoriler",
                                    count = favorites.size,
                                    leadingIcon = Icons.Filled.Star,
                                    iconTint = GoldAccent
                                )
                            }
                            items(items = favorites, key = { it.id }) { platform ->
                                PlatformCard(
                                    platform = platform,
                                    onCardClick = { onNavigateToDetail(platform.id) },
                                    onQuickCopyPassword = { viewModel.quickCopyPassword(platform) },
                                    onQuickCopyUsername = { viewModel.quickCopyUsername(platform) },
                                    onFavoriteClick = { viewModel.toggleFavorite(platform.id, platform.isFavorite) },
                                    onEditClick = { onNavigateToEdit(platform.id) },
                                    onDeleteClick = { viewModel.deletePlatform(platform.id) },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(240),
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        fadeOutSpec = tween(200)
                                    )
                                )
                            }

                            if (nonFavorites.isNotEmpty()) {
                                item {
                                    SectionHeader(
                                        title = "Tüm Kayıtlar",
                                        count = nonFavorites.size
                                    )
                                }
                            }
                        }

                        val displayList = if (favorites.isNotEmpty() && !hasSearchOrFilter) nonFavorites else uiState.platforms

                        items(items = displayList, key = { it.id }) { platform ->
                            PlatformCard(
                                platform = platform,
                                onCardClick = { onNavigateToDetail(platform.id) },
                                onQuickCopyPassword = { viewModel.quickCopyPassword(platform) },
                                onQuickCopyUsername = { viewModel.quickCopyUsername(platform) },
                                onFavoriteClick = { viewModel.toggleFavorite(platform.id, platform.isFavorite) },
                                onEditClick = { onNavigateToEdit(platform.id) },
                                onDeleteClick = { viewModel.deletePlatform(platform.id) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(240),
                                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    fadeOutSpec = tween(200)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showFilterSheet) {
        FilterBottomSheet(
            currentFilter = uiState.searchFilter,
            categories = uiState.categories,
            onDismiss = { viewModel.showFilterSheet(false) },
            onCategorySelected = viewModel::onCategoryFilterChanged,
            onFavoritesToggled = viewModel::onFavoritesFilterToggled
        )
    }

    if (uiState.showSortSheet) {
        SortBottomSheet(
            currentSort = uiState.searchFilter.sortOrder,
            onDismiss = { viewModel.showSortSheet(false) },
            onSortSelected = viewModel::onSortOrderChanged
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        )
        Spacer(Modifier.width(8.dp))
        Badge(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
            Text(count.toString())
        }
    }
}

@Composable
private fun EmptyVaultState(
    hasActiveFilter: Boolean,
    query: String,
    onClearFilter: () -> Unit,
    onAddEntry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (hasActiveFilter) Icons.Outlined.SearchOff else Icons.Outlined.Lock,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = when {
                query.isNotBlank() -> "\"$query\" için kayıt bulunamadı"
                hasActiveFilter -> "Bu filtrede kayıt bulunmuyor"
                else -> "Kasanız henüz boş"
            },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasActiveFilter)
                "Filtreyi temizleyerek tüm kayıtlarınızı görebilirsiniz."
            else
                "İlk platform şifrenizi kaydederek geçmişinizi güvenle takip etmeye başlayın.",
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        if (hasActiveFilter) {
            OutlinedButton(onClick = onClearFilter) {
                Text("Filtreleri Temizle")
            }
        } else {
            Button(onClick = onAddEntry) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Yeni Kayıt Oluştur")
            }
        }
    }
}
