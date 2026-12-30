package com.gbetton.ramonage

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.feature.customers.CustomersUiState
import com.gbetton.ramonage.feature.customers.CustomersViewModel
import com.gbetton.ramonage.feature.settings.AdminTheme
import com.gbetton.ramonage.feature.settings.ThemeViewModel
import com.gbetton.ramonage.feature.signin.SessionState
import com.gbetton.ramonage.feature.signin.SignInUiState
import com.gbetton.ramonage.feature.signin.SignInViewModel
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.testing.MainLooperFlush
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The theme of the app, by administrator. */
@RunWith(AndroidJUnit4::class)
class RamonageAppTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val session = MutableStateFlow(SignInUiState(session = SessionState.SignedOut()))
    private val theme = MutableStateFlow<AdminTheme?>(null)
    private val signIn = mockk<SignInViewModel>(relaxed = true) { every { uiState } returns session }
    private val customers =
        mockk<CustomersViewModel>(relaxed = true) {
            every { uiState } returns MutableStateFlow(CustomersUiState())
            every { pages } returns emptyFlow()
        }
    private val themes =
        mockk<ThemeViewModel>(relaxed = true) {
            every { uiState } returns theme
            every { choose(any()) } answers { theme.value = AdminTheme(ALEX, firstArg()) }
        }
    private val shown = mutableListOf<AppTheme>()

    private fun show() = compose.setContent { RamonageApp(shown::add, signIn, customers, themes) }

    private fun signedIn(email: String) {
        session.value = SignInUiState(session = SessionState.SignedIn(SignedInAdmin(email, null)))
        compose.waitForIdle()
    }

    @Test
    fun `shows the app in the theme of the administrator, and the sign-in in the dark one`() {
        show()
        compose.onNodeWithText("Bienvenue").assertExists()

        signedIn(ALEX)
        verify { themes.open(ALEX) }
        // Neither screen while the theme is read.
        compose.onNodeWithText("Bienvenue").assertDoesNotExist()
        compose.onNodeWithText("Réglages").assertDoesNotExist()

        theme.value = AdminTheme(ALEX, AppTheme.LIGHT)
        compose.onNodeWithText("Réglages").assertExists()
        session.value = SignInUiState(session = SessionState.SignedOut())
        compose.onNodeWithText("Bienvenue").assertExists()

        assertEquals(listOf(AppTheme.DARK, AppTheme.LIGHT, AppTheme.DARK), shown)
    }

    @Test
    fun `never shows an administrator the theme of another one`() {
        theme.value = AdminTheme("charlie@example.com", AppTheme.LIGHT)
        show()

        signedIn(ALEX)

        compose.onNodeWithText("Réglages").assertDoesNotExist()
        assertEquals(listOf(AppTheme.DARK), shown)
    }

    @Test
    fun `changes the theme from the settings`() {
        theme.value = AdminTheme(ALEX, AppTheme.DARK)
        show()
        signedIn(ALEX)
        compose.onNodeWithText("Réglages").performClick()

        compose.onNodeWithText("Thème sombre").performScrollTo().assertIsOn().performClick()

        compose.onNodeWithText("Thème sombre").performScrollTo().assertIsOff()
        assertEquals(listOf(AppTheme.DARK, AppTheme.LIGHT), shown)
    }

    private companion object {
        const val ALEX = "alex@example.com"
    }
}
