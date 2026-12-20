package com.gbetton.ramonage.feature.customers

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.signin.SignInRepository
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// advanceTimeBy and advanceUntilIdle are still experimental in kotlinx-coroutines-test; they are the documented way
// to test a delay.
@OptIn(ExperimentalCoroutinesApi::class)
class CarCustomersViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val repository = mockk<CustomersRepository>()
    private val signIn =
        mockk<SignInRepository> { coEvery { lastAdmin() } returns SignedInAdmin("admin@example.com", "Admin") }
    private val everyone = CustomerPage(listOf(customer(), elise()), 2, 10)
    private val viewModel = CarCustomersViewModel(repository, signIn)

    private val state get() = viewModel.uiState.value

    @Test
    fun `shows the first customers`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns ApiResult.Success(everyone)
        assertEquals(CarCustomersUiState.Loading(), state)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(CarCustomersUiState.Shown("", everyone), state)
    }

    @Test
    fun `searches once the text pauses, and once only`() = runTest(dispatcher) {
        val found = CustomerPage(listOf(elise()), 1, 10)
        coEvery { repository.page(1, "martin") } returns ApiResult.Success(found)

        viewModel.onSearchChange("mar")
        advanceTimeBy(SEARCH_DELAY_MS - 1)
        viewModel.onSearchChange("martin ")
        viewModel.onSearchChange("martin")
        advanceUntilIdle()

        assertEquals(CarCustomersUiState.Shown("martin", found), state)
        coVerify(exactly = 1) { repository.page(any(), any()) }
    }

    @Test
    fun `shows every customer again once the search is cleared`() = runTest(dispatcher) {
        coEvery { repository.page(1, any()) } returns ApiResult.Success(everyone)
        viewModel.onSearchChange("martin")
        advanceUntilIdle()

        viewModel.onSearchChange("")
        advanceUntilIdle()

        assertEquals(CarCustomersUiState.Shown("", everyone), state)
    }

    @Test
    fun `says that the server wakes up when it takes long, then shows the customers`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } coAnswers {
            delay(LONG_WAIT_MS * 2)
            ApiResult.Success(everyone)
        }

        viewModel.refresh()
        advanceTimeBy(LONG_WAIT_MS + 1)
        assertEquals(CarCustomersUiState.Loading(long = true), state)

        advanceUntilIdle()
        assertEquals(CarCustomersUiState.Shown("", everyone), state)
    }

    @Test
    fun `keeps the customers shown while they are loaded again`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns ApiResult.Success(everyone)
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.refresh()

        assertEquals(CarCustomersUiState.Shown("", everyone), state)
    }

    @Test
    fun `keeps the customers shown while others are searched, unless it takes long`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns ApiResult.Success(everyone)
        coEvery { repository.page(1, "martin") } coAnswers {
            delay(LONG_WAIT_MS * 2)
            ApiResult.Success(CustomerPage(listOf(elise()), 1, 10))
        }
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.onSearchChange("martin ")
        advanceTimeBy(SEARCH_DELAY_MS + 1)
        assertEquals("martin ", viewModel.searchText)
        assertEquals(CarCustomersUiState.Shown("", everyone), state)

        advanceTimeBy(LONG_WAIT_MS + 1)
        assertEquals(CarCustomersUiState.Loading(long = true), state)
    }

    @Test
    fun `tells why the customers could not be loaded, then loads them when asked again`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns ApiResult.Failure(ApiError.Network)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(CarCustomersUiState.Failed(ApiError.Network), state)

        coEvery { repository.page(1, "") } returns ApiResult.Success(everyone)
        viewModel.refresh()
        assertEquals(CarCustomersUiState.Loading(), state)
        advanceUntilIdle()

        assertEquals(CarCustomersUiState.Shown("", everyone), state)
    }

    @Test
    fun `asks to sign in once the session has ended`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns ApiResult.Failure(ApiError.Http(401))

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(CarCustomersUiState.SignedOut, state)
    }

    @Test
    fun `asks to sign in, without asking the back end, when nobody is signed in`() = runTest(dispatcher) {
        coEvery { signIn.lastAdmin() } returns null

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(CarCustomersUiState.SignedOut, state)
        coVerify(exactly = 0) { repository.page(any(), any()) }
    }
}
