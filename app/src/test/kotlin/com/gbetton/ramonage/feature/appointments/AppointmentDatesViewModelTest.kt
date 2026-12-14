package com.gbetton.ramonage.feature.appointments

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentDatesViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<AppointmentsRepository>()
    private val dates = AppointmentDates(next = AppointmentStart("a", LocalDate.of(2026, 12, 17), 14 * 60), last = null)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads the dates of the customer shown, keeping them while they load again`() = runTest(dispatcher) {
        coEvery { repository.appointmentDates("c1") } returns ApiResult.Success(dates)
        val viewModel = AppointmentDatesViewModel(repository)

        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.load("c1")

        assertEquals(dates, viewModel.uiState.value.dates)
    }

    @Test
    fun `never shows the dates of the customer before, and tells an expired session`() = runTest(dispatcher) {
        coEvery { repository.appointmentDates("c1") } returns ApiResult.Success(dates)
        coEvery { repository.appointmentDates("c2") } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = AppointmentDatesViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()

        viewModel.load("c2")
        assertNull(viewModel.uiState.value.dates)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sessionExpired)
    }
}
