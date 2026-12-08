package com.gbetton.ramonage.feature.status

import com.gbetton.ramonage.api.StatusApi
import com.gbetton.ramonage.api.model.Status
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response

class StatusRepositoryTest {
    private val api = mockk<StatusApi>()

    @Test
    fun `gives the version of a running back end`() = runTest {
        coEvery { api.getStatus() } returns Response.success(Status(Status.Status.UP, "1.2.3"))

        val result = StatusRepository(api, StandardTestDispatcher(testScheduler)).backendStatus()

        assertEquals(ApiResult.Success(BackendStatus("1.2.3")), result)
    }

    @Test
    fun `gives the error of a failing back end`() = runTest {
        coEvery { api.getStatus() } returns Response.error(500, "".toResponseBody())

        val result = StatusRepository(api, StandardTestDispatcher(testScheduler)).backendStatus()

        assertEquals(ApiResult.Failure(ApiError.Http(500)), result)
    }
}
