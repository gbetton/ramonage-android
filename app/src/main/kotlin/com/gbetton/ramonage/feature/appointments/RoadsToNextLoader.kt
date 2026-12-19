package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Loads into [state] the roads between the appointments of each day chosen in the form, each day once. */
internal class RoadsToNextLoader(
    private val repository: TravelsRepository,
    private val state: MutableStateFlow<AppointmentFormUiState>,
    private val scope: CoroutineScope,
) {
    private val loads = mutableMapOf<LocalDate, Job>()

    /** Loads the roads of the day [date], unless they are known or already asked; asked again after a failure. */
    fun load(date: LocalDate) {
        if (date in state.value.roadsToNext || loads[date]?.isActive == true) return
        loads[date] =
            scope.launch {
                val result = repository.roadsToNext(date)
                state.update {
                    when (result) {
                        is ApiResult.Success -> it.copy(roadsToNext = it.roadsToNext + (date to result.value))

                        // Without the roads, the appointments show none.
                        is ApiResult.Failure ->
                            it.copy(sessionExpired = it.sessionExpired || result.error.isSessionExpired)
                    }
                }
            }
    }

    /** Drops what still runs: the next form asks its own. */
    fun cancel() {
        loads.values.forEach { it.cancel() }
        loads.clear()
    }
}
