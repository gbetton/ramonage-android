package com.gbetton.ramonage.feature.request

import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.feature.appointments.AppointmentCustomer
import com.gbetton.ramonage.feature.appointments.minutesOf
import java.time.LocalDate
import java.time.OffsetDateTime

/** A slot of a request, on [date], "2026-12-17", from [start] to [end], "10:00". */
fun slot(date: String, start: String, end: String, state: SlotState = SlotState.FREE) =
    RequestedSlot(LocalDate.parse(date), minutesOf(start), minutesOf(end), state)

/** Made-up requests, the oldest first, as the back end gives them. */
val sampleAppointmentRequests =
    listOf(
        AppointmentRequest(
            id = "a1",
            customer =
            AppointmentCustomer("c1", "Camille", "Durand", "06 39 98 00 01", "12 Rue des Lilas 74000 Annecy"),
            services = listOf(ServiceKind.ROOF_CLEANING),
            slots =
            listOf(
                slot("2026-12-17", "10:00", "12:00"),
                slot("2026-12-18", "14:00", "16:00"),
                slot("2026-12-22", "15:30", "17:30"),
            ),
            message = "Sonnez au portail, la maison est au fond de la cour.",
            sentAt = OffsetDateTime.parse("2026-12-11T17:05:00Z"),
        ),
        AppointmentRequest(
            id = "a2",
            customer =
            AppointmentCustomer("c4", "Hugo", "Roux", "06 39 98 00 04", "3 Rue du Lac 74940 Annecy-le-Vieux"),
            services = listOf(ServiceKind.CHIMNEY_SWEEPING),
            slots =
            listOf(
                slot("2026-12-18", "09:00", "10:00", SlotState.TAKEN),
                slot("2026-12-16", "15:00", "16:00"),
            ),
            message = null,
            sentAt = OffsetDateTime.parse("2026-12-12T08:12:00Z"),
        ),
        AppointmentRequest(
            id = "a3",
            customer = AppointmentCustomer("c5", null, "Bernard", "", "5 Rue de la Saulne 74230 Thônes"),
            services = listOf(ServiceKind.CHIMNEY_SWEEPING, ServiceKind.ROOF_CLEANING),
            slots = listOf(slot("2026-12-13", "10:00", "13:00", SlotState.PAST)),
            message = null,
            sentAt = OffsetDateTime.parse("2026-12-12T10:30:00Z"),
        ),
    )
