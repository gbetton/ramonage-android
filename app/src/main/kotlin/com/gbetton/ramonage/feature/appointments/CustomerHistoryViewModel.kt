package com.gbetton.ramonage.feature.appointments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.httpCode
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The appointment history of a customer.
 *
 * @param customerId the customer shown, null before one is opened.
 * @param appointments the last ones loaded, the most recent first; null until loaded.
 * @param loading whether a load runs: the first one, or a refresh while [appointments] stay shown.
 * @param error why the last load failed, null when it succeeded.
 */
data class CustomerHistoryUiState(
    val customerId: String? = null,
    val appointments: List<DatedAppointment>? = null,
    val loading: Boolean = false,
    val error: ApiError? = null,
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired

    /** Whether the back end does not know the customer: deleted meanwhile, on the web. */
    val unknownCustomer: Boolean
        get() = error?.httpCode == NOT_FOUND

    private companion object {
        const val NOT_FOUND = 404
    }
}

/** Loads the appointments of a customer from the back end, each time the history is opened or pulled down. */
class CustomerHistoryViewModel(private val repository: AppointmentsRepository) : ViewModel() {
    private val state = MutableStateFlow(CustomerHistoryUiState())
    val uiState: StateFlow<CustomerHistoryUiState> = state.asStateFlow()
    private var job: Job? = null

    /**
     * Shows the history of the customer [customerId] and loads it again; the appointments of another customer are not
     * shown meanwhile.
     */
    fun open(customerId: String) {
        if (state.value.customerId != customerId) {
            job?.cancel()
            state.value = CustomerHistoryUiState(customerId = customerId)
        }
        refresh()
    }

    /** Loads the history again, unless a load already runs; what is shown stays until it ends. */
    fun refresh() {
        val customerId = state.value.customerId ?: return
        if (job?.isActive == true) return
        state.update { it.copy(loading = true) }
        job =
            viewModelScope.launch {
                val result = repository.customerAppointments(customerId)
                state.update {
                    when (result) {
                        is ApiResult.Success -> it.copy(appointments = result.value, loading = false, error = null)
                        is ApiResult.Failure -> it.copy(loading = false, error = result.error)
                    }
                }
            }
    }

    /** Forgets the history, at sign-out. */
    fun clear() {
        job?.cancel()
        state.value = CustomerHistoryUiState()
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    CustomerHistoryViewModel(container.appointmentsRepository)
                }
            }
    }
}
