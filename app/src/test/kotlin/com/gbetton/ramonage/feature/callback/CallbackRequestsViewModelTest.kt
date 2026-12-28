package com.gbetton.ramonage.feature.callback

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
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
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        mockk<CallbackRequestsRepository> { coEvery { requests(any(), any()) } returns ApiResult.Success(requests) }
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
        coVerify(exactly = 1) { repository.requests(any(), any()) }
    }

    @Test
    fun `keeps the requests shown when a refresh fails, tells the failure, then forgets it`() = runTest(dispatcher) {
        viewModel.refresh()
        advanceUntilIdle()
        coEvery { repository.requests(any(), any()) } returns ApiResult.Failure(ApiError.Network)

        viewModel.refresh()
        assertEquals(CallbackRequestsUiState(requests, loading = true), viewModel.uiState.value)
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(requests, error = ApiError.Network), viewModel.uiState.value)

        coEvery { repository.requests(any(), any()) } returns ApiResult.Success(requests)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(requests), viewModel.uiState.value)
    }

    @Test
    fun `counts the requests to handle, none before a load nor after a failed one, as on the web`() {
        assertEquals(0, CallbackRequestsUiState(loading = true).toHandleCount)
        assertEquals(3, CallbackRequestsUiState(requests).toHandleCount)
        assertEquals(3, CallbackRequestsUiState(requests, loading = true).toHandleCount)
        assertEquals(0, CallbackRequestsUiState(requests, error = ApiError.Network).toHandleCount)
    }

    @Test
    fun `tells an expired session`() = runTest(dispatcher) {
        coEvery { repository.requests(any(), any()) } returns ApiResult.Failure(ApiError.Http(401))

        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sessionExpired)
    }

    /** The view model with the requests loaded; marking one gives [result] after a second. */
    private fun TestScope.loaded(result: ApiResult<Unit>) {
        coEvery { repository.markHandled(any()) } coAnswers {
            delay(1_000)
            result
        }
        viewModel.refresh()
        advanceUntilIdle()
    }

    @Test
    fun `removes a request once the back end has marked it, sent once`() = runTest(dispatcher) {
        loaded(ApiResult.Success(Unit))

        viewModel.markHandled("r1")
        viewModel.markHandled("r1")
        assertEquals(CallbackRequestsUiState(requests, handling = setOf("r1")), viewModel.uiState.value)
        advanceUntilIdle()

        val left = CallbackRequests(sampleCallbackRequests.drop(1), someHandled = true)
        assertEquals(CallbackRequestsUiState(left), viewModel.uiState.value)
        coVerify(exactly = 1) { repository.markHandled("r1") }
        coVerify(exactly = 1) { repository.requests(any(), any()) }
    }

    @Test
    fun `marks several requests at the same time`() = runTest(dispatcher) {
        loaded(ApiResult.Success(Unit))

        sampleCallbackRequests.forEach { viewModel.markHandled(it.id) }
        assertEquals(setOf("r1", "r2", "r3"), viewModel.uiState.value.handling)
        advanceUntilIdle()

        assertEquals(
            CallbackRequestsUiState(CallbackRequests(emptyList(), someHandled = true)),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `loads again when a load began before the request was marked`() = runTest(dispatcher) {
        loaded(ApiResult.Success(Unit))
        val left = CallbackRequests(sampleCallbackRequests.drop(1), someHandled = true)
        coEvery { repository.requests(any(), any()) } coAnswers {
            delay(2_000)
            ApiResult.Success(requests)
        } andThen ApiResult.Success(left)

        viewModel.markHandled("r1")
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(CallbackRequestsUiState(left), viewModel.uiState.value)
        coVerify(exactly = 3) { repository.requests(any(), any()) }
    }

    @Test
    fun `keeps a request that could not be marked, until the user is told`() = runTest(dispatcher) {
        loaded(ApiResult.Failure(ApiError.Network))

        viewModel.markHandled("r1")
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(requests, notHandled = setOf("r1")), viewModel.uiState.value)
        coVerify(exactly = 1) { repository.requests(any(), any()) }

        viewModel.notHandledTold()
        assertEquals(CallbackRequestsUiState(requests), viewModel.uiState.value)
    }

    @Test
    fun `loads again when the back end refuses, which tells an expired session`() = runTest(dispatcher) {
        loaded(ApiResult.Failure(ApiError.Http(401)))
        coEvery { repository.requests(any(), any()) } returns ApiResult.Failure(ApiError.Http(401))

        viewModel.markHandled("r1")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sessionExpired)
    }

    /** The first two sample requests, of three to handle. */
    private val firstTwo = CallbackRequests(sampleCallbackRequests.take(2), someHandled = false, toHandleCount = 3)

    @Test
    fun `loads the next requests once at a time, until all are`() = runTest(dispatcher) {
        coEvery { repository.requests(1, any()) } returns ApiResult.Success(firstTwo)
        coEvery { repository.requests(3, firstTwo) } returns ApiResult.Success(requests)
        viewModel.loadNext()
        viewModel.refresh()
        viewModel.loadNext()
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(firstTwo), viewModel.uiState.value)
        assertEquals(3, viewModel.uiState.value.toHandleCount)
        assertTrue(viewModel.uiState.value.canLoadNext)

        viewModel.loadNext()
        viewModel.loadNext()
        assertEquals(CallbackRequestsUiState(firstTwo, loadingNext = true), viewModel.uiState.value)
        assertFalse(viewModel.uiState.value.canLoadNext)
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(requests), viewModel.uiState.value)

        viewModel.loadNext()
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(requests), viewModel.uiState.value)
        coVerify(exactly = 1) { repository.requests(3, firstTwo) }
    }

    @Test
    fun `keeps the requests when the next ones cannot be loaded, and tries again when asked`() = runTest(dispatcher) {
        coEvery { repository.requests(1, any()) } returns ApiResult.Success(firstTwo)
        coEvery { repository.requests(3, firstTwo) } returnsMany
            listOf(ApiResult.Failure(ApiError.Network), ApiResult.Failure(ApiError.Http(401)))
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.loadNext()
        advanceUntilIdle()
        assertEquals(CallbackRequestsUiState(firstTwo, nextError = ApiError.Network), viewModel.uiState.value)
        assertFalse(viewModel.uiState.value.canLoadNext)
        assertEquals(3, viewModel.uiState.value.toHandleCount)

        viewModel.loadNext()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `loads as many requests again as are shown`() = runTest(dispatcher) {
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.refresh()
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.requests(1, any()) }
        coVerify(exactly = 1) { repository.requests(3, any()) }
    }

    @Test
    fun `loads the next requests again when one is handled meanwhile`() = runTest(dispatcher) {
        val left = firstTwo.handled("r1")
        val all = requests.handled("r1")
        coEvery { repository.requests(1, any()) } returns ApiResult.Success(firstTwo)
        coEvery { repository.requests(any(), firstTwo) } coAnswers {
            delay(2_000)
            ApiResult.Success(requests)
        }
        coEvery { repository.requests(2, left) } returns ApiResult.Success(all)
        coEvery { repository.markHandled("r1") } returns ApiResult.Success(Unit)
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.loadNext()
        viewModel.markHandled("r1")
        advanceUntilIdle()

        assertEquals(CallbackRequestsUiState(all), viewModel.uiState.value)
        assertEquals(2, viewModel.uiState.value.toHandleCount)
    }

    @Test
    fun `forgets at sign-out a request being marked`() = runTest(dispatcher) {
        loaded(ApiResult.Failure(ApiError.Network))
        viewModel.markHandled("r1")

        viewModel.clear()
        advanceUntilIdle()

        assertEquals(CallbackRequestsUiState(), viewModel.uiState.value)
    }

    @Test
    fun `forgets the requests at sign-out, even those being loaded`() = runTest(dispatcher) {
        viewModel.refresh()

        viewModel.clear()
        advanceUntilIdle()

        assertEquals(CallbackRequestsUiState(), viewModel.uiState.value)
    }
}
