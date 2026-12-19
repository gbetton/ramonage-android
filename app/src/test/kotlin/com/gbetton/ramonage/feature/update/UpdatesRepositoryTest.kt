package com.gbetton.ramonage.feature.update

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
import java.io.ByteArrayOutputStream
import java.io.OutputStream

/** The repository with the real HTTP client, against a fake GitHub. */
class UpdatesRepositoryTest {
    private val server = MockWebServer()
    private val installer = FakeInstaller()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository(release: String = "tags/test") = UpdatesRepository(
        GithubReleasesApi.create(server.url("/").toString()),
        installer,
        release,
        StandardTestDispatcher(testScheduler),
    )

    private fun update(size: Long) = AppUpdate(AppVersion.parse("0.1.0.60")!!, server.url("/apk").toString(), size)

    @Test
    fun `reads the newest APK of the release`() = runTest {
        server.enqueue(
            answer(release(asset("ramonage-0.1.0.9.apk"), asset("notes.txt"), asset("ramonage-0.1.0.60.apk"))),
        )

        val published = repository().published()

        assertEquals("/repos/gbetton/ramonage-android/releases/tags/test", server.takeRequest().url.encodedPath)
        val expected = AppUpdate(AppVersion.parse("0.1.0.60")!!, "https://example.com/ramonage-0.1.0.60.apk", 12)
        assertEquals(ApiResult.Success(expected), published)
    }

    @Test
    fun `finds nothing in a release without an APK, nor for an app that is not published`() = runTest {
        server.enqueue(answer(release(asset("notes.txt"))))

        assertEquals(ApiResult.Success(null), repository("latest").published())
        assertEquals(ApiResult.Success(null), repository("").published())

        assertEquals(1, server.requestCount)
    }

    @Test
    fun `tells that there is no release`() = runTest {
        server.enqueue(answer("{}", 404))

        assertEquals(ApiResult.Failure(ApiError.Http(404)), repository("latest").published())
    }

    @Test
    fun `hands the APK to the installer, with its progress`() = runTest {
        server.enqueue(answer("the bytes"))
        val progress = mutableListOf<Int>()

        val downloaded = repository().download(update(size = 9)) { progress += it }

        assertEquals(ApiResult.Success(FakeInstaller.ID), downloaded)
        assertEquals("the bytes", installer.written.toString())
        assertEquals(100, progress.last())
        assertEquals(InstallOutcome.INSTALLED, repository().install(FakeInstaller.ID))
    }

    @Test
    fun `refuses an APK cut short, or not found`() = runTest {
        server.enqueue(answer("the by"))
        server.enqueue(answer("", 404))
        val repository = repository()

        assertEquals(ApiResult.Failure(ApiError.Network), repository.download(update(size = 9)) {})
        assertEquals(ApiResult.Failure(ApiError.Http(404)), repository.download(update(size = 9)) {})
    }

    private class FakeInstaller : AppInstaller {
        val written = ByteArrayOutputStream()

        override suspend fun write(size: Long, copy: suspend (OutputStream) -> Unit): Int {
            copy(written)
            return ID
        }

        override suspend fun install(id: Int) = InstallOutcome.INSTALLED

        companion object {
            const val ID = 7
        }
    }

    private companion object {
        fun answer(body: String, code: Int = 200) = MockResponse.Builder().code(code).body(body).build()

        fun release(vararg assets: String) = """{"tag_name":"test","assets":[${assets.joinToString()}]}"""

        fun asset(name: String) =
            """{"name":"$name","size":12,"browser_download_url":"https://example.com/$name","state":"uploaded"}"""
    }
}
