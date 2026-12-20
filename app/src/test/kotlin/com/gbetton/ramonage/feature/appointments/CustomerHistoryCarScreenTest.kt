package com.gbetton.ramonage.feature.appointments

import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

// advanceTimeBy and advanceUntilIdle are still experimental in kotlinx-coroutines-test; they are the documented way
// to test a delay.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CustomerHistoryCarScreenTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val repository = mockk<AppointmentsRepository>()
    private val now = LocalDate.of(2026, 12, 20).atTime(12, 0)

    private fun answer(result: ApiResult<List<DatedAppointment>>) =
        coEvery { repository.customerAppointments(customer().id) } returns result

    private fun open(): CustomerHistoryCarScreen {
        val screen = CustomerHistoryCarScreen(carContext, customer(), { now }) { CustomerHistoryViewModel(repository) }
        ScreenController(screen).moveToState(Lifecycle.State.RESUMED)
        return screen
    }

    private fun on(year: Int) = DatedAppointment(LocalDate.of(year, 1, 14), appointment("09:00", "10:00"))

    private val CustomerHistoryCarScreen.list get() = onGetTemplate() as ListTemplate
    private val CustomerHistoryCarScreen.message get() = onGetTemplate() as MessageTemplate
    private val CustomerHistoryCarScreen.years
        get() = list.sectionedLists.associate { section ->
            section.header.toString() to section.itemList.items.map { (it as Row).title.toString() }
        }

    @Test
    fun `shows the appointments by year, the upcoming ones first`() = runTest(dispatcher) {
        answer(ApiResult.Success(listOf(on(2027), on(2026))))
        val screen = open()
        advanceUntilIdle()

        assertEquals("Rendez-vous de Camille Durand", screen.list.header!!.title.toString())
        assertEquals(
            mapOf(
                "2027" to listOf("jeu. 14 janv. · 09:00 – 10:00 · à venir"),
                "2026" to listOf("mer. 14 janv. · 09:00 – 10:00"),
            ),
            screen.years,
        )
    }

    @Test
    fun `fills the lines the car allows, the last one counting the older appointments`() = runTest(dispatcher) {
        answer(ApiResult.Success((2026 downTo 2019).map(::on)))
        val screen = open()
        advanceUntilIdle()

        assertEquals(6, screen.years.values.sumOf { it.size })
        assertEquals("3 rendez-vous plus anciens, à voir sur le téléphone.", screen.years.getValue("2022").last())
    }

    @Test
    fun `says when there is no appointment`() = runTest(dispatcher) {
        answer(ApiResult.Success(emptyList()))
        val screen = open()
        advanceUntilIdle()

        assertEquals("Aucun rendez-vous pour ce client.", screen.list.singleList!!.noItemsMessage.toString())
    }

    @Test
    fun `waits for the server, and says when it wakes up`() = runTest(dispatcher) {
        coEvery { repository.customerAppointments(any()) } coAnswers { awaitCancellation() }
        val screen = open()
        assertTrue(screen.list.isLoading)

        advanceTimeBy(LONG_WAIT_MS + 1)
        assertEquals("Le serveur se réveille, encore quelques secondes.", screen.message.message.toString())
    }

    @Test
    fun `tells each failure and tries again`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Network))
        val screen = open()
        advanceUntilIdle()
        assertTrue(screen.message.message.toString().endsWith("Le serveur ne répond pas."))

        for ((error, text) in listOf(ApiError.Http(500) to "(code 500).", ApiError.InvalidResponse to "illisible.")) {
            answer(ApiResult.Failure(error))
            retry(screen)
            advanceUntilIdle()
            assertTrue(screen.message.message.toString().endsWith(text))
        }

        answer(ApiResult.Success(listOf(on(2026))))
        retry(screen)
        advanceUntilIdle()
        assertEquals(1, screen.years.size)
    }

    private fun retry(screen: CustomerHistoryCarScreen) =
        screen.message.actions.single().onClickDelegate!!.sendClick(mockk(relaxed = true))

    @Test
    fun `tells an ended session and a deleted customer`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Http(401)))
        val signedOut = open()
        advanceUntilIdle()
        assertTrue(signedOut.message.message.toString().startsWith("Connectez-vous sur le téléphone."))

        answer(ApiResult.Failure(ApiError.Http(404)))
        val deleted = open()
        advanceUntilIdle()
        assertEquals("Ce client n'existe pas ou a été supprimé.", deleted.message.message.toString())
    }
}
