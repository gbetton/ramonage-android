package com.gbetton.ramonage.feature.request

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.DayUiState
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RequestDayScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val requests = AppointmentRequestsUiState(sampleAppointmentRequests)
    private var state by
        mutableStateOf(
            RequestDayUiState(requests, sampleAppointmentRequests[0], sampleRequestDay, sampleRequestRoads),
        )
    private var backs = 0
    private var refreshes = 0
    private val chosen = mutableListOf<Int>()
    private var accepts = 0
    private var refusals = 0

    private fun show(shown: RequestDayUiState = state) {
        state = shown
        compose.setContent {
            RamonageTheme {
                RequestDayContent(
                    state,
                    RequestDayActions(
                        onBack = { backs++ },
                        onRefresh = { refreshes++ },
                        onChoose = { chosen += it },
                        onAccept = { accepts++ },
                        onRefuse = { refusals++ },
                    ),
                    messages = remember { SnackbarHostState() },
                )
            }
        }
    }

    @Test
    fun `shows the customer, the day, and the slot between the appointments around it, with their roads`() {
        show()

        compose.onNodeWithText("Jeudi 17 décembre · Nettoyage de toit").assertIsDisplayed()
        compose.onNodeWithContentDescription("Appeler Camille Durand").assertIsDisplayed()
        compose.onNodeWithText("10:00 – 12:00 · 1er choix", useUnmergedTree = true).performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText(" · 18 km ↓", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(" · 5,2 km ↓", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("appointment-Girard-13:30").performScrollTo().assertIsDisplayed()

        compose.onNodeWithContentDescription("Retour").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun `goes to another slot, not to one that can no longer be given`() {
        show()
        compose.onNodeWithText("Jeu. 17 déc.").assertIsSelected()

        compose.onNodeWithText("Mar. 22 déc.").performClick()
        assertEquals(listOf(2), chosen)

        state = state.copy(request = sampleAppointmentRequests[1])
        compose.onNodeWithText("Déjà pris").assertIsNotEnabled()
        compose.onNodeWithText("Mer. 16 déc.").assertIsSelected()
    }

    @Test
    fun `accepts the slot chosen, and tells why it could not be`() {
        show()

        compose.onNodeWithContentDescription("Valider le créneau choisi pour Camille Durand").performClick()
        assertEquals(1, accepts)

        val taken = AnswerOutcome("a1", "Camille Durand", AnswerResult.SlotTaken)
        state = state.copy(requests = requests.copy(outcome = taken))
        compose.onNodeWithText("Le créneau choisi pour Camille Durand n'est plus libre", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `refuses the request once confirmed`() {
        show()

        compose.onNodeWithContentDescription("Refuser la demande de Camille Durand").performClick()
        assertEquals(0, refusals)
        compose.onNodeWithTag("refuse-confirm").performClick()

        assertEquals(1, refusals)
    }

    @Test
    fun `scrolls to a slot of the afternoon`() {
        show(state.copy(requests = requests.copy(picked = mapOf("a1" to 2)), day = DayUiState(EMPTY)))

        compose.onNodeWithText("15:30 – 17:30 · 3e choix", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `tells the day that cannot be loaded, with a way to try again`() {
        show(state.copy(day = DayUiState(error = ApiError.Network)))

        compose.onNodeWithText("Réessayer").performClick()

        assertEquals(1, refreshes)
    }

    @Test
    fun `says that the request no longer waits, or that it could not be loaded`() {
        show(state.copy(request = null))
        compose.onNodeWithText("Demande de rendez-vous").assertIsDisplayed()
        compose.onNodeWithText("Cette demande n'attend plus de réponse.").assertIsDisplayed()
        compose.onNodeWithText("Valider").assertDoesNotExist()

        state = state.copy(requests = AppointmentRequestsUiState(error = ApiError.Http(500)))

        compose.onNodeWithText("(code 500)", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, refreshes)
    }

    private companion object {
        val EMPTY = sampleRequestDay.schedule?.copy(appointments = emptyList())
    }
}
