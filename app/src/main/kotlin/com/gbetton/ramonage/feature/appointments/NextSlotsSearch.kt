package com.gbetton.ramonage.feature.appointments

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/**
 * What the next free slots of the form depend on: they are looked for again only when one of these changes, not when
 * the notes or the customer search are typed.
 *
 * @param from when the form opened: the slots are looked for from then on.
 * @param appointment the appointment changed, if any, on the day [date] when the form opened.
 * @param customer the customer chosen, if any.
 * @param settled the customers whose road is settled for the near slot: known, missing or failed.
 * @param minutes how long the slots must last at least.
 */
data class SearchInputs(
    val from: LocalDateTime,
    val appointment: Appointment?,
    val date: LocalDate?,
    val months: Map<YearMonth, PeriodSchedule>,
    val customer: String?,
    val travel: Travel?,
    val nearness: Int,
    val roads: Map<String, Road>,
    val settled: Set<String>,
    val minutes: Int = SLOT_MINUTES,
) {
    /** The search over the months loaded, without the appointment changed, which may move. */
    fun search(): SlotSearch = SlotSearch(
        now = from,
        day = { months[YearMonth.from(it)]?.day(it, appointment?.id) },
        changed = appointment?.let { appointment -> date?.let { ChangedSlot(it, appointment.start, appointment.end) } },
        minutes = minutes,
    )

    /**
     * Whether the appointments of a customer are near the customer chosen; null for a customer whose road is not
     * settled yet. Null without a customer or before the settings are known.
     */
    private fun nearness(): ((String) -> Boolean?)? {
        val customer = customer
        val travel = travel
        if (customer == null || travel == null) return null
        val near = isNear(customer, roads, travel, nearness)
        return { other -> if (other == customer || other in roads || other in settled) near(other) else null }
    }

    /** The two suggestions, and whether the near one waits for roads not asked yet. */
    fun result(): SearchResult {
        val search = search()
        val lastDay = search.end.minusDays(1)
        val earliest =
            if (search.ready) search.nextFreeSlot()?.let(Suggestion::Slot) ?: Suggestion.None else Suggestion.Searching
        val nearness = nearness()
        val near = if (search.ready && nearness != null) search.nextNearSlot(nearness) else null
        val nearSuggestion =
            when {
                !search.ready -> Suggestion.Searching
                customer == null -> Suggestion.NoCustomer
                near is NearSearch.Found -> Suggestion.Slot(near.slot)
                near == NearSearch.None -> Suggestion.None
                else -> Suggestion.Searching
            }
        return SearchResult(
            search,
            NextSlots(earliest, nearSuggestion, lastDay),
            nearUnknown =
            near == NearSearch.Unknown,
        )
    }
}

/** The suggestions of the form, the search they come from, and whether the near one waits for more roads. */
class SearchResult(val search: SlotSearch, val slots: NextSlots, val nearUnknown: Boolean)

/** Looks for the next free slots once for each change of what they depend on. */
internal class NextSlotsMemo {
    private var last: Pair<SearchInputs, SearchResult>? = null

    fun of(inputs: SearchInputs?): SearchResult? = inputs?.let {
        last?.takeIf { (before, _) -> before == it }?.second ?: it.result().also { result -> last = it to result }
    }
}
