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
import kotlinx.coroutines.cancelChildren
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
 * @param handling the ids of the requests being marked as handled; they stay in [requests] until the back end agrees.
 * @param notHandled the ids of those that could not be marked, until the user is told.
 */
data class CallbackRequestsUiState(
    val requests: CallbackRequests? = null,
    val loading: Boolean = false,
    val error: ApiError? = null,
    val handling: Set<String> = emptySet(),
    val notHandled: Set<String> = emptySet(),
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired

    /** The number of requests to handle, or 0 while it is not known: before the first load, or after a failed one. */
    val toHandleCount: Int
        get() = if (error == null) requests?.toHandle?.size ?: 0 else 0
}

/** Loads the callback requests, each time they are shown or pulled down, and marks them as handled. */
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
                        is ApiResult.Success -> it.copy(requests = result.value, loading = false, error = null)
                        is ApiResult.Failure -> it.copy(loading = false, error = result.error)
                    }
                }
            }
    }

    /** Marks the request [id] as handled, unless it is already being marked; several can be at the same time. */
    fun markHandled(id: String) {
        if (id in state.value.handling) return
        state.update { it.copy(handling = it.handling + id, notHandled = it.notHandled - id) }
        viewModelScope.launch {
            when (val result = repository.markHandled(id)) {
                is ApiResult.Success -> onHandled(id)
                is ApiResult.Failure -> onNotHandled(id, result.error)
            }
        }
    }

    private fun onHandled(id: String) {
        state.update { it.copy(requests = it.requests?.handled(id), handling = it.handling - id) }
        // A load that began before may still give the request as one to handle.
        if (job?.isActive == true) {
            job?.cancel()
            refresh()
        }
    }

    private fun onNotHandled(id: String, error: ApiError) {
        state.update { it.copy(handling = it.handling - id, notHandled = it.notHandled + id) }
        // The back end refused: what is shown may be out of date, or the session expired. The load tells.
        if (error is ApiError.Http) refresh()
    }

    /** The user has been told that requests could not be marked as handled. */
    fun notHandledTold() = state.update { it.copy(notHandled = emptySet()) }

    /** Forgets the requests, at sign-out: the next administrator must not see them. */
    fun clear() {
        viewModelScope.coroutineContext.cancelChildren()
        state.value = CallbackRequestsUiState()
    }

    private fun CallbackRequests.handled(id: String) =
        CallbackRequests(toHandle.filterNot { it.id == id }, someHandled = true)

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
