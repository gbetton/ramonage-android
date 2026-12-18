package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
    private val travels = mockk<TravelsRepository>()
    private val monday = LocalDate.of(2026, 12, 14)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { travels.travelsToNext(any()) } returns ApiResult.Success(sampleTravels)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `waits for a day, then gives it`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        val viewModel = AppointmentsViewModel(repository, travels)

        viewModel.load(monday)
        assertEquals(DayUiState(loading = true), viewModel.uiState.value.day(monday))
        advanceUntilIdle()

        assertEquals(DayUiState(schedule = sampleDay, travels = sampleTravels), viewModel.uiState.value.day(monday))
        assertEquals(DayUiState(), viewModel.uiState.value.day(monday.plusDays(1)))
    }

    @Test
    fun `keeps a day while it loads again, and after a failure`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        val viewModel = AppointmentsViewModel(repository, travels)
        viewModel.load(monday)
        advanceUntilIdle()
        coEvery { repository.day(monday) } returns ApiResult.Failure(ApiError.Network)

        viewModel.load(monday)
        val kept = DayUiState(schedule = sampleDay, travels = sampleTravels)
        assertEquals(kept.copy(loading = true), viewModel.uiState.value.day(monday))
        advanceUntilIdle()

        assertEquals(kept.copy(error = ApiError.Network), viewModel.uiState.value.day(monday))
        assertFalse(viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `shows a day before its roads, and without them when they fail`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        coEvery { travels.travelsToNext(monday) } coAnswers {
            delay(MEASURE_MILLIS)
            ApiResult.Failure(ApiError.Network)
        }
        val viewModel = AppointmentsViewModel(repository, travels)

        viewModel.load(monday)
        advanceTimeBy(MEASURE_MILLIS / 2)
        assertEquals(DayUiState(schedule = sampleDay), viewModel.uiState.value.day(monday))
        advanceUntilIdle()

        assertEquals(DayUiState(schedule = sampleDay), viewModel.uiState.value.day(monday))
    }

    @Test
    fun `keeps the roads of a day that did not change when they fail to load again`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        val viewModel = AppointmentsViewModel(repository, travels)
        viewModel.load(monday)
        advanceUntilIdle()
        coEvery { travels.travelsToNext(monday) } returns ApiResult.Failure(ApiError.Http(503))

        viewModel.load(monday)
        advanceUntilIdle()

        coVerify(exactly = 2) { travels.travelsToNext(monday) }
        assertEquals(DayUiState(schedule = sampleDay, travels = sampleTravels), viewModel.uiState.value.day(monday))
    }

    @Test
    fun `drops the roads of a day that changed until the new ones are known`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        val viewModel = AppointmentsViewModel(repository, travels)
        viewModel.load(monday)
        advanceUntilIdle()
        val changed = sampleDay.copy(appointments = sampleDay.appointments.drop(1))
        val newTravels = sampleTravels.copy(roads = sampleTravels.roads - "Durand-08:00")
        coEvery { repository.day(monday) } returns ApiResult.Success(changed)
        coEvery { travels.travelsToNext(monday) } coAnswers {
            delay(MEASURE_MILLIS)
            ApiResult.Success(newTravels)
        }

        viewModel.load(monday)
        advanceTimeBy(MEASURE_MILLIS / 2)
        assertEquals(DayUiState(schedule = changed), viewModel.uiState.value.day(monday))
        advanceUntilIdle()

        assertEquals(DayUiState(schedule = changed, travels = newTravels), viewModel.uiState.value.day(monday))
    }

    @Test
    fun `loads a day again while its roads are still asked, and keeps only the last ones`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        coEvery { travels.travelsToNext(monday) } coAnswers {
            delay(MEASURE_MILLIS)
            ApiResult.Success(sampleTravels.copy(roads = emptyMap()))
        } andThen ApiResult.Success(sampleTravels)
        val viewModel = AppointmentsViewModel(repository, travels)
        viewModel.load(monday)
        advanceTimeBy(MEASURE_MILLIS / 2)

        viewModel.load(monday)
        advanceUntilIdle()

        coVerify(exactly = 2) { repository.day(monday) }
        assertEquals(DayUiState(schedule = sampleDay, travels = sampleTravels), viewModel.uiState.value.day(monday))
    }

    @Test
    fun `loads a day once at a time`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Success(sampleDay)
        val viewModel = AppointmentsViewModel(repository, travels)

        viewModel.load(monday)
        viewModel.load(monday)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.day(monday) }
    }

    @Test
    fun `tells when the session expired, and forgets everything at sign-out`() = runTest(dispatcher) {
        coEvery { repository.day(monday) } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = AppointmentsViewModel(repository, travels)
        viewModel.load(monday)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sessionExpired)

        viewModel.clear()

        assertEquals(AppointmentsUiState(), viewModel.uiState.value)
    }

    private companion object {
        /** How long the back end takes to measure the roads, in these tests. */
        const val MEASURE_MILLIS = 1_000L
    }
}
