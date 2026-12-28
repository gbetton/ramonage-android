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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
        server.enqueue(page("$THEO,$INES,$HANDLED", toHandle = 2, total = 3))

        val requests = repository().requests()

        assertEquals("/api/callback-requests/page?page=1", server.takeRequest().target)
        assertEquals(
            ApiResult.Success(
                CallbackRequests(listOf(sampleCallbackRequests[1], sampleCallbackRequests[0]), someHandled = true),
            ),
            requests,
        )
    }

    @Test
    fun `has none handled without any request, and tells a failure`() = runTest {
        server.enqueue(page("", toHandle = 0))
        server.enqueue(json("{}", 401))
        val repository = repository()

        assertEquals(ApiResult.Success(CallbackRequests(emptyList(), someHandled = false)), repository.requests())
        assertEquals(ApiResult.Failure(ApiError.Http(401)), repository.requests())
    }

    @Test
    fun `loads the next page after those loaded, until enough are`() = runTest {
        val repository = repository()
        server.enqueue(page(1..10, of = 23))
        server.enqueue(page(11..20, of = 23))
        server.enqueue(page(21..23, of = 23))

        val first = repository.requests().value()
        assertEquals(1..10, first.numbers())
        assertEquals(23, first.toHandleCount)
        assertTrue(first.hasMore)

        val all = repository.requests(atLeast = 21, after = first).value()
        assertEquals(1..23, all.numbers())
        assertFalse(all.hasMore)
        assertEquals(listOf(1, 2, 3), pagesAsked(3))
    }

    @Test
    fun `misses none and repeats none after requests were handled in the app`() = runTest {
        val repository = repository()
        server.enqueue(page(1..10, of = 23))
        val loaded = repository.requests().value().handled(id(3)).handled(id(7))
        // The back end no longer has them either: its first page now goes to the 12th request.
        server.enqueue(page((1..12) - 3 - 7, of = 21))

        val next = repository.requests(atLeast = 9, after = loaded).value()

        assertEquals((1..12) - 3 - 7, next.numbers().toList())
        assertEquals(21, next.toHandleCount)
        assertEquals(listOf(1, 1), pagesAsked(2))
    }

    @Test
    fun `starts over when requests were handled elsewhere meanwhile`() = runTest {
        val repository = repository()
        server.enqueue(page(1..10, of = 12))
        val loaded = repository.requests().value()
        // The first two were handled on the web.
        server.enqueue(page(emptyList(), of = 10))
        server.enqueue(page(3..12, of = 10))

        val next = repository.requests(atLeast = 11, after = loaded).value()

        assertEquals(3..12, next.numbers())
        assertFalse(next.hasMore)
        assertEquals(listOf(1, 2, 1), pagesAsked(3))
    }

    @Test
    fun `gives up when the back end counts requests that it never gives`() = runTest {
        val repository = repository()
        server.enqueue(page(1..10, of = 12))
        val loaded = repository.requests().value()
        server.enqueue(page(emptyList(), of = 12))
        server.enqueue(page(1..10, of = 12))
        server.enqueue(page(emptyList(), of = 12))

        assertEquals(
            ApiResult.Failure(ApiError.InvalidResponse),
            repository.requests(atLeast = 11, after = loaded),
        )
        assertEquals(listOf(1, 2, 1, 2), pagesAsked(4))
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

    private fun ApiResult<CallbackRequests>.value() = (this as ApiResult.Success).value

    /** The numbers of the requests, as a range when none is missing. */
    private fun CallbackRequests.numbers(): Iterable<Int> {
        val numbers = toHandle.map { it.id.toInt() }
        val range = numbers.first()..numbers.last()
        return if (range.toList() == numbers) range else numbers
    }

    private fun id(number: Int) = "$number"

    private fun pagesAsked(count: Int) = List(count) { server.takeRequest().url.queryParameter("page")?.toInt() }

    /** A page with the requests to handle [numbers], [of] all those to handle. */
    private fun page(numbers: Iterable<Int>, of: Int) =
        page(numbers.joinToString { INES.replace("\"r1\"", "\"${id(it)}\"") }, toHandle = of)

    private fun page(requests: String, toHandle: Int, total: Int = toHandle) =
        json("""{"requests":[$requests],"total":$total,"toHandle":$toHandle,"pageSize":10}""")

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
