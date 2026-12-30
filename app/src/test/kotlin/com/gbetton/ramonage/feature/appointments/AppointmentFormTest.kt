package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.model.ServiceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AppointmentFormTest {
    private fun times(vararg times: String) = times.map(::minutesOf)

    @Test
    fun `offers every half hour of the working hours as a start, but their ends, and keeps the current one`() {
        val starts = startOptions(workingHours, minutesOf("08:00"))

        assertEquals(
            times("08:00", "08:30", "11:30", "13:30", "17:00"),
            starts.filterIndexed { i, _ ->
                i in
                    listOf(0, 1, 7, 8, 15)
            },
        )
        assertEquals(16, starts.size)
        assertEquals(times("07:15", "08:00"), startOptions(workingHours, minutesOf("07:15")).take(2))
    }

    @Test
    fun `offers the ends after the start until the end of its period, or of the day outside the working hours`() {
        assertEquals(times("11:00", "11:30", "12:00"), endOptions(workingHours, minutesOf("10:30"), null))
        assertEquals(
            times("11:00", "11:30", "12:00", "14:00"),
            endOptions(workingHours, minutesOf("10:30"), minutesOf("14:00")),
        )
        assertEquals(times("23:00", "23:30"), endOptions(workingHours, minutesOf("22:30"), null))
    }

    @Test
    fun `proposes an end after the time of the services, or at the end of the period`() {
        assertEquals(minutesOf("10:00"), proposedEnd(workingHours, minutesOf("09:00"), minutes = 60))
        assertEquals(minutesOf("12:00"), proposedEnd(workingHours, minutesOf("09:00"), minutes = 180))
        assertEquals(minutesOf("12:00"), proposedEnd(workingHours, minutesOf("11:30"), minutes = 60))
        assertNull(proposedEnd(workingHours, minutesOf("23:30"), minutes = 60))
    }

    @Test
    fun `keeps the end chosen while it can follow the new start, and proposes one otherwise`() {
        assertEquals(
            minutesOf("11:30"),
            endAfter(workingHours, minutesOf("09:00"), minutes = 60, chosen = minutesOf("11:30")),
        )
        assertEquals(
            minutesOf("10:00"),
            endAfter(workingHours, minutesOf("09:00"), minutes = 60, chosen = null),
        )
        assertEquals(
            minutesOf("15:00"),
            endAfter(workingHours, minutesOf("14:00"), minutes = 60, chosen = minutesOf("11:30")),
        )
    }

    @Test
    fun `tells a missing end, or one not after the start`() {
        val values = newFormValues(
            LocalDate.of(2026, 12, 14),
            null,
        ).copy(start = minutesOf("09:00"), end = minutesOf("10:30"))

        assertEquals(90, values.duration)
        assertNull(values.endError())
        assertEquals(EndError.MISSING, values.copy(end = null).endError())
        assertEquals(EndError.NOT_AFTER_START, values.copy(end = minutesOf("09:00")).endError())
    }

    @Test
    fun `tells a missing customer, start and end, as the web does`() {
        val values = newFormValues(LocalDate.of(2026, 12, 14), null)

        assertEquals(
            FormErrors(customerMissing = true, servicesMissing = false, startMissing = true, end = EndError.MISSING),
            values.errors(),
        )
        assertNull(values.duration)
        val customer = appointment("09:00", "10:00").customer
        val filled = values.copy(customer = customer, start = minutesOf("09:00"), end = minutesOf("10:00"))
        assertTrue(filled.errors().none)
        val without = filled.copy(services = emptyList()).errors()
        assertTrue(without.servicesMissing)
        assertFalse(without.none)
        assertEquals(EndError.MISSING, values.copy(end = null, start = minutesOf("09:00")).endError())
    }

    @Test
    fun `opens a new form for a chimney sweeping, as on the web`() {
        assertEquals(listOf(ServiceKind.CHIMNEY_SWEEPING), newFormValues(LocalDate.of(2026, 12, 14), null).services)
    }

    @Test
    fun `offers no end before the start is chosen`() {
        assertEquals(emptyList<Int>(), endOptions(workingHours, null, null))
    }

    @Test
    fun `opens the form with the appointment's services, day, times and notes`() {
        val appointment = appointment(
            "09:00",
            "10:00",
        ).copy(services = listOf(ServiceKind.ROOF_CLEANING), notes = "Portail")

        assertEquals(
            AppointmentFormValues(
                appointment.customer,
                listOf(ServiceKind.ROOF_CLEANING),
                LocalDate.of(2026, 12, 14),
                minutesOf("09:00"),
                minutesOf("10:00"),
                "Portail",
            ),
            formValues(appointment, LocalDate.of(2026, 12, 14)),
        )
    }
}
