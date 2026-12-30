package com.gbetton.ramonage.feature.request

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.feature.appointments.Appointment
import com.gbetton.ramonage.feature.appointments.DaySchedule
import com.gbetton.ramonage.feature.appointments.DayUiState
import com.gbetton.ramonage.feature.appointments.MINUTES_PER_HOUR
import com.gbetton.ramonage.feature.appointments.Road

/**
 * The day of a slot of a request.
 *
 * @param requests the requests, among which is the one shown.
 * @param request the one shown; null until loaded, or once it no longer waits for an answer.
 * @param day the agenda of the day of the slot.
 * @param roads the roads to the customer and from there.
 */
data class RequestDayUiState(
    val requests: AppointmentRequestsUiState,
    val request: AppointmentRequest?,
    val day: DayUiState = DayUiState(),
    val roads: RequestRoads = RequestRoads(),
) {
    /** The place of the slot chosen, from 0; null when none is free. */
    val chosen: Int?
        get() = request?.let(requests::chosenSlot)

    /** The slot chosen; without any, the first one, whose day is shown all the same, as on the web. */
    val slot: RequestedSlot?
        get() = request?.slots?.getOrNull(chosen ?: 0)

    /** Whether the request was answered or cancelled elsewhere: the last requests loaded do not have it. */
    val answered: Boolean
        get() = request == null && requests.requests != null && !requests.loading &&
            requests.outcome?.result?.done != true

    /** Why the last answer changed nothing. Once an answer is saved, the app goes back to the requests instead. */
    val failure: AnswerOutcome?
        get() = requests.outcome?.takeUnless { it.result.done }

    /** Why the request could not be loaded, unless it is shown. */
    val error: ApiError?
        get() = requests.error.takeIf { request == null }

    /** The day with the slot chosen in it, as an appointment [ASKED]; as it is when there is none, or no room. */
    fun schedule(): DaySchedule? = day.schedule?.let { booked ->
        asked()?.let { booked.copy(appointments = (booked.appointments + it).sortedBy(Appointment::start)) } ?: booked
    }

    /** The appointments just before and just after the slot chosen, on its day. */
    fun around(): Pair<Appointment?, Appointment?> {
        val slot = asked() ?: return null to null
        return booked().lastOrNull { it.end <= slot.start } to booked().firstOrNull { it.start >= slot.end }
    }

    /** Where the day shows from, in minutes: the appointment before the slot, or an hour above it when that is far. */
    fun top(): Int? = slot?.let { slot ->
        around().first?.start?.takeIf { slot.start - it <= MAX_ABOVE } ?: (slot.start - MINUTES_PER_HOUR)
    }

    /** The road after the appointment [id]: around the slot chosen, by its customer; else to the next appointment. */
    fun roadAfter(id: String): Road? = when {
        id == ASKED -> roads.fromCustomer
        id == around().first?.id -> roads.toCustomer
        else -> day.travels?.roads?.get(id)
    }

    /** The slot chosen; null when it was taken since the requests were loaded, which the next load will say. */
    private fun asked(): Appointment? = request?.let { request ->
        chosen?.let { request.slots[it] }
            ?.takeUnless { slot -> booked().any { it.start < slot.end && it.end > slot.start } }
            ?.let { Appointment(ASKED, it.start, it.end, request.customer, request.services) }
    }

    private fun booked(): List<Appointment> = day.schedule?.appointments.orEmpty()

    companion object {
        /** The id of the slot chosen among the appointments of its day. */
        const val ASKED = "asked"

        /** Higher above the slot, in minutes, an appointment would leave too little room for the slot on the screen. */
        private const val MAX_ABOVE = 150
    }
}
