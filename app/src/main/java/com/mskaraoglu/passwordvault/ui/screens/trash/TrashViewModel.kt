package com.mskaraoglu.passwordvault.ui.screens.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mskaraoglu.passwordvault.domain.model.Platform
import com.mskaraoglu.passwordvault.domain.usecase.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrashUiState(
    val deletedPlatforms: List<Platform> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val getDeletedPlatformsUseCase: GetDeletedPlatformsUseCase,
    private val restorePlatformUseCase: RestorePlatformUseCase,
    private val permanentlyDeletePlatformUseCase: PermanentlyDeletePlatformUseCase,
    private val emptyTrashUseCase: EmptyTrashUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrashUiState())
    val uiState: StateFlow<TrashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            getDeletedPlatformsUseCase().collect { platforms ->
                _uiState.update { it.copy(deletedPlatforms = platforms, isLoading = false) }
            }
        }
    }

    fun restore(platformId: Long) {
        viewModelScope.launch {
            restorePlatformUseCase(platformId)
        }
    }

    fun permanentlyDelete(platformId: Long) {
        viewModelScope.launch {
            permanentlyDeletePlatformUseCase(platformId)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            emptyTrashUseCase()
        }
    }
}
