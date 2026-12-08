package com.gbetton.ramonage.feature.status

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatusScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows that the back end is being asked`() {
        show(StatusUiState.Loading)

        compose.onNodeWithText("Ramonage Gestion").assertIsDisplayed()
        compose.onNodeWithText("Connexion au serveur…").assertIsDisplayed()
    }

    @Test
    fun `shows the version of a reachable back end`() {
        show(StatusUiState.Reachable("1.2.3"))

        compose.onNodeWithText("Joignable").assertIsDisplayed()
        compose.onNodeWithText("Version 1.2.3").assertIsDisplayed()
    }

    @Test
    fun `explains each error`() {
        show(StatusUiState.Unreachable(ApiError.Network))
        compose.onNodeWithText("Injoignable").assertIsDisplayed()
        compose.onNodeWithText("Le serveur ne répond pas", substring = true).assertIsDisplayed()
    }

    @Test
    fun `gives the status code of an HTTP error`() {
        show(StatusUiState.Unreachable(ApiError.Http(503)))

        compose.onNodeWithText("Le serveur a répondu par une erreur (code 503).").assertIsDisplayed()
    }

    @Test
    fun `explains an invalid response`() {
        show(StatusUiState.Unreachable(ApiError.InvalidResponse))

        compose.onNodeWithText("La réponse du serveur est illisible.").assertIsDisplayed()
    }

    @Test
    fun `retries on request`() {
        var retries = 0
        show(StatusUiState.Unreachable(ApiError.Network)) { retries++ }

        compose.onNodeWithText("Réessayer").performClick()

        assertEquals(1, retries)
    }

    private fun show(state: StatusUiState, onRetry: () -> Unit = {}) {
        compose.setContent { RamonageTheme { StatusContent(state = state, onRetry = onRetry) } }
    }
}
