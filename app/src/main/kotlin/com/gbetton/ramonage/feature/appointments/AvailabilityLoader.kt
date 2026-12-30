package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Loads into [state] what the form of an appointment needs around it: how long the services take, how the roads are
 * shown, the agenda of each month seen, and the roads to the customers that can change the colors, each asked once.
 */
internal class AvailabilityLoader(
    private val repository: AppointmentsRepository,
    private val state: MutableStateFlow<AppointmentFormUiState>,
    private val scope: CoroutineScope,
    private val suggestions: NextSlotsMemo,
    private val today: () -> LocalDate,
) {
    private val jobs = mutableListOf<Job>()
    private val roadJobs = mutableListOf<Job>()
    private var searchJob: Job? = null
    private val asked = mutableSetOf<String>()
    private var pendingRoads = 0

    /**
     * Loads the settings, the time that the services take, the month of the day [date] and those searched for the next
     * free slots.
     */
    fun start(date: LocalDate) {
        launch {
            val travel = repository.travel()
            state.update {
                when (travel) {
                    is ApiResult.Success -> it.copy(travel = travel.value)

                    // Without the settings, the roads are shown as distances, as on a new instance.
                    is ApiResult.Failure ->
                        it.copy(
                            travel = Travel.DISTANCE,
                            sessionExpired =
                            it.sessionExpired || travel.error.isSessionExpired,
                        )
                }
            }
            askSearchRoads()
        }
        launch {
            val durations = repository.serviceDurations()
            state.update {
                when (durations) {
                    is ApiResult.Success -> it.copy(durations = durations.value)

                    // Without the durations, the end is proposed an hour after the start.
                    is ApiResult.Failure ->
                        it.copy(sessionExpired = it.sessionExpired || durations.error.isSessionExpired)
                }
            }
        }
        // The month of the day, then those of the next free slots, each asked once.
        (
            listOf(
                YearMonth.from(date),
            ) + state.value.searchInputs?.search()?.months.orEmpty()
            ).distinct().forEach(::loadMonth)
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
                        it.copy(
                            monthError = result.error,
                            sessionExpired =
                            it.sessionExpired || result.error.isSessionExpired,
                        )
                }
            }
            askRoads()
            askSearchRoads()
        }
    }

    /**
     * Asks the roads that can change what the day's slots and the calendar show, and are not known yet: first to the
     * customers beside the free slots of the day chosen, which shows them, then to those of the days to come of the
     * month shown. The calendar shows the proximity once none is still asked.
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
            askSearchRoads()
        }
    }

    private suspend fun addRoads(customer: String, others: List<String>) {
        val result = repository.roads(customer, others)
        // Without the roads, no other appointment is near: the slots stay bookable. They are asked again with the next
        // ones.
        if (result is ApiResult.Failure) asked -= others.toSet()
        state.update {
            when (result) {
                // Settled for the near slot too, even when missing: not near, as in the calendar.
                is ApiResult.Success -> it.copy(
                    roads = it.roads + result.value,
                    searchSettled =
                    it.searchSettled + others,
                )

                is ApiResult.Failure -> it.copy(sessionExpired = it.sessionExpired || result.error.isSessionExpired)
            }
        }
    }

    /**
     * Asks the next roads the near slot needs, [SEARCH_ROADS] at a time in the order of the free slots, as on the web:
     * once they are settled, the next ones if an earlier slot may still be near. Nothing more once the near slot is
     * known, which is shown at once though later roads are not known.
     */
    fun askSearchRoads() {
        val customer = state.value.values?.customer?.id
        // One batch at a time: the next one is asked once this one is settled.
        val next = if (searchJob?.isActive == true) emptyList() else nextSearchRoads()
        if (customer == null || next.isEmpty()) return
        asked += next
        searchJob = scope.launch {
            val result = repository.roads(customer, next)
            // The calendar asks a failed road again, with its next ones.
            if (result is ApiResult.Failure) asked -= next.toSet()
            // A road missing or failed is settled: that customer is not near, as in the calendar.
            state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(
                        roads = it.roads + result.value,
                        searchSettled =
                        it.searchSettled + next,
                    )

                    is ApiResult.Failure ->
                        it.copy(
                            searchSettled = it.searchSettled + next,
                            sessionExpired = it.sessionExpired || result.error.isSessionExpired,
                        )
                }
            }
            searchJob = null
            askSearchRoads()
        }
    }

    /** The next roads the near slot needs, while an earlier slot may still be near; none once it is known. */
    private fun nextSearchRoads(): List<String> {
        val current = state.value
        val customer = current.values?.customer?.id
        val result = suggestions.of(current.searchInputs)
        if (customer == null || result == null || !result.nearUnknown) return emptyList()
        return result.search.customersBesideSlots()
            // Those the calendar asks meanwhile are not asked twice: the search goes on once the calendar has them.
            .filter { it != customer && it !in asked && it !in current.searchSettled }
            .take(SEARCH_ROADS)
    }

    /** Forgets the roads of the customer before, and asks those from the customer chosen, if any. */
    fun changeCustomer() {
        roadJobs.forEach { it.cancel() }
        roadJobs.clear()
        searchJob?.cancel()
        searchJob = null
        asked.clear()
        pendingRoads = 0
        state.update { it.copy(roads = emptyMap(), roadsLoading = false, searchSettled = emptySet()) }
        askRoads()
        askSearchRoads()
    }

    fun launch(block: suspend () -> Unit) {
        jobs.removeAll { !it.isActive }
        jobs += scope.launch { block() }
    }

    /** Drops what still runs, and forgets the roads asked: the next form asks its own. */
    fun cancel() {
        (jobs + roadJobs + listOfNotNull(searchJob)).forEach { it.cancel() }
        searchJob = null
        jobs.clear()
        roadJobs.clear()
        asked.clear()
        pendingRoads = 0
    }
}

/**
 * How many roads the near slot asks at a time: about 2 seconds for the routing service when none is known yet, so
 * that a near slot early in the coming days shows at once.
 */
private const val SEARCH_ROADS = 10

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

/** The customers of the day chosen whose appointment shows the road to the customer chosen. */
private fun AppointmentFormUiState.dayCustomers(): List<String> =
    values?.date?.let(::day)?.let { besideFreeSlots(it.slots()) }.orEmpty().map { it.customer.id }
