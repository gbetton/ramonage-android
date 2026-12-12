package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.AbsencesApi
import com.gbetton.ramonage.api.AppointmentsApi
import com.gbetton.ramonage.api.WorkingHoursApi
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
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
import com.gbetton.ramonage.api.model.WorkingHours as ApiWorkingHours

/** Reads the agenda of a day through the back end: its appointments, its absences and the working hours. */
class AppointmentsRepository(
    private val appointmentsApi: AppointmentsApi,
    private val workingHoursApi: WorkingHoursApi,
    private val absencesApi: AbsencesApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The day [date] in France, as the back end gives it; the first failure of its three calls otherwise. */
    suspend fun day(date: LocalDate): ApiResult<DaySchedule> = withContext(ioDispatcher) {
        coroutineScope {
            val from = date.atStartOfDay(FRANCE)
            val to = date.plusDays(1).atStartOfDay(FRANCE)
            val appointments =
                async { apiCall { appointmentsApi.listAppointments(from.format(ISO), to.format(ISO)) } }
            val hours = async { apiCall { workingHoursApi.getWorkingHours() } }
            val absences = async { apiCall { absencesApi.listAbsences(date.toString(), date.plusDays(1).toString()) } }
            combine(date, appointments.await(), hours.await(), absences.await())
        }
    }

    private fun combine(
        date: LocalDate,
        appointments: ApiResult<List<ApiAppointment>>,
        hours: ApiResult<ApiWorkingHours>,
        absences: ApiResult<List<ApiAbsence>>,
    ): ApiResult<DaySchedule> = when {
        appointments is ApiResult.Failure -> appointments

        hours is ApiResult.Failure -> hours

        absences is ApiResult.Failure -> absences

        else ->
            ApiResult.Success(
                DaySchedule(
                    hours = (hours as ApiResult.Success).value.toWorkingHours(),
                    appointments =
                    (appointments as ApiResult.Success).value.map { it.toAppointment(date) }.sortedBy { it.start },
                    absences = (absences as ApiResult.Success).value.filter { it.date == date.toString() }
                        .map { it.toAbsence() },
                ),
            )
    }

    private companion object {
        val ISO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

        fun ApiAppointment.toAppointment(date: LocalDate): Appointment {
            val startsAt = OffsetDateTime.parse(startsAt).atZoneSameInstant(FRANCE)
            val endsAt = startsAt.plusMinutes(durationMinutes.toLong())
            val start = startsAt.hour * MINUTES_PER_HOUR + startsAt.minute
            // An appointment that goes on past midnight is shown until the end of its day.
            val end =
                if (endsAt.toLocalDate() == date) {
                    endsAt.hour * MINUTES_PER_HOUR + endsAt.minute
                } else {
                    DAY_MINUTES
                }
            return Appointment(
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
            )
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

        const val MINUTES_PER_HOUR = 60
    }
}
