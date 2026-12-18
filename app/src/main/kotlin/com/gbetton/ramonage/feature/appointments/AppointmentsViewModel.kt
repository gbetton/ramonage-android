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
import java.time.LocalDate

/**
 * A day of the agenda.
 *
 * @param schedule the last one loaded, null until one is.
 * @param loading whether a load runs: the first one, or a refresh while [schedule] stays shown.
 * @param error why the last load failed, null when it succeeded.
 * @param travels the roads between the appointments of [schedule], null until they are known.
 */
data class DayUiState(
    val schedule: DaySchedule? = null,
    val loading: Boolean = false,
    val error: ApiError? = null,
    val travels: TravelsToNext? = null,
)

/** The days of the agenda seen so far. */
data class AppointmentsUiState(val days: Map<LocalDate, DayUiState> = emptyMap()) {
    fun day(date: LocalDate): DayUiState = days[date] ?: DayUiState()

    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = days.values.any { it.error.isSessionExpired }
}

/** Loads the days of the agenda from the back end, again each time one is shown, keeping the last one meanwhile. */
class AppointmentsViewModel(
    private val repository: AppointmentsRepository,
    private val travelsRepository: TravelsRepository,
) : ViewModel() {
    private val state = MutableStateFlow(AppointmentsUiState())
    val uiState: StateFlow<AppointmentsUiState> = state.asStateFlow()
    private val loads = mutableMapOf<LocalDate, Job>()
    private val travelLoads = mutableMapOf<LocalDate, Job>()

    /** Loads the day [date], unless a load of it already runs. */
    fun load(date: LocalDate) {
        if (loads[date]?.isActive == true) return
        update(date) { it.copy(loading = true) }
        loads[date] =
            viewModelScope.launch {
                val result = repository.day(date)
                update(date) {
                    when (result) {
                        is ApiResult.Success ->
                            DayUiState(
                                schedule = result.value,
                                // Those of other appointments could be wrong: none, until the new ones are known.
                                travels = it.travels.takeIf { _ -> result.value == it.schedule },
                            )

                        is ApiResult.Failure -> it.copy(loading = false, error = result.error)
                    }
                }
                if (result is ApiResult.Success) loadTravels(date)
            }
    }

    /**
     * Loads the roads between the appointments of the day [date], once they are shown: the back end may have to
     * measure some, which the appointments do not wait for. When that fails, those already
     * shown, of the same appointments, stay.
     */
    private fun loadTravels(date: LocalDate) {
        travelLoads[date]?.cancel()
        travelLoads[date] =
            viewModelScope.launch {
                val travels = (travelsRepository.travelsToNext(date) as? ApiResult.Success)?.value
                update(date) { it.copy(travels = travels ?: it.travels) }
            }
    }

    /** Forgets the days, at sign-out: the next administrator starts from new loads. */
    fun clear() {
        (loads.values + travelLoads.values).forEach { it.cancel() }
        loads.clear()
        travelLoads.clear()
        state.value = AppointmentsUiState()
    }

    private fun update(date: LocalDate, change: (DayUiState) -> DayUiState) =
        state.update { it.copy(days = it.days + (date to change(it.day(date)))) }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    AppointmentsViewModel(container.appointmentsRepository, container.travelsRepository)
                }
            }
    }
}
