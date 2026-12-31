package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loads into [state] the free slots of the months the form needs, each once, then calls [onLoaded]. */
internal class FreeDaysLoader(
    private val repository: FreeDaysRepository,
    private val state: MutableStateFlow<AppointmentFormUiState>,
    private val scope: CoroutineScope,
    private val onLoaded: () -> Unit,
) {
    private val loads = mutableMapOf<FreeMonth, Job>()

    /** Loads the free slots of [asked], unless they are known or already asked; asked again after a failure. */
    fun load(asked: FreeMonth) {
        if (asked in state.value.freeDays || loads[asked]?.isActive == true) return
        state.update { it.copy(monthError = null) }
        loads[asked] =
            scope.launch {
                val result = repository.freeDays(asked, exceptId = state.value.appointment?.id)
                state.update {
                    when (result) {
                        is ApiResult.Success -> it.copy(freeDays = it.freeDays + (asked to result.value))

                        is ApiResult.Failure ->
                            it.copy(
                                monthError = result.error,
                                sessionExpired = it.sessionExpired || result.error.isSessionExpired,
                            )
                    }
                }
                onLoaded()
            }
    }

    /** Drops what still runs: the next form asks its own. */
    fun cancel() {
        loads.values.forEach { it.cancel() }
        loads.clear()
    }
}
