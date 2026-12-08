package com.gbetton.ramonage.feature.status

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import io.mockk.coEvery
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
import org.junit.Before
import org.junit.Test

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class StatusViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<StatusRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `is loading, then shows a reachable back end`() = runTest(dispatcher) {
        coEvery { repository.backendStatus() } returns ApiResult.Success(BackendStatus("1.2.3"))

        val viewModel = StatusViewModel(repository)
        assertEquals(StatusUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(StatusUiState.Reachable("1.2.3"), viewModel.uiState.value)
    }

    @Test
    fun `shows why the back end is unreachable`() = runTest(dispatcher) {
        coEvery { repository.backendStatus() } returns ApiResult.Failure(ApiError.Network)

        val viewModel = StatusViewModel(repository)
        advanceUntilIdle()

        assertEquals(StatusUiState.Unreachable(ApiError.Network), viewModel.uiState.value)
    }

    @Test
    fun `asks again on retry`() = runTest(dispatcher) {
        coEvery { repository.backendStatus() } returnsMany
            listOf(ApiResult.Failure(ApiError.Network), ApiResult.Success(BackendStatus("1.2.3")))
        val viewModel = StatusViewModel(repository)
        advanceUntilIdle()

        viewModel.retry()
        assertEquals(StatusUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(StatusUiState.Reachable("1.2.3"), viewModel.uiState.value)
    }
}
