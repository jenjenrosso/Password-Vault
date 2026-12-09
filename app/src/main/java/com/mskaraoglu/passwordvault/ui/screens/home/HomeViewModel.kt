package com.mskaraoglu.passwordvault.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.domain.model.*
import com.mskaraoglu.passwordvault.domain.usecase.*
import com.mskaraoglu.passwordvault.security.SecureClipboardManager
import com.mskaraoglu.passwordvault.security.VaultPreferences
import com.mskaraoglu.passwordvault.widget.FavoritesWidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val platforms: List<Platform> = emptyList(),
    val recentAccess: List<RecentAccess> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val searchFilter: SearchFilter = SearchFilter(),
    val categories: List<Category> = emptyList(),
    val showFilterSheet: Boolean = false,
    val showSortSheet: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val getAllPlatformsUseCase: GetAllPlatformsUseCase,
    private val getRecentAccessUseCase: GetRecentAccessUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val deletePlatformUseCase: DeletePlatformUseCase,
    private val getCategoriesUseCase: GetCategoriesUseCase,
    private val secureClipboard: SecureClipboardManager,
    private val vaultPreferences: VaultPreferences
) : ViewModel() {

    private val _searchFilter = MutableStateFlow(SearchFilter())
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun loadData() {
        viewModelScope.launch {
            _searchFilter.flatMapLatest { filter ->
                getAllPlatformsUseCase(filter)
            }.catch { e ->
                _uiState.update { it.copy(error = e.message, isLoading = false) }
            }.collect { platforms ->
                _uiState.update { it.copy(platforms = platforms, isLoading = false) }
            }
        }

        viewModelScope.launch {
            getRecentAccessUseCase().collect { recent ->
                _uiState.update { it.copy(recentAccess = recent) }
            }
        }

        viewModelScope.launch {
            getCategoriesUseCase().collect { categories ->
                _uiState.update { it.copy(categories = categories) }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchFilter.update { it.copy(query = query) }
        _uiState.update { it.copy(searchFilter = _searchFilter.value) }
    }

    fun onCategoryFilterChanged(categoryId: Long?) {
        _searchFilter.update { it.copy(categoryId = categoryId) }
        _uiState.update { it.copy(searchFilter = _searchFilter.value) }
    }

    fun onFavoritesFilterToggled() {
        _searchFilter.update { it.copy(showOnlyFavorites = !it.showOnlyFavorites) }
        _uiState.update { it.copy(searchFilter = _searchFilter.value) }
    }

    fun onSortOrderChanged(sortOrder: SortOrder) {
        _searchFilter.update { it.copy(sortOrder = sortOrder) }
        _uiState.update { it.copy(searchFilter = _searchFilter.value, showSortSheet = false) }
    }

    fun quickCopyPassword(platform: Platform) {
        if (platform.currentPassword.isBlank()) return
        viewModelScope.launch {
            val seconds = vaultPreferences.getSettingsOnce().clipboardClearSeconds
            secureClipboard.copyPassword(
                password = platform.currentPassword,
                clearAfterMs = seconds * 1000L,
                label = "${platform.platformName} şifresi"
            )
        }
    }

    fun quickCopyUsername(platform: Platform) {
        val text = platform.username.ifBlank { platform.email }
        if (text.isBlank()) return
        viewModelScope.launch {
            val seconds = vaultPreferences.getSettingsOnce().clipboardClearSeconds
            secureClipboard.copyPassword(
                password = text,
                clearAfterMs = seconds * 1000L,
                label = "${platform.platformName} kullanıcı adı"
            )
        }
    }

    fun toggleFavorite(platformId: Long, currentState: Boolean) {
        viewModelScope.launch {
            toggleFavoriteUseCase(platformId, !currentState)
            FavoritesWidgetUpdater.refresh(context)
        }
    }

    fun deletePlatform(platformId: Long) {
        viewModelScope.launch {
            deletePlatformUseCase(platformId)
            FavoritesWidgetUpdater.refresh(context)
        }
    }

    fun showFilterSheet(show: Boolean) {
        _uiState.update { it.copy(showFilterSheet = show) }
    }

    fun showSortSheet(show: Boolean) {
        _uiState.update { it.copy(showSortSheet = show) }
    }

    fun clearFilter() {
        _searchFilter.update { SearchFilter() }
        _uiState.update { it.copy(searchFilter = SearchFilter()) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }
}
