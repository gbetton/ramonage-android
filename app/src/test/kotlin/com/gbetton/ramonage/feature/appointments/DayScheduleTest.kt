package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.feature.appointments.DaySegment.Absent
import com.gbetton.ramonage.feature.appointments.DaySegment.Booked
import com.gbetton.ramonage.feature.appointments.DaySegment.Break
import com.gbetton.ramonage.feature.appointments.DaySegment.Free
import com.gbetton.ramonage.feature.appointments.DaySegment.Outside
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DayScheduleTest {
    private fun m(time: String) = minutesOf(time)

    private fun free(start: String) = Free(m(start), m(start) + SLOT_MINUTES)

    @Test
    fun `cuts a day without appointments into free half hours, with the break between`() {
        val segments = DaySchedule(workingHours, emptyList(), emptyList()).segments()

        assertEquals(16, segments.count { it is Free })
        assertEquals(free("08:00"), segments.first())
        assertEquals(Break(m("12:00"), m("13:30")), segments[8])
        assertEquals(free("17:00"), segments.last())
    }

    @Test
    fun `shows each appointment as one segment, between the free half hours`() {
        val durand = appointment("08:00", "09:00")
        val favre = appointment("09:30", "10:30", "Favre")
        val segments = DaySchedule(workingHours, listOf(durand, favre), emptyList()).segments()

        assertEquals(
            listOf(Booked(durand), free("09:00"), Booked(favre), free("10:30"), free("11:00"), free("11:30")),
            segments.take(6),
        )
    }

    @Test
    fun `stops a free time at an appointment that starts off the half hour`() {
        val durand = appointment("08:15", "09:00")
        val segments = DaySchedule(workingHours, listOf(durand), emptyList()).segments()

        assertEquals(listOf(Free(m("08:00"), m("08:15")), Booked(durand), free("09:00")), segments.take(3))
    }

    @Test
    fun `widens the day to an appointment outside the working hours`() {
        val early = appointment("07:00", "07:30")
        val late = appointment("18:00", "19:00")
        val segments = DaySchedule(workingHours, listOf(early, late), emptyList()).segments()

        assertEquals(listOf(Booked(early), Outside(m("07:30"), m("08:00")), free("08:00")), segments.take(3))
        assertEquals(listOf(Outside(m("17:30"), m("18:00")), Booked(late)), segments.takeLast(2))
    }

    @Test
    fun `shows an absence instead of the free half hours it takes, one segment for each run`() {
        val segments = sampleDay.segments()
        val training = sampleDay.absences.single()

        assertEquals(Absent(m("15:30"), m("17:30"), training), segments.last())
        assertEquals(Booked(sampleDay.appointments.last()), segments[segments.lastIndex - 1])
    }

    @Test
    fun `keeps an appointment booked during an absence`() {
        val day = Absence(start = null, end = null, text = "Congés")
        val durand = appointment("10:00", "11:00")
        val segments = DaySchedule(workingHours, listOf(durand), listOf(day)).segments()

        assertEquals(
            listOf(
                Absent(m("08:00"), m("10:00"), day),
                Booked(durand),
                Absent(m("11:00"), m("12:00"), day),
                Break(m("12:00"), m("13:30")),
                Absent(m("13:30"), m("17:30"), day),
            ),
            segments,
        )
    }

    @Test
    fun `finds the town after the postal code`() {
        assertEquals("Annecy", townOf("12 Rue des Lilas 74000 Annecy"))
        assertEquals("Talloires-Montmin", townOf(" 3 Avenue du Lac 74290 Talloires-Montmin "))
        assertEquals("Lieu-dit Les Granges", townOf("Lieu-dit Les Granges"))
    }

    @Test
    fun `writes the times as the back end does`() {
        assertEquals("09:05", timeText(9 * 60 + 5))
        assertEquals(13 * 60 + 30, minutesOf("13:30"))
    }

    @Test
    fun `counts today in France`() {
        assertEquals(LocalDate.now(ZoneId.of("Europe/Paris")), today())
    }

    @Test
    fun `stops the break, the outside time and the free time at the next appointment or working hours`() {
        val beforeBreak = appointment("11:00", "11:45")
        val inBreak = appointment("12:20", "12:50", "Favre")
        val late = appointment("17:40", "18:10", "Martin")
        val later = appointment("18:20", "18:50", "Roux")
        val segments = DaySchedule(workingHours, listOf(beforeBreak, inBreak, late, later), emptyList()).segments()

        assertEquals(
            listOf(
                Booked(beforeBreak),
                Free(m("11:45"), m("12:00")),
                Break(m("12:00"), m("12:20")),
                Booked(inBreak),
                Break(m("12:50"), m("13:30")),
            ),
            segments.subList(segments.indexOf(Booked(beforeBreak)), segments.indexOf(Booked(inBreak)) + 2),
        )
        assertEquals(
            listOf(Outside(m("17:30"), m("17:40")), Booked(late), Outside(m("18:10"), m("18:20")), Booked(later)),
            segments.takeLast(4),
        )
        segments.zipWithNext().forEach { (a, b) -> assertEquals(a.end, b.start) }
    }

    @Test
    fun `makes one period of a run of free time, without the time outside the working hours`() {
        val day = DaySchedule(workingHours, listOf(appointment("19:00", "20:00")), emptyList())

        assertEquals(
            listOf("08:00" to "12:00", "12:00" to "13:30", "13:30" to "17:30", "19:00" to "20:00"),
            day.periods().map { timeText(it.start) to timeText(it.end) },
        )
    }
}
