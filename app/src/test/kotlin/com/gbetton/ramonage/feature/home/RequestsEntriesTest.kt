package com.gbetton.ramonage.feature.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.appointments.AppointmentsViewModel
import com.gbetton.ramonage.feature.appointments.Road
import com.gbetton.ramonage.feature.appointments.TravelsRepository
import com.gbetton.ramonage.feature.callback.CallbackRequests
import com.gbetton.ramonage.feature.callback.CallbackRequestsRepository
import com.gbetton.ramonage.feature.callback.CallbackRequestsViewModel
import com.gbetton.ramonage.feature.callback.sampleCallbackRequests
import com.gbetton.ramonage.feature.phone.RequestToOpenViewModel
import com.gbetton.ramonage.feature.request.AppointmentRequestsRepository
import com.gbetton.ramonage.feature.request.AppointmentRequestsViewModel
import com.gbetton.ramonage.feature.request.RequestRoadsViewModel
import com.gbetton.ramonage.feature.request.sampleAppointmentRequests
import com.gbetton.ramonage.feature.request.sampleRequestDay
import com.gbetton.ramonage.testing.MainLooperFlush
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RequestsEntriesTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val app =
        object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
    private val repository = mockk<CallbackRequestsRepository>()
    private val appointmentsRepository = mockk<AppointmentRequestsRepository>()
    private val agendaRepository =
        mockk<AppointmentsRepository> {
            coEvery { day(any()) } returns ApiResult.Success(checkNotNull(sampleRequestDay.schedule))
            coEvery { roads(any(), any()) } returns ApiResult.Success(mapOf("c1" to Road(18_000, 1_300)))
        }
    private val travelsRepository =
        mockk<TravelsRepository> {
            coEvery { travelsToNext(any()) } returns ApiResult.Success(checkNotNull(sampleRequestDay.travels))
        }
    private val agenda = AppointmentsViewModel(agendaRepository, travelsRepository)
    private var toHandle = -1
    private var toAnswer = -1

    /** The back end now gives [callbacks] callback requests and [appointments] appointment requests. */
    private fun receive(callbacks: Int, appointments: Int) {
        coEvery { repository.requests(any(), any()) } returns
            ApiResult.Success(CallbackRequests(sampleCallbackRequests.take(callbacks), someHandled = false))
        coEvery { appointmentsRepository.waiting() } returns
            ApiResult.Success(sampleAppointmentRequests.take(appointments))
    }

    private fun moveTo(state: Lifecycle.State) = compose.runOnIdle { app.lifecycle.currentState = state }

    /** Waits for the numbers: Compose does not know that a new state is on its way to the screen. */
    private fun assertWaiting(callbacks: Int, appointments: Int) =
        compose.waitUntil("$callbacks to handle, $appointments to answer") {
            toHandle == callbacks && toAnswer == appointments
        }

    @Test
    fun `loads the day of the slot chosen, and the roads around it`() {
        val requests =
            RequestsViewModels(
                AppointmentRequestsViewModel(appointmentsRepository),
                RequestRoadsViewModel(agendaRepository),
                CallbackRequestsViewModel(repository),
                toOpen = RequestToOpenViewModel(),
            )
        receive(callbacks = 0, appointments = 1)
        moveTo(Lifecycle.State.RESUMED)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides app) {
                RequestDayEntry("a1", requests, agenda, onBack = {}, messages = remember { SnackbarHostState() })
            }
        }

        compose.waitUntil("the road to the customer") {
            compose.onAllNodesWithText(" · 18 km ↓", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        coVerify { agendaRepository.day(LocalDate.of(2026, 12, 17)) }
        coVerify { agendaRepository.roads("customer-Martin", listOf("c1")) }
        coVerify { agendaRepository.roads("c1", listOf("customer-Girard")) }

        compose.onNodeWithText("Ven. 18 déc.").performClick()

        compose.waitUntil("the day of the other slot") {
            compose.onAllNodesWithText("Vendredi 18 décembre", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        coVerify { agendaRepository.day(LocalDate.of(2026, 12, 18)) }
    }

    @Test
    fun `goes back from the day once the slot is accepted, and the list tells it until it is left`() {
        val requests =
            RequestsViewModels(
                AppointmentRequestsViewModel(appointmentsRepository),
                RequestRoadsViewModel(agendaRepository),
                CallbackRequestsViewModel(repository),
                toOpen = RequestToOpenViewModel(),
            )
        val made = AppointmentStart("p1", LocalDate.of(2026, 12, 17), 10 * 60)
        val shown = mutableListOf<AppointmentStart>()
        var screen by mutableStateOf("day")
        receive(callbacks = 0, appointments = 1)
        coEvery { appointmentsRepository.accept("a1", any()) } returns
            ApiResult.Failure(ApiError.Http(409, "slot_taken")) andThen ApiResult.Success(made)
        moveTo(Lifecycle.State.RESUMED)
        compose.setContent {
            val messages = remember { SnackbarHostState() }
            val navigation = RequestsNavigation(onShowDay = {}, onShowAppointment = { shown += it })
            CompositionLocalProvider(LocalLifecycleOwner provides app) {
                when (screen) {
                    "day" -> RequestDayEntry("a1", requests, agenda, onBack = { screen = "list" }, messages)
                    "list" -> AppointmentRequestsEntry(requests.appointments, agenda, navigation, messages)
                }
            }
        }
        val accept = "Valider le créneau choisi pour Camille Durand"
        compose.waitUntil("the request") {
            compose.onAllNodesWithContentDescription(accept).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithContentDescription(accept).performClick()
        waitForText("n'est plus libre")
        coVerify(atLeast = 2) { agendaRepository.day(LocalDate.of(2026, 12, 17)) }

        compose.onNodeWithContentDescription(accept).performClick()
        waitForText("Le rendez-vous de Camille Durand est créé")
        assertEquals("list", screen)
        compose.onNodeWithText("Voir le rendez-vous").performClick()
        assertEquals(listOf(made), shown)

        compose.runOnIdle { screen = "elsewhere" }
        compose.runOnIdle { assertNull(requests.appointments.uiState.value.outcome) }
    }

    @Test
    fun `goes back from the day once the request is refused, even if it is the last one`() {
        val requests =
            RequestsViewModels(
                AppointmentRequestsViewModel(appointmentsRepository),
                RequestRoadsViewModel(agendaRepository),
                CallbackRequestsViewModel(repository),
                toOpen = RequestToOpenViewModel(),
            )
        var backs by mutableIntStateOf(0)
        receive(callbacks = 0, appointments = 1)
        coEvery { appointmentsRepository.refuse("a1") } returns ApiResult.Success(Unit)
        moveTo(Lifecycle.State.RESUMED)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides app) {
                RequestDayEntry("a1", requests, agenda, onBack = { backs++ }, remember { SnackbarHostState() })
            }
        }
        waitForText("Refuser")

        compose.onNodeWithText("Refuser").performClick()
        receive(callbacks = 0, appointments = 0)
        compose.onNodeWithTag("refuse-confirm").performClick()

        compose.waitUntil("the way back") { backs == 1 }
    }

    private fun waitForText(text: String) = compose.waitUntil(text) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `counts the requests when the app opens, comes back to the foreground, and once one is handled`() {
        val requests =
            RequestsViewModels(
                AppointmentRequestsViewModel(appointmentsRepository),
                RequestRoadsViewModel(agendaRepository),
                CallbackRequestsViewModel(repository),
                toOpen = RequestToOpenViewModel(),
            )
        coEvery { repository.markHandled("r1") } returns ApiResult.Success(Unit)
        receive(callbacks = 1, appointments = 2)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides app) {
                RefreshWhenShown(mockk(relaxed = true), mockk(relaxed = true), requests)
                val tabs = requests.tabs(agenda)
                toHandle = tabs.callbacks.toHandle
                toAnswer = tabs.appointments.toHandle
            }
        }
        assertWaiting(callbacks = 0, appointments = 0)

        moveTo(Lifecycle.State.RESUMED)
        assertWaiting(callbacks = 1, appointments = 2)

        moveTo(Lifecycle.State.CREATED)
        receive(callbacks = 3, appointments = 1)
        moveTo(Lifecycle.State.RESUMED)
        assertWaiting(callbacks = 3, appointments = 1)

        compose.runOnIdle { requests.callbacks.markHandled("r1") }
        assertWaiting(callbacks = 2, appointments = 1)

        compose.runOnIdle { requests.clear() }
        assertWaiting(callbacks = 0, appointments = 0)
    }
}
