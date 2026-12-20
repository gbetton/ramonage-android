package com.gbetton.ramonage.feature.customers

import android.content.Intent
import androidx.car.app.model.Action
import androidx.car.app.model.ForegroundCarColorSpan
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.signin.SignInRepository
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// advanceTimeBy and advanceUntilIdle are still experimental in kotlinx-coroutines-test; they are the documented way
// to test a delay.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CustomersCarScreenTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val repository = mockk<CustomersRepository>()
    private val signIn =
        mockk<SignInRepository> { coEvery { lastAdmin() } returns SignedInAdmin("admin@example.com", "Admin") }

    private val opened = mutableListOf<Customer>()

    private fun found(vararg customers: Customer, total: Int = customers.size) =
        ApiResult.Success(CustomerPage(customers.toList(), total, 10))

    private fun open(): CustomersCarScreen {
        val screen = CustomersCarScreen(carContext, { opened += it }) { CarCustomersViewModel(repository, signIn) }
        ScreenController(screen).moveToState(Lifecycle.State.RESUMED)
        return screen
    }

    private val CustomersCarScreen.search get() = onGetTemplate() as SearchTemplate
    private val CustomersCarScreen.rows get() = search.itemList!!.items.map { it as Row }
    private val CustomersCarScreen.message get() = search.itemList!!.noItemsMessage.toString()

    @Test
    fun `shows each customer with its address, its appliances in orange and its call button`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns found(customer())
        val screen = open()
        advanceUntilIdle()

        val row = screen.rows.single()
        assertEquals("DURAND Camille", row.title.toString())
        val (address, appliances) = row.texts
        assertEquals("12 Rue des Lilas 74000 Annecy", address.toString())
        assertEquals("Bois · Poêle à bois, Insert", appliances.toString())
        assertTrue((appliances.toCharSequence() as android.text.Spanned).hasColor())

        row.actions.single().onClickDelegate!!.sendClick(mockk(relaxed = true))
        val call = carContext.startCarAppIntents.single()
        assertEquals(Intent.ACTION_DIAL, call.action)
        assertEquals("tel:0612345678", call.dataString)

        row.onClickDelegate!!.sendClick(mockk(relaxed = true))
        assertEquals(listOf(customer()), opened)
    }

    private fun android.text.Spanned.hasColor() = getSpans(0, length, ForegroundCarColorSpan::class.java).isNotEmpty()

    @Test
    fun `cannot call a customer without a phone number, and says when the appliances are unknown`() =
        runTest(dispatcher) {
            coEvery { repository.page(1, "") } returns
                found(customer().copy(phone = "", inserts = emptyList(), heatingSystems = emptyList()))
            val screen = open()
            advanceUntilIdle()

            val row = screen.rows.single()
            assertFalse(row.actions.single().isEnabled)
            assertEquals("Appareils non renseignés", row.texts.last().toString())
        }

    @Test
    fun `fills the lines the car allows, the last one counting the other customers`() = runTest(dispatcher) {
        val ten = (0..9).map { customer().copy(id = "c$it", firstName = "Camille $it") }.toTypedArray()
        coEvery { repository.page(1, "") } returns found(*ten, total = 87)
        coEvery { repository.page(1, "camille") } returns found(*ten.take(7).toTypedArray())
        val screen = open()
        advanceUntilIdle()

        assertEquals(6, screen.rows.size)
        assertEquals("82 autres clients : faites une recherche.", screen.rows.last().title.toString())

        screen.search.searchCallbackDelegate.sendSearchSubmitted("camille", mockk(relaxed = true))
        advanceUntilIdle()
        assertEquals("2 autres clients : précisez la recherche.", screen.rows.last().title.toString())
        assertEquals("camille", screen.search.initialSearchText)
    }

    @Test
    fun `shows as many customers as the car allows without a line for the others`() = runTest(dispatcher) {
        val six = (0..5).map { customer().copy(id = "c$it", firstName = "Camille $it") }.toTypedArray()
        coEvery { repository.page(1, "") } returns found(*six)
        val screen = open()
        advanceUntilIdle()

        assertEquals("DURAND Camille 5", screen.rows.last().title.toString())
    }

    @Test
    fun `says when there is no customer, or none for the search`() = runTest(dispatcher) {
        coEvery { repository.page(1, any()) } returns found()
        val screen = open()
        advanceUntilIdle()
        assertEquals("Aucun client pour le moment.", screen.message)

        screen.search.searchCallbackDelegate.sendSearchTextChanged("zurich", mockk(relaxed = true))
        advanceUntilIdle()
        assertEquals("Aucun client ne correspond à « zurich ».", screen.message)
    }

    @Test
    fun `waits for the server, and says when it wakes up`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } coAnswers { awaitCancellation() }
        val screen = open()
        assertTrue(screen.search.isLoading)

        advanceTimeBy(LONG_WAIT_MS + 1)
        assertEquals("Le serveur se réveille, encore quelques secondes.", screen.message)
    }

    @Test
    fun `tells each failure and tries again`() = runTest(dispatcher) {
        coEvery { repository.page(1, "") } returns ApiResult.Failure(ApiError.Network)
        val screen = open()
        advanceUntilIdle()
        assertTrue(screen.message.endsWith("Le serveur ne répond pas."))

        for ((error, text) in listOf(ApiError.Http(500) to "(code 500).", ApiError.InvalidResponse to "illisible.")) {
            coEvery { repository.page(1, "") } returns ApiResult.Failure(error)
            retry(screen.search.actionStrip!!.actions.single())
            advanceUntilIdle()
            assertTrue(screen.message.endsWith(text))
        }

        coEvery { repository.page(1, "") } returns found(customer())
        retry(screen.search.actionStrip!!.actions.single())
        advanceUntilIdle()
        assertEquals(1, screen.rows.size)
    }

    @Test
    fun `asks to sign in on the phone, then shows the customers`() = runTest(dispatcher) {
        coEvery { signIn.lastAdmin() } returns null
        coEvery { repository.page(1, "") } returns found(customer())
        val screen = open()
        advanceUntilIdle()
        val template = screen.onGetTemplate() as MessageTemplate
        assertTrue(template.message.toString().startsWith("Connectez-vous sur le téléphone."))

        coEvery { signIn.lastAdmin() } returns SignedInAdmin("admin@example.com", "Admin")
        retry(template.actions.single())
        advanceUntilIdle()
        assertEquals(1, screen.rows.size)
    }

    private fun retry(action: Action) {
        assertEquals("Réessayer", action.title.toString())
        action.onClickDelegate!!.sendClick(mockk(relaxed = true))
    }
}
