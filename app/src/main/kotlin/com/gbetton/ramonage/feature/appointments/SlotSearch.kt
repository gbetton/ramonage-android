package com.gbetton.ramonage.feature.appointments

import java.time.LocalDate
import java.time.YearMonth

/** How many months ahead the next free slots are looked for, as on the web. */
const val SEARCH_MONTHS = 3L

/** A free slot to suggest: its day, and its start in minutes of the day. */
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

/**
 * What the next free slots are looked for among: the free slots that the back end suggests, as the web does.
 *
 * @param from the day the form opened: it is searched, with the next 3 months.
 * @param day the free time of a day; null while its month is not loaded.
 */
class SlotSearch(from: LocalDate, private val day: (LocalDate) -> FreeDay?) {
    /** The first day after the search. */
    val end: LocalDate = from.plusMonths(SEARCH_MONTHS)

    private val days: List<LocalDate> = generateSequence(from) { it.plusDays(1) }.takeWhile { it < end }.toList()

    /** The months the search needs loaded. */
    val months: List<YearMonth> = days.map(YearMonth::from).distinct()

    /** Whether every day searched is loaded. */
    val ready: Boolean
        get() = days.all { day(it) != null }

    /** The earliest slot to suggest, or null when there is none. */
    fun nextFreeSlot(): SuggestedSlot? =
        suggested().firstOrNull()?.let { (date, _, free) -> SuggestedSlot(date, free.start) }

    /**
     * The earliest slot to suggest near another appointment, by the same rule as the calendar and the slots of the day.
     * It is known as soon as every slot before it is far, though later roads are not known yet.
     *
     * @param nearness whether the appointments of a customer are near; null while its road is not known yet.
     */
    fun nextNearSlot(nearness: (String) -> Boolean?): NearSearch = suggested()
        .mapNotNull { (date, period, free) ->
            when {
                period.isNear(free) { nearness(it) == true } -> NearSearch.Found(SuggestedSlot(date, free.start))
                period.isNear(free) { nearness(it) != false } -> NearSearch.Unknown
                else -> null
            }
        }.firstOrNull() ?: NearSearch.None

    /** The customers whose road can make a slot to suggest near, in the order of the slots. */
    fun customersBesideSlots(): List<String> = suggested().flatMap { (_, _, free) -> free.beside }.distinct().toList()

    /** The slots to suggest, in order, each with its day and its half-day. */
    private fun suggested(): Sequence<Triple<LocalDate, FreePeriod, FreeStart>> = days.asSequence().flatMap { date ->
        day(date)?.periods.orEmpty().flatMap { period ->
            period.starts.filter { it.suggested }.map { Triple(date, period, it) }
        }
    }
}
