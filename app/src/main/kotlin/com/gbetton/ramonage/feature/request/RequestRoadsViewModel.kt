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
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.appointments.Road
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The customers around a slot: the one who asks for it, and those visited just before and after, if any. */
data class CustomersAround(val customer: String, val before: String?, val after: String?)

/**
 * The roads around a slot; each is null while it is not known, or when nobody is visited then.
 *
 * @param around whose roads they are; null until some are asked.
 * @param toCustomer from the customer visited just before to the one who asks for the slot.
 * @param fromCustomer from there to the customer visited just after.
 */
data class RequestRoads(
    val around: CustomersAround? = null,
    val toCustomer: Road? = null,
    val fromCustomer: Road? = null,
    val error: ApiError? = null,
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired
}

/** Loads the roads around the slot shown, which the back end may have to measure: the day does not wait for them. */
class RequestRoadsViewModel(private val repository: AppointmentsRepository) : ViewModel() {
    private val state = MutableStateFlow(RequestRoads())
    val uiState: StateFlow<RequestRoads> = state.asStateFlow()
    private var job: Job? = null

    /** Loads the roads of [around], unless they are known or on their way; asked again after a failure. */
    fun load(around: CustomersAround) {
        if (state.value.around == around && state.value.error == null) return
        job?.cancel()
        // Those of another slot would be wrong.
        state.value = RequestRoads(around)
        job =
            viewModelScope.launch {
                around.before?.let { before ->
                    road(before, around.customer) { road -> copy(toCustomer = road) }
                }
                around.after?.let { after ->
                    road(around.customer, after) { road -> copy(fromCustomer = road) }
                }
            }
    }

    private suspend fun road(from: String, to: String, change: RequestRoads.(Road?) -> RequestRoads) {
        val result = repository.roads(from, listOf(to))
        state.update {
            when (result) {
                is ApiResult.Success -> it.change(result.value[to])

                // Without the road, the day shows none.
                is ApiResult.Failure -> it.copy(error = result.error)
            }
        }
    }

    /** Forgets the roads, at sign-out. */
    fun clear() {
        job?.cancel()
        state.value = RequestRoads()
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    RequestRoadsViewModel(container.appointmentsRepository)
                }
            }
    }
}
