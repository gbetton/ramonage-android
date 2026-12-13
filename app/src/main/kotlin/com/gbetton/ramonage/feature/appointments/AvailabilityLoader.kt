package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Loads into [state] what the form of an appointment shows around it: how the roads are shown, the agenda of each
 * month seen, and the roads to the customers that can change the colors, each asked once.
 */
internal class AvailabilityLoader(
    private val repository: AppointmentsRepository,
    private val state: MutableStateFlow<AppointmentFormUiState>,
    private val scope: CoroutineScope,
    private val today: () -> LocalDate,
) {
    private val jobs = mutableListOf<Job>()
    private val roadJobs = mutableListOf<Job>()
    private val asked = mutableSetOf<String>()
    private var pendingRoads = 0

    /** Loads the settings and the month of the day [date]. */
    fun start(date: LocalDate) {
        launch {
            val travel = repository.travel()
            state.update {
                when (travel) {
                    is ApiResult.Success -> it.copy(travel = travel.value)

                    // Without the settings, the roads are shown as distances, as on a new instance.
                    is ApiResult.Failure ->
                        it.copy(travel = Travel.DISTANCE, sessionExpired = it.sessionExpired || travel.expired)
                }
            }
        }
        loadMonth(YearMonth.from(date))
    }

    /** Loads [month] unless it already is, then the roads it needs. */
    fun loadMonth(month: YearMonth) {
        if (month in state.value.months) return askRoads()
        state.update { it.copy(monthError = null) }
        launch {
            val result = repository.period(month.atDay(1), month.plusMonths(1).atDay(1))
            state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(months = it.months + (month to result.value))

                    is ApiResult.Failure ->
                        it.copy(monthError = result.error, sessionExpired = it.sessionExpired || result.expired)
                }
            }
            askRoads()
        }
    }

    /**
     * Asks the roads that can change what the day's slots and the calendar show, and are not known yet: first to every
     * customer of the day chosen, which shows them, then to the customers beside the free slots of the days to come of
     * the month shown. The calendar shows the proximity once none is still asked.
     */
    private fun askRoads() {
        val current = state.value
        val customer = current.values?.customer?.id ?: return
        val day = current.dayCustomers().distinct().filter { it != customer && it !in asked }
        asked += day
        val calendar = current.calendarCustomers(today()).distinct().filter { it != customer && it !in asked }
        asked += calendar
        if (day.isEmpty() && calendar.isEmpty()) return
        pendingRoads++
        state.update { it.copy(roadsLoading = true) }
        roadJobs.removeAll { !it.isActive }
        roadJobs += scope.launch {
            listOf(day, calendar).filter { it.isNotEmpty() }.forEach { others -> addRoads(customer, others) }
            pendingRoads--
            state.update { it.copy(roadsLoading = pendingRoads > 0) }
        }
    }

    private suspend fun addRoads(customer: String, others: List<String>) {
        val result = repository.roads(customer, others)
        // Without the roads, no other appointment is near: the slots stay bookable. They are asked again with the next
        // ones.
        if (result is ApiResult.Failure) asked -= others.toSet()
        state.update {
            when (result) {
                is ApiResult.Success -> it.copy(roads = it.roads + result.value)
                is ApiResult.Failure -> it.copy(sessionExpired = it.sessionExpired || result.expired)
            }
        }
    }

    /** Forgets the roads of the customer before, and asks those from the customer chosen, if any. */
    fun changeCustomer() {
        roadJobs.forEach { it.cancel() }
        roadJobs.clear()
        asked.clear()
        pendingRoads = 0
        state.update { it.copy(roads = emptyMap(), roadsLoading = false) }
        askRoads()
    }

    fun launch(block: suspend () -> Unit) {
        jobs.removeAll { !it.isActive }
        jobs += scope.launch { block() }
    }

    /** Drops what still runs, and forgets the roads asked: the next form asks its own. */
    fun cancel() {
        (jobs + roadJobs).forEach { it.cancel() }
        jobs.clear()
        roadJobs.clear()
        asked.clear()
        pendingRoads = 0
    }
}

/** The customers beside the free slots of the days of the month shown, from [today] on, but Sundays. */
private fun AppointmentFormUiState.calendarCustomers(today: LocalDate): List<String> {
    val month = month
    val schedule = month?.let { months[it] } ?: return emptyList()
    return generateSequence(maxOf(month.atDay(1), today)) { it.plusDays(1) }
        .takeWhile { YearMonth.from(it) == month }
        .filter { it.dayOfWeek != DayOfWeek.SUNDAY }
        .flatMap { customersBesideFreeSlots(schedule.day(it, appointment?.id).slots(), schedule.hours) }
        .toList()
}

/** The customers of the day chosen. */
private fun AppointmentFormUiState.dayCustomers(): List<String> =
    values?.date?.let(::day)?.appointments.orEmpty().map { it.customer.id }

/** The HTTP status of a failure, if the back end answered. */
internal val ApiError.httpCode: Int?
    get() = (this as? ApiError.Http)?.code

/** Whether the back end no longer knows the session. */
internal val ApiResult.Failure.expired: Boolean
    get() = error.httpCode == UNAUTHORIZED

private const val UNAUTHORIZED = 401
