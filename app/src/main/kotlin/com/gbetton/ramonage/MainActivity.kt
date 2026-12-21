package com.gbetton.ramonage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.CustomersViewModel
import com.gbetton.ramonage.feature.home.HomeScreen
import com.gbetton.ramonage.feature.settings.ThemeChoice
import com.gbetton.ramonage.feature.settings.ThemeViewModel
import com.gbetton.ramonage.feature.signin.SessionState
import com.gbetton.ramonage.feature.signin.SignInScreen
import com.gbetton.ramonage.feature.signin.SignInViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showSystemBars(AppTheme.DARK)
        setContent { RamonageApp(onTheme = ::showSystemBars) }
    }

    /** The icons of the system bars, light on the dark theme and dark on the light one, whatever the device's own. */
    private fun showSystemBars(theme: AppTheme) {
        val transparent = Color.Transparent.toArgb()
        val style =
            when (theme) {
                AppTheme.DARK -> SystemBarStyle.dark(transparent)
                AppTheme.LIGHT -> SystemBarStyle.light(transparent, transparent)
            }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}

/**
 * The sign-in, always dark, then the app once signed in, in the theme of the administrator.
 *
 * @param onTheme told the theme shown, for what is drawn outside the app.
 */
@Composable
fun RamonageApp(
    onTheme: (AppTheme) -> Unit,
    signIn: SignInViewModel = viewModel(factory = SignInViewModel.Factory),
    customers: CustomersViewModel = viewModel(factory = CustomersViewModel.Factory),
    themes: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory),
) {
    val state by signIn.uiState.collectAsStateWithLifecycle()
    val adminTheme by themes.uiState.collectAsStateWithLifecycle()
    val session = state.session
    val email = (session as? SessionState.SignedIn)?.admin?.email
    LaunchedEffect(email) { email?.let(themes::open) }
    // Null when signed out, and for a moment once signed in, while the theme is read.
    val chosen = adminTheme?.takeIf { it.email == email }?.theme
    val theme = chosen ?: AppTheme.DARK
    LaunchedEffect(theme) { onTheme(theme) }
    RamonageTheme(theme) {
        when {
            session is SessionState.SignedIn && chosen != null ->
                HomeScreen(
                    admin = session.admin,
                    customers = customers,
                    theme = ThemeChoice(chosen, themes::choose),
                    onSignOut = {
                        customers.clear()
                        signIn.signOut()
                    },
                    onSessionExpired = {
                        customers.clear()
                        signIn.onSessionExpired()
                    },
                )

            // For a moment: neither the sign-in nor the customers yet.
            session is SessionState.SignedIn || session == SessionState.Checking ->
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}

            else -> SignInScreen(signIn)
        }
    }
}
