package com.gbetton.ramonage.feature.callback

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import io.mockk.coEvery
import io.mockk.coVerify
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
class CallbackRequestsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val requests = CallbackRequests(sampleCallbackRequests, someHandled = false)
    private val repository =
        mockk<CallbackRequestsRepository> { coEvery { requests() } returns ApiResult.Success(requests) }
    private val viewModel = CallbackRequestsViewModel(repository)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads the requests, once at a time`() = runTest(dispatcher) {
        viewModel.refresh()
        viewModel.refresh()
        assertEquals(CallbackRequestsUiState(loading = true), viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(CallbackRequestsUiState(requests), viewModel.uiState.value)
        coVerify(exactly = 1) { repository.requests() }
    }

    @Test
    fun `keeps the requests shown when a refresh fails, tells the failure, then forgets it`() = runTest(dispatcher) {
        viewModel.refresh()
        advanceUntilIdle()
        coEvery { repository.requests() } returns ApiResult.Failure(ApiError.Network)

        viewModel.refresh()
        assertEquals(CallbackRequestsUiState(requests, loading = true), viewModel.uiState.value)
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(requests, error = ApiError.Network), viewModel.uiState.value)

        coEvery { repository.requests() } returns ApiResult.Success(requests)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(requests), viewModel.uiState.value)
    }

    @Test
    fun `tells an expired session`() = runTest(dispatcher) {
        coEvery { repository.requests() } returns ApiResult.Failure(ApiError.Http(401))

        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `forgets the requests at sign-out, even those being loaded`() = runTest(dispatcher) {
        viewModel.refresh()

        viewModel.clear()
        advanceUntilIdle()

        assertEquals(CallbackRequestsUiState(), viewModel.uiState.value)
    }
}
