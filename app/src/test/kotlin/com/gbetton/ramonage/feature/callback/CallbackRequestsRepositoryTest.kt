package com.gbetton.ramonage.feature.callback

import com.gbetton.ramonage.api.CallbackApi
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

/** The repository with the real HTTP client, against a fake back end. */
class CallbackRequestsRepositoryTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository() = CallbackRequestsRepository(
        ApiClient.create(server.url("/").toString()).create(CallbackApi::class.java),
        StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `gives the requests to handle in the order of the back end, without the handled ones`() = runTest {
        server.enqueue(json("[$THEO,$INES,$HANDLED]"))

        val requests = repository().requests()

        assertEquals("/api/callback-requests", server.takeRequest().url.encodedPath)
        assertEquals(
            ApiResult.Success(
                CallbackRequests(listOf(sampleCallbackRequests[1], sampleCallbackRequests[0]), someHandled = true),
            ),
            requests,
        )
    }

    @Test
    fun `has none handled without any request, and tells a failure`() = runTest {
        server.enqueue(json("[]"))
        server.enqueue(json("{}", 401))
        val repository = repository()

        assertEquals(ApiResult.Success(CallbackRequests(emptyList(), someHandled = false)), repository.requests())
        assertEquals(ApiResult.Failure(ApiError.Http(401)), repository.requests())
    }

    @Test
    fun `marks a request as handled, and tells a failure`() = runTest {
        server.enqueue(MockResponse(code = 204))
        server.enqueue(json("{}", 404))
        val repository = repository()

        assertEquals(ApiResult.Success(Unit), repository.markHandled("r1"))
        val sent = server.takeRequest()
        assertEquals("PATCH", sent.method)
        assertEquals("/api/callback-requests/r1", sent.url.encodedPath)
        assertEquals("""{"handled":true}""", sent.body?.utf8())
        assertEquals(ApiResult.Failure(ApiError.Http(404)), repository.markHandled("r1"))
    }

    private fun json(body: String, code: Int = 200) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    private companion object {
        const val INES =
            """{"id":"r1","services":["roof-cleaning"],"inserts":[],"lastName":"Faure","firstName":"Inès",""" +
                """"phone":"07 61 08 94 35","town":"Thônes","sentAt":"2026-12-22T19:17:00Z"}"""
        const val THEO =
            """{"id":"r2","services":["chimney-sweeping","roof-cleaning"],"inserts":["gas","wood"],""" +
                """"lastName":"Lambert","firstName":"Théo","phone":"06 90 12 47 58","town":"Cran-Gevrier",""" +
                """"sentAt":"2026-12-24T10:30:00Z"}"""
        const val HANDLED =
            """{"id":"r4","services":["roof-cleaning"],"inserts":[],"lastName":"Perrin","firstName":"Marc",""" +
                """"phone":"04 50 33 72 46","town":"Rumilly","sentAt":"2026-12-20T08:00:00Z",""" +
                """"handledAt":"2026-12-25T09:20:00Z","customerId":"c1"}"""
    }
}
