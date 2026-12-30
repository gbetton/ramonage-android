package com.gbetton.ramonage.feature.request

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentRequestsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val requests = sampleAppointmentRequests
    private val repository =
        mockk<AppointmentRequestsRepository> { coEvery { waiting() } returns ApiResult.Success(requests) }
    private val viewModel = AppointmentRequestsViewModel(repository)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads the requests, once at a time`() = runTest(dispatcher) {
        viewModel.refresh()
        viewModel.refresh()
        assertEquals(AppointmentRequestsUiState(loading = true), viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(AppointmentRequestsUiState(requests), viewModel.uiState.value)
        coVerify(exactly = 1) { repository.waiting() }
    }

    @Test
    fun `keeps the requests shown when a refresh fails, tells the failure, then forgets it`() = runTest(dispatcher) {
        viewModel.refresh()
        advanceUntilIdle()
        coEvery { repository.waiting() } returns ApiResult.Failure(ApiError.Network)

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(AppointmentRequestsUiState(requests, error = ApiError.Network), viewModel.uiState.value)

        coEvery { repository.waiting() } returns ApiResult.Success(requests)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(AppointmentRequestsUiState(requests), viewModel.uiState.value)
    }

    @Test
    fun `counts the requests, none before a load nor after a failed one, as on the web`() {
        assertEquals(0, AppointmentRequestsUiState(loading = true).waitingCount)
        assertEquals(3, AppointmentRequestsUiState(requests, loading = true).waitingCount)
        assertEquals(0, AppointmentRequestsUiState(requests, error = ApiError.Network).waitingCount)
    }

    @Test
    fun `chooses the first free slot, then the one picked, until it is taken`() = runTest(dispatcher) {
        viewModel.refresh()
        advanceUntilIdle()
        val (camille, hugo, bernard) = requests
        assertEquals(0, viewModel.uiState.value.chosenSlot(camille))
        assertEquals(1, viewModel.uiState.value.chosenSlot(hugo))
        assertNull(viewModel.uiState.value.chosenSlot(bernard))

        viewModel.pick(camille.id, 2)

        assertEquals(2, viewModel.uiState.value.chosenSlot(camille))
        assertEquals(1, viewModel.uiState.value.chosenSlot(hugo))
        val taken = camille.copy(slots = camille.slots.dropLast(1) + camille.slots[2].copy(state = SlotState.TAKEN))
        assertEquals(0, viewModel.uiState.value.chosenSlot(taken))
    }

    @Test
    fun `tells an expired session, and forgets the requests at sign-out, even those on their way`() =
        runTest(dispatcher) {
            coEvery { repository.waiting() } returns ApiResult.Failure(ApiError.Http(401))
            viewModel.refresh()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.sessionExpired)

            coEvery { repository.waiting() } returns ApiResult.Success(requests)
            viewModel.refresh()
            viewModel.clear()
            advanceUntilIdle()

            assertEquals(AppointmentRequestsUiState(), viewModel.uiState.value)
        }
}
