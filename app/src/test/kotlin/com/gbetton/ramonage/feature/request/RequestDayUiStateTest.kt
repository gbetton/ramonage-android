package com.gbetton.ramonage.feature.request

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.feature.appointments.appointment
import com.gbetton.ramonage.feature.appointments.minutesOf
import com.gbetton.ramonage.feature.request.RequestDayUiState.Companion.ASKED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestDayUiStateTest {
    private val requests = AppointmentRequestsUiState(sampleAppointmentRequests)
    private val state =
        RequestDayUiState(requests, sampleAppointmentRequests[0], sampleRequestDay, sampleRequestRoads)
    private val booked = checkNotNull(sampleRequestDay.schedule)

    private fun withDay(vararg appointments: String) = state.copy(
        day =
        sampleRequestDay.copy(
            schedule =
            booked.copy(appointments = appointments.map { it.split("-") }.map { appointment(it[0], it[1], it[2]) }),
        ),
    )

    @Test
    fun `puts the slot chosen among the appointments of its day`() {
        assertEquals(
            listOf("Martin-08:00", ASKED, "Girard-13:30", "Simon-15:30"),
            state.schedule()?.appointments?.map { it.id },
        )
        assertEquals("Martin-08:00" to "Girard-13:30", state.around().let { it.first?.id to it.second?.id })
    }

    @Test
    fun `has nobody around the slot of an empty day, and takes the appointments that touch it`() {
        assertEquals(null to null, withDay().around())

        val touching = withDay("09:00-10:00-Avant", "12:00-13:00-Après")

        assertEquals(
            "Avant" to "Après",
            touching.around().let {
                it.first?.customer?.lastName to
                    it.second?.customer?.lastName
            },
        )
        assertEquals(3, touching.schedule()?.appointments?.size)
    }

    @Test
    fun `leaves out a slot taken since the requests were loaded`() {
        val taken = withDay("08:00-09:00-Martin", "11:30-12:00-Girard")

        assertEquals(listOf("Martin-08:00", "Girard-11:30"), taken.schedule()?.appointments?.map { it.id })
        assertEquals(null to null, taken.around())
        assertEquals(36_000, taken.roadAfter("Martin-08:00")?.meters)
    }

    @Test
    fun `shows the day from the appointment before the slot, or from an hour above it when that is far`() {
        assertEquals(minutesOf("08:00"), state.top())
        assertEquals(minutesOf("09:00"), withDay().top())
        val afternoon = state.copy(requests = requests.copy(picked = mapOf("a1" to 1)))
        assertEquals(minutesOf("13:00"), afternoon.copy(day = withDay("08:00-09:00-Martin").day).top())
    }

    @Test
    fun `goes through the slot on the road, and keeps the other roads of the day`() {
        assertEquals(18_000, state.roadAfter("Martin-08:00")?.meters)
        assertEquals(5_200, state.roadAfter(ASKED)?.meters)
        assertEquals(24_000, state.roadAfter("Girard-13:30")?.meters)
        assertNull(state.roadAfter("Simon-15:30"))
        // Not the road to the next appointment, which the slot would come before.
        assertNull(state.copy(roads = RequestRoads()).roadAfter("Martin-08:00"))
    }

    @Test
    fun `shows the day of the first slot, as it is, when none is free`() {
        val past = state.copy(request = sampleAppointmentRequests[2])

        assertNull(past.chosen)
        assertEquals(sampleAppointmentRequests[2].slots[0], past.slot)
        assertEquals(booked, past.schedule())
        assertEquals(36_000, past.roadAfter("Martin-08:00")?.meters)
    }

    @Test
    fun `tells a request that no longer waits from one not loaded yet`() {
        val gone = state.copy(request = null)

        assertTrue(gone.answered)
        assertFalse(gone.copy(requests = requests.copy(loading = true)).answered)
        assertFalse(gone.copy(requests = AppointmentRequestsUiState()).answered)
        assertFalse(state.answered)
        val failed = requests.copy(error = ApiError.Network)
        assertEquals(ApiError.Network, gone.copy(requests = failed).error)
        assertNull(state.copy(requests = failed).error)
    }
}
