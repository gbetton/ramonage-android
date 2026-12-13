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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerHistoryViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<AppointmentsRepository>()
    private val history = listOf(DatedAppointment(LocalDate.of(2026, 12, 14), appointment("09:00", "10:00")))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads the history of the customer opened, again each time it is opened`() = runTest(dispatcher) {
        coEvery { repository.customerAppointments("c1") } returns ApiResult.Success(history)
        val viewModel = CustomerHistoryViewModel(repository)

        viewModel.open("c1")
        assertTrue(viewModel.uiState.value.loading)
        advanceUntilIdle()
        assertEquals(history, viewModel.uiState.value.appointments)
        viewModel.open("c1")
        assertEquals(history, viewModel.uiState.value.appointments)
        advanceUntilIdle()

        coVerify(exactly = 2) { repository.customerAppointments("c1") }
        assertFalse(viewModel.uiState.value.loading)
    }

    @Test
    fun `never shows the history of the customer before`() = runTest(dispatcher) {
        coEvery { repository.customerAppointments("c1") } returns ApiResult.Success(history)
        coEvery { repository.customerAppointments("c2") } returns ApiResult.Success(emptyList())
        val viewModel = CustomerHistoryViewModel(repository)
        viewModel.open("c1")
        advanceUntilIdle()

        viewModel.open("c2")

        assertNull(viewModel.uiState.value.appointments)
        advanceUntilIdle()
        assertEquals(emptyList<DatedAppointment>(), viewModel.uiState.value.appointments)
    }

    @Test
    fun `keeps the history shown when a refresh fails, and tells the failure`() = runTest(dispatcher) {
        coEvery { repository.customerAppointments("c1") } returns ApiResult.Success(history)
        val viewModel = CustomerHistoryViewModel(repository)
        viewModel.open("c1")
        advanceUntilIdle()
        coEvery { repository.customerAppointments("c1") } returns ApiResult.Failure(ApiError.Network)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(history, viewModel.uiState.value.appointments)
        assertEquals(ApiError.Network, viewModel.uiState.value.error)
    }

    @Test
    fun `tells an unknown customer and an expired session`() = runTest(dispatcher) {
        coEvery { repository.customerAppointments("c1") } returns ApiResult.Failure(ApiError.Http(404))
        coEvery { repository.customerAppointments("c2") } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = CustomerHistoryViewModel(repository)

        viewModel.open("c1")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.unknownCustomer)
        viewModel.open("c2")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sessionExpired)
    }
}
