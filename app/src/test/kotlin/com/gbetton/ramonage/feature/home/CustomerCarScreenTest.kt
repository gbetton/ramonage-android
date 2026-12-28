package com.gbetton.ramonage.feature.home

import android.content.Intent
import androidx.car.app.CarContext
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.PaneTemplate
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.car.app.testing.TestScreenManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.appointments.AppointmentDates
import com.gbetton.ramonage.feature.appointments.AppointmentDatesViewModel
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.CustomerViewModel
import com.gbetton.ramonage.feature.customers.CustomersRepository
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.testing.MainDispatcherRule
import com.gbetton.ramonage.testing.tap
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
import java.time.LocalDate

// advanceTimeBy and advanceUntilIdle are still experimental in kotlinx-coroutines-test; they are the documented way
// to test a delay.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CustomerCarScreenTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val customers = mockk<CustomersRepository>()
    private val appointments = mockk<AppointmentsRepository>()
    private val next = AppointmentStart("a2", LocalDate.of(2027, 1, 14), 14 * 60)
    private val last = AppointmentStart("a1", LocalDate.of(2026, 1, 13), 9 * 60 + 30)
    private var historyOpened = 0
    private val newFor = mutableListOf<Customer>()

    private fun answer(customer: ApiResult<Customer>, dates: ApiResult<AppointmentDates>) {
        coEvery { customers.customer(customer().id) } returns customer
        coEvery { appointments.appointmentDates(customer().id) } returns dates
    }

    private fun screen() = CustomerCarScreen(
        carContext,
        customer(),
        onHistory = { historyOpened++ },
        onNewAppointment = newFor::add,
        createCustomer = { CustomerViewModel(customers) },
        createDates = { AppointmentDatesViewModel(appointments) },
    )

    private fun controller() = ScreenController(screen()).moveToState(Lifecycle.State.RESUMED)

    private fun open() = controller().screen as CustomerCarScreen

    private val CustomerCarScreen.details get() = onGetTemplate() as PaneTemplate
    private val CustomerCarScreen.message get() = onGetTemplate() as MessageTemplate
    private val CustomerCarScreen.lines
        get() = details.pane.rows.associate { row -> row.title.toString() to row.texts.map { it.toString() } }

    @Test
    fun `shows the customer as the phone does`() = runTest(dispatcher) {
        answer(ApiResult.Success(customer()), ApiResult.Success(AppointmentDates(next, last)))
        val screen = open()
        advanceUntilIdle()

        assertEquals("Camille Durand", screen.details.header!!.title.toString())
        assertEquals(
            mapOf(
                "Coordonnées" to
                    listOf("06 12 34 56 78 · camille.durand@example.com", "12 Rue des Lilas 74000 Annecy"),
                "Installation" to listOf("Bois · Poêle à bois, Insert", "Tuyau de raccordement : oui"),
                "Rendez-vous" to
                    listOf("Prochain : jeu. 14 janv. 2027 · 14:00", "Dernier : mar. 13 janv. 2026 · 09:30"),
                "Notes" to listOf("Accès par le portail arrière, chien dans le jardin."),
            ),
            screen.lines,
        )
    }

    @Test
    fun `opens the directions, the dialer and the history`() = runTest(dispatcher) {
        answer(ApiResult.Success(customer()), ApiResult.Success(AppointmentDates(next, last)))
        val screen = open()
        advanceUntilIdle()

        val (directions, call) = screen.details.pane.actions
        assertEquals("Itinéraire", directions.title.toString())
        assertEquals("Appeler", call.title.toString())
        directions.tap()
        call.tap()
        val (navigation, dialer) = carContext.startCarAppIntents
        assertEquals(CarContext.ACTION_NAVIGATE, navigation.action)
        assertEquals("geo:0,0?q=12%20Rue%20des%20Lilas%2074000%20Annecy", navigation.dataString)
        assertEquals(Intent.ACTION_DIAL, dialer.action)
        assertEquals("tel:0612345678", dialer.dataString)

        val (add, history) = screen.details.header!!.endHeaderActions
        history.tap()
        assertEquals(1, historyOpened)
        add.tap()
        assertEquals(listOf(customer()), newFor)
    }

    @Test
    fun `offers neither directions, call nor history without an address, a number and a past appointment`() =
        runTest(dispatcher) {
            val bare =
                customer().copy(
                    phone = "",
                    address = "",
                    email = null,
                    notes = null,
                    inserts = emptyList(),
                    heatingSystems = emptyList(),
                    fluePipe = false,
                )
            answer(ApiResult.Success(bare), ApiResult.Success(AppointmentDates(null, null)))
            val screen = open()
            advanceUntilIdle()

            assertTrue(screen.details.pane.actions.none { it.isEnabled })
            // Only the button to add an appointment.
            assertEquals(1, screen.details.header!!.endHeaderActions.size)
            assertEquals(listOf("—", "—"), screen.lines["Coordonnées"])
            assertEquals(listOf("Tuyau de raccordement : non"), screen.lines["Installation"])
            assertEquals(listOf("Aucun rendez-vous pour ce client."), screen.lines["Rendez-vous"])
            assertFalse("Notes" in screen.lines)
        }

    @Test
    fun `shows the customer without the dates when they cannot be loaded`() = runTest(dispatcher) {
        answer(ApiResult.Success(customer()), ApiResult.Failure(ApiError.Network))
        val screen = open()
        advanceUntilIdle()

        assertEquals(listOf("Prochain : —", "Dernier : —"), screen.lines["Rendez-vous"])
        // The button to add an appointment, and the history.
        assertEquals(2, screen.details.header!!.endHeaderActions.size)
    }

    @Test
    fun `waits for the server, and says when it wakes up`() = runTest(dispatcher) {
        coEvery { customers.customer(any()) } coAnswers { awaitCancellation() }
        coEvery { appointments.appointmentDates(any()) } coAnswers { awaitCancellation() }
        val screen = open()
        assertTrue(screen.details.pane.isLoading)

        advanceTimeBy(LONG_WAIT_MS + 1)
        assertEquals("Le serveur se réveille, encore quelques secondes.", screen.message.message.toString())
    }

    @Test
    fun `tells a failure and tries again`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Network), ApiResult.Failure(ApiError.Network))
        val screen = open()
        advanceUntilIdle()
        assertTrue(screen.message.message.toString().endsWith("Le serveur ne répond pas."))

        answer(ApiResult.Success(customer()), ApiResult.Success(AppointmentDates(next, last)))
        screen.message.actions.single().tap()
        advanceUntilIdle()
        assertEquals(4, screen.lines.size)
    }

    @Test
    fun `keeps the customer shown when the network is lost`() = runTest(dispatcher) {
        answer(ApiResult.Success(customer()), ApiResult.Success(AppointmentDates(next, last)))
        val controller = controller()
        advanceUntilIdle()

        answer(ApiResult.Failure(ApiError.Network), ApiResult.Failure(ApiError.Network))
        controller.moveToState(Lifecycle.State.CREATED).moveToState(Lifecycle.State.RESUMED)
        advanceUntilIdle()

        assertEquals(4, (controller.screen as CustomerCarScreen).lines.size)
    }

    @Test
    fun `asks to sign in once the session has ended`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Http(401)), ApiResult.Failure(ApiError.Http(401)))
        val screen = open()
        advanceUntilIdle()

        assertTrue(screen.message.message.toString().startsWith("Connectez-vous sur le téléphone."))
    }

    @Test
    fun `goes back once the customer is deleted`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Http(404)), ApiResult.Failure(ApiError.Http(404)))
        val screens = carContext.getCarService(TestScreenManager::class.java)
        val list = screen()
        screens.push(list)
        val deleted = screen()
        screens.push(deleted)
        ScreenController(deleted).moveToState(Lifecycle.State.RESUMED)
        advanceUntilIdle()

        assertEquals(listOf(deleted), screens.screensRemoved)
    }
}
