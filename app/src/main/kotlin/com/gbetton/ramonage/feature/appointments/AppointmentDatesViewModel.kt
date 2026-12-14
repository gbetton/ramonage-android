package com.gbetton.ramonage.feature.appointments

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
 * The next and last appointments of the customer whose details are shown.
 *
 * @param customerId the customer, null before one is shown.
 * @param dates the last ones loaded for it, null until loaded.
 * @param error why the last load failed, null when it succeeded.
 */
data class AppointmentDatesUiState(
    val customerId: String? = null,
    val dates: AppointmentDates? = null,
    val error: ApiError? = null,
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired
}

/** Loads the next and last appointments of a customer, each time its details are shown or pulled down. */
class AppointmentDatesViewModel(private val repository: AppointmentsRepository) : ViewModel() {
    private val state = MutableStateFlow(AppointmentDatesUiState())
    val uiState: StateFlow<AppointmentDatesUiState> = state.asStateFlow()
    private var job: Job? = null

    /**
     * Loads the dates of the customer [customerId] again; those of another customer are not shown meanwhile, those of
     * the same one stay until the load ends.
     */
    fun load(customerId: String) {
        job?.cancel()
        if (state.value.customerId != customerId) state.value = AppointmentDatesUiState(customerId = customerId)
        job =
            viewModelScope.launch {
                val result = repository.appointmentDates(customerId)
                state.update {
                    when (result) {
                        is ApiResult.Success -> it.copy(dates = result.value, error = null)
                        is ApiResult.Failure -> it.copy(error = result.error)
                    }
                }
            }
    }

    /** Forgets the dates, at sign-out. */
    fun clear() {
        job?.cancel()
        state.value = AppointmentDatesUiState()
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    AppointmentDatesViewModel(container.appointmentsRepository)
                }
            }
    }
}
