package com.gbetton.ramonage.feature.signin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SignInScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var signIns = 0
    private var signOuts = 0

    private fun show(session: SessionState, instance: Instance? = Instance.TEST) {
        compose.setContent {
            RamonageTheme {
                SignInContent(
                    state = SignInUiState(instance, session),
                    onSignIn = { signIns++ },
                    onSignOut = { signOuts++ },
                )
            }
        }
    }

    private fun showsText(text: String, substring: Boolean = false) {
        // The screen scrolls: on a small screen, the alert is below the fold.
        compose.onNodeWithText(text, substring = substring).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `offers the Google sign-in, as on the web`() {
        show(SessionState.SignedOut())

        showsText("Ramonage Gestion")
        showsText("INSTANCE TEST")
        showsText("Bienvenue")
        showsText("Connectez-vous avec le compte Google d'un administrateur.")
        showsText("Accès réservé aux administrateurs du service.")
        compose.onNodeWithText("Se connecter avec Google").performClick()
        assertEquals(1, signIns)
    }

    @Test
    fun `shows the production instance`() {
        show(SessionState.SignedOut(), Instance.PRODUCTION)

        showsText("INSTANCE PRODUCTION")
    }

    @Test
    fun `waits while the session is checked, then while signing in`() {
        show(SessionState.Checking)
        showsText("Vérification de la session…")
    }

    @Test
    fun `waits while signing in`() {
        show(SessionState.SigningIn)
        showsText("Connexion en cours…")
    }

    @Test
    fun `shows the administrator signed in, and signs out`() {
        show(SessionState.SignedIn(SignedInAdmin("admin@example.com", "Alex Bernard")))

        showsText("Connecté")
        showsText("Alex Bernard")
        showsText("admin@example.com")
        compose.onNodeWithText("Se déconnecter").performClick()
        assertEquals(1, signOuts)
    }

    @Test
    fun `names the refused account`() {
        show(SessionState.SignedOut(SignInError.AccessDenied("autre@example.com")))

        showsText("Accès refusé")
        showsText("Le compte autre@example.com n'est pas administrateur de cette instance.")
    }

    @Test
    fun `refuses an account without address`() {
        show(SessionState.SignedOut(SignInError.AccessDenied(null)))

        showsText("Ce compte n'est pas administrateur de cette instance.")
    }

    @Test
    fun `explains a Google failure`() {
        show(SessionState.SignedOut(SignInError.GoogleFailed))

        showsText("Connexion impossible")
        showsText("La connexion avec Google n'a pas abouti. Réessayez.")
    }

    @Test
    fun `explains a device without Google account`() {
        show(SessionState.SignedOut(SignInError.NoGoogleAccount))

        showsText("Aucun compte Google n'est enregistré sur cet appareil", substring = true)
    }

    @Test
    fun `explains a build without OAuth client`() {
        show(SessionState.SignedOut(SignInError.NotConfigured))

        showsText("n'est pas configurée pour la connexion Google", substring = true)
    }

    @Test
    fun `explains each server failure`() {
        show(SessionState.SignedOut(SignInError.Server(ApiError.Network)))
        showsText("Le serveur ne répond pas", substring = true)
    }

    @Test
    fun `explains that Google cannot be reached by the back end`() {
        show(SessionState.SignedOut(SignInError.Server(ApiError.Http(503))))
        showsText("Le serveur n'a pas pu joindre Google pour vérifier la connexion. Réessayez.")
    }

    @Test
    fun `gives the status code of another HTTP error`() {
        show(SessionState.SignedOut(SignInError.Server(ApiError.Http(500))))
        showsText("Le serveur a répondu par une erreur (code 500).")
    }

    @Test
    fun `explains an invalid response`() {
        show(SessionState.SignedOut(SignInError.Server(ApiError.InvalidResponse)))
        showsText("La réponse du serveur est illisible.")
    }
}
