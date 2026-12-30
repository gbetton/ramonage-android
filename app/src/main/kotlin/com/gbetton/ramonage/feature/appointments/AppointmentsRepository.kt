package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.AbsencesApi
import com.gbetton.ramonage.api.AppointmentsApi
import com.gbetton.ramonage.api.DistancesApi
import com.gbetton.ramonage.api.PlanningApi
import com.gbetton.ramonage.api.ServiceDurationsApi
import com.gbetton.ramonage.api.WorkingHoursApi
import com.gbetton.ramonage.api.model.AppointmentDetails
import com.gbetton.ramonage.api.model.PlanningSettings
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.apiCallWithoutContent
import com.gbetton.ramonage.core.network.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import com.gbetton.ramonage.api.model.Absence as ApiAbsence
import com.gbetton.ramonage.api.model.Appointment as ApiAppointment
import com.gbetton.ramonage.api.model.AppointmentDate as ApiAppointmentDate
import com.gbetton.ramonage.api.model.WorkingHours as ApiWorkingHours

/** The APIs of the agenda, generated from the contract of the back end. */
class AppointmentsApis(
    val appointments: AppointmentsApi,
    val workingHours: WorkingHoursApi,
    val absences: AbsencesApi,
    val distances: DistancesApi,
    val planning: PlanningApi,
    val serviceDurations: ServiceDurationsApi,
)

/** How the road to the other appointments is shown and compared, as in the planning settings of ramonage-web. */
enum class Travel { DISTANCE, TIME }

/** The road by car to a customer: its length, in meters, and how long it takes to drive, in seconds. */
data class Road(val meters: Int, val seconds: Int)

/** Reads the agenda through the back end, and changes or deletes its appointments. */
class AppointmentsRepository(
    private val apis: AppointmentsApis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The day [date] in France, as the back end gives it; the first failure of its three calls otherwise. */
    suspend fun day(date: LocalDate): ApiResult<DaySchedule> = period(date, date.plusDays(1)).map { it.day(date) }

    /**
     * The days from [from], included, to [to], excluded, at most 31 of them: their appointments, their absences and the
     * working hours, asked together; the first failure of the three calls otherwise.
     */
    suspend fun period(from: LocalDate, to: LocalDate): ApiResult<PeriodSchedule> = withContext(ioDispatcher) {
        coroutineScope {
            val appointments =
                async {
                    apiCall {
                        apis.appointments.listAppointments(startOfDay(from), startOfDay(to))
                    }
                }
            val hours = async { apiCall { apis.workingHours.getWorkingHours() } }
            val absences = async { apiCall { apis.absences.listAbsences(from.toString(), to.toString()) } }
            combine(appointments.await(), hours.await(), absences.await())
        }
    }

    /** How the road to the other appointments is shown: as a distance or as a driving time. */
    suspend fun travel(): ApiResult<Travel> = withContext(ioDispatcher) {
        apiCall { apis.planning.getPlanningSettings() }.map { it.toTravel() }
    }

    /** How long each service takes, in minutes, as the administrators set it on the web. */
    suspend fun serviceDurations(): ApiResult<Map<ServiceKind, Int>> = withContext(ioDispatcher) {
        apiCall { apis.serviceDurations.getServiceDurations() }.map {
            mapOf(ServiceKind.CHIMNEY_SWEEPING to it.chimneySweeping, ServiceKind.ROOF_CLEANING to it.roofCleaning)
        }
    }

    /**
     * The roads by car from the customer [customerId] to each of [others] whose road is known. The back end measures
     * about 4 new roads a second, all requests together: they are asked [ROADS_PER_REQUEST] at a time, one request
     * after the other, so that each answer comes before the client stops waiting; the first failure otherwise.
     */
    suspend fun roads(customerId: String, others: Collection<String>): ApiResult<Map<String, Road>> =
        withContext(ioDispatcher) {
            val roads = mutableMapOf<String, Road>()
            for (batch in others.distinct().filter { it != customerId }.sorted().chunked(ROADS_PER_REQUEST)) {
                when (val result = apiCall { apis.distances.listCustomerDistances(customerId, batch) }) {
                    is ApiResult.Failure -> return@withContext result

                    is ApiResult.Success ->
                        result.value.forEach { road ->
                            val meters = road.meters
                            val seconds = road.seconds
                            if (meters != null && seconds != null) roads[road.customerId] = Road(meters, seconds)
                        }
                }
            }
            ApiResult.Success(roads)
        }

    /** Adds an appointment from a valid form. */
    suspend fun create(values: AppointmentFormValues): ApiResult<Unit> = withContext(ioDispatcher) {
        apiCall { apis.appointments.createAppointment(values.toDetails()) }.map {}
    }

    /** Moves the appointment [id], or changes its services or its notes, from a valid form. */
    suspend fun update(id: String, values: AppointmentFormValues): ApiResult<Unit> = withContext(ioDispatcher) {
        apiCall { apis.appointments.updateAppointment(id, values.toDetails()) }.map {}
    }

    /**
     * The appointments of the customer [customerId], past and upcoming, the most recent first, as the back end gives
     * them.
     */
    suspend fun customerAppointments(customerId: String): ApiResult<List<DatedAppointment>> =
        withContext(ioDispatcher) {
            apiCall { apis.appointments.listCustomerAppointments(customerId) }.map { list -> list.map { it.toDated() } }
        }

    /** The next and last appointments of the customer [customerId], each on its day and at its start in France. */
    suspend fun appointmentDates(customerId: String): ApiResult<AppointmentDates> = withContext(ioDispatcher) {
        apiCall { apis.appointments.getCustomerAppointmentDates(customerId) }
            .map { AppointmentDates(next = it.next?.toStart(), last = it.last?.toStart()) }
    }

    /** Deletes the appointment [id]: the back end answers without content. */
    suspend fun delete(id: String): ApiResult<Unit> = withContext(ioDispatcher) {
        apiCallWithoutContent { apis.appointments.deleteAppointment(id) }
    }

    private companion object {
        /**
         * The customers asked in one request for roads: measured in about 5 seconds when none is known yet, within
         * the 10 seconds the client waits for an answer, and below the 50 the back end takes.
         */
        const val ROADS_PER_REQUEST = 20

        const val INVALID_FORM = "The appointment form is not valid"

        /** The days of a period from its three calls, or the first failure of them. */
        fun combine(
            appointments: ApiResult<List<ApiAppointment>>,
            hours: ApiResult<ApiWorkingHours>,
            absences: ApiResult<List<ApiAbsence>>,
        ): ApiResult<PeriodSchedule> = when {
            appointments is ApiResult.Failure -> appointments

            hours is ApiResult.Failure -> hours

            absences is ApiResult.Failure -> absences

            else ->
                ApiResult.Success(
                    PeriodSchedule(
                        hours = (hours as ApiResult.Success).value.toWorkingHours(),
                        appointments =
                        (appointments as ApiResult.Success).value.map { it.toDated() }
                            .groupBy({ it.date }, { it.appointment })
                            .mapValues { (_, list) -> list.sortedBy { it.start } },
                        absences =
                        (absences as ApiResult.Success).value.groupBy({ LocalDate.parse(it.date) }, { it.toAbsence() }),
                    ),
                )
        }

        /** What the back end saves of a valid form. */
        fun AppointmentFormValues.toDetails(): AppointmentDetails {
            val customer = checkNotNull(customer) { INVALID_FORM }
            val start = checkNotNull(start) { INVALID_FORM }
            return AppointmentDetails(
                customerId = customer.id,
                startsAt = startText(date, start),
                durationMinutes = checkNotNull(duration) { INVALID_FORM },
                services = services.toSet(),
                notes = notes.trim().takeIf { it.isNotEmpty() },
            )
        }

        /** The appointment, on the day it starts in France. */
        fun ApiAppointment.toDated(): DatedAppointment {
            val startsAt = OffsetDateTime.parse(startsAt).atZoneSameInstant(FRANCE)
            val date = startsAt.toLocalDate()
            val endsAt = startsAt.plusMinutes(durationMinutes.toLong())
            val start = startsAt.hour * MINUTES_PER_HOUR + startsAt.minute
            // An appointment that goes on past midnight is shown until the end of its day.
            val end =
                if (endsAt.toLocalDate() == date) {
                    endsAt.hour * MINUTES_PER_HOUR + endsAt.minute
                } else {
                    DAY_MINUTES
                }
            return DatedAppointment(
                date,
                Appointment(
                    id = id,
                    start = start,
                    end = maxOf(end, start + 1),
                    customer =
                    AppointmentCustomer(
                        id = customer.id,
                        firstName = customer.firstName?.takeIf { it.isNotBlank() },
                        lastName = customer.lastName,
                        phone = customer.phone,
                        address = customer.address,
                    ),
                    services = services.sortedBy { it.ordinal },
                    notes = notes?.takeIf { it.isNotBlank() },
                ),
            )
        }

        fun ApiAppointmentDate.toStart(): AppointmentStart {
            val startsAt = OffsetDateTime.parse(startsAt).atZoneSameInstant(FRANCE)
            return AppointmentStart(id, startsAt.toLocalDate(), startsAt.hour * MINUTES_PER_HOUR + startsAt.minute)
        }

        fun ApiWorkingHours.toWorkingHours() = WorkingHours(
            morning = Period(minutesOf(morning.start), minutesOf(morning.end)),
            afternoon = Period(minutesOf(afternoon.start), minutesOf(afternoon.end)),
        )

        fun ApiAbsence.toAbsence() = Absence(
            start = start?.let(::minutesOf),
            end = end?.let(::minutesOf),
            text = text?.takeIf { it.isNotBlank() },
        )
    }
}

/** How the settings show the roads. */
internal fun PlanningSettings.toTravel(): Travel =
    if (travel == PlanningSettings.Travel.TIME) Travel.TIME else Travel.DISTANCE

/** A time as the back end reads it, with its offset: "2026-12-14T00:00:00+01:00". */
private val ISO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

/** A [start] in minutes of the day [date] in France, as the back end reads it: "2026-12-14T09:30:00+01:00". */
fun startText(date: LocalDate, start: Int): String =
    date.atTime(start / MINUTES_PER_HOUR, start % MINUTES_PER_HOUR).atZone(FRANCE).format(ISO)

/** The start of the day [date] in France, as the back end reads it: "2026-12-14T00:00:00+01:00". */
fun startOfDay(date: LocalDate): String = date.atStartOfDay(FRANCE).format(ISO)
