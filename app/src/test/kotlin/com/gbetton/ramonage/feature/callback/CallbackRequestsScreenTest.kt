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
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    private var nextLoads = 0
    private var state by mutableStateOf(CallbackRequestsUiState())
    private val callbacks =
        object : CallbackRequestsCallbacks {
            override fun refresh() {
                refreshes++
            }

            override fun loadNext() {
                nextLoads++
            }

            override fun markHandled(id: String) {
                handled += id
            }

            override fun notHandledTold() {
                state = state.copy(notHandled = emptySet())
            }
        }

    private fun show(shown: CallbackRequestsUiState) {
        state = shown
        compose.setContent {
            RamonageTheme {
                CallbackRequestsContent(state, callbacks, messages = remember { SnackbarHostState() })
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
    fun `marks a request as handled by swiping its card to the left, which comes back on a failure`() {
        show(*sampleCallbackRequests.toTypedArray())
        val card = compose.onNodeWithText("LAMBERT Théo")

        card.performTouchInput { swipeLeft(startX = right, endX = right - 300.dp.toPx()) }
        compose.waitForIdle()
        assertEquals(listOf("r2"), handled)
        state = state.copy(handling = setOf("r2"))
        card.assertIsNotDisplayed()
        compose.onNodeWithText("Traitée").assertIsDisplayed()

        state = state.copy(handling = emptySet(), notHandled = setOf("r2"))
        card.assertIsDisplayed()
        compose.onNodeWithText("Traitée").assertDoesNotExist()
        compose.onNodeWithText("La demande n'a pas pu être marquée comme traitée. Réessayez.").assertIsDisplayed()

        card.performTouchInput { swipeLeft(startX = right, endX = right - 300.dp.toPx()) }
        compose.waitForIdle()
        assertEquals(listOf("r2", "r2"), handled)
    }

    @Test
    fun `leaves a card swiped a little, to the right, or while it is being marked`() {
        show(sampleCallbackRequests[0])
        val card = compose.onNodeWithText("FAURE Inès")

        card.performTouchInput { swipeLeft(startX = right, endX = right - 80.dp.toPx(), durationMillis = 3_000) }
        card.performTouchInput { swipeRight(startX = left, endX = left + 300.dp.toPx()) }
        state = state.copy(handling = setOf("r1"))
        compose.waitForIdle()
        card.performTouchInput { swipeLeft(startX = right, endX = right - 300.dp.toPx()) }

        card.assertIsDisplayed()
        assertEquals(emptyList<String>(), handled)
    }

    @Test
    fun `tells once that a request could not be marked as handled, and keeps it`() {
        show(sampleCallbackRequests[0])

        state = state.copy(notHandled = setOf("r1"))

        compose.onNodeWithText("La demande n'a pas pu être marquée comme traitée. Réessayez.").assertIsDisplayed()
        compose.onNodeWithText("FAURE Inès").assertIsDisplayed()
        assertEquals(emptySet<String>(), state.notHandled)
    }

    /** Ten requests, of [toHandle] in all. */
    private fun tenOf(toHandle: Int): CallbackRequests {
        val ten = List(10) { sampleCallbackRequests[0].copy(id = "n$it", firstName = "Inès $it") }
        return CallbackRequests(ten, someHandled = false, toHandleCount = toHandle)
    }

    private fun scrollToEnd() = compose.onNode(hasScrollAction()).performScrollToIndex(10)

    @Test
    fun `counts every request, and loads the next ones near the end of the list, under a spinner`() {
        show(CallbackRequestsUiState(tenOf(23)))
        compose.onNodeWithText("23").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, nextLoads) }

        scrollToEnd()

        compose.onNodeWithContentDescription("Chargement des demandes suivantes").assertIsDisplayed()
        compose.runOnIdle { assertTrue(nextLoads > 0) }
    }

    @Test
    fun `tells under the requests that the next ones could not be loaded, and tries again only when asked`() {
        show(CallbackRequestsUiState(tenOf(23), nextError = ApiError.Network))

        scrollToEnd()
        compose
            .onNodeWithText("Les demandes suivantes n'ont pas pu être chargées. Le serveur ne répond pas.")
            .assertIsDisplayed()
        compose.onNodeWithText("FAURE Inès 9").assertExists()
        compose.runOnIdle { assertEquals(0, nextLoads) }
        compose.onNodeWithText("Réessayer").performScrollTo().performClick()

        compose.runOnIdle { assertEquals(1, nextLoads) }
    }

    @Test
    fun `just ends once all the requests are loaded`() {
        show(CallbackRequestsUiState(tenOf(10)))

        compose.onNode(hasScrollAction()).performScrollToIndex(9)

        compose.onNodeWithText("FAURE Inès 9").assertIsDisplayed()
        compose.onNodeWithContentDescription("Chargement des demandes suivantes").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, nextLoads) }
    }

    @Test
    fun `loads the next requests once all those loaded are handled, without saying that none is left`() {
        show(CallbackRequestsUiState(CallbackRequests(emptyList(), someHandled = true, toHandleCount = 4)))

        compose.onNodeWithText("Aucune demande de rappel à traiter.").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, nextLoads) }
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
