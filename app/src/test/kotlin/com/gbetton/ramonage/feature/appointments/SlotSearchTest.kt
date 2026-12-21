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

    /** Every day full but those given, Sundays left open: they must be skipped. */
    private fun search(
        days: Map<LocalDate, DaySchedule>,
        at: String = "07:00",
        changed: ChangedSlot? = null,
        loaded: Boolean = true,
        minutes: Int = SLOT_MINUTES,
    ) = SlotSearch(
        now = monday.atTime(minutesOf(at) / 60, minutesOf(at) % 60),
        day = { date -> if (!loaded) null else days[date] ?: full(date) },
        changed = changed,
        minutes = minutes,
    )

    private fun full(date: LocalDate) = DaySchedule(
        workingHours,
        if (date.dayOfWeek == java.time.DayOfWeek.SUNDAY) emptyList() else listOf(appointment("08:00", "17:30")),
        emptyList(),
    )

    private fun day(vararg appointments: Appointment, absences: List<Absence> = emptyList()) =
        DaySchedule(workingHours, appointments.toList(), absences)

    @Test
    fun `searches today and the next 3 months, without Sundays`() {
        val search = search(emptyMap())

        assertEquals(monday, search.days.first())
        assertEquals(LocalDate.of(2027, 3, 13), search.days.last())
        assertTrue(search.days.none { it.dayOfWeek == java.time.DayOfWeek.SUNDAY })
        assertEquals((0L..3L).map { YearMonth.of(2026, 12).plusMonths(it) }, search.months)
        assertFalse(search(emptyMap(), loaded = false).ready)
    }

    @Test
    fun `suggests a slot free for the whole duration, without an appointment, an absence or the break`() {
        val absent = Absence(minutesOf("14:30"), minutesOf("15:30"), "Formation")
        val days = mapOf(monday to day(favre, absences = listOf(absent)))

        assertEquals(SuggestedSlot(monday, minutesOf("08:00")), search(days, minutes = 150).nextFreeSlot())
        assertEquals(SuggestedSlot(monday, minutesOf("13:30")), search(days, "10:00", minutes = 60).nextFreeSlot())
        assertEquals(SuggestedSlot(monday, minutesOf("15:30")), search(days, "10:00", minutes = 90).nextFreeSlot())
        assertNull(search(days, minutes = 180).nextFreeSlot())
    }

    @Test
    fun `suggests the earliest free half hour from now on, out of the absences`() {
        val absent = Absence(minutesOf("09:30"), minutesOf("10:30"), "Formation")

        assertEquals(
            SuggestedSlot(monday, minutesOf("11:30")),
            search(mapOf(monday to day(favre, absences = listOf(absent))), at = "09:10").nextFreeSlot(),
        )
        assertEquals(SuggestedSlot(monday, minutesOf("08:00")), search(mapOf(monday to day(favre))).nextFreeSlot())
        assertNull(search(emptyMap()).nextFreeSlot())
    }

    @Test
    fun `never suggests the slot of the appointment changed, though the time around it is free`() {
        val changed = ChangedSlot(monday, minutesOf("08:00"), minutesOf("09:00"))

        assertEquals(
            SuggestedSlot(monday, minutesOf("09:00")),
            search(mapOf(monday to day()), changed = changed).nextFreeSlot(),
        )
    }

    @Test
    fun `suggests the earliest slot beside a near appointment, once every earlier one is known to be far`() {
        val days = mapOf(monday to day(favre, appointment("08:00", "10:30"), martin), tuesday to day())
        val search = search(days)

        assertEquals(NearSearch.Unknown, search.nextNearSlot { null })
        assertEquals(
            NearSearch.Found(SuggestedSlot(monday, minutesOf("11:30"))),
            search.nextNearSlot { it == favre.customer.id },
        )
        // Martin is near: the slot before his appointment comes first in the afternoon.
        assertEquals(
            NearSearch.Found(SuggestedSlot(monday, minutesOf("13:30"))),
            search.nextNearSlot { if (it == martin.customer.id) true else false },
        )
        // Nobody near on Monday: the whole free Tuesday is near.
        assertEquals(NearSearch.Found(SuggestedSlot(tuesday, minutesOf("08:00"))), search.nextNearSlot { false })
        assertEquals(NearSearch.None, search(emptyMap()).nextNearSlot { false })
    }

    @Test
    fun `asks the roads to the customers beside the free slots, in their order`() {
        val search = search(mapOf(monday to day(favre, martin), tuesday to day(martin)))

        assertEquals(listOf(favre.customer.id, martin.customer.id), search.customersBesideSlots())
    }
}
