package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.model.ServiceKind
import java.time.LocalDate

/**
 * The fields of the form of an appointment, as chosen: its customer, what it is for, its day, its start and its end in
 * minutes of the day, in France, and its notes as typed. [customer] and [start] are null until chosen; [services], in
 * the order of [ServiceKind], is empty while none is chosen; [end] is null until chosen, or when no end can follow the
 * start.
 */
data class AppointmentFormValues(
    val customer: AppointmentCustomer?,
    val services: List<ServiceKind>,
    val date: LocalDate,
    val start: Int?,
    val end: Int?,
    val notes: String,
) {
    /** How long the appointment lasts, in minutes, or null while the times do not give a positive duration. */
    val duration: Int?
        get() = start?.let { start -> end?.let { it - start } }?.takeIf { it > 0 }
}

/** Why the end of the form is not valid, as in ramonage-web. */
enum class EndError { MISSING, NOT_AFTER_START }

/** What is wrong with the form, as in ramonage-web: each field missing, and the end. */
data class FormErrors(
    val customerMissing: Boolean,
    val servicesMissing: Boolean,
    val startMissing: Boolean,
    val end: EndError?,
) {
    val none: Boolean
        get() = !customerMissing && !servicesMissing && !startMissing && end == null
}

/** The longest notes of an appointment, as the back end takes them. */
const val MAX_NOTES_LENGTH = 2000

/** The latest end of an appointment that starts outside the working hours: it ends on the day it starts. */
private const val LAST_END_OF_DAY = DAY_MINUTES - SLOT_MINUTES

/** The usual length of a visit: in the car, and while the time that the services take is not known. */
internal const val USUAL_MINUTES = 60

/** The form of the appointment [appointment] of the day [date]. */
fun formValues(appointment: Appointment, date: LocalDate) = AppointmentFormValues(
    customer = appointment.customer,
    services = appointment.services,
    date = date,
    start = appointment.start,
    end = appointment.end,
    notes = appointment.notes.orEmpty(),
)

/**
 * The form of a new appointment on the day [date], for a chimney sweeping until another service is chosen, for
 * [customer] if already known, over the free half hour [slot] if it was tapped in the agenda, as on the web.
 */
fun newFormValues(date: LocalDate, customer: AppointmentCustomer?, slot: DaySegment.Free? = null) =
    AppointmentFormValues(
        customer = customer,
        services = listOf(ServiceKind.CHIMNEY_SWEEPING),
        date = date,
        start = slot?.start,
        end = slot?.end,
        notes = "",
    )

/**
 * The times a start can be: every half hour of the morning and of the afternoon but their ends, and [current] if any,
 * so that an older time stays shown.
 */
fun startOptions(hours: WorkingHours, current: Int?): List<Int> = withCurrent(
    listOf(hours.morning, hours.afternoon).flatMap { (it.start until it.end step SLOT_MINUTES).toList() },
    current,
)

/** The times an end can be: those after [start], within its period, and [current] if any; none before the start. */
fun endOptions(hours: WorkingHours, start: Int?, current: Int?): List<Int> =
    if (start == null) emptyList() else withCurrent(endsAfter(hours, start), current)

/**
 * The ends after [start], until the end of its period, so that an appointment never spans the break; until the end of
 * the day for a start outside the working hours, such as an appointment scheduled before they changed.
 */
private fun endsAfter(hours: WorkingHours, start: Int): List<Int> {
    val period = listOf(hours.morning, hours.afternoon).find { start in it }
    val last = period?.end ?: LAST_END_OF_DAY
    return (start + SLOT_MINUTES..last step SLOT_MINUTES).toList()
}

private fun withCurrent(times: List<Int>, current: Int?): List<Int> =
    if (current == null || current in times) times else (times + current).sorted()

/**
 * The end proposed once the start is chosen: after the [minutes] that the services take, or at the end of the period
 * when it comes first, as on the web; null when no end can follow it.
 */
fun proposedEnd(hours: WorkingHours, start: Int, minutes: Int): Int? =
    endsAfter(hours, start).lastOrNull { it <= start + minutes }

/**
 * The end once the start or the services change: [chosen], the one chosen if any, while it still can end the
 * appointment, or the one proposed after [minutes].
 */
fun endAfter(hours: WorkingHours, start: Int, minutes: Int, chosen: Int?): Int? =
    chosen?.takeIf { it in endsAfter(hours, start) } ?: proposedEnd(hours, start, minutes)

/** What is wrong with the end of the form, or null when it is valid. */
fun AppointmentFormValues.endError(): EndError? = when {
    end == null -> EndError.MISSING
    start != null && duration == null -> EndError.NOT_AFTER_START
    else -> null
}

/** What is wrong with the form; [FormErrors.none] when it can be saved. */
fun AppointmentFormValues.errors() = FormErrors(
    customerMissing = customer == null,
    servicesMissing = services.isEmpty(),
    startMissing = start == null,
    end = endError(),
)
