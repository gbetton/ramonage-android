package com.gbetton.ramonage.feature.appointments

import java.time.YearMonth
import com.gbetton.ramonage.api.model.FreeDay as ApiFreeDay
import com.gbetton.ramonage.api.model.FreePeriod as ApiFreePeriod
import com.gbetton.ramonage.api.model.FreeSlot as ApiFreeSlot

/** A month of free slots, for an appointment that lasts [minutes]. */
data class FreeMonth(val month: YearMonth, val minutes: Int = SLOT_MINUTES)

/**
 * A time when an appointment can start, as the back end gives it.
 *
 * @param start in minutes of the day, in France.
 * @param beside the customers of the appointments just before and after it in its half-day.
 * @param suggested whether to suggest it; another one can still be chosen.
 * @param absence the absence of its half hour, if any.
 */
data class FreeStart(val start: Int, val beside: List<String>, val suggested: Boolean, val absence: Absence? = null)

/** The free time of a morning or an afternoon: [PeriodState.FREE], [PeriodState.BUSY] or [PeriodState.FULL]. */
data class FreePeriod(val state: PeriodState, val starts: List<FreeStart>)

/** The free time of a day, worked out by the back end. */
data class FreeDay(val morning: FreePeriod, val afternoon: FreePeriod) {
    val periods: List<FreePeriod>
        get() = listOf(morning, afternoon)

    val starts: List<FreeStart>
        get() = morning.starts + afternoon.starts

    /** How free the half-days are, before the roads are known. */
    val availability: DayState
        get() = DayState(morning.state, afternoon.state)

    /** The absences of the free half hours, by their start. */
    val absences: Map<Int, Absence>
        get() = starts.mapNotNull { free -> free.absence?.let { free.start to it } }.toMap()

    /** Until when the time from [start] is free in its half-day, absences included; null when it is not free. */
    fun freeUntil(start: Int): Int? {
        val free = periods.map { period -> period.starts.map { it.start }.toSet() }.find { start in it } ?: return null
        return generateSequence(start) { it + SLOT_MINUTES }.first { it !in free }
    }
}

internal fun ApiFreeDay.toFreeDay() = FreeDay(morning.toFreePeriod(), afternoon.toFreePeriod())

private fun ApiFreePeriod.toFreePeriod() = FreePeriod(
    state =
    when (availability) {
        ApiFreePeriod.Availability.FREE -> PeriodState.FREE
        ApiFreePeriod.Availability.BUSY -> PeriodState.BUSY
        ApiFreePeriod.Availability.FULL -> PeriodState.FULL
    },
    starts = slots.map { it.toFreeStart() },
)

private fun ApiFreeSlot.toFreeStart(): FreeStart {
    val start = minutesOf(time)
    return FreeStart(
        start = start,
        beside = besideCustomerIds,
        suggested = suggested,
        absence = absence?.let { Absence(start, start + SLOT_MINUTES, it.text?.takeIf(String::isNotBlank)) },
    )
}
