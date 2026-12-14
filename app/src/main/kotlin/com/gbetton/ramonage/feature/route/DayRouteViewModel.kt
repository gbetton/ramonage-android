package com.gbetton.ramonage.feature.route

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
import java.time.LocalDate

/**
 * The route of a day, asked from the agenda.
 *
 * @param loading the day whose route is being asked, null when none is.
 * @param link the Google Maps link to open, until it is opened.
 * @param problem why the route is not opened, until it is dismissed.
 * @param error why the back end did not give the route, until it is dismissed.
 */
data class DayRouteUiState(
    val loading: LocalDate? = null,
    val link: String? = null,
    val problem: RouteProblem? = null,
    val error: ApiError? = null,
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired
}

/** Asks the back end for the route of a day, and turns it into a Google Maps link, or into why there is none. */
class DayRouteViewModel(private val repository: DayRouteRepository) : ViewModel() {
    private val state = MutableStateFlow(DayRouteUiState())
    val uiState: StateFlow<DayRouteUiState> = state.asStateFlow()
    private var job: Job? = null

    /** Asks for the route of the day [date]; nothing while another one is being asked. */
    fun open(date: LocalDate) {
        if (state.value.loading != null) return
        state.value = DayRouteUiState(loading = date)
        job = viewModelScope.launch {
            val result = repository.stops(date)
            state.value =
                when (result) {
                    is ApiResult.Failure -> DayRouteUiState(error = result.error)

                    is ApiResult.Success ->
                        when (val link = result.value.link()) {
                            is RouteLink.Open -> DayRouteUiState(link = link.url)
                            is RouteLink.Refused -> DayRouteUiState(problem = link.problem)
                        }
                }
        }
    }

    /** The link was handed to the device: [started] false when no app could open it. */
    fun opened(started: Boolean) = state.update {
        it.copy(link = null, problem = if (started) null else RouteProblem.NO_APP)
    }

    /** The administrator has read why the route did not open. */
    fun dismiss() = state.update { it.copy(problem = null, error = null) }

    /** Forgets everything, at sign-out, and stops asking: the next administrator must not get this route. */
    fun clear() {
        job?.cancel()
        state.value = DayRouteUiState()
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    DayRouteViewModel(container.dayRouteRepository)
                }
            }
    }
}
