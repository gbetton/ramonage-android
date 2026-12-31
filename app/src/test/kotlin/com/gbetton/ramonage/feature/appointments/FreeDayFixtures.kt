package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.core.network.ApiResult
import io.mockk.coEvery
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.MonthDay

/** The public holidays of the winter of the tests. */
private val HOLIDAYS = setOf(MonthDay.of(12, 25), MonthDay.of(1, 1))

/** What a fake back end works out the free slots from, with the rules of `FreeDays.kt` in ramonage-web. */
class FakeAgenda(private val period: PeriodSchedule, private val now: LocalDateTime) {
    /** The free time of the day [date] for [minutes], without the appointment [exceptId], being changed. */
    fun freeDay(date: LocalDate, minutes: Int = SLOT_MINUTES, exceptId: String? = null): FreeDay {
        val day = period.day(date, exceptId)
        val changed = period.day(date).appointments.find { it.id == exceptId }
        val closed = date.dayOfWeek == DayOfWeek.SUNDAY || MonthDay.from(date) in HOLIDAYS
        val half = { hours: Period ->
            FakeHalfDay(hours, day, minutes).free { slot ->
                !closed && date.atTime(slot.start / 60, slot.start % 60) >= now &&
                    changed?.let { Period(it.start, it.end).overlaps(slot) } != true
            }
        }
        return FreeDay(half(day.hours.morning), half(day.hours.afternoon))
    }

    fun freeDays(asked: FreeMonth, exceptId: String?): Map<LocalDate, FreeDay> =
        (1..asked.month.lengthOfMonth()).map(asked.month::atDay).associateWith {
            freeDay(it, asked.minutes, exceptId)
        }
}

private fun Period.overlaps(other: Period) = start < other.end && end > other.start

/** The working [hours] of a morning or an afternoon of [day], and its slots of [minutes]. */
private class FakeHalfDay(private val hours: Period, private val day: DaySchedule, private val minutes: Int) {
    private val taken = day.appointments.filter { Period(it.start, it.end).overlaps(hours) }
    private val starts = (hours.start until hours.end step SLOT_MINUTES).toList()

    private fun isTaken(slot: Period) = taken.any { Period(it.start, it.end).overlaps(slot) }

    /** The free time, [open] telling whether a slot out of the absences can be suggested. */
    fun free(open: (Period) -> Boolean): FreePeriod {
        val state =
            when (starts.count { isTaken(Period(it, it + SLOT_MINUTES)) }) {
                0 -> PeriodState.FREE
                starts.size -> PeriodState.FULL
                else -> PeriodState.BUSY
            }
        val slots = starts.map { Period(it, it + minutes) }.filter { it.end <= hours.end && !isTaken(it) }
        return FreePeriod(state, slots.map { slot -> freeStart(slot, open(slot)) })
    }

    private fun freeStart(slot: Period, open: Boolean): FreeStart {
        val absence = day.absences.find { Period(it.start ?: 0, it.end ?: DAY_MINUTES).overlaps(slot) }
        val beside = listOfNotNull(taken.lastOrNull { it.end <= slot.start }, taken.find { it.start >= slot.end })
        return FreeStart(
            start = slot.start,
            beside = beside.map { it.customer.id }.distinct(),
            suggested = open && absence == null,
            absence = absence?.let { Absence(slot.start, slot.start + SLOT_MINUTES, it.text) },
        )
    }
}

/** The free time of a day of [this], whose appointments are far ahead: nothing is gone by. */
fun DaySchedule.freeDay(minutes: Int = SLOT_MINUTES): FreeDay {
    val monday = LocalDate.of(2026, 12, 14)
    val period = PeriodSchedule(hours, mapOf(monday to appointments), mapOf(monday to absences))
    return FakeAgenda(period, monday.atStartOfDay()).freeDay(monday, minutes)
}

/** The day of [this] as the form gets it. */
fun DaySchedule.formDay() = FormDay(this, freeDay())

/**
 * Makes the mocks of the repositories give [period] for each month, and its free slots at [now], as the back end does.
 */
fun AppointmentsRepository.gives(
    freeDays: FreeDaysRepository,
    period: PeriodSchedule,
    now: LocalDateTime = LocalDate.of(2026, 12, 14).atTime(7, 0),
) {
    coEvery { period(any(), any()) } returns ApiResult.Success(period)
    coEvery { freeDays.freeDays(any(), any()) } answers {
        ApiResult.Success(FakeAgenda(period, now).freeDays(firstArg(), secondArg()))
    }
}
