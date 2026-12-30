package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.AbsencesApi
import com.gbetton.ramonage.api.AppointmentsApi
import com.gbetton.ramonage.api.DistancesApi
import com.gbetton.ramonage.api.PlanningApi
import com.gbetton.ramonage.api.ServiceDurationsApi
import com.gbetton.ramonage.api.WorkingHoursApi
import com.gbetton.ramonage.api.model.ServiceKind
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
    private val bodies = mutableListOf<String>()
    private var appointments = "[]"
    private var absences = "[]"
    private var appointmentsCode = 200
    private var travel = "distance"
    private var changeCode = 200

    @Before
    fun setUp() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val url = request.url
                    synchronized(requests) {
                        requests += "${request.method} ${url.encodedPath}?${url.encodedQuery ?: ""}"
                        request.body?.utf8()?.takeIf { it.isNotEmpty() }?.let { bodies += it }
                    }
                    return when {
                        request.method == "POST" -> json(APPOINTMENT, if (changeCode == 200) 201 else changeCode)

                        url.encodedPath == "/api/appointments" -> json(appointments, appointmentsCode)

                        url.encodedPath == "/api/working-hours" -> json(HOURS)

                        url.encodedPath == "/api/absences" -> json(absences)

                        url.encodedPath == "/api/planning-settings" -> json("""{"travel":"$travel"}""")

                        url.encodedPath == "/api/service-durations" ->
                            json("""{"chimneySweeping":90,"roofCleaning":150}""")

                        url.encodedPath.endsWith("/appointments") -> json(appointments, appointmentsCode)

                        url.encodedPath.endsWith("/appointment-dates") ->
                            json("""{"next":{"id":"n","startsAt":"2026-12-17T13:00:00Z"}}""")

                        url.encodedPath.endsWith("/distances") -> json(distances(url.queryParameterValues("to")))

                        request.method == "PUT" -> json(APPOINTMENT, changeCode)

                        request.method == "DELETE" -> MockResponse.Builder().code(changeCode).build()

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
            AppointmentsApis(
                appointments = retrofit.create(AppointmentsApi::class.java),
                workingHours = retrofit.create(WorkingHoursApi::class.java),
                absences = retrofit.create(AbsencesApi::class.java),
                distances = retrofit.create(DistancesApi::class.java),
                planning = retrofit.create(PlanningApi::class.java),
                serviceDurations = retrofit.create(ServiceDurationsApi::class.java),
            ),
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
               "address":"4 Chemin des Granges 74320 Sevrier"},"startsAt":"2026-12-14T08:30:00Z","durationMinutes":60,
               "services":["chimney-sweeping"]},
             {"id":"a","customer":{"id":"c1","lastName":"Durand","firstName":"","phone":"06 12 34 56 78",
               "address":"12 Rue des Lilas 74000 Annecy"},"startsAt":"2026-12-14T08:00:00+01:00","durationMinutes":60,
               "services":["chimney-sweeping"]}]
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
                        Appointment("a", 8 * 60, 9 * 60, durand, SWEEPING),
                        Appointment("b", 9 * 60 + 30, 10 * 60 + 30, favre, SWEEPING),
                    ),
                    absences =
                    listOf(Absence(15 * 60 + 30, 17 * 60 + 30, "Formation"), Absence(null, null, null)),
                ),
            ),
            day,
        )
        assertEquals(
            setOf(
                "GET /api/appointments?from=2026-12-14T00%3A00%3A00%2B01%3A00&to=2026-12-15T00%3A00%3A00%2B01%3A00",
                "GET /api/working-hours?",
                "GET /api/absences?from=2026-12-14&to=2026-12-15",
            ),
            requests.toSet(),
        )
    }

    @Test
    fun `ends at midnight an appointment that goes on the next day`() = runTest {
        appointments =
            """
            [{"id":"a","customer":{"id":"c1","lastName":"Durand","phone":"06","address":"Annecy"},
              "startsAt":"2026-07-01T23:00:00+02:00","durationMinutes":120,"services":["chimney-sweeping"]}]
            """

        val day = repository().day(LocalDate.of(2026, 7, 1)) as ApiResult.Success

        assertEquals(
            Appointment("a", 23 * 60, DAY_MINUTES, AppointmentCustomer("c1", null, "Durand", "06", "Annecy"), SWEEPING),
            day.value.appointments.single(),
        )
    }

    @Test
    fun `gives the services of an appointment, the chimney sweeping first`() = runTest {
        appointments =
            "[${APPOINTMENT.replace("""["chimney-sweeping"]""", """["roof-cleaning","chimney-sweeping"]""")}]"

        val day = repository().day(LocalDate.of(2026, 7, 1)) as ApiResult.Success

        assertEquals(BOTH, day.value.appointments.single().services)
    }

    @Test
    fun `fails when one of the calls fails`() = runTest {
        appointmentsCode = 401

        assertEquals(ApiResult.Failure(ApiError.Http(401)), repository().day(LocalDate.of(2026, 12, 14)))
    }

    @Test
    fun `gives each day of a period its appointments and absences, by the day they start in France`() = runTest {
        appointments =
            """
            [{"id":"a","customer":{"id":"c1","lastName":"Durand","phone":"06","address":"Annecy"},
              "startsAt":"2026-12-14T23:30:00Z","durationMinutes":30,"services":["chimney-sweeping"],"notes":"Portail"},
             {"id":"b","customer":{"id":"c1","lastName":"Durand","phone":"06","address":"Annecy"},
              "startsAt":"2026-12-14T08:00:00Z","durationMinutes":30,"services":["chimney-sweeping"],"notes":" "}]
            """
        absences = """[{"id":"x","date":"2026-12-16"}]"""

        val period = (
            repository().period(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 1, 1),
            ) as ApiResult.Success
            ).value

        assertEquals(listOf("b"), period.appointments.getValue(LocalDate.of(2026, 12, 14)).map { it.id })
        assertEquals("Portail", period.appointments.getValue(LocalDate.of(2026, 12, 15)).single().notes)
        assertEquals(null, period.day(LocalDate.of(2026, 12, 14)).appointments.single().notes)
        assertEquals(listOf(Absence(null, null, null)), period.day(LocalDate.of(2026, 12, 16)).absences)
        assertEquals(emptyList<Appointment>(), period.day(LocalDate.of(2026, 12, 14), exceptId = "b").appointments)
    }

    @Test
    fun `gives how the roads are shown`() = runTest {
        assertEquals(ApiResult.Success(Travel.DISTANCE), repository().travel())
        travel = "time"
        assertEquals(ApiResult.Success(Travel.TIME), repository().travel())
    }

    @Test
    fun `gives how long each service takes`() = runTest {
        assertEquals(
            ApiResult.Success(mapOf(ServiceKind.CHIMNEY_SWEEPING to 90, ServiceKind.ROOF_CLEANING to 150)),
            repository().serviceDurations(),
        )
    }

    @Test
    fun `asks the roads 20 at a time, without the customer itself, and drops those not known`() = runTest {
        val others = (1..60).map { "c$it" } + "c1" + "me"

        val roads = (repository().roads("me", others) as ApiResult.Success).value

        assertEquals(3, requests.count { it.contains("/distances") })
        assertEquals((2..60).associate { "c$it" to Road(it * 100, it * 10) }, roads)
    }

    @Test
    fun `moves an appointment with its customer, its services, its times and its notes`() = runTest {
        val values =
            AppointmentFormValues(CUSTOMER, BOTH, LocalDate.of(2026, 7, 1), 9 * 60 + 30, 11 * 60, "  Portail  ")

        val result = repository().update("a", values)

        assertEquals(ApiResult.Success(Unit), result)
        assertEquals("PUT /api/appointments/a?", requests.single())
        assertEquals(
            """{"customerId":"c1","startsAt":"2026-07-01T09:30:00+02:00","durationMinutes":90,""" +
                """"services":["chimney-sweeping","roof-cleaning"],"notes":"Portail"}""",
            bodies.single(),
        )
    }

    @Test
    fun `tells a slot taken by another appointment`() = runTest {
        changeCode = 409
        val values = AppointmentFormValues(CUSTOMER, SWEEPING, LocalDate.of(2026, 7, 1), 9 * 60, 10 * 60, "")

        assertEquals(ApiResult.Failure(ApiError.Http(409)), repository().update("a", values))
        assertEquals(ApiResult.Failure(ApiError.Http(409)), repository().create(values))
    }

    @Test
    fun `adds an appointment with its customer, its service, its start in France and no blank notes`() = runTest {
        val values =
            AppointmentFormValues(CUSTOMER, SWEEPING, LocalDate.of(2026, 12, 14), 14 * 60, 15 * 60 + 30, "   ")

        val result = repository().create(values)

        assertEquals(ApiResult.Success(Unit), result)
        assertEquals("POST /api/appointments?", requests.single())
        assertEquals(
            """{"customerId":"c1","startsAt":"2026-12-14T14:00:00+01:00","durationMinutes":90,""" +
                """"services":["chimney-sweeping"]}""",
            bodies.single(),
        )
    }

    @Test
    fun `gives the appointments of a customer in the order of the back end, each on its day in France`() = runTest {
        appointments =
            """[${APPOINTMENT.replace("2026-07-01T09:30:00+02:00", "2027-01-04T23:30:00Z")},
                ${APPOINTMENT.replace("\"a\"", "\"b\"").dropLast(1)},"notes":"Portail"}]"""

        val result = (repository().customerAppointments("c1") as ApiResult.Success).value

        assertEquals("GET /api/customers/c1/appointments?", requests.single())
        assertEquals(listOf(LocalDate.of(2027, 1, 5), LocalDate.of(2026, 7, 1)), result.map { it.date })
        assertEquals(listOf(30, 9 * 60 + 30), result.map { it.appointment.start })
        assertEquals("Portail", result[1].appointment.notes)
    }

    @Test
    fun `gives the next and last appointments of a customer, at their start in France`() = runTest {
        val dates = (repository().appointmentDates("c1") as ApiResult.Success).value

        assertEquals("GET /api/customers/c1/appointment-dates?", requests.single())
        assertEquals(
            AppointmentDates(next = AppointmentStart("n", LocalDate.of(2026, 12, 17), 14 * 60), last = null),
            dates,
        )
    }

    @Test
    fun `tells a customer the back end does not know`() = runTest {
        appointmentsCode = 404

        assertEquals(ApiResult.Failure(ApiError.Http(404)), repository().customerAppointments("c1"))
    }

    @Test
    fun `deletes an appointment, the back end answering without content`() = runTest {
        changeCode = 204

        assertEquals(ApiResult.Success(Unit), repository().delete("a"))
        assertEquals("DELETE /api/appointments/a?", requests.single())
    }

    private companion object {
        val CUSTOMER = AppointmentCustomer("c1", "Camille", "Durand", "06", "Annecy")

        val SWEEPING = listOf(ServiceKind.CHIMNEY_SWEEPING)
        val BOTH = listOf(ServiceKind.CHIMNEY_SWEEPING, ServiceKind.ROOF_CLEANING)

        const val APPOINTMENT =
            """{"id":"a","customer":{"id":"c1","lastName":"Durand","phone":"06","address":"Annecy"},
               "startsAt":"2026-07-01T09:30:00+02:00","durationMinutes":90,"services":["chimney-sweeping"]}"""

        /** The roads to [to]: from "c2" on, 100 m and 10 s for each unit of the number; unknown for "c1". */
        fun distances(to: List<String?>) = to.filterNotNull().joinToString(",", "[", "]") {
            val n = it.removePrefix("c").toInt()
            if (n ==
                1
            ) {
                """{"customerId":"$it"}"""
            } else {
                """{"customerId":"$it","meters":${n * 100},"seconds":${n * 10}}"""
            }
        }

        const val HOURS = """{"morning":{"start":"08:00","end":"12:00"},"afternoon":{"start":"13:30","end":"17:30"}}"""
    }
}
