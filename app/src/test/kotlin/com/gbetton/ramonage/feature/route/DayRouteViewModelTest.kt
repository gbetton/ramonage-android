package com.gbetton.ramonage.feature.route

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
import java.time.LocalDate

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class DayRouteViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<DayRouteRepository>()
    private val day = LocalDate.of(2026, 12, 14)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `asks the route once, then gives its link until it is opened`() = runTest(dispatcher) {
        coEvery { repository.stops(day) } returns ApiResult.Success(DayStops("Annecy", listOf("Sévrier")))
        val viewModel = DayRouteViewModel(repository)

        viewModel.open(day)
        viewModel.open(day)
        assertEquals(day, viewModel.uiState.value.loading)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.stops(day) }
        assertTrue(viewModel.uiState.value.link!!.startsWith("https://www.google.com/maps/dir/?api=1"))
        viewModel.opened(started = true)
        assertEquals(DayRouteUiState(), viewModel.uiState.value)
    }

    @Test
    fun `tells why the route does not open, until it is dismissed`() = runTest(dispatcher) {
        coEvery { repository.stops(day) } returns ApiResult.Success(DayStops(null, listOf("Sévrier")))
        val viewModel = DayRouteViewModel(repository)

        viewModel.open(day)
        advanceUntilIdle()
        assertEquals(RouteProblem.NO_DEPARTURE, viewModel.uiState.value.problem)
        viewModel.dismiss()

        assertEquals(DayRouteUiState(), viewModel.uiState.value)
    }

    @Test
    fun `tells when no app opens the link`() = runTest(dispatcher) {
        coEvery { repository.stops(day) } returns ApiResult.Success(DayStops("Annecy", listOf("Sévrier")))
        val viewModel = DayRouteViewModel(repository)
        viewModel.open(day)
        advanceUntilIdle()

        viewModel.opened(started = false)

        assertEquals(DayRouteUiState(problem = RouteProblem.NO_APP), viewModel.uiState.value)
    }

    @Test
    fun `stops asking at sign-out, so that the route never opens for the next administrator`() = runTest(dispatcher) {
        coEvery { repository.stops(day) } returns ApiResult.Success(DayStops("Annecy", listOf("Sévrier")))
        val viewModel = DayRouteViewModel(repository)

        viewModel.open(day)
        viewModel.clear()
        advanceUntilIdle()

        assertEquals(DayRouteUiState(), viewModel.uiState.value)
    }

    @Test
    fun `tells an expired session, and forgets everything at sign-out`() = runTest(dispatcher) {
        coEvery { repository.stops(day) } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = DayRouteViewModel(repository)
        viewModel.open(day)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sessionExpired)
        viewModel.clear()
        assertEquals(DayRouteUiState(), viewModel.uiState.value)
    }
}
