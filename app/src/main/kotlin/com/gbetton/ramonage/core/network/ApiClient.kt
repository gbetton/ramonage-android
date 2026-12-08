package com.gbetton.ramonage.core.network

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Duration

/** Builds the HTTP client of the Ramonage API, whose interfaces are generated from its OpenAPI contract. */
object ApiClient {
    private val TIMEOUT: Duration = Duration.ofSeconds(10)

    // The back end leaves empty fields out and may add new ones: an older app must keep reading its answers.
    private val json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

    /**
     * @param backendUrl the root URL of the back end, ending with a slash; the API lives under `api/`.
     */
    fun create(backendUrl: String, httpClient: OkHttpClient = defaultHttpClient()): Retrofit = Retrofit
        .Builder()
        .baseUrl(backendUrl + "api/")
        .client(httpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    private fun defaultHttpClient(): OkHttpClient = OkHttpClient
        .Builder()
        .connectTimeout(TIMEOUT)
        .readTimeout(TIMEOUT)
        .writeTimeout(TIMEOUT)
        .build()
}
