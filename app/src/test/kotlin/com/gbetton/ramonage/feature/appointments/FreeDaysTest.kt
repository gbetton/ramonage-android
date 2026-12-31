package com.gbetton.ramonage.feature.appointments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FreeDaysTest {
    private val favre = appointment("09:00", "10:00", "Favre")
    private val away = Absence(minutesOf("10:30"), minutesOf("12:00"), "Formation")
    private val schedule = DaySchedule(workingHours, listOf(favre), listOf(away))

    @Test
    fun `tells until when a time is free in its half-day, absences included`() {
        val day = schedule.freeDay()

        assertEquals(minutesOf("09:00"), day.freeUntil(minutesOf("08:30")))
        assertEquals(minutesOf("12:00"), day.freeUntil(minutesOf("10:00")))
        assertNull(day.freeUntil(minutesOf("09:30")))
    }

    @Test
    fun `cuts the day of the form with the free half hours given, those of an absence included`() {
        val segments = schedule.formDay().segments

        assertEquals(
            listOf("08:00", "08:30", "10:00", "10:30", "11:00", "11:30"),
            segments.filterIsInstance<DaySegment.Free>().map { timeText(it.start) }.take(6),
        )
        assertEquals(DaySegment.Booked(favre), segments[2])
        assertEquals(DaySegment.Break(minutesOf("12:00"), minutesOf("13:30")), segments[7])
        assertEquals(setOf("10:30", "11:00", "11:30"), schedule.freeDay().absences.keys.map(::timeText).toSet())
    }

    @Test
    fun `does not show free a working time that the back end does not give`() {
        val none = FreePeriod(PeriodState.FULL, emptyList())
        val day = FormDay(schedule, FreeDay(none, none))

        assertEquals(emptyList<DaySegment>(), day.segments.filterIsInstance<DaySegment.Free>())
    }
}
