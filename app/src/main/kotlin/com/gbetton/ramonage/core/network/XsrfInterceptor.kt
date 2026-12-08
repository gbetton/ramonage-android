package com.gbetton.ramonage.core.network

import okhttp3.CookieJar
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Sends back the CSRF token of the back end, as its web front end does: the value of the `XSRF-TOKEN` cookie in the
 * `X-XSRF-TOKEN` header of every request that may change data. The back end refuses such requests without it.
 */
class XsrfInterceptor(private val cookieJar: CookieJar) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method in SAFE_METHODS || request.header(HEADER) != null) {
            return chain.proceed(request)
        }
        val token = cookieJar.loadForRequest(request.url).firstOrNull { it.name == COOKIE }?.value
        return chain.proceed(if (token == null) request else request.newBuilder().header(HEADER, token).build())
    }

    companion object {
        const val COOKIE = "XSRF-TOKEN"
        const val HEADER = "X-XSRF-TOKEN"
        private val SAFE_METHODS = setOf("GET", "HEAD", "OPTIONS", "TRACE")
    }
}
