package com.gbetton.ramonage.feature.customers

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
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

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class CustomersViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<CustomersRepository>()
    private val camille = customer()
    private val elise = customer().copy(id = "e1", firstName = "Élise", lastName = "Martin")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `waits for the first load, then gives the customers`() = runTest(dispatcher) {
        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille, elise))
        val viewModel = CustomersViewModel(repository)
        assertEquals(CustomersUiState(), viewModel.uiState.value)

        viewModel.refresh()
        assertEquals(CustomersUiState(loading = true), viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(CustomersUiState(customers = listOf(camille, elise)), viewModel.uiState.value)
        assertEquals(elise, viewModel.uiState.value.customer("e1"))
        assertNull(viewModel.uiState.value.customer("gone"))
    }

    @Test
    fun `keeps the list while it refreshes, then shows the changes`() = runTest(dispatcher) {
        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille))
        val viewModel = CustomersViewModel(repository)
        viewModel.refresh()
        advanceUntilIdle()
        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille, elise))

        viewModel.refresh()
        assertEquals(CustomersUiState(customers = listOf(camille), loading = true), viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(CustomersUiState(customers = listOf(camille, elise)), viewModel.uiState.value)
    }

    @Test
    fun `keeps the list when a refresh fails, and clears the error with the next one`() = runTest(dispatcher) {
        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille))
        val viewModel = CustomersViewModel(repository)
        viewModel.refresh()
        advanceUntilIdle()
        coEvery { repository.customers() } returns ApiResult.Failure(ApiError.Network)

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(CustomersUiState(customers = listOf(camille), error = ApiError.Network), viewModel.uiState.value)

        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille))
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(CustomersUiState(customers = listOf(camille)), viewModel.uiState.value)
    }

    @Test
    fun `does not load twice at once`() = runTest(dispatcher) {
        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille))
        val viewModel = CustomersViewModel(repository)

        viewModel.refresh()
        viewModel.refresh()
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.customers() }
    }

    @Test
    fun `tells when the session has expired`() = runTest(dispatcher) {
        coEvery { repository.customers() } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = CustomersViewModel(repository)

        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sessionExpired)
        assertFalse(CustomersUiState(error = ApiError.Http(500)).sessionExpired)
        assertFalse(CustomersUiState(error = ApiError.Network).sessionExpired)
    }

    @Test
    fun `keeps the search across the loads, and forgets it with the customers`() = runTest(dispatcher) {
        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille, elise))
        val viewModel = CustomersViewModel(repository)
        viewModel.onSearchChange("élise")

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals("élise", viewModel.uiState.value.search)
        assertEquals(listOf(elise), viewModel.uiState.value.shown)

        viewModel.clear()
        assertEquals(CustomersUiState(), viewModel.uiState.value)
    }

    @Test
    fun `shows a customer just added in its place, without the search, then reloads`() = runTest(dispatcher) {
        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille))
        val viewModel = CustomersViewModel(repository)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.onSearchChange("durand")

        viewModel.onCustomerSaved(elise, isNew = true)

        assertEquals(listOf(camille, elise), viewModel.uiState.value.customers)
        assertEquals("", viewModel.uiState.value.search)
        advanceUntilIdle()
        coVerify(exactly = 2) { repository.customers() }
    }

    @Test
    fun `keeps a customer just added when a load started before it ends`() = runTest(dispatcher) {
        val before = CompletableDeferred<ApiResult<List<Customer>>>()
        coEvery { repository.customers() } coAnswers { before.await() }
        val viewModel = CustomersViewModel(repository)
        viewModel.refresh()
        advanceUntilIdle()

        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille, elise))
        viewModel.onCustomerSaved(elise, isNew = true)
        before.complete(ApiResult.Success(listOf(camille)))
        advanceUntilIdle()

        assertEquals(listOf(camille, elise), viewModel.uiState.value.customers)
        assertFalse(viewModel.uiState.value.loading)
    }

    @Test
    fun `shows a customer just changed in its place, keeping the search`() = runTest(dispatcher) {
        coEvery { repository.customers() } returns ApiResult.Success(listOf(camille, elise))
        val viewModel = CustomersViewModel(repository)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.onSearchChange("annecy")
        val renamed = camille.copy(lastName = "Roux")

        viewModel.onCustomerSaved(renamed, isNew = false)

        assertEquals(listOf(elise, renamed), viewModel.uiState.value.customers)
        assertEquals("annecy", viewModel.uiState.value.search)
    }
}
