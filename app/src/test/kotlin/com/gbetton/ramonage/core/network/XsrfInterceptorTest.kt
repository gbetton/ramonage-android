package com.gbetton.ramonage.core.network

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class XsrfInterceptorTest {
    private val server = MockWebServer()
    private val cookies =
        object : CookieJar {
            val kept = mutableListOf<Cookie>()

            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                kept += cookies
            }

            override fun loadForRequest(url: HttpUrl) = kept.filter { it.matches(url) }
        }
    private val client = OkHttpClient.Builder().cookieJar(cookies).addInterceptor(XsrfInterceptor(cookies)).build()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    @Test
    fun `sends the token of the cookie on a request that changes data`() {
        server.enqueue(MockResponse.Builder().addHeader("Set-Cookie", "XSRF-TOKEN=abc; Path=/").build())
        server.enqueue(MockResponse.Builder().build())

        client.newCall(Request.Builder().url(server.url("/api/instance")).build()).execute().close()
        client.newCall(post()).execute().close()

        assertNull(server.takeRequest().headers[XsrfInterceptor.HEADER])
        assertEquals("abc", server.takeRequest().headers[XsrfInterceptor.HEADER])
    }

    @Test
    fun `sends no token before the back end gave one`() {
        server.enqueue(MockResponse.Builder().build())

        client.newCall(post()).execute().close()

        assertNull(server.takeRequest().headers[XsrfInterceptor.HEADER])
    }

    private fun post() = Request.Builder().url(server.url("/api/logout")).post("".toRequestBody()).build()
}
