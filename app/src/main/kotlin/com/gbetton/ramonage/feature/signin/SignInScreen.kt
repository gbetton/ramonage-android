package com.gbetton.ramonage.feature.signin

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberDark
import com.gbetton.ramonage.core.ui.theme.EmberLight
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.core.ui.theme.Stone300
import com.gbetton.ramonage.core.ui.theme.Stone400
import com.gbetton.ramonage.core.ui.theme.SuccessOnDark
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun SignInScreen(viewModel: SignInViewModel = viewModel(factory = SignInViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    // Google's account picker belongs to this screen: a rotation cancels the request with it.
    val scope = rememberCoroutineScope()
    // A second tap before the picker shows would ask Google twice.
    val request = remember { mutableStateOf<Job?>(null) }
    SignInContent(
        state = state,
        onSignIn = {
            if (activity != null && request.value?.isActive != true) {
                request.value = scope.launch { viewModel.onGoogleIdToken(viewModel.requestGoogleIdToken(activity)) }
            }
        },
        onSignOut = viewModel::signOut,
    )
}

/** The sign-in screen of ramonage-web, with Google's own "Sign in with Google" button. */
@Composable
fun SignInContent(state: SignInUiState, onSignIn: () -> Unit, onSignOut: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier =
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
        ) {
            Brand(state.instance)
            Card(state.session, onSignIn, onSignOut)
            Text(
                text = stringResource(R.string.sign_in_footer),
                style = MaterialTheme.typography.bodySmall,
                color = Stone400,
            )
        }
    }
}

@Composable
private fun Brand(instance: Instance?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Image(
            painter = painterResource(R.drawable.ic_logo),
            // Decorative: the app name is just below.
            contentDescription = null,
            modifier = Modifier.size(40.dp),
        )
        Text(text = stringResource(R.string.app_title), style = MaterialTheme.typography.headlineMedium)
        instance?.let { InstanceBadge(it) }
    }
}

@Composable
private fun InstanceBadge(instance: Instance) {
    // The test instance stands out, so that nobody mistakes it for production.
    val (label, border, color) =
        when (instance) {
            Instance.TEST -> Triple(R.string.instance_test, EmberDark, EmberLight)
            Instance.PRODUCTION -> Triple(R.string.instance_production, MaterialTheme.colorScheme.outline, Stone300)
        }
    Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.dp, border)) {
        Text(
            text = stringResource(label).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun Card(session: SessionState, onSignIn: () -> Unit, onSignOut: () -> Unit) {
    Surface(
        modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(text = stringResource(R.string.sign_in_title), style = MaterialTheme.typography.titleLarge)
            when (session) {
                SessionState.Checking -> Progress(stringResource(R.string.sign_in_checking))
                SessionState.SigningIn -> Progress(stringResource(R.string.sign_in_signing_in))
                is SessionState.SignedOut -> SignedOut(session.error, onSignIn)
                is SessionState.SignedIn -> SignedIn(session.admin, onSignOut)
            }
        }
    }
}

@Composable
private fun Progress(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = Stone300)
    }
}

@Composable
private fun SignedOut(error: SignInError?, onSignIn: () -> Unit) {
    Text(text = stringResource(R.string.sign_in_intro), style = MaterialTheme.typography.bodyLarge, color = Stone300)
    GoogleSignInButton(onSignIn)
    error?.let { SignInErrorAlert(it) }
}

@Composable
private fun SignedIn(admin: SignedInAdmin, onSignOut: () -> Unit) {
    Column(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(modifier = Modifier.size(10.dp), shape = CircleShape, color = SuccessOnDark) {}
            Text(
                text = stringResource(R.string.signed_in),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = SuccessOnDark,
            )
        }
        Column(modifier = Modifier.padding(start = 22.dp)) {
            admin.name?.let { Text(text = it, style = MaterialTheme.typography.bodyLarge) }
            Text(text = admin.email, style = MaterialTheme.typography.bodyLarge, color = Stone300)
            TextButton(onClick = onSignOut, contentPadding = PaddingValues(0.dp)) {
                Text(
                    text = stringResource(R.string.sign_out),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Preview
@Composable
private fun SignedOutPreview() {
    RamonageTheme {
        SignInContent(
            state =
            SignInUiState(
                instance = Instance.TEST,
                session = SessionState.SignedOut(SignInError.AccessDenied("autre@example.com")),
            ),
            onSignIn = {},
            onSignOut = {},
        )
    }
}

@Preview
@Composable
private fun SignedInPreview() {
    RamonageTheme {
        SignInContent(
            state =
            SignInUiState(
                instance = Instance.TEST,
                session = SessionState.SignedIn(SignedInAdmin("admin@example.com", "Alex Bernard")),
            ),
            onSignIn = {},
            onSignOut = {},
        )
    }
}
