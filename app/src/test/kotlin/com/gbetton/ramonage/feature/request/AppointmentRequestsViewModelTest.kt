package com.gbetton.ramonage.feature.request

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
    fun `accepts the slot chosen, one request at a time, takes it off the list, then loads the others again`() =
        runTest(dispatcher) {
            coEvery { repository.accept(any(), any()) } returns ApiResult.Success(MADE)
            viewModel.refresh()
            advanceUntilIdle()
            viewModel.pick("a1", 1)

            viewModel.accept("a1")
            viewModel.accept("a2")
            assertEquals("a1", viewModel.uiState.value.answering)
            // The back end no longer gives the request, and the appointment took the slot of another one.
            val left = requests.drop(1).map { it.copy(slots = it.slots.take(1)) }
            coEvery { repository.waiting() } returns ApiResult.Success(left)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(left, state.requests)
            assertNull(state.answering)
            assertEquals(AnswerOutcome("a1", "Camille Durand", AnswerResult.Accepted(MADE)), state.outcome)
            coVerify(exactly = 1) { repository.accept(any(), any()) }
            coVerify { repository.accept("a1", requests[0].slots[1]) }

            viewModel.outcomeTold()
            assertNull(viewModel.uiState.value.outcome)
        }

    @Test
    fun `does not let a load that began before the answer bring the request back`() = runTest(dispatcher) {
        viewModel.refresh()
        advanceUntilIdle()
        coEvery { repository.accept(any(), any()) } returns ApiResult.Success(MADE)
        coEvery { repository.waiting() } coAnswers {
            delay(1_000)
            ApiResult.Success(requests)
        }
        viewModel.refresh()
        runCurrent()

        coEvery { repository.waiting() } returns ApiResult.Success(requests.drop(1))
        viewModel.accept("a1")
        advanceUntilIdle()

        assertEquals(requests.drop(1), viewModel.uiState.value.requests)
    }

    @Test
    fun `accepts nothing without a free slot, nor for a request that is gone`() = runTest(dispatcher) {
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.accept("a3")
        viewModel.accept("gone")
        advanceUntilIdle()

        coVerify(exactly = 0) { repository.accept(any(), any()) }
        assertEquals(AppointmentRequestsUiState(requests), viewModel.uiState.value)
    }

    @Test
    fun `tells a slot taken meanwhile, and loads the requests again to show it`() = runTest(dispatcher) {
        val taken = requests.map { request -> request.copy(slots = request.slots.map { it.copy(state = TAKEN) }) }

        val state = stateAfter(ApiError.Http(409, "slot_taken")) { ApiResult.Success(taken) }

        assertEquals(AnswerResult.SlotTaken, state.outcome?.result)
        assertEquals(taken, state.requests)
    }

    @Test
    fun `takes off the list a request answered, cancelled or deleted meanwhile`() = runTest(dispatcher) {
        for (error in listOf(ApiError.Http(409, "not_waiting"), ApiError.Http(404))) {
            // Even when the list cannot be loaded again.
            val state = stateAfter(error) { ApiResult.Failure(ApiError.Network) }

            assertEquals(AnswerResult.NotWaiting, state.outcome?.result)
            assertEquals(requests.drop(1), state.requests)
        }
    }

    @Test
    fun `keeps the request when the back end cannot be reached or fails`() = runTest(dispatcher) {
        for (error in listOf(ApiError.Network, ApiError.Http(500))) {
            val state = stateAfter(error) { ApiResult.Success(requests) }

            assertEquals(AnswerResult.Failed(error), state.outcome?.result)
            assertEquals(requests, state.requests)
            assertNull(state.answering)
        }
        // Loaded at first each time, and again only after the back end answered.
        coVerify(exactly = 3) { repository.waiting() }
    }

    @Test
    fun `refuses a request, even without a free slot, and takes it off the list`() = runTest(dispatcher) {
        coEvery { repository.refuse("a3") } returns ApiResult.Success(Unit)
        viewModel.refresh()
        advanceUntilIdle()
        coEvery { repository.waiting() } returns ApiResult.Success(requests.dropLast(1))

        viewModel.refuse("gone")
        viewModel.refuse("a3")
        advanceUntilIdle()

        val outcome = AnswerOutcome("a3", "Bernard", AnswerResult.Refused)
        assertEquals(AppointmentRequestsUiState(requests.dropLast(1), outcome = outcome), viewModel.uiState.value)
        coVerify(exactly = 1) { repository.refuse(any()) }
    }

    @Test
    fun `keeps a request whose refusal failed, not one answered meanwhile`() = runTest(dispatcher) {
        coEvery { repository.refuse("a1") } returns
            ApiResult.Failure(ApiError.Network) andThen ApiResult.Failure(ApiError.Http(409, "not_waiting"))
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.refuse("a1")
        advanceUntilIdle()
        assertEquals(AnswerResult.Failed(ApiError.Network), viewModel.uiState.value.outcome?.result)
        assertEquals(requests, viewModel.uiState.value.requests)

        coEvery { repository.waiting() } returns ApiResult.Success(requests.drop(1))
        viewModel.refuse("a1")
        advanceUntilIdle()
        assertEquals(AnswerResult.NotWaiting, viewModel.uiState.value.outcome?.result)
        assertEquals(requests.drop(1), viewModel.uiState.value.requests)
    }

    /** The state once the acceptance of the first request failed with [error], and the next load gave [reloaded]. */
    private fun TestScope.stateAfter(
        error: ApiError,
        reloaded: () -> ApiResult<List<AppointmentRequest>>,
    ): AppointmentRequestsUiState {
        coEvery { repository.waiting() } returns ApiResult.Success(requests)
        coEvery { repository.accept(any(), any()) } returns ApiResult.Failure(error)
        viewModel.refresh()
        advanceUntilIdle()
        coEvery { repository.waiting() } returns reloaded()
        viewModel.accept("a1")
        advanceUntilIdle()
        return viewModel.uiState.value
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

    private companion object {
        val TAKEN = SlotState.TAKEN
        val MADE = AppointmentStart("p1", LocalDate.of(2026, 12, 18), 14 * 60)
    }
}
