package com.gbetton.ramonage.feature.update

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import java.io.IOException
import java.io.OutputStream

/** An APK published on GitHub, of [size] bytes. */
data class AppUpdate(val version: AppVersion, val url: String, val size: Long)

/**
 * The versions of the app published on GitHub.
 *
 * @param release the release that holds the APK of this app, as [GithubReleasesApi.release] takes it; empty for an app
 *   that is not published.
 */
class UpdatesRepository(
    private val api: GithubReleasesApi,
    private val installer: AppInstaller,
    private val release: String,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** The version published, null when there is none. */
    suspend fun published(): ApiResult<AppUpdate?> {
        if (release.isEmpty()) return ApiResult.Success(null)
        return withContext(io) { apiCall { api.release(release) } }.map { found ->
            // Two APKs for a moment, while the test release is being replaced.
            found.assets.mapNotNull { it.toUpdate() }.maxByOrNull { it.version }
        }
    }

    /**
     * Downloads [update], telling its progress in percent, and returns the number to [install] it with.
     */
    suspend fun download(update: AppUpdate, onProgress: (Int) -> Unit): ApiResult<Int> = withContext(io) {
        when (val response = apiCall { api.download(update.url) }) {
            is ApiResult.Failure -> response

            is ApiResult.Success ->
                try {
                    response.value.use { body ->
                        ApiResult.Success(installer.write(update.size) { body.copyTo(it, update.size, onProgress) })
                    }
                } catch (_: IOException) {
                    ApiResult.Failure(ApiError.Network)
                }
        }
    }

    suspend fun install(id: Int): InstallOutcome = installer.install(id)

    private suspend fun ResponseBody.copyTo(output: OutputStream, size: Long, onProgress: (Int) -> Unit) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val input = byteStream()
        var copied = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            copied += read
            onProgress((copied * PERCENT / size).toInt())
        }
        if (copied != size) throw IOException("$copied bytes instead of $size")
    }

    private fun GithubAsset.toUpdate(): AppUpdate? = APK_NAME
        .matchEntire(name)
        ?.let { AppVersion.parse(it.groupValues[1]) }
        ?.let { AppUpdate(it, downloadUrl, size) }

    private companion object {
        /** The name that scripts/publish-test-release.sh gives to the APK, and that production releases must give. */
        val APK_NAME = Regex("""ramonage-(\d+(?:\.\d+)*)\.apk""")
        const val PERCENT = 100
    }
}
