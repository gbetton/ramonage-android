package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.FreeSlotsApi
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Reads the free slots, which the back end works out for the web and the app. */
class FreeDaysRepository(
    private val freeSlotsApi: FreeSlotsApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The free time of each day of [asked]: the appointment [exceptId], being changed, does not take its own slot. */
    suspend fun freeDays(asked: FreeMonth, exceptId: String?): ApiResult<Map<LocalDate, FreeDay>> =
        withContext(ioDispatcher) {
            val from = asked.month.atDay(1)
            apiCall {
                freeSlotsApi.listFreeSlots("$from", "${from.plusMonths(1)}", asked.minutes, exceptId)
            }.map { days -> days.associate { LocalDate.parse(it.date) to it.toFreeDay() } }
        }
}
