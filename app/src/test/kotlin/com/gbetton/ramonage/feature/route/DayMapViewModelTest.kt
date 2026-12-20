package com.gbetton.ramonage.feature.route

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

// advanceUntilIdle is still experimental in kotlinx-coroutines-test; it is the documented way to run coroutines.
@OptIn(ExperimentalCoroutinesApi::class)
class DayMapViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val repository = mockk<DayRouteRepository>()
    private val day = LocalDate.of(2026, 12, 14)
    private val places = DayMap(Place(45.9, 6.1), mapOf("1" to Place(45.8, 6.2)))
    private val whole = places.copy(road = listOf(Place(45.9, 6.1), Place(45.8, 6.2)))

    @Test
    fun `gives the customers without waiting for the road`() = runTest(dispatcher) {
        coEvery { repository.map(day, road = false) } returns ApiResult.Success(places)
        coEvery { repository.map(day, road = true) } coAnswers { awaitCancellation() }
        val viewModel = DayMapViewModel(repository)
        viewModel.load(day)
        advanceUntilIdle()
        assertEquals(mapOf(day to places), viewModel.uiState.value)

        coEvery { repository.map(day, road = true) } returns ApiResult.Success(whole)
        viewModel.load(day)
        advanceUntilIdle()
        assertEquals(mapOf(day to whole), viewModel.uiState.value)
    }

    @Test
    fun `keeps the road while it is loaded again, and the map after a failure`() = runTest(dispatcher) {
        coEvery { repository.map(day, road = false) } returns ApiResult.Success(places)
        coEvery { repository.map(day, road = true) } returns ApiResult.Success(whole)
        val viewModel = DayMapViewModel(repository)
        viewModel.load(day)
        advanceUntilIdle()

        coEvery { repository.map(day, road = true) } returns ApiResult.Failure(ApiError.Network)
        viewModel.load(day)
        advanceUntilIdle()
        assertEquals(whole, viewModel.uiState.value[day])

        coEvery { repository.map(day, road = false) } returns ApiResult.Failure(ApiError.Network)
        viewModel.load(day)
        advanceUntilIdle()
        assertEquals(whole, viewModel.uiState.value[day])
    }
}
