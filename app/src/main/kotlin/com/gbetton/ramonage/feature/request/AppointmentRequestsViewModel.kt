package com.gbetton.ramonage.feature.request

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The appointment requests that wait for an answer.
 *
 * @param requests the last ones loaded, the oldest first; null until loaded.
 * @param loading whether a load runs: the first one, or a refresh while [requests] stay shown.
 * @param error why the last load failed, null when it succeeded.
 * @param picked the place of the slot that the user picked in a request, from 0, by the id of the request.
 */
data class AppointmentRequestsUiState(
    val requests: List<AppointmentRequest>? = null,
    val loading: Boolean = false,
    val error: ApiError? = null,
    val picked: Map<String, Int> = emptyMap(),
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired

    /** The number of requests, or 0 while it is not known: before the first load, or after a failed one. */
    val waitingCount: Int
        get() = if (error == null) requests?.size ?: 0 else 0

    /**
     * The place of the slot chosen in [request]: the one picked, or the first one still free when none was, or when
     * the one picked is taken meanwhile, as on the web. Null when no slot is free.
     */
    fun chosenSlot(request: AppointmentRequest): Int? =
        picked[request.id]?.takeIf { request.slots.getOrNull(it)?.free == true } ?: request.firstFreeSlot
}

/** Loads the appointment requests each time they are shown or pulled down, and keeps the slot chosen in each. */
class AppointmentRequestsViewModel(private val repository: AppointmentRequestsRepository) : ViewModel() {
    private val state = MutableStateFlow(AppointmentRequestsUiState())
    val uiState: StateFlow<AppointmentRequestsUiState> = state.asStateFlow()

    /** Unless a load already runs; what is shown stays until it ends. */
    fun refresh() {
        if (state.value.loading) return
        state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val result = repository.waiting()
            state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(requests = result.value, loading = false, error = null)
                    is ApiResult.Failure -> it.copy(loading = false, error = result.error)
                }
            }
        }
    }

    /** Chooses the slot at the place [slot], from 0, of the request [id]. */
    fun pick(id: String, slot: Int) = state.update { it.copy(picked = it.picked + (id to slot)) }

    /** Forgets the requests, at sign-out: the next administrator must not see them. */
    fun clear() {
        viewModelScope.coroutineContext.cancelChildren()
        state.value = AppointmentRequestsUiState()
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    AppointmentRequestsViewModel(container.appointmentRequestsRepository)
                }
            }
    }
}
