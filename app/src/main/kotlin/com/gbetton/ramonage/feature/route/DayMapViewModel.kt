package com.gbetton.ramonage.feature.route

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Loads the maps of the days: the customers first, then the road, which may take longer. A failure only leaves the map
 * as it was: the appointments, loaded at the same time, tell it.
 */
class DayMapViewModel(private val repository: DayRouteRepository) : ViewModel() {
    private val state = MutableStateFlow<Map<LocalDate, DayMap>>(emptyMap())
    val uiState: StateFlow<Map<LocalDate, DayMap>> = state.asStateFlow()
    private var loading: Job? = null

    /** Loads the map of the day [date], the only one shown: a load of another day stops. */
    fun load(date: LocalDate) {
        loading?.cancel()
        loading =
            viewModelScope.launch {
                val places = (repository.map(date, road = false) as? ApiResult.Success)?.value ?: return@launch
                // The road already known stays until the new one comes, if it goes through the same places.
                state.update { days ->
                    val before = days[date]?.takeIf { it.copy(road = emptyList()) == places }
                    days + (date to (before ?: places))
                }
                val whole = repository.map(date, road = true)
                if (whole is ApiResult.Success) state.update { it + (date to whole.value) }
            }
    }
}
