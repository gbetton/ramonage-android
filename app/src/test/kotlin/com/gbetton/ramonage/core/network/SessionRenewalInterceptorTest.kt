package com.gbetton.ramonage.core.network

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SessionRenewalInterceptorTest {
    private val server = MockWebServer()
    private var outcome = Renewal.RENEWED

    @Volatile
    private var renewals = 0
    private val client =
        OkHttpClient
            .Builder()
            .addInterceptor(
                SessionRenewalInterceptor {
                    renewals++
                    outcome
                },
            ).build()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun answer(vararg codes: Int) = codes.forEach { server.enqueue(MockResponse.Builder().code(it).build()) }

    private fun call(path: String = "/api/customers/page", body: String? = null): Int = client
        .newCall(
            Request
                .Builder()
                .url(server.url(path))
                .apply { body?.let { post(it.toRequestBody()) } }
                .build(),
        ).execute()
        .use { it.code }

    @Test
    fun `opens a new session, then sends the request again`() {
        answer(401, 200)

        assertEquals(200, call())
        assertEquals(1, renewals)
    }

    @Test
    fun `sends a change again with what was typed, refused with 403 without a session`() {
        answer(403, 201)

        assertEquals(201, call("/api/customers", body = "typed"))

        server.takeRequest()
        assertEquals("typed", server.takeRequest().body?.utf8())
    }

    @Test
    fun `tries once only`() {
        answer(401, 401)

        assertEquals(401, call())
        assertEquals(1, renewals)
    }

    @Test
    fun `lets the other answers through, and the sign-out`() {
        answer(200, 404, 403, 401)

        assertEquals(listOf(200, 404, 403), List(3) { call() })
        assertEquals(401, call("/api/logout", body = ""))
        assertEquals(0, renewals)
    }

    @Test
    fun `gives the refusal back when the administrator has to sign in`() {
        outcome = Renewal.REFUSED
        answer(401)

        assertEquals(401, call())
    }

    @Test
    fun `fails as a network error when nobody could tell`() {
        outcome = Renewal.UNREACHABLE
        answer(401)

        assertThrows(IOException::class.java) { call() }
    }

    @Test
    fun `renews once for the requests that lose the session together`() {
        val together = CountDownLatch(REQUESTS)
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val lost = together.count > 0
                    together.countDown()
                    together.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    return MockResponse.Builder().code(if (lost) 401 else 200).build()
                }
            }
        val threads = Executors.newFixedThreadPool(REQUESTS)

        val answers = List(REQUESTS) {
            threads.submit<Int> { call() }
        }.map { it.get(TIMEOUT_SECONDS, TimeUnit.SECONDS) }

        threads.shutdown()
        assertEquals(List(REQUESTS) { 200 }, answers)
        assertEquals(1, renewals)
    }

    private companion object {
        const val REQUESTS = 3
        const val TIMEOUT_SECONDS = 10L
    }
}
