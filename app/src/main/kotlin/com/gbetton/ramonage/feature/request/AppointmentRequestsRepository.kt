package com.gbetton.ramonage.feature.request

import com.gbetton.ramonage.api.AppointmentRequestsApi
import com.gbetton.ramonage.api.model.AppointmentRequestAcceptance
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.api.model.WaitingAppointmentRequest
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.apiCallWithoutContent
import com.gbetton.ramonage.core.network.map
import com.gbetton.ramonage.feature.appointments.AppointmentCustomer
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.feature.appointments.DAY_MINUTES
import com.gbetton.ramonage.feature.appointments.FRANCE
import com.gbetton.ramonage.feature.appointments.MINUTES_PER_HOUR
import com.gbetton.ramonage.feature.appointments.startText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.OffsetDateTime
import com.gbetton.ramonage.api.model.RequestedSlot as ApiRequestedSlot

/**
 * An appointment that a customer asks for, waiting for an answer.
 *
 * @param slots when it could be, one to three, in the customer's order of preference.
 * @param message what the customer added; null when there is nothing.
 */
data class AppointmentRequest(
    val id: String,
    val customer: AppointmentCustomer,
    val services: List<ServiceKind>,
    val slots: List<RequestedSlot>,
    val message: String?,
    val sentAt: OffsetDateTime,
) {
    /** The place of the first slot that can still be given, from 0; null without any. */
    val firstFreeSlot: Int?
        get() = slots.indexOfFirst { it.free }.takeIf { it >= 0 }
}

/** Whether a slot can still be given: not once an appointment is over it, even in part, nor once it has started. */
enum class SlotState { FREE, TAKEN, PAST }

/** A slot asked for: its day and, in minutes of that day, its [start] and its [end], in France. */
data class RequestedSlot(val date: LocalDate, val start: Int, val end: Int, val state: SlotState) {
    val free: Boolean
        get() = state == SlotState.FREE
}

/** Reads the appointments that the customers ask for, and answers them, through the back end. */
class AppointmentRequestsRepository(
    private val api: AppointmentRequestsApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** All the requests that wait for an answer, the oldest first, as the back end gives them. */
    suspend fun waiting(): ApiResult<List<AppointmentRequest>> = withContext(ioDispatcher) {
        apiCall { api.listAppointmentRequests() }.map { list -> list.map { it.toRequest() } }
    }

    /**
     * Accepts [slot] of the request [id]: the back end makes the appointment and closes the request, or changes
     * nothing. Gives the appointment.
     */
    suspend fun accept(id: String, slot: RequestedSlot): ApiResult<AppointmentStart> = withContext(ioDispatcher) {
        val acceptance = AppointmentRequestAcceptance(startText(slot.date, slot.start))
        apiCall { api.acceptAppointmentRequest(id, acceptance) }.map { AppointmentStart(it.id, slot.date, slot.start) }
    }

    /** Refuses the request [id]: the back end closes it without an appointment. */
    suspend fun refuse(id: String): ApiResult<Unit> = withContext(ioDispatcher) {
        apiCallWithoutContent { api.refuseAppointmentRequest(id) }
    }
}

private fun WaitingAppointmentRequest.toRequest() = AppointmentRequest(
    id = id,
    customer =
    AppointmentCustomer(
        id = customer.id,
        firstName = customer.firstName?.takeIf { it.isNotBlank() },
        lastName = customer.lastName,
        phone = customer.phone,
        address = customer.address,
    ),
    services = services.sortedBy { it.ordinal },
    slots = slots.map { it.toSlot() },
    message = message?.takeIf { it.isNotBlank() },
    sentAt = OffsetDateTime.parse(sentAt),
)

private fun ApiRequestedSlot.toSlot(): RequestedSlot {
    val startsAt = OffsetDateTime.parse(startsAt).atZoneSameInstant(FRANCE)
    val start = startsAt.hour * MINUTES_PER_HOUR + startsAt.minute
    return RequestedSlot(
        date = startsAt.toLocalDate(),
        start = start,
        end = minOf(start + durationMinutes, DAY_MINUTES),
        state =
        when (state) {
            ApiRequestedSlot.State.FREE -> SlotState.FREE
            ApiRequestedSlot.State.TAKEN -> SlotState.TAKEN
            ApiRequestedSlot.State.PAST -> SlotState.PAST
        },
    )
}
