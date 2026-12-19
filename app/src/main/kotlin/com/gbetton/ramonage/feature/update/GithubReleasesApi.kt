package com.gbetton.ramonage.feature.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Streaming
import retrofit2.http.Url
import java.time.Duration

/** What the app reads of a GitHub release: its files. */
@Serializable
data class GithubRelease(val assets: List<GithubAsset>)

@Serializable
data class GithubAsset(val name: String, val size: Long, @SerialName("browser_download_url") val downloadUrl: String)

/** The releases of the app, in its public GitHub repository: no account is needed. */
interface GithubReleasesApi {
    /** @param release `latest`, the latest release published, pre-releases left out, or `tags/<tag>`. */
    @GET("repos/gbetton/ramonage-android/releases/{release}")
    suspend fun release(@Path("release", encoded = true) release: String): Response<GithubRelease>

    @Streaming
    @GET
    suspend fun download(@Url url: String): Response<ResponseBody>

    companion object {
        private const val GITHUB_URL = "https://api.github.com/"
        private val TIMEOUT = Duration.ofSeconds(10)
        private val json = Json { ignoreUnknownKeys = true }

        /** With an HTTP client of its own: the cookies of the back end are never sent to GitHub. */
        fun create(url: String = GITHUB_URL): GithubReleasesApi = Retrofit
            .Builder()
            .baseUrl(url)
            .client(OkHttpClient.Builder().connectTimeout(TIMEOUT).readTimeout(TIMEOUT).build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GithubReleasesApi::class.java)
    }
}
