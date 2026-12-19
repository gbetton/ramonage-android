package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.PlanningApi
import com.gbetton.ramonage.api.TravelsApi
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
class TravelsRepositoryTest {
    private val server = MockWebServer()
    private val monday = LocalDate.of(2026, 12, 14)
    private var period: Pair<String?, String?>? = null
    private var travel = "distance"
    private var travelsCode = 200
    private var settingsCode = 200

    @Before
    fun setUp() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val url = request.url
                    return when (url.encodedPath) {
                        "/api/appointments/travels" -> {
                            period = url.queryParameter("from") to url.queryParameter("to")
                            json("""[{"appointmentId":"a","meters":6400,"seconds":540}]""", travelsCode)
                        }

                        "/api/planning-settings" -> json("""{"travel":"$travel"}""", settingsCode)

                        else -> json("{}", 404)
                    }
                }
            }
        server.start()
    }

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository(): TravelsRepository {
        val retrofit = ApiClient.create(server.url("/").toString())
        return TravelsRepository(
            retrofit.create(TravelsApi::class.java),
            retrofit.create(PlanningApi::class.java),
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    private fun json(body: String, code: Int) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    @Test
    fun `gives the roads of a day in France, by appointment, as distances`() = runTest {
        val travels = repository().travelsToNext(monday)

        assertEquals(ApiResult.Success(TravelsToNext(Travel.DISTANCE, mapOf("a" to Road(6_400, 540)))), travels)
        assertEquals("2026-12-14T00:00:00+01:00" to "2026-12-15T00:00:00+01:00", period)
    }

    @Test
    fun `gives the roads as driving times when the settings say so`() = runTest {
        travel = "time"

        val travels = repository().travelsToNext(monday)

        assertEquals(ApiResult.Success(TravelsToNext(Travel.TIME, mapOf("a" to Road(6_400, 540)))), travels)
    }

    @Test
    fun `gives the roads alone, without asking how to show them`() = runTest {
        settingsCode = 500

        assertEquals(ApiResult.Success(mapOf("a" to Road(6_400, 540))), repository().roadsToNext(monday))
        assertEquals("2026-12-14T00:00:00+01:00" to "2026-12-15T00:00:00+01:00", period)
    }

    @Test
    fun `fails when one of the calls fails`() = runTest {
        travelsCode = 500
        assertEquals(ApiResult.Failure(ApiError.Http(500)), repository().travelsToNext(monday))

        settingsCode = 401
        assertEquals(ApiResult.Failure(ApiError.Http(401)), repository().travelsToNext(monday))
    }
}
