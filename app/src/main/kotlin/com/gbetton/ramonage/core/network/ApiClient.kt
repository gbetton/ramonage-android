package com.gbetton.ramonage.core.network

import kotlinx.serialization.json.Json
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Duration

/** Builds the HTTP client of the Ramonage API, whose interfaces are generated from its OpenAPI contract. */
object ApiClient {
    private val TIMEOUT: Duration = Duration.ofSeconds(10)

    // The server sleeps when nobody uses it, and its first answer then takes 10 to 20 seconds. Firebase Hosting, in
    // front of it, gives up after 60 seconds.
    private val ANSWER_TIMEOUT: Duration = Duration.ofSeconds(60)

    // The back end leaves empty fields out and may add new ones: an older app must keep reading its answers.
    private val json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

    /**
     * @param backendUrl the root URL of the back end, ending with a slash; the API lives under `api/`.
     * @param cookieJar keeps the session and CSRF cookies of the back end.
     * @param renewal opens a new session when the back end no longer knows the one of a request.
     */
    fun create(
        backendUrl: String,
        cookieJar: CookieJar = CookieJar.NO_COOKIES,
        renewal: SessionRenewal? = null,
    ): Retrofit = Retrofit
        .Builder()
        .baseUrl(backendUrl + "api/")
        .client(httpClient(cookieJar, renewal))
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private fun httpClient(cookieJar: CookieJar, renewal: SessionRenewal?): OkHttpClient = OkHttpClient
        .Builder()
        .cookieJar(cookieJar)
        .apply { renewal?.let { addInterceptor(SessionRenewalInterceptor(it)) } }
        .addInterceptor(XsrfInterceptor(cookieJar))
        .connectTimeout(TIMEOUT)
        .readTimeout(ANSWER_TIMEOUT)
        .writeTimeout(TIMEOUT)
        .build()
}
