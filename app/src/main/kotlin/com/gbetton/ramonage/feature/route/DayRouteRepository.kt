package com.gbetton.ramonage.feature.route

import com.gbetton.ramonage.api.RouteApi
import com.gbetton.ramonage.api.model.Location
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

    /**
     * Where the departure and the customers of the day [date], in France, are, and with [road] the road through them,
     * which the back end may take longer to give.
     */
    suspend fun map(date: LocalDate, road: Boolean): ApiResult<DayMap> = withContext(ioDispatcher) {
        apiCall { api.getDayRoute(startOfDay(date), startOfDay(date.plusDays(1)), road) }.map { route ->
            DayMap(
                departure = route.departure?.location?.toPlace(),
                customers =
                route.stops
                    .mapNotNull { stop -> stop.location?.let { stop.appointment.id to it.toPlace() } }
                    .toMap(),
                road = route.road?.line.orEmpty().map { (longitude, latitude) -> Place(latitude, longitude) },
            )
        }
    }

    /** The picture of a square of the map. */
    suspend fun tile(tile: Tile): ApiResult<ByteArray> = withContext(ioDispatcher) {
        apiCall { api.getMapTile(tile.zoom, tile.column, tile.row) }.map { it.bytes() }
    }

    private fun Location.toPlace() = Place(latitude, longitude)
}
