package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.PlanningApi
import com.gbetton.ramonage.api.TravelsApi
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * The roads from the appointments of a day to the next one, by the id of the appointment they start from, and how to
 * show them. There is none from the last appointment of the day, nor when the road is not known.
 */
data class TravelsToNext(val travel: Travel, val roads: Map<String, Road>)

/** Reads the roads between the appointments of a day, which the back end measures once and keeps. */
class TravelsRepository(
    private val travelsApi: TravelsApi,
    private val planningApi: PlanningApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * The roads from each appointment of the day [date], in France, to the next one, and how they are shown, asked
     * together; the first failure of the two calls otherwise.
     */
    suspend fun travelsToNext(date: LocalDate): ApiResult<TravelsToNext> = withContext(ioDispatcher) {
        coroutineScope {
            val settings = async { apiCall { planningApi.getPlanningSettings() } }
            val travels =
                async { apiCall { travelsApi.listTravelsToNext(startOfDay(date), startOfDay(date.plusDays(1))) } }
            when (val shown = settings.await()) {
                is ApiResult.Failure -> shown

                is ApiResult.Success ->
                    travels.await().map { list ->
                        TravelsToNext(
                            travel = shown.value.toTravel(),
                            roads = list.associate { it.appointmentId to Road(it.meters, it.seconds) },
                        )
                    }
            }
        }
    }
}
