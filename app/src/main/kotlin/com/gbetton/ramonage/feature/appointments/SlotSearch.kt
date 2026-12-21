package com.gbetton.ramonage.feature.appointments

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** How many months ahead the next free slots are looked for, as on the web. */
const val SEARCH_MONTHS = 3L

/** A free slot of 30 minutes to suggest: its day, and its start in minutes of the day. */
data class SuggestedSlot(val date: LocalDate, val start: Int)

/** A suggestion: a free slot found, none in the months searched, still looked for, or no customer chosen yet. */
sealed interface Suggestion {
    data class Slot(val slot: SuggestedSlot) : Suggestion

    data object None : Suggestion

    data object Searching : Suggestion

    data object NoCustomer : Suggestion
}

/** The two suggestions of the form: the earliest free slot, and the earliest near another appointment. */
data class NextSlots(val earliest: Suggestion, val near: Suggestion, val lastDay: LocalDate)

/** The earliest near slot: found, none in the days, or not known while an earlier slot may still be near. */
sealed interface NearSearch {
    data class Found(val slot: SuggestedSlot) : NearSearch

    data object None : NearSearch

    data object Unknown : NearSearch
}

/** The time the appointment changed takes on the day it was on, which is not suggested though left free around it. */
data class ChangedSlot(val date: LocalDate, val start: Int, val end: Int)

/**
 * What the next free slots are looked for among, as the web's `slotSearch.ts` does.
 *
 * @param now the moment the search starts from: the free slots starting before it are gone by.
 * @param day the agenda of a day, without the appointment changed; null while its month is not loaded.
 * @param changed the slot of the appointment changed, if any.
 * @param minutes how long the free time from the start must last at least.
 */
class SlotSearch(
    private val now: LocalDateTime,
    private val day: (LocalDate) -> DaySchedule?,
    private val changed: ChangedSlot?,
    private val minutes: Int = SLOT_MINUTES,
) {
    /** The first day after the search: today and the next 3 months are searched. */
    val end: LocalDate = now.toLocalDate().plusMonths(SEARCH_MONTHS)

    /** The days searched, from today on: Sundays cannot be chosen, so they are left out. */
    val days: List<LocalDate> =
        generateSequence(now.toLocalDate()) { it.plusDays(1) }
            .takeWhile { it < end }
            .filter { it.dayOfWeek != DayOfWeek.SUNDAY }
            .toList()

    /** The months the search needs loaded. */
    val months: List<YearMonth> = days.map(YearMonth::from).distinct()

    /** Whether every day searched is loaded. */
    val ready: Boolean
        get() = days.all { day(it) != null }

    /** The earliest free slot of the days, or null when they have none. */
    fun nextFreeSlot(): SuggestedSlot? = days.firstNotNullOfOrNull { date ->
        day(date)?.let { openStarts(date, it).firstOrNull()?.let { start -> SuggestedSlot(date, start) } }
    }

    /**
     * The earliest free slot of the days near another appointment, by the same rule as the calendar and the slots of
     * the day. It is known as soon as every free slot before it is far, though later roads are not known yet.
     *
     * @param nearness whether the appointments of a customer are near; null while its road is not known yet.
     */
    fun nextNearSlot(nearness: (String) -> Boolean?): NearSearch = days
        .asSequence()
        .mapNotNull { date -> day(date)?.let { nearIn(date, it, nearness) } }
        .firstOrNull() ?: NearSearch.None

    /**
     * The first free slot of the day that is or may be near: found if it is, not known yet if it only may be; null when
     * every free slot of the day is far.
     */
    private fun nearIn(date: LocalDate, schedule: DaySchedule, nearness: (String) -> Boolean?): NearSearch? {
        val segments = schedule.slots()
        val near = nearSlots(segments, schedule.hours) { nearness(it) == true }
        val mayBeNear = nearSlots(segments, schedule.hours) { nearness(it) != false }
        val start = openStarts(date, schedule).firstOrNull { it in mayBeNear } ?: return null
        return if (start in near) NearSearch.Found(SuggestedSlot(date, start)) else NearSearch.Unknown
    }

    /**
     * The customers whose road can make a free slot of the days near: those of the appointments beside one, in the
     * order of the days and of their appointments.
     */
    fun customersBesideSlots(): List<String> = days
        .flatMap { date -> day(date)?.let { customersBesideFreeSlots(it.slots(), it.hours) }.orEmpty() }
        .distinct()

    /**
     * The starts of the free slots of the day that can be suggested: not gone by, free for [minutes] without an
     * appointment, an absence or the break, and not the slot of the appointment changed.
     */
    private fun openStarts(date: LocalDate, schedule: DaySchedule): List<Int> {
        val nowMinutes = now.hour * MINUTES_PER_HOUR + now.minute
        val changed = changed?.takeIf { it.date == date }
        val runs = schedule.freeRuns()
        return schedule.slots()
            .filterIsInstance<DaySegment.Free>()
            .map { it.start }
            .filter { start ->
                (date != now.toLocalDate() || start >= nowMinutes) &&
                    runs.any { start in it && start + minutes <= it.end } &&
                    schedule.absences.none { it.overlaps(start, start + minutes) } &&
                    (changed == null || start + SLOT_MINUTES <= changed.start || start >= changed.end)
            }
    }
}
