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

    @Test
    fun `gives where the departure and the customers are, and the road`() = runTest {
        server.enqueue(json(MAP))
        server.enqueue(json("""{"stops":[]}"""))
        val repository = repository()

        assertEquals(
            ApiResult.Success(
                DayMap(Place(45.9, 6.1), mapOf("1" to Place(45.8, 6.2)), listOf(Place(45.9, 6.1), Place(45.8, 6.2))),
            ),
            repository.map(LocalDate.of(2026, 12, 14), road = true),
        )
        assertEquals("true", server.takeRequest().url.queryParameter("road"))
        assertEquals(
            ApiResult.Success(DayMap(null, emptyMap())),
            repository.map(LocalDate.of(2026, 12, 14), road = false),
        )
        assertEquals("false", server.takeRequest().url.queryParameter("road"))
    }

    @Test
    fun `gives the picture of a tile`() = runTest {
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "image/png").body("png").build())

        val picture = repository().tile(Tile(14, 8470, 5842)) as ApiResult.Success

        assertEquals("png", picture.value.decodeToString())
        assertEquals("/api/map-tiles/14/8470/5842", server.takeRequest().url.encodedPath)
    }

    private fun json(body: String, code: Int = 200) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private companion object {
        fun stop(id: String, address: String, time: String, more: String = "") =
            """{$more"appointment":{"id":"$id","customer":{"id":"c$id","lastName":"Durand","phone":"06",""" +
                """"address":"$address"},"startsAt":"2026-12-14T$time:00Z","durationMinutes":60,""" +
                """"services":["chimney-sweeping"]}}"""

        val ROUTE =
            """{"departure":{"address":"20 Rue de la Paix 74000 Annecy"},"stops":[""" +
                stop("1", "12 Rue des Lilas", "07") + "," + stop("2", "3 Chemin du Lac", "09") + "]}"

        val MAP =
            """{"departure":{"address":"20 Rue de la Paix","location":{"latitude":45.9,"longitude":6.1}},"stops":[""" +
                stop("1", "12 Rue des Lilas", "07", """"location":{"latitude":45.8,"longitude":6.2},""") + "," +
                stop("2", "Inconnue", "09") +
                """],"road":{"meters":10.5,"seconds":60.5,"line":[[6.1,45.9],[6.2,45.8]]}}"""
    }
}
