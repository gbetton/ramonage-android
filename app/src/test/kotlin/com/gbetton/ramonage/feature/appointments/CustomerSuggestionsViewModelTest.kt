package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.customers.CustomerPage
import com.gbetton.ramonage.feature.customers.CustomersRepository
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.feature.customers.elise
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// advanceTimeBy is still experimental in kotlinx-coroutines-test; it is the documented way to test a delay.
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerSuggestionsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val repository = mockk<CustomersRepository>()
    private val camille = customer()
    private val elise = elise()

    @Test
    fun `searches the first page once the typing pauses, keeping the last customers found meanwhile`() =
        runTest(dispatcher) {
            coEvery { repository.page(1, "dur") } returns ApiResult.Success(CustomerPage(listOf(camille), 1, 10))
            coEvery { repository.page(1, "durand") } returns ApiResult.Success(CustomerPage(listOf(camille), 1, 10))
            val viewModel = CustomerSuggestionsViewModel(repository)

            viewModel.search(" dur ")
            advanceUntilIdle()
            assertEquals(CustomerSuggestionsUiState("dur", listOf(camille)), viewModel.uiState.value)

            viewModel.search("dura")
            advanceTimeBy(100)
            viewModel.search("durand")
            assertEquals(CustomerSuggestionsUiState("durand", listOf(camille)), viewModel.uiState.value)
            advanceUntilIdle()

            coVerify(exactly = 0) { repository.page(1, "dura") }
            coVerify(exactly = 1) { repository.page(1, "durand") }
        }

    @Test
    fun `suggests nothing for a blank search, and forgets the suggestions at sign-out`() = runTest(dispatcher) {
        coEvery { repository.page(1, "martin") } returns ApiResult.Success(CustomerPage(listOf(elise), 1, 10))
        val viewModel = CustomerSuggestionsViewModel(repository)
        viewModel.search("martin")
        advanceUntilIdle()

        viewModel.search(" ")
        assertEquals(CustomerSuggestionsUiState(), viewModel.uiState.value)

        viewModel.search("martin")
        advanceUntilIdle()
        viewModel.clear()
        assertEquals(CustomerSuggestionsUiState(), viewModel.uiState.value)
    }

    @Test
    fun `tells a failed search, and a session the back end no longer knows`() = runTest(dispatcher) {
        coEvery { repository.page(1, "x") } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = CustomerSuggestionsViewModel(repository)

        viewModel.search("x")
        advanceUntilIdle()

        assertEquals(CustomerSuggestionsUiState("x", error = ApiError.Http(401)), viewModel.uiState.value)
        assertEquals(true, viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `sends a failed search again, but not one that succeeded`() = runTest(dispatcher) {
        coEvery { repository.page(1, "martin") } returnsMany
            listOf(ApiResult.Failure(ApiError.Network), ApiResult.Success(CustomerPage(listOf(elise), 1, 10)))
        val viewModel = CustomerSuggestionsViewModel(repository)
        viewModel.search("martin")
        advanceUntilIdle()

        viewModel.search("martin")
        advanceUntilIdle()
        viewModel.search("martin")
        advanceUntilIdle()

        assertEquals(CustomerSuggestionsUiState("martin", listOf(elise)), viewModel.uiState.value)
        coVerify(exactly = 2) { repository.page(1, "martin") }
    }
}
