package com.gbetton.ramonage.feature.customers

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

// advanceUntilIdle is still experimental in kotlinx-coroutines-test; it is the documented way to run what the view
// model launched.
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val repository = mockk<CustomersRepository>()
    private val camille = customer()
    private val elise = elise()

    @Test
    fun `loads the customer opened, and only once while it stays opened`() = runTest(dispatcher) {
        coEvery { repository.customer(camille.id) } returns ApiResult.Success(camille)
        val viewModel = CustomerViewModel(repository)

        viewModel.open(camille.id)
        assertEquals(CustomerUiState(id = camille.id, loading = true), viewModel.uiState.value)
        advanceUntilIdle()
        viewModel.open(camille.id)
        advanceUntilIdle()

        assertEquals(CustomerUiState(id = camille.id, customer = camille), viewModel.uiState.value)
        assertEquals(camille, viewModel.uiState.value.customer(camille.id))
        assertNull(viewModel.uiState.value.customer(elise.id))
        coVerify(exactly = 1) { repository.customer(camille.id) }
    }

    @Test
    fun `never shows the customer opened before, nor its late answer`() = runTest(dispatcher) {
        val late = CompletableDeferred<ApiResult<Customer>>()
        coEvery { repository.customer(camille.id) } coAnswers { late.await() }
        coEvery { repository.customer(elise.id) } returns ApiResult.Success(elise)
        val viewModel = CustomerViewModel(repository)
        viewModel.open(camille.id)
        advanceUntilIdle()

        viewModel.open(elise.id)
        late.complete(ApiResult.Success(camille))
        advanceUntilIdle()

        assertEquals(CustomerUiState(id = elise.id, customer = elise), viewModel.uiState.value)
    }

    @Test
    fun `keeps the customer when a refresh fails, and shows the changes of the next one`() = runTest(dispatcher) {
        coEvery { repository.customer(camille.id) } returns ApiResult.Success(camille)
        val viewModel = CustomerViewModel(repository)
        viewModel.open(camille.id)
        advanceUntilIdle()
        coEvery { repository.customer(camille.id) } returns ApiResult.Failure(ApiError.Network)

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(
            CustomerUiState(id = camille.id, customer = camille, error = ApiError.Network),
            viewModel.uiState.value,
        )

        coEvery { repository.customer(camille.id) } returns ApiResult.Success(camille.copy(phone = "04"))
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(CustomerUiState(id = camille.id, customer = camille.copy(phone = "04")), viewModel.uiState.value)
    }

    @Test
    fun `knows a customer deleted meanwhile, and a session the back end no longer knows`() = runTest(dispatcher) {
        coEvery { repository.customer(camille.id) } returns ApiResult.Failure(ApiError.Http(404))
        coEvery { repository.customer(elise.id) } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = CustomerViewModel(repository)

        viewModel.open(camille.id)
        advanceUntilIdle()
        assertEquals(CustomerUiState(id = camille.id, gone = true), viewModel.uiState.value)

        viewModel.open(elise.id)
        advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `does nothing on a refresh before a customer is opened`() = runTest(dispatcher) {
        val viewModel = CustomerViewModel(repository)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(CustomerUiState(), viewModel.uiState.value)
    }

    @Test
    fun `shows a customer just saved over a load still running, and forgets it at sign-out`() = runTest(dispatcher) {
        val late = CompletableDeferred<ApiResult<Customer>>()
        coEvery { repository.customer(camille.id) } coAnswers { late.await() }
        val viewModel = CustomerViewModel(repository)
        viewModel.open(camille.id)
        advanceUntilIdle()

        viewModel.onCustomerSaved(camille.copy(phone = "04"))
        late.complete(ApiResult.Success(camille))
        advanceUntilIdle()
        assertEquals(CustomerUiState(id = camille.id, customer = camille.copy(phone = "04")), viewModel.uiState.value)

        viewModel.clear()
        assertEquals(CustomerUiState(), viewModel.uiState.value)
    }
}
