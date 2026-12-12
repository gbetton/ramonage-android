package com.gbetton.ramonage.feature.appointments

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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<AppointmentsRepository>()
    private val monday = LocalDate.of(2026, 12, 14)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `waits for a day, then gives it`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        val viewModel = AppointmentsViewModel(repository)

        viewModel.load(monday)
        assertEquals(DayUiState(loading = true), viewModel.uiState.value.day(monday))
        advanceUntilIdle()

        assertEquals(DayUiState(schedule = sampleDay), viewModel.uiState.value.day(monday))
        assertEquals(DayUiState(), viewModel.uiState.value.day(monday.plusDays(1)))
    }

    @Test
    fun `keeps a day while it loads again, and after a failure`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        val viewModel = AppointmentsViewModel(repository)
        viewModel.load(monday)
        advanceUntilIdle()
        coEvery { repository.day(monday) } returns ApiResult.Failure(ApiError.Network)

        viewModel.load(monday)
        assertEquals(DayUiState(schedule = sampleDay, loading = true), viewModel.uiState.value.day(monday))
        advanceUntilIdle()

        assertEquals(DayUiState(schedule = sampleDay, error = ApiError.Network), viewModel.uiState.value.day(monday))
        assertFalse(viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `loads a day once at a time`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        val viewModel = AppointmentsViewModel(repository)

        viewModel.load(monday)
        viewModel.load(monday)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.day(monday) }
    }

    @Test
    fun `tells when the session expired, and forgets everything at sign-out`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = AppointmentsViewModel(repository)
        viewModel.load(monday)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sessionExpired)

        viewModel.clear()

        assertEquals(AppointmentsUiState(), viewModel.uiState.value)
    }
}
