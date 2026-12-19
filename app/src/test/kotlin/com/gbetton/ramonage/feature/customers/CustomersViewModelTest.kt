package com.gbetton.ramonage.feature.customers

import androidx.paging.testing.ErrorRecovery
import androidx.paging.testing.asSnapshot
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// advanceTimeBy and advanceUntilIdle are still experimental in kotlinx-coroutines-test; they are the documented way
// to test a delay.
@OptIn(ExperimentalCoroutinesApi::class)
class CustomersViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val repository = mockk<CustomersRepository>()
    private val camille = customer()
    private val elise = elise()
    private val tenCustomers = (0..9).map { camille.copy(id = "c$it", firstName = "Camille $it") }

    private fun page(vararg customers: Customer, total: Int = customers.size) =
        ApiResult.Success(CustomerPage(customers.toList(), total, 10))

    @Test
    fun `loads the first page, counts every customer, then the next page as the list scrolls`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns page(*tenCustomers.toTypedArray(), total = 11)
        coEvery { repository.page(2, "") } returns page(elise, total = 11)
        val viewModel = CustomersViewModel(repository)

        assertEquals(tenCustomers, viewModel.pages.asSnapshot())
        assertEquals(CustomerCount("", 11), viewModel.uiState.value.count)
        assertEquals(tenCustomers + elise, viewModel.pages.asSnapshot { appendScrollWhile { true } })
        coVerify(exactly = 0) { repository.page(3, any()) }
    }

    @Test
    fun `searches the back end once the typing pauses, at once when the search is cleared`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns page(camille, elise)
        coEvery { repository.page(1, "martin") } returns page(elise)
        val viewModel = CustomersViewModel(repository)
        viewModel.pages.asSnapshot()

        viewModel.onSearchChange("mar")
        advanceTimeBy(100)
        viewModel.onSearchChange(" martin ")
        advanceUntilIdle()

        assertEquals(listOf(elise), viewModel.pages.asSnapshot())
        assertEquals(CustomerCount("martin", 1), viewModel.uiState.value.count)
        coVerify(exactly = 0) { repository.page(1, "mar") }

        viewModel.onSearchChange("")
        advanceUntilIdle()
        assertEquals(listOf(camille, elise), viewModel.pages.asSnapshot())
    }

    @Test
    fun `loads the customers again on a refresh`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returnsMany listOf(page(camille), page(camille, elise))
        val viewModel = CustomersViewModel(repository)
        assertEquals(listOf(camille), viewModel.pages.asSnapshot())

        viewModel.refresh()

        assertEquals(listOf(camille, elise), viewModel.pages.asSnapshot())
        assertEquals(CustomerCount("", 2), viewModel.uiState.value.count)
    }

    @Test
    fun `tells when the session has expired`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = CustomersViewModel(repository)

        viewModel.pages.asSnapshot(onError = { ErrorRecovery.RETURN_CURRENT_SNAPSHOT })

        assertTrue(viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `shows a customer just added without the search, and one just changed with it`() = runTest(dispatcher) {
        coEvery { repository.page(1, any()) } returns page(camille)
        val viewModel = CustomersViewModel(repository)
        viewModel.onSearchChange("durand")
        viewModel.pages.asSnapshot()

        viewModel.onCustomerSaved(isNew = false)
        assertEquals("durand", viewModel.uiState.value.search)
        viewModel.onCustomerSaved(isNew = true)
        advanceUntilIdle()
        viewModel.pages.asSnapshot()

        assertEquals("", viewModel.uiState.value.search)
        coVerify { repository.page(1, "") }
    }

    @Test
    fun `forgets the search and the customers at sign-out`() = runTest(dispatcher) {
        coEvery { repository.page(1, any()) } returns page(camille)
        val viewModel = CustomersViewModel(repository)
        viewModel.onSearchChange("durand")
        viewModel.pages.asSnapshot()

        viewModel.clear()

        assertEquals(CustomersUiState(), viewModel.uiState.value)
        advanceUntilIdle()
        viewModel.refresh()
        viewModel.pages.asSnapshot()
        coVerify { repository.page(1, "") }
    }

    @Test
    fun `asks nothing more once the session has expired, until the next administrator is signed in`() =
        runTest(dispatcher) {
            coEvery { repository.page(1, "") } returns ApiResult.Failure(ApiError.Http(401))
            val viewModel = CustomersViewModel(repository)
            viewModel.pages.asSnapshot(onError = { ErrorRecovery.RETURN_CURRENT_SNAPSHOT })

            viewModel.clear()
            // The list is still on the screen for a moment.
            backgroundScope.launch {
                viewModel.pages.asSnapshot(onError = { ErrorRecovery.RETURN_CURRENT_SNAPSHOT })
            }
            advanceUntilIdle()

            coVerify(exactly = 1) { repository.page(1, "") }
            assertFalse(viewModel.uiState.value.sessionExpired)

            coEvery { repository.page(1, "") } returns page(camille)
            viewModel.refresh()
            assertEquals(listOf(camille), viewModel.pages.asSnapshot())
            assertFalse(viewModel.uiState.value.sessionExpired)
        }
}
