package com.gbetton.ramonage.feature.appointments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class NextSlotsSearchTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val agenda = FakeAgenda(PeriodSchedule(workingHours, emptyMap(), emptyMap()), monday.atTime(7, 0))
    private val months = (0L..3L).map { FreeMonth(YearMonth.of(2026, 12).plusMonths(it)) }
    private val inputs =
        SearchInputs(
            from = monday,
            freeDays = months.associateWith { agenda.freeDays(it, exceptId = null) },
            minutes = SLOT_MINUTES,
            customer = null,
            travel = Travel.DISTANCE,
            nearness = 10,
            roads = emptyMap(),
            settled = emptySet(),
        )

    @Test
    fun `looks for the slots once the months are loaded, and for the near one once a customer is chosen`() {
        val loading = inputs.copy(freeDays = emptyMap()).result().slots
        assertEquals(Suggestion.Searching, loading.earliest)
        assertEquals(Suggestion.Searching, loading.near)
        // Those of another duration do not count.
        assertEquals(Suggestion.Searching, inputs.copy(minutes = 60).result().slots.earliest)

        val slot = Suggestion.Slot(SuggestedSlot(monday, minutesOf("08:00")))
        assertEquals(NextSlots(slot, Suggestion.NoCustomer, LocalDate.of(2027, 3, 13)), inputs.result().slots)
        assertEquals(slot, inputs.copy(customer = "c").result().slots.near)
        assertEquals(Suggestion.Searching, inputs.copy(customer = "c", travel = null).result().slots.near)
    }

    @Test
    fun `looks for the slots again only when what they depend on changes`() {
        val memo = NextSlotsMemo()
        val first = memo.of(inputs)

        assertSame(first, memo.of(inputs.copy()))
        assertNotSame(first, memo.of(inputs.copy(nearness = 20)))
    }
}
