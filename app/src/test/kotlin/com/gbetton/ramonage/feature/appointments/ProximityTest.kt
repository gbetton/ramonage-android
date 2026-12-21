package com.gbetton.ramonage.feature.appointments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProximityTest {
    private fun day(vararg appointments: Appointment, absences: List<Absence> = emptyList()) =
        DaySchedule(workingHours, appointments.toList(), absences)

    private val nearFavre: (String) -> Boolean = { it == "customer-Favre" }

    @Test
    fun `counts the absences as free time in the form`() {
        val slots = day(absences = listOf(Absence(null, null, "Congés"))).slots()

        assertTrue(slots.filter { it.start in workingHours.morning }.all { it is DaySegment.Free })
    }

    @Test
    fun `tells free, busy and full half-days before the roads are known`() {
        assertEquals(DayState(PeriodState.FREE, PeriodState.FREE), day().availability())
        assertEquals(
            DayState(PeriodState.FULL, PeriodState.BUSY),
            day(appointment("08:00", "12:00"), appointment("14:00", "15:00", "Favre")).availability(),
        )
        assertTrue(day(appointment("08:00", "12:00"), appointment("13:30", "17:30", "Favre")).availability().full)
    }

    @Test
    fun `finds the free slots beside a near appointment of the same half-day, and every slot of an empty one`() {
        val schedule = day(appointment("09:00", "10:00", "Favre"), appointment("11:00", "11:30", "Martin"))

        val near = nearSlots(schedule.slots(), workingHours, nearFavre)

        assertEquals(setOf("08:00", "08:30", "10:00", "10:30").map(::minutesOf).toSet() + afternoon(), near)
    }

    @Test
    fun `finds the appointments just before or after a free slot, even during an absence, but not beside the break`() {
        val schedule =
            day(
                appointment("08:00", "09:00", "Durand"),
                appointment("09:00", "10:00", "Favre"),
                appointment("10:30", "12:00", "Martin"),
                appointment("13:30", "14:30", "Perrin"),
                appointment("14:30", "16:30", "Roux"),
                absences = listOf(Absence(minutesOf("16:30"), minutesOf("17:30"), "Formation")),
            )

        val beside = besideFreeSlots(schedule.slots())

        assertEquals(listOf("Favre", "Martin", "Roux"), beside.map { it.customer.lastName })
        assertEquals(beside.map { it.customer.id }, customersBesideFreeSlots(schedule.slots(), workingHours))
    }

    @Test
    fun `finds the appointments around a start, in its half-day only`() {
        val morning = appointment("09:00", "10:00", "Favre")
        val late = appointment("11:00", "11:30", "Martin")
        val slots = day(morning, late, appointment("15:00", "16:00", "Roux")).slots()

        assertEquals(morning to late, neighbors(slots, workingHours, minutesOf("10:00")))
        assertEquals(late to null, neighbors(slots, workingHours, minutesOf("11:30")))
        assertEquals(null to null, neighbors(slots, workingHours, minutesOf("12:30")))
    }

    @Test
    fun `asks the roads to the customers of the half-days with a free slot only`() {
        val schedule =
            day(appointment("08:00", "12:00", "Favre"), appointment("14:00", "15:00", "Martin"))

        assertEquals(listOf("customer-Martin"), customersBesideFreeSlots(schedule.slots(), workingHours))
    }

    @Test
    fun `tells near, far and full half-days once the roads are known`() {
        val schedule = day(appointment("08:00", "12:00", "Favre"), appointment("14:00", "15:00", "Martin"))

        assertEquals(
            DayState(PeriodState.FULL, PeriodState.FAR),
            periodsProximity(schedule.slots(), workingHours, nearFavre),
        )
        assertTrue(periodsProximity(day().slots(), workingHours, nearFavre).near)
    }

    @Test
    fun `tells near the customer itself and the roads within the maximum, in kilometers or minutes`() {
        val roads = mapOf("a" to Road(meters = 9_000, seconds = 900), "b" to Road(meters = 30_000, seconds = 1_500))

        val byDistance = isNear("me", roads, Travel.DISTANCE, 10)
        val byTime = isNear("me", roads, Travel.TIME, 20)

        assertTrue(byDistance("me"))
        assertTrue(byDistance("a"))
        assertFalse(byDistance("b"))
        assertFalse(byDistance("unknown"))
        assertTrue(byTime("a"))
        assertFalse(byTime("b"))
    }

    private fun afternoon() = (minutesOf("13:30") until minutesOf("17:30") step SLOT_MINUTES).toSet()
}
