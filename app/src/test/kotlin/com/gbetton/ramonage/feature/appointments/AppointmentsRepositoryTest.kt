package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.AbsencesApi
import com.gbetton.ramonage.api.AppointmentsApi
import com.gbetton.ramonage.api.WorkingHoursApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The repository with the real HTTP client, against a fake back end. */
class AppointmentsRepositoryTest {
    private val server = MockWebServer()
    private val requests = mutableListOf<String>()
    private var appointments = "[]"
    private var absences = "[]"
    private var appointmentsCode = 200

    @Before
    fun setUp() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val url = request.url
                    synchronized(requests) { requests += url.encodedPath + "?" + (url.encodedQuery ?: "") }
                    return when (url.encodedPath) {
                        "/api/appointments" -> json(appointments, appointmentsCode)
                        "/api/working-hours" -> json(HOURS)
                        "/api/absences" -> json(absences)
                        else -> json("{}", 404)
                    }
                }
            }
        server.start()
    }

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository(): AppointmentsRepository {
        val retrofit = ApiClient.create(server.url("/").toString())
        return AppointmentsRepository(
            appointmentsApi = retrofit.create(AppointmentsApi::class.java),
            workingHoursApi = retrofit.create(WorkingHoursApi::class.java),
            absencesApi = retrofit.create(AbsencesApi::class.java),
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    private fun json(body: String, code: Int = 200) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    @Test
    fun `gives the day in France, its appointments sorted, its town and its absences`() = runTest {
        appointments =
            """
            [{"id":"b","customer":{"id":"c2","lastName":"Favre","firstName":"Lucien","phone":"06 12 34 56 78",
               "address":"4 Chemin des Granges 74320 Sevrier"},"startsAt":"2026-12-14T08:30:00Z","durationMinutes":60},
             {"id":"a","customer":{"id":"c1","lastName":"Durand","firstName":"","phone":"06 12 34 56 78",
               "address":"12 Rue des Lilas 74000 Annecy"},"startsAt":"2026-12-14T08:00:00+01:00","durationMinutes":60}]
            """
        absences =
            """
            [{"id":"x","date":"2026-12-14","start":"15:30","end":"17:30","text":"Formation"},
             {"id":"y","date":"2026-12-14"}]
            """

        val day = repository().day(LocalDate.of(2026, 12, 14))

        val durand = AppointmentCustomer("c1", null, "Durand", "06 12 34 56 78", "12 Rue des Lilas 74000 Annecy")
        val favre = AppointmentCustomer("c2", "Lucien", "Favre", "06 12 34 56 78", "4 Chemin des Granges 74320 Sevrier")
        assertEquals(
            ApiResult.Success(
                DaySchedule(
                    hours = workingHours,
                    appointments =
                    listOf(
                        Appointment("a", 8 * 60, 9 * 60, durand),
                        Appointment("b", 9 * 60 + 30, 10 * 60 + 30, favre),
                    ),
                    absences =
                    listOf(Absence(15 * 60 + 30, 17 * 60 + 30, "Formation"), Absence(null, null, null)),
                ),
            ),
            day,
        )
        assertEquals(
            setOf(
                "/api/appointments?from=2026-12-14T00%3A00%3A00%2B01%3A00&to=2026-12-15T00%3A00%3A00%2B01%3A00",
                "/api/working-hours?",
                "/api/absences?from=2026-12-14&to=2026-12-15",
            ),
            requests.toSet(),
        )
    }

    @Test
    fun `ends at midnight an appointment that goes on the next day`() = runTest {
        appointments =
            """
            [{"id":"a","customer":{"id":"c1","lastName":"Durand","phone":"06","address":"Annecy"},
              "startsAt":"2026-07-01T23:00:00+02:00","durationMinutes":120}]
            """

        val day = repository().day(LocalDate.of(2026, 7, 1)) as ApiResult.Success

        assertEquals(
            Appointment("a", 23 * 60, DAY_MINUTES, AppointmentCustomer("c1", null, "Durand", "06", "Annecy")),
            day.value.appointments.single(),
        )
    }

    @Test
    fun `fails when one of the calls fails`() = runTest {
        appointmentsCode = 401

        assertEquals(ApiResult.Failure(ApiError.Http(401)), repository().day(LocalDate.of(2026, 12, 14)))
    }

    private companion object {
        const val HOURS = """{"morning":{"start":"08:00","end":"12:00"},"afternoon":{"start":"13:30","end":"17:30"}}"""
    }
}
