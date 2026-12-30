package com.gbetton.ramonage.feature.request

import com.gbetton.ramonage.api.AppointmentRequestsApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.appointments.DAY_MINUTES
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The repository with the real HTTP client, against a fake back end. */
class AppointmentRequestsRepositoryTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository() = AppointmentRequestsRepository(
        ApiClient.create(server.url("/").toString()).create(AppointmentRequestsApi::class.java),
        StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `gives the requests in the order of the back end, their slots in France, in order of preference`() = runTest {
        server.enqueue(json("[$CAMILLE,$HUGO,$BERNARD]"))

        val requests = repository().waiting()

        assertEquals("/api/appointment-requests", server.takeRequest().target)
        assertEquals(ApiResult.Success(sampleAppointmentRequests), requests)
    }

    @Test
    fun `ends at midnight a slot that goes on the next day`() = runTest {
        server.enqueue(json("[${HUGO.replace("2026-12-16T15:00:00+01:00", "2026-12-16T23:30:00+01:00")}]"))

        val requests = (repository().waiting() as ApiResult.Success).value

        assertEquals(DAY_MINUTES, requests.single().slots.last().end)
    }

    @Test
    fun `gives none without any, and tells a failure`() = runTest {
        server.enqueue(json("[]"))
        server.enqueue(json("{}", 401))
        val repository = repository()

        assertEquals(ApiResult.Success(emptyList<AppointmentRequest>()), repository.waiting())
        assertEquals(ApiResult.Failure(ApiError.Http(401)), repository.waiting())
    }

    private fun json(body: String, code: Int = 200) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private companion object {
        const val CAMILLE =
            """{"id":"a1","customer":{"id":"c1","firstName":"Camille","lastName":"Durand","phone":"06 39 98 00 01",
               "address":"12 Rue des Lilas 74000 Annecy"},"services":["roof-cleaning"],"slots":[
               {"startsAt":"2026-12-17T09:00:00Z","durationMinutes":120,"state":"free"},
               {"startsAt":"2026-12-18T14:00:00+01:00","durationMinutes":120,"state":"free"},
               {"startsAt":"2026-12-22T15:30:00+01:00","durationMinutes":120,"state":"free"}],
               "message":"Sonnez au portail, la maison est au fond de la cour.","sentAt":"2026-12-11T17:05:00Z"}"""
        const val HUGO =
            """{"id":"a2","customer":{"id":"c4","firstName":"Hugo","lastName":"Roux","phone":"06 39 98 00 04",
               "address":"3 Rue du Lac 74940 Annecy-le-Vieux"},"services":["chimney-sweeping"],"slots":[
               {"startsAt":"2026-12-18T09:00:00+01:00","durationMinutes":60,"state":"taken"},
               {"startsAt":"2026-12-16T15:00:00+01:00","durationMinutes":60,"state":"free"}],
               "sentAt":"2026-12-12T08:12:00Z"}"""
        const val BERNARD =
            """{"id":"a3","customer":{"id":"c5","firstName":" ","lastName":"Bernard","phone":"",
               "address":"5 Rue de la Saulne 74230 Thônes"},"services":["roof-cleaning","chimney-sweeping"],"slots":[
               {"startsAt":"2026-12-13T10:00:00+01:00","durationMinutes":180,"state":"past"}],
               "message":" ","sentAt":"2026-12-12T10:30:00Z"}"""
    }
}
