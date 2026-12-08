package com.gbetton.ramonage.feature.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface StatusUiState {
    data object Loading : StatusUiState

    data class Reachable(val version: String) : StatusUiState

    data class Unreachable(val error: ApiError) : StatusUiState
}

/** Asks the back end for its state when created, and again on [retry]. */
class StatusViewModel(private val repository: StatusRepository) : ViewModel() {
    private val state = MutableStateFlow<StatusUiState>(StatusUiState.Loading)
    val uiState: StateFlow<StatusUiState> = state.asStateFlow()

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        state.value = StatusUiState.Loading
        viewModelScope.launch {
            state.value =
                when (val result = repository.backendStatus()) {
                    is ApiResult.Success -> StatusUiState.Reachable(result.value.version)
                    is ApiResult.Failure -> StatusUiState.Unreachable(result.error)
                }
        }
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val application = this[APPLICATION_KEY] as RamonageApplication
                    StatusViewModel(application.container.statusRepository)
                }
            }
    }
}
