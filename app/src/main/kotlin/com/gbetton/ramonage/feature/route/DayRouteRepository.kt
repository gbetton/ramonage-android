package com.gbetton.ramonage.feature.route

import com.gbetton.ramonage.api.RouteApi
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.map
import com.gbetton.ramonage.feature.appointments.startOfDay
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Reads the route of a day through the back end. */
class DayRouteRepository(private val api: RouteApi, private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO) {
    /**
     * The departure address and the stops of the day [date] in France, in their order, as the web's route page shows
     * them; without the road, which Google Maps draws, so that the back end answers at once.
     */
    suspend fun stops(date: LocalDate): ApiResult<DayStops> = withContext(ioDispatcher) {
        apiCall { api.getDayRoute(startOfDay(date), startOfDay(date.plusDays(1)), road = false) }.map { route ->
            DayStops(
                departure = route.departure?.address,
                stops = route.stops.map { it.appointment.customer.address },
            )
        }
    }
}
