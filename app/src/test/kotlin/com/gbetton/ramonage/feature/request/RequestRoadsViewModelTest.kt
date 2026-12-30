package com.gbetton.ramonage.feature.request

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.appointments.Road
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class RequestRoadsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository =
        mockk<AppointmentsRepository> {
            coEvery { roads("before", listOf("c1")) } returns ApiResult.Success(mapOf("c1" to TO))
            coEvery { roads("c1", listOf("after")) } returns ApiResult.Success(mapOf("after" to FROM))
        }
    private val viewModel = RequestRoadsViewModel(repository)
    private val around = CustomersAround("c1", "before", "after")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads the road to the customer and the one from there, once`() = runTest(dispatcher) {
        viewModel.load(around)
        assertEquals(RequestRoads(around), viewModel.uiState.value)
        viewModel.load(around)
        advanceUntilIdle()
        viewModel.load(around)
        advanceUntilIdle()

        assertEquals(RequestRoads(around, TO, FROM), viewModel.uiState.value)
        coVerify(exactly = 1) { repository.roads("before", listOf("c1")) }
        coVerify(exactly = 1) { repository.roads("c1", listOf("after")) }
    }

    @Test
    fun `asks no road without anybody around, and drops those of another slot`() = runTest(dispatcher) {
        viewModel.load(around)
        val alone = CustomersAround("c1", null, null)
        viewModel.load(alone)
        advanceUntilIdle()

        assertEquals(RequestRoads(alone), viewModel.uiState.value)
        confirmVerified(repository)
    }

    @Test
    fun `asks again after a failure, and tells an expired session`() = runTest(dispatcher) {
        coEvery { repository.roads("before", listOf("c1")) } returns ApiResult.Failure(ApiError.Http(401))
        viewModel.load(around)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sessionExpired)

        coEvery { repository.roads("before", listOf("c1")) } returns ApiResult.Success(emptyMap())
        viewModel.load(around)
        advanceUntilIdle()
        assertEquals(RequestRoads(around, toCustomer = null, fromCustomer = FROM), viewModel.uiState.value)

        viewModel.clear()
        assertEquals(RequestRoads(), viewModel.uiState.value)
    }

    private companion object {
        val TO = Road(18_000, 1_300)
        val FROM = Road(5_200, 480)
    }
}
