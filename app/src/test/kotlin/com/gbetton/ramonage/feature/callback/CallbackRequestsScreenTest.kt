package com.gbetton.ramonage.feature.callback

import android.app.Application
import android.content.Intent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.OffsetDateTime

@RunWith(AndroidJUnit4::class)
class CallbackRequestsScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private var refreshes = 0
    private val handled = mutableListOf<String>()
    private var state by mutableStateOf(CallbackRequestsUiState())

    private fun show(shown: CallbackRequestsUiState) {
        state = shown
        compose.setContent {
            RamonageTheme {
                CallbackRequestsContent(
                    state,
                    onRefresh = { refreshes++ },
                    onHandled = { handled += it },
                    onNotHandledTold = { state = state.copy(notHandled = emptySet()) },
                    messages = remember { SnackbarHostState() },
                )
            }
        }
    }

    private fun show(vararg requests: CallbackRequest, someHandled: Boolean = false) =
        show(CallbackRequestsUiState(CallbackRequests(requests.toList(), someHandled)))

    private fun assertDials(number: String) {
        val intent = shadowOf(application).nextStartedActivity
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertEquals("tel:$number", intent.dataString)
    }

    @Test
    fun `shows all that the visitor gave, the date, and how many requests there are`() {
        show(sampleCallbackRequests[1])

        compose.onNodeWithText("Demandes de rappel").assertIsDisplayed()
        compose.onNodeWithText("1").assertIsDisplayed()
        compose.onNodeWithText("LAMBERT Théo").assertIsDisplayed()
        compose.onNodeWithText("06 90 12 47 58").assertIsDisplayed()
        compose.onNodeWithText("Cran-Gevrier").assertIsDisplayed()
        compose.onNodeWithText("Ramonage").assertIsDisplayed()
        compose.onNodeWithText("Nettoyage de toit").assertIsDisplayed()
        compose.onNodeWithText("Insert : bois, gaz").assertIsDisplayed()
        compose.onNodeWithText("Envoyée jeu. 24 déc. 2026, 11 h 30").assertIsDisplayed()
    }

    @Test
    fun `says nothing of the inserts that the visitor did not give`() {
        show(sampleCallbackRequests[0])

        compose.onNodeWithText("Insert", substring = true).assertDoesNotExist()
    }

    @Test
    fun `calls from the number and from the button`() {
        show(*sampleCallbackRequests.toTypedArray())

        compose.onNodeWithText("07 61 08 94 35").performClick()
        assertDials("0761089435")
        compose.onNodeWithContentDescription("Appeler Théo Lambert").performClick()
        assertDials("0690124758")
    }

    @Test
    fun `marks a request as handled from its button, which waits for the back end`() {
        show(*sampleCallbackRequests.toTypedArray())
        val button = compose.onNodeWithContentDescription("Marquer comme traitée la demande de Inès Faure")

        button.performClick()
        assertEquals(listOf("r1"), handled)
        state = state.copy(handling = setOf("r1"))

        button.assertIsNotEnabled()
        compose.onNodeWithContentDescription("Marquer comme traitée la demande de Théo Lambert").assertIsEnabled()
    }

    @Test
    fun `tells once that a request could not be marked as handled, and keeps it`() {
        show(sampleCallbackRequests[0])

        state = state.copy(notHandled = setOf("r1"))

        compose.onNodeWithText("La demande n'a pas pu être marquée comme traitée. Réessayez.").assertIsDisplayed()
        compose.onNodeWithText("FAURE Inès").assertIsDisplayed()
        assertEquals(emptySet<String>(), state.notHandled)
    }

    @Test
    fun `tells that there is no request, without a count`() {
        show()

        compose.onNodeWithText("Aucune demande de rappel.").assertIsDisplayed()
        compose.onNodeWithText("0").assertDoesNotExist()
    }

    @Test
    fun `tells that they are all handled`() {
        show(someHandled = true)

        compose.onNodeWithText("Aucune demande de rappel à traiter.").assertIsDisplayed()
    }

    @Test
    fun `tells that the requests load, and after a moment that the server wakes up`() {
        compose.mainClock.autoAdvance = false
        show(CallbackRequestsUiState(loading = true))

        compose.onNodeWithContentDescription("Chargement des demandes de rappel").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(4_000)

        compose.onNodeWithText("Le serveur se réveille, encore quelques secondes.").assertIsDisplayed()
    }

    @Test
    fun `tells a server that cannot be reached, and tries again`() {
        show(CallbackRequestsUiState(error = ApiError.Network))

        compose.onNodeWithText("Serveur injoignable").assertIsDisplayed()
        compose.onNodeWithText("Réessayer").performClick()

        assertEquals(1, refreshes)
    }

    @Test
    fun `tells a failed refresh above the requests already loaded`() {
        show(
            CallbackRequestsUiState(
                CallbackRequests(sampleCallbackRequests, someHandled = false),
                error = ApiError.Http(500),
            ),
        )

        compose
            .onNodeWithText(
                "Les demandes de rappel n'ont pas pu être chargées. Le serveur a répondu par une erreur (code 500).",
            ).assertIsDisplayed()
        compose.onNodeWithText("FAURE Inès").assertIsDisplayed()
    }

    @Test
    fun `writes the time in France, without the minutes on the hour, as on the web`() {
        assertEquals("ven. 25 déc. 2026, 9 h 05", sentText(OffsetDateTime.parse("2026-12-25T08:05:00Z")))
        assertEquals("mer. 1 juil. 2026, 0 h", sentText(OffsetDateTime.parse("2026-06-30T22:00:00Z")))
    }
}
