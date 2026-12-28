package com.gbetton.ramonage.feature.customers

import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.address.AddressesRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
class CustomerFormViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val customers = mockk<CustomersRepository>()
    private val addresses = mockk<AddressesRepository>()
    private val viewModel by lazy { CustomerFormViewModel(customers, addresses) }
    private val valid =
        CustomerFormValues(
            lastName = "Durand",
            phone = "06 12 34 56 78",
            address = "12 Rue des Lilas 74000 Annecy",
            inserts = listOf(InsertType.WOOD),
            heatingSystems = listOf(HeatingSystemType.WOOD_STOVE),
        )

    private val emailUsed = ApiError.Http(409, "email_used")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel.open(null)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows the error of a field once edited, and all of them once submitted`() {
        assertEquals(emptyMap<CustomerField, FieldError>(), viewModel.uiState.value.errors)

        viewModel.change(CustomerField.PHONE, CustomerFormValues(phone = "06 12"))
        assertEquals(mapOf(CustomerField.PHONE to FieldError.PHONE_INVALID), viewModel.uiState.value.errors)
        assertTrue(viewModel.uiState.value.changed)

        assertEquals(CustomerField.LAST_NAME, viewModel.save())
        assertEquals(
            setOf(CustomerField.LAST_NAME, CustomerField.PHONE, CustomerField.ADDRESS),
            viewModel.uiState.value.errors.keys,
        )
        coVerify(exactly = 0) { customers.create(any()) }
    }

    @Test
    fun `saves a valid form and gives the customer added`() = runTest(dispatcher) {
        coEvery { customers.create(valid) } returns ApiResult.Success(customer())
        viewModel.change(null, valid)

        assertNull(viewModel.save())
        assertTrue(viewModel.uiState.value.saving)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.saving)
        assertEquals(customer(), viewModel.uiState.value.saved)
    }

    @Test
    fun `keeps the values when the save fails, and tells when the session has expired`() = runTest(dispatcher) {
        coEvery { customers.create(valid) } returns ApiResult.Failure(ApiError.Network)
        viewModel.change(null, valid)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(ApiError.Network, viewModel.uiState.value.saveError)
        assertEquals(valid, viewModel.uiState.value.values)
        assertFalse(viewModel.uiState.value.sessionExpired)

        coEvery { customers.create(valid) } returns ApiResult.Failure(ApiError.Http(401))
        viewModel.save()
        assertNull(viewModel.uiState.value.saveError)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `shows an email address already used until it is changed, and saves with another`() = runTest(dispatcher) {
        val used = valid.copy(email = " camille.durand@example.com ")
        val other = valid.copy(email = "camille@example.com")
        coEvery { customers.create(used) } returns ApiResult.Failure(emailUsed)
        coEvery { customers.create(other) } returns ApiResult.Success(customer())
        viewModel.change(CustomerField.EMAIL, used)
        viewModel.save()
        advanceUntilIdle()

        assertEquals(mapOf(CustomerField.EMAIL to FieldError.EMAIL_USED), viewModel.uiState.value.errors)
        assertNull(viewModel.uiState.value.saveError)
        assertEquals(used, viewModel.uiState.value.values)
        assertFalse(viewModel.uiState.value.saving)

        viewModel.change(CustomerField.EMAIL, other)
        assertEquals(emptyMap<CustomerField, FieldError>(), viewModel.uiState.value.errors)
        assertNull(viewModel.save())
        advanceUntilIdle()
        assertEquals(customer(), viewModel.uiState.value.saved)
    }

    @Test
    fun `can send again the email address refused, once the other customer is corrected`() = runTest(dispatcher) {
        val camille = customer()
        val values = camille.toFormValues()
        coEvery { customers.update(camille.id, values) } returns ApiResult.Failure(emailUsed)
        viewModel.open(camille)
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.emailRefused)

        coEvery { customers.update(camille.id, values) } returns ApiResult.Success(camille)
        assertNull(viewModel.save())
        advanceUntilIdle()

        assertEquals(camille, viewModel.uiState.value.saved)
        assertFalse(viewModel.uiState.value.emailRefused)
    }

    @Test
    fun `suggests addresses once the typing pauses, and takes the one picked`() = runTest(dispatcher) {
        coEvery { addresses.suggest("12 rue des") } returns
            ApiResult.Success(listOf("12 Rue des Lilas 74000 Annecy", "12 Rue des Lys 74000 Annecy"))

        viewModel.changeAddress("12 rue")
        viewModel.changeAddress("12 rue des")
        advanceTimeBy(CustomerFormViewModel.SUGGESTION_DELAY_MILLIS - 1)
        assertEquals(emptyList<String>(), viewModel.uiState.value.suggestions)
        advanceUntilIdle()

        assertEquals(
            listOf("12 Rue des Lilas 74000 Annecy", "12 Rue des Lys 74000 Annecy"),
            viewModel.uiState.value.suggestions,
        )
        coVerify(exactly = 0) { addresses.suggest("12 rue") }
        viewModel.pickAddress("12 Rue des Lilas 74000 Annecy")
        assertEquals("12 Rue des Lilas 74000 Annecy", viewModel.uiState.value.values.address)
        assertEquals(emptyList<String>(), viewModel.uiState.value.suggestions)
    }

    @Test
    fun `suggests nothing when the address service fails, or for the address already typed`() = runTest(dispatcher) {
        coEvery { addresses.suggest("12 rue des") } returns ApiResult.Failure(ApiError.Network)
        viewModel.changeAddress("12 rue des")
        advanceUntilIdle()
        assertEquals(emptyList<String>(), viewModel.uiState.value.suggestions)

        coEvery { addresses.suggest("12 Rue des Lilas 74000 Annecy") } returns
            ApiResult.Success(listOf("12 Rue des Lilas 74000 Annecy"))
        viewModel.changeAddress("12 Rue des Lilas 74000 Annecy")
        advanceUntilIdle()
        assertEquals(emptyList<String>(), viewModel.uiState.value.suggestions)
    }

    @Test
    fun `drops a save still running when closed, and starts again from the customer`() = runTest(dispatcher) {
        val answer = CompletableDeferred<ApiResult<Customer>>()
        coEvery { customers.create(valid) } coAnswers { answer.await() }
        viewModel.open(null)
        viewModel.change(null, valid)
        viewModel.save()
        advanceUntilIdle()

        viewModel.close()
        answer.complete(ApiResult.Success(customer()))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.saved)
        assertFalse(viewModel.uiState.value.saving)
        viewModel.open(null)
        assertEquals(CustomerFormUiState(opened = CustomerFormUiState.NEW_CUSTOMER), viewModel.uiState.value)
    }

    @Test
    fun `opens a customer filled in, and saves its changes`() = runTest(dispatcher) {
        val camille = customer()
        val changed = camille.toFormValues().copy(notes = "Chien gentil.")
        coEvery { customers.update(camille.id, changed) } returns
            ApiResult.Success(camille.copy(notes = "Chien gentil."))

        viewModel.open(camille)
        assertEquals(camille.toFormValues(), viewModel.uiState.value.values)
        assertEquals(camille.id, viewModel.uiState.value.editing)
        assertFalse(viewModel.uiState.value.changed)
        viewModel.change(CustomerField.NOTES, changed)
        assertTrue(viewModel.uiState.value.changed)

        assertNull(viewModel.save())
        advanceUntilIdle()

        assertEquals("Chien gentil.", viewModel.uiState.value.saved?.notes)
        coVerify(exactly = 0) { customers.create(any()) }
    }

    @Test
    fun `keeps the changes when the same form is opened again`() {
        viewModel.open(customer())
        viewModel.change(CustomerField.NOTES, customer().toFormValues().copy(notes = "Chien gentil."))

        viewModel.open(customer())

        assertEquals("Chien gentil.", viewModel.uiState.value.values.notes)
        viewModel.close()
        viewModel.open(customer())
        assertEquals(customer().toFormValues(), viewModel.uiState.value.values)
    }

    @Test
    fun `shows no suggestion still coming once the form is saved`() = runTest(dispatcher) {
        coEvery { addresses.suggest(any()) } returns ApiResult.Success(listOf("12 Rue des Lilas 74000 Annecy"))
        viewModel.changeAddress("12 rue des")

        viewModel.save()
        advanceUntilIdle()

        assertEquals(emptyList<String>(), viewModel.uiState.value.suggestions)
    }

    @Test
    fun `sends nothing while the form is not open`() = runTest(dispatcher) {
        viewModel.close()
        viewModel.change(null, valid)

        assertNull(viewModel.save())
        advanceUntilIdle()

        coVerify(exactly = 0) { customers.create(any()) }
        coVerify(exactly = 0) { customers.update(any(), any()) }
        assertFalse(viewModel.uiState.value.saving)
    }
}
