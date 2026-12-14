package com.gbetton.ramonage.core.network

import com.gbetton.ramonage.api.StatusApi
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ApiCallTest {
    private val server = MockWebServer()
    private lateinit var api: StatusApi

    @Before
    fun setUp() {
        server.start()
        api = ApiClient.create(server.url("/").toString()).create(StatusApi::class.java)
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `asks the API under api of the back end URL`() = runTest {
        server.enqueue(json("""{"status":"UP","version":"1.2.3"}"""))

        apiCall { api.getStatus() }

        assertEquals("/api/status", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `returns the body of a successful response`() = runTest {
        server.enqueue(json("""{"status":"UP","version":"1.2.3","unknown":"ignored"}"""))

        val result = apiCall { api.getStatus() }

        assertEquals("1.2.3", (result as ApiResult.Success).value.version)
    }

    @Test
    fun `returns the status code of an HTTP error`() = runTest {
        server.enqueue(MockResponse.Builder().code(503).build())

        assertEquals(ApiResult.Failure(ApiError.Http(503)), apiCall { api.getStatus() })
    }

    @Test
    fun `gives the reason of an error body`() = runTest {
        server.enqueue(json("""{"code":"not_admin"}""").newBuilder().code(403).build())

        assertEquals(ApiResult.Failure(ApiError.Http(403, "not_admin")), apiCall { api.getStatus() })
    }

    @Test
    fun `ignores an error body without a code`() = runTest {
        server.enqueue(json("""{"message":"anything"}""").newBuilder().code(400).build())

        assertEquals(ApiResult.Failure(ApiError.Http(400)), apiCall { api.getStatus() })
    }

    @Test
    fun `ignores an error body that is not JSON`() = runTest {
        server.enqueue(MockResponse.Builder().code(500).body("<html>").build())

        assertEquals(ApiResult.Failure(ApiError.Http(500)), apiCall { api.getStatus() })
    }

    @Test
    fun `returns an invalid response for a body that does not match the contract`() = runTest {
        server.enqueue(json("""{"status":"DOWN"}"""))

        assertEquals(ApiResult.Failure(ApiError.InvalidResponse), apiCall { api.getStatus() })
    }

    @Test
    fun `returns an invalid response for an empty successful response`() = runTest {
        server.enqueue(MockResponse.Builder().code(204).build())

        assertEquals(ApiResult.Failure(ApiError.InvalidResponse), apiCall { api.getStatus() })
    }

    @Test
    fun `returns a network error when the back end cannot be reached`() = runTest {
        server.close()

        assertEquals(ApiResult.Failure(ApiError.Network), apiCall { api.getStatus() })
    }

    @Test
    fun `maps the value of a success and keeps a failure`() {
        assertEquals(ApiResult.Success(2), ApiResult.Success(1).map { it + 1 })
        val failure = ApiResult.Failure(ApiError.Network)
        assertEquals(failure, (failure as ApiResult<Int>).map { it + 1 })
    }

    @Test
    fun `tells an expired session from the other failures`() {
        assertEquals(true, ApiError.Http(401).isSessionExpired)
        assertEquals(false, ApiError.Http(403).isSessionExpired)
        assertEquals(false, ApiError.Network.isSessionExpired)
        assertEquals(false, (null as ApiError?).isSessionExpired)
    }

    private fun json(body: String) = MockResponse
        .Builder()
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()
}
