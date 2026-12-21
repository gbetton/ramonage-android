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
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.appointments.CustomerHistoryViewModel
import com.gbetton.ramonage.feature.appointments.DatedAppointment
import com.gbetton.ramonage.feature.appointments.appointment
import com.gbetton.ramonage.feature.appointments.minutesOf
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
class AppointmentCarScreenTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val customers = mockk<CustomersRepository>()
    private val appointments = mockk<AppointmentsRepository>()
    private val customersOpened = mutableListOf<Customer>()
    private val edited = mutableListOf<DatedAppointment>()
    private val opened =
        appointment("09:30", "10:30").let {
            DatedAppointment(
                LocalDate.of(2026, 12, 21),
                it.copy(customer = it.customer.copy(id = customer().id), notes = "Clé chez la voisine."),
            )
        }

    private fun answer(
        customer: ApiResult<Customer>,
        dated: ApiResult<List<DatedAppointment>> = ApiResult.Success(listOf(opened)),
    ) {
        coEvery { customers.customer(customer().id) } returns customer
        coEvery { appointments.customerAppointments(customer().id) } returns dated
    }

    private fun screen() = AppointmentCarScreen(
        carContext,
        opened,
        onCustomer = customersOpened::add,
        onEdit = edited::add,
        createCustomer = { CustomerViewModel(customers) },
        createAppointments = { CustomerHistoryViewModel(appointments) },
    )

    private fun controller() = ScreenController(screen()).moveToState(Lifecycle.State.RESUMED)

    private fun open() = controller().screen as AppointmentCarScreen

    private val AppointmentCarScreen.details get() = onGetTemplate() as PaneTemplate
    private val AppointmentCarScreen.message get() = onGetTemplate() as MessageTemplate
    private val AppointmentCarScreen.lines
        get() = details.pane.rows.associate { row -> row.title.toString() to row.texts.map { it.toString() } }

    /** Opens the screen over another one, and gives the screens closed since. */
    private fun closedAfterOpening(): Pair<AppointmentCarScreen, List<Any>> {
        val screens = carContext.getCarService(TestScreenManager::class.java)
        screens.push(screen())
        val shown = screen()
        screens.push(shown)
        ScreenController(shown).moveToState(Lifecycle.State.RESUMED)
        main.dispatcher.scheduler.advanceUntilIdle()
        return shown to screens.screensRemoved
    }

    @Test
    fun `shows the appointment and its customer`() = runTest(dispatcher) {
        answer(ApiResult.Success(customer()))
        val screen = open()
        advanceUntilIdle()

        assertEquals("Camille Durand", screen.details.header!!.title.toString())
        assertEquals(
            mapOf(
                "Lundi 21 décembre" to listOf("09:30 – 10:30 · 1 h"),
                "Coordonnées" to listOf("06 12 34 56 78", "12 Rue des Lilas 74000 Annecy"),
                "Installation" to listOf("Bois · Poêle à bois, Insert", "Tuyau de raccordement : oui"),
                "Notes" to listOf("Clé chez la voisine."),
            ),
            screen.lines,
        )
    }

    @Test
    fun `opens the directions, the dialer and the customer`() = runTest(dispatcher) {
        answer(ApiResult.Success(customer()))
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

        val (edit, open) = screen.details.header!!.endHeaderActions
        open.tap()
        assertEquals(listOf(customer()), customersOpened)
        edit.tap()
        assertEquals(listOf(opened), edited)
    }

    @Test
    fun `offers neither directions nor call without an address and a number`() = runTest(dispatcher) {
        val bare = opened.copy(appointment = opened.appointment.copy(notes = null))
        answer(ApiResult.Success(customer().copy(phone = "", address = "")), ApiResult.Success(listOf(bare)))
        val screen = open()
        advanceUntilIdle()

        assertTrue(screen.details.pane.actions.none { it.isEnabled })
        assertEquals(listOf("—", "—"), screen.lines["Coordonnées"])
        assertFalse("Notes" in screen.lines)
    }

    @Test
    fun `shows the appointment as moved meanwhile`() = runTest(dispatcher) {
        val later = opened.appointment.copy(start = minutesOf("14:00"), end = minutesOf("14:45"))
        val moved = DatedAppointment(opened.date.plusDays(1), later)
        answer(ApiResult.Success(customer()), ApiResult.Success(listOf(moved)))
        val screen = open()
        advanceUntilIdle()

        assertEquals(listOf("14:00 – 14:45 · 45 min"), screen.lines["Mardi 22 décembre"])
    }

    @Test
    fun `waits for the server, and says when it wakes up`() = runTest(dispatcher) {
        coEvery { customers.customer(any()) } coAnswers { awaitCancellation() }
        coEvery { appointments.customerAppointments(any()) } coAnswers { awaitCancellation() }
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

        answer(ApiResult.Success(customer()))
        screen.message.actions.single().tap()
        advanceUntilIdle()
        assertEquals(4, screen.lines.size)
    }

    @Test
    fun `keeps the appointment shown when the network is lost`() = runTest(dispatcher) {
        answer(ApiResult.Success(customer()))
        val controller = controller()
        advanceUntilIdle()

        answer(ApiResult.Failure(ApiError.Network), ApiResult.Failure(ApiError.Network))
        controller.moveToState(Lifecycle.State.CREATED).moveToState(Lifecycle.State.RESUMED)
        advanceUntilIdle()

        assertEquals(4, (controller.screen as AppointmentCarScreen).lines.size)
    }

    @Test
    fun `asks to sign in once the session has ended`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Http(401)), ApiResult.Failure(ApiError.Http(401)))
        val screen = open()
        advanceUntilIdle()

        assertTrue(screen.message.message.toString().startsWith("Connectez-vous sur le téléphone."))
    }

    @Test
    fun `goes back once the appointment is deleted`() = runTest(dispatcher) {
        answer(ApiResult.Success(customer()), ApiResult.Success(emptyList()))
        val (screen, closed) = closedAfterOpening()

        assertEquals(listOf(screen), closed)
    }

    @Test
    fun `goes back once the customer is deleted`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Http(404)), ApiResult.Failure(ApiError.Http(404)))
        val (screen, closed) = closedAfterOpening()

        assertEquals(listOf(screen), closed)
    }
}
