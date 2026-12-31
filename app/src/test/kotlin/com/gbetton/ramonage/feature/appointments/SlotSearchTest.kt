package com.gbetton.ramonage.feature.appointments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SlotSearchTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val tuesday = monday.plusDays(1)
    private val favre = appointment("10:30", "11:30", "Favre", "Lucien", "Sevrier")
    private val martin = appointment("14:00", "15:00", "Martin", "Élise", "Talloires-Montmin")
    private val full = day(appointment("08:00", "17:30"))

    /** Every day full but those given. */
    private fun search(days: Map<LocalDate, DaySchedule>, minutes: Int = SLOT_MINUTES) =
        SlotSearch(monday) { date -> (days[date] ?: full).freeDay(minutes) }

    private fun day(vararg appointments: Appointment, absences: List<Absence> = emptyList()) =
        DaySchedule(workingHours, appointments.toList(), absences)

    @Test
    fun `searches today and the next 3 months, once they are loaded`() {
        val search = search(emptyMap())

        assertEquals(LocalDate.of(2027, 3, 14), search.end)
        assertEquals((0L..3L).map { YearMonth.of(2026, 12).plusMonths(it) }, search.months)
        assertTrue(search.ready)
        assertFalse(SlotSearch(monday) { date -> full.freeDay().takeIf { date == monday } }.ready)
    }

    @Test
    fun `suggests the earliest slot that the back end suggests`() {
        val absent = Absence(minutesOf("08:00"), minutesOf("10:30"), "Formation")

        assertEquals(
            SuggestedSlot(monday, minutesOf("11:30")),
            search(mapOf(monday to day(favre, absences = listOf(absent)))).nextFreeSlot(),
        )
        assertEquals(
            SuggestedSlot(tuesday, minutesOf("08:00")),
            search(mapOf(monday to day(favre, martin), tuesday to day()), minutes = 240).nextFreeSlot(),
        )
        assertNull(search(emptyMap()).nextFreeSlot())
    }

    @Test
    fun `suggests the earliest slot beside a near appointment, once every earlier one is known to be far`() {
        val days = mapOf(monday to day(appointment("08:00", "10:30"), favre, martin), tuesday to day())
        val search = search(days)

        assertEquals(NearSearch.Unknown, search.nextNearSlot { null })
        assertEquals(
            NearSearch.Found(SuggestedSlot(monday, minutesOf("11:30"))),
            search.nextNearSlot { it == favre.customer.id },
        )
        // Martin is near: the slot before his appointment comes first in the afternoon.
        assertEquals(
            NearSearch.Found(SuggestedSlot(monday, minutesOf("13:30"))),
            search.nextNearSlot { it == martin.customer.id },
        )
        // Nobody near on Monday: the whole free Tuesday is near.
        assertEquals(NearSearch.Found(SuggestedSlot(tuesday, minutesOf("08:00"))), search.nextNearSlot { false })
        assertEquals(NearSearch.None, search(emptyMap()).nextNearSlot { false })
    }

    @Test
    fun `asks the roads to the customers beside the slots to suggest, in their order`() {
        val absent = Absence(minutesOf("08:00"), minutesOf("12:00"), "Formation")
        val roux = appointment("09:00", "10:00", "Roux")
        val days = mapOf(monday to day(favre, martin), tuesday to day(roux, martin, absences = listOf(absent)))

        assertEquals(listOf(favre.customer.id, martin.customer.id), search(days).customersBesideSlots())
    }
}
