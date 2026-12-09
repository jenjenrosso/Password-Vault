package com.mskaraoglu.passwordvault.ui.screens.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.domain.model.Statistics
import com.mskaraoglu.passwordvault.domain.repository.*
import com.mskaraoglu.passwordvault.domain.usecase.GetStatisticsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StatisticsUiState(
    val statistics: Statistics? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val getStatisticsUseCase: GetStatisticsUseCase,
    private val platformRepository: PlatformRepository,
    private val passwordHistoryRepository: PasswordHistoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    init {
        loadStatistics()
    }

    private fun loadStatistics() {
        viewModelScope.launch {
            // Gerçek zamanlı istatistikler için flow combine
            combine(
                platformRepository.getTotalCount(),
                platformRepository.getFavoritesCount(),
                passwordHistoryRepository.getTotalPasswordCount(),
                passwordHistoryRepository.getTotalOldPasswordCount()
            ) { total, favorites, passwords, oldPasswords ->
                // getStatistics çağırarak detaylı istatistikleri al
                val stats = getStatisticsUseCase()
                stats.getOrNull()?.copy(
                    totalPlatforms = total,
                    favoritesCount = favorites,
                    totalPasswords = passwords,
                    totalOldPasswords = oldPasswords
                )
            }.catch { e ->
                _uiState.update { it.copy(error = e.message, isLoading = false) }
            }.collect { stats ->
                _uiState.update { it.copy(statistics = stats, isLoading = false) }
            }
        }
    }
}
