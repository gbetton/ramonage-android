package com.gbetton.ramonage.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.phone.RequestKind
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.feature.update.UpdateProblem
import com.gbetton.ramonage.feature.update.UpdateUiState
import com.gbetton.ramonage.feature.update.updateState
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var updates = 0

    private val chosen = mutableListOf<AppTheme>()
    private val opened = mutableListOf<RequestKind>()

    private fun show(update: UpdateUiState, theme: AppTheme = AppTheme.DARK) = compose.setContent {
        RamonageTheme {
            SettingsContent(
                admin = SignedInAdmin("admin@example.com", "Alex Bernard"),
                update = update,
                choices =
                SettingsChoices(
                    ThemeChoice(theme) { chosen += it },
                    NotificationsChoice(setOf(RequestKind.APPOINTMENT)) { opened += it },
                ),
                onUpdate = { updates++ },
                onSignOut = {},
            )
        }
    }

    private fun showsText(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun hidesText(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    @Test
    fun `shows the version alone when there is no newer one`() {
        show(updateState())

        showsText("0.1.0.57")
        hidesText("Mettre à jour")
    }

    @Test
    fun `offers the newer version beside the one installed`() {
        show(updateState(available = "0.1.0.60"))

        showsText("0.1.0.57")
        showsText("Disponible : 0.1.0.60")
        compose.onNodeWithText("Mettre à jour").performClick()

        assertEquals(1, updates)
    }

    @Test
    fun `shows the progress of the download in place of the button`() {
        show(updateState(available = "0.1.0.60", progress = 45))

        showsText("Téléchargement… 45 %")
        hidesText("Mettre à jour")
    }

    @Test
    fun `tells a failed download, and offers it again`() {
        show(updateState(available = "0.1.0.60", problem = UpdateProblem.DOWNLOAD))

        showsText("Le téléchargement n'a pas abouti. Vérifiez la connexion, puis réessayez.")
        showsText("Mettre à jour")
    }

    @Test
    fun `tells a failed installation`() {
        show(updateState(available = "0.1.0.60", problem = UpdateProblem.INSTALL))

        showsText("L'installation n'a pas abouti. Réessayez.")
    }

    @Test
    fun `tells which requests are notified, and opens the settings of Android`() {
        show(updateState())

        compose.onNodeWithText("Demandes de rendez-vous").assertTextContains("Activées")
        compose.onNodeWithText("Demandes de rappel").assertTextContains("Désactivées").performClick()

        assertEquals(listOf(RequestKind.CALLBACK), opened)
    }

    @Test
    fun `turns the dark theme off`() {
        show(updateState())

        compose.onNodeWithText("Thème sombre").performScrollTo().assertIsOn().performClick()

        assertEquals(listOf(AppTheme.LIGHT), chosen)
    }

    @Test
    fun `turns the dark theme on again`() {
        show(updateState(), theme = AppTheme.LIGHT)

        compose.onNodeWithText("Thème sombre").performScrollTo().assertIsOff().performClick()

        assertEquals(listOf(AppTheme.DARK), chosen)
    }
}
