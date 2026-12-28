package com.gbetton.ramonage.feature.callback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The callback requests.
 *
 * @param requests the last ones loaded; null until loaded.
 * @param loading whether a load runs: the first one, or a refresh while [requests] stay shown.
 * @param error why the last load failed, null when it succeeded.
 */
data class CallbackRequestsUiState(
    val requests: CallbackRequests? = null,
    val loading: Boolean = false,
    val error: ApiError? = null,
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired
}

/** Loads the callback requests from the back end, each time they are shown or pulled down. */
class CallbackRequestsViewModel(private val repository: CallbackRequestsRepository) : ViewModel() {
    private val state = MutableStateFlow(CallbackRequestsUiState())
    val uiState: StateFlow<CallbackRequestsUiState> = state.asStateFlow()
    private var job: Job? = null

    /** Loads the requests again, unless a load already runs; what is shown stays until it ends. */
    fun refresh() {
        if (job?.isActive == true) return
        state.update { it.copy(loading = true) }
        job =
            viewModelScope.launch {
                val result = repository.requests()
                state.update {
                    when (result) {
                        is ApiResult.Success -> CallbackRequestsUiState(result.value)
                        is ApiResult.Failure -> it.copy(loading = false, error = result.error)
                    }
                }
            }
    }

    /** Forgets the requests, at sign-out: the next administrator must not see them. */
    fun clear() {
        job?.cancel()
        state.value = CallbackRequestsUiState()
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    CallbackRequestsViewModel(container.callbackRequestsRepository)
                }
            }
    }
}
