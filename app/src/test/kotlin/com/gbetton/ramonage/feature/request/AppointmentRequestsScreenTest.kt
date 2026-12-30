package com.gbetton.ramonage.feature.request

import android.app.Application
import android.content.Intent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AppointmentRequestsScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private var refreshes = 0
    private val shownDays = mutableListOf<String>()
    private val accepted = mutableListOf<String>()
    private val refused = mutableListOf<String>()
    private val shownAppointments = mutableListOf<AppointmentStart>()
    private var state by mutableStateOf(AppointmentRequestsUiState())
    private val actions =
        AppointmentRequestsActions(
            onRefresh = { refreshes++ },
            onChoose = { id, slot -> state = state.copy(picked = state.picked + (id to slot)) },
            onShowDay = { shownDays += it },
            onAccept = { accepted += it },
            onRefuse = { refused += it },
            onShowAppointment = { shownAppointments += it },
        )

    private fun show(shown: AppointmentRequestsUiState) {
        state = shown
        compose.setContent {
            RamonageTheme { AppointmentRequestsContent(state, actions, messages = remember { SnackbarHostState() }) }
        }
    }

    private fun show(vararg requests: AppointmentRequest) = show(AppointmentRequestsUiState(requests.toList()))

    private fun assertDials(number: String) {
        val intent = shadowOf(application).nextStartedActivity
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertEquals("tel:$number", intent.dataString)
    }

    @Test
    fun `shows the customer, what they need, their message, their slots and the date, and how many requests`() {
        show(sampleAppointmentRequests[0])

        compose.onNodeWithText("Demandes de RDV").assertIsDisplayed()
        compose.onNodeWithText("1").assertIsDisplayed()
        compose.onNodeWithText("DURAND Camille").assertIsDisplayed()
        compose.onNodeWithText("06 39 98 00 01").assertIsDisplayed()
        compose.onNodeWithText("12 Rue des Lilas 74000 Annecy").assertIsDisplayed()
        compose.onNodeWithText("Nettoyage de toit").assertIsDisplayed()
        compose.onNodeWithText("« Sonnez au portail, la maison est au fond de la cour. »").assertIsDisplayed()
        compose.onNodeWithText("Jeu. 17 déc. · 10 h – 12 h").assertIsDisplayed()
        compose.onNodeWithText("1er choix").assertIsDisplayed()
        compose.onNodeWithText("Mar. 22 déc. · 15 h 30 – 17 h 30").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("3e choix").assertIsDisplayed()
        compose.onNodeWithText("Envoyée ven. 11 déc. 2026, 18 h 05").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `chooses the first free slot, then the one tapped`() {
        show(sampleAppointmentRequests[0])
        compose.onNodeWithText("1er choix").assertIsSelected()

        compose.onNodeWithText("2e choix").performClick()

        compose.onNodeWithText("2e choix").assertIsSelected()
        compose.onNodeWithText("1er choix").assertIsNotSelected()
    }

    @Test
    fun `tells the slots that can no longer be given, and does not choose them`() {
        show(sampleAppointmentRequests[1])

        compose.onNodeWithText("Déjà pris").assertIsNotEnabled().assertIsNotSelected()
        compose.onNodeWithText("2e choix").assertIsSelected()

        state = AppointmentRequestsUiState(listOf(sampleAppointmentRequests[2]))

        compose.onNodeWithText("Passé").assertIsNotEnabled().assertIsNotSelected()
    }

    @Test
    fun `shows the day of a request`() {
        show(sampleAppointmentRequests[0])

        compose.onNodeWithContentDescription("Voir dans le calendrier la demande de Camille Durand").performScrollTo()
            .performClick()

        assertEquals(listOf("a1"), shownDays)
    }

    @Test
    fun `accepts a request, unless no slot is free or a request is being answered`() {
        show(sampleAppointmentRequests[0])
        val accept = compose.onNodeWithContentDescription("Valider le créneau choisi pour Camille Durand")

        accept.performScrollTo().performClick()
        assertEquals(listOf("a1"), accepted)

        state = state.copy(answering = "a2")
        accept.assertIsNotEnabled()

        state = AppointmentRequestsUiState(listOf(sampleAppointmentRequests[2]))
        compose.onNodeWithContentDescription("Valider le créneau choisi pour Bernard").assertIsNotEnabled()
    }

    @Test
    fun `refuses a request once confirmed, after a call if wanted`() {
        show(sampleAppointmentRequests[0])
        val refuse = compose.onNodeWithContentDescription("Refuser la demande de Camille Durand")

        refuse.performScrollTo().performClick()
        compose.onNodeWithText("Refuser la demande de DURAND Camille ?").assertIsDisplayed()
        compose.onNodeWithText("Appeler le 06 39 98 00 01").performClick()
        assertDials("0639980001")
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText("Annuler").assertDoesNotExist()
        assertEquals(emptyList<String>(), refused)

        refuse.performClick()
        compose.onNodeWithTag("refuse-confirm").performClick()
        compose.onNodeWithText("Annuler").assertDoesNotExist()
        assertEquals(listOf("a1"), refused)

        state = state.copy(answering = "a1")
        refuse.assertIsNotEnabled()
    }

    @Test
    fun `refuses a request without a free slot nor a phone number`() {
        show(sampleAppointmentRequests[2])

        compose.onNodeWithContentDescription("Refuser la demande de Bernard").performScrollTo().performClick()
        compose.onNodeWithText("La demande sera refusée, sans rendez-vous.").assertIsDisplayed()
        compose.onNodeWithText("Appeler le", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("refuse-confirm").performClick()

        assertEquals(listOf("a3"), refused)
        state = AppointmentRequestsUiState(emptyList(), outcome = AnswerOutcome("a3", "Bernard", AnswerResult.Refused))
        compose.onNodeWithText("La demande de Bernard est refusée.").assertIsDisplayed()
        compose.onNodeWithText("Voir le rendez-vous").assertDoesNotExist()
    }

    @Test
    fun `goes up to the appointment made, which it opens`() {
        show(*sampleAppointmentRequests.toTypedArray())
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(2)
        val made = AppointmentStart("p1", LocalDate.of(2026, 12, 17), 10 * 60)

        state = state.copy(outcome = AnswerOutcome("a0", "Camille Durand", AnswerResult.Accepted(made)))

        compose.onNodeWithText("Le rendez-vous de Camille Durand est créé : jeudi 17 décembre à 10 h.")
            .assertIsDisplayed()
        compose.onNodeWithText("Voir le rendez-vous").performClick()
        assertEquals(listOf(made), shownAppointments)
    }

    @Test
    fun `tells why a request could not be answered`() {
        show(sampleAppointmentRequests[0])
        val texts =
            mapOf(
                AnswerResult.SlotTaken to "n'est plus libre : aucun rendez-vous n'a été créé.",
                AnswerResult.NotWaiting to "n'attend plus de réponse : elle a été traitée ou annulée entre-temps.",
                AnswerResult.Failed(ApiError.Network) to "n'a pas pu être enregistrée. Réessayez.",
            )

        for ((result, text) in texts) {
            state = state.copy(outcome = AnswerOutcome("a1", "Camille Durand", result))

            compose.onNodeWithText(text, substring = true).assertIsDisplayed()
            compose.onNodeWithText("Voir le rendez-vous").assertDoesNotExist()
        }
    }

    @Test
    fun `calls from the number and from the button, not without a number`() {
        show(sampleAppointmentRequests[0], sampleAppointmentRequests[2])

        compose.onNodeWithText("06 39 98 00 01").performClick()
        assertDials("0639980001")
        compose.onNodeWithContentDescription("Appeler Camille Durand").performClick()
        assertDials("0639980001")
        compose.onNodeWithContentDescription("Appeler Bernard", substring = true).assertDoesNotExist()
    }

    @Test
    fun `says that there is no request, or that they load`() {
        show()
        compose.onNodeWithText("Aucune demande de rendez-vous.").assertIsDisplayed()
        compose.onNodeWithText("0").assertDoesNotExist()

        state = AppointmentRequestsUiState(loading = true)

        compose.onNodeWithContentDescription("Chargement des demandes de rendez-vous").assertIsDisplayed()
    }

    @Test
    fun `tells a failure, with a way to try again, above the requests loaded before`() {
        show(AppointmentRequestsUiState(error = ApiError.Network))
        compose.onNodeWithText("Serveur injoignable").assertIsDisplayed()

        state = AppointmentRequestsUiState(sampleAppointmentRequests, error = ApiError.Http(500))

        compose.onNodeWithText("(code 500)", substring = true).assertIsDisplayed()
        compose.onNodeWithText("DURAND Camille").assertIsDisplayed()
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, refreshes)
        state = state.copy(error = ApiError.Network)
        compose.onNodeWithText("Le serveur ne répond pas.", substring = true).assertIsDisplayed()
        state = state.copy(error = ApiError.InvalidResponse)
        compose.onNodeWithText("illisible", substring = true).assertIsDisplayed()
    }
}
