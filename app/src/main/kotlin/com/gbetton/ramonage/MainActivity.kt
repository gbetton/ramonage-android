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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.CustomersViewModel
import com.gbetton.ramonage.feature.home.HomeScreen
import com.gbetton.ramonage.feature.signin.SessionState
import com.gbetton.ramonage.feature.signin.SignInScreen
import com.gbetton.ramonage.feature.signin.SignInViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light icons on the soot background, whatever the theme of the device.
        val transparent = Color.Transparent.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(transparent),
            navigationBarStyle = SystemBarStyle.dark(transparent),
        )
        setContent {
            RamonageTheme {
                RamonageApp()
            }
        }
    }
}

/** The sign-in, then the app once signed in. */
@Composable
fun RamonageApp(
    signIn: SignInViewModel = viewModel(factory = SignInViewModel.Factory),
    customers: CustomersViewModel = viewModel(factory = CustomersViewModel.Factory),
) {
    val state by signIn.uiState.collectAsStateWithLifecycle()
    when (val session = state.session) {
        is SessionState.SignedIn ->
            HomeScreen(
                admin = session.admin,
                customers = customers,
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
        SessionState.Checking -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}

        else -> SignInScreen(signIn)
    }
}
