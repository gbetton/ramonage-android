package com.gbetton.ramonage.feature.route

import com.gbetton.ramonage.api.RouteApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The repository with the real HTTP client, against a fake back end. */
class DayRouteRepositoryTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository() = DayRouteRepository(
        ApiClient.create(server.url("/").toString()).create(RouteApi::class.java),
        StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `asks the route of the day in France without its road, and keeps its departure and its stops in their order`() =
        runTest {
            server.enqueue(json(ROUTE))

            val stops = repository().stops(LocalDate.of(2026, 12, 14))

            val url = server.takeRequest().url
            assertEquals("/api/day-route", url.encodedPath)
            assertEquals("2026-12-14T00:00:00+01:00", url.queryParameter("from"))
            assertEquals("2026-12-15T00:00:00+01:00", url.queryParameter("to"))
            assertEquals("false", url.queryParameter("road"))
            assertEquals(
                ApiResult.Success(
                    DayStops("20 Rue de la Paix 74000 Annecy", listOf("12 Rue des Lilas", "3 Chemin du Lac")),
                ),
                stops,
            )
        }

    @Test
    fun `has no departure when the administrator has none, and tells a failure`() = runTest {
        server.enqueue(json("""{"stops":[]}"""))
        server.enqueue(json("{}", 401))
        val repository = repository()

        assertEquals(ApiResult.Success(DayStops(null, emptyList())), repository.stops(LocalDate.of(2026, 12, 14)))
        assertEquals(ApiResult.Failure(ApiError.Http(401)), repository.stops(LocalDate.of(2026, 12, 14)))
    }

    private fun json(body: String, code: Int = 200) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private companion object {
        fun stop(id: String, address: String, time: String) =
            """{"appointment":{"id":"$id","customer":{"id":"c$id","lastName":"Durand","phone":"06",""" +
                """"address":"$address"},"startsAt":"2026-12-14T$time:00Z","durationMinutes":60}}"""

        val ROUTE =
            """{"departure":{"address":"20 Rue de la Paix 74000 Annecy"},"stops":[""" +
                stop("1", "12 Rue des Lilas", "07") + "," + stop("2", "3 Chemin du Lac", "09") + "]}"
    }
}
