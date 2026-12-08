package com.gbetton.ramonage.feature.status

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.core.ui.theme.SuccessOnDark

@Composable
fun StatusScreen(viewModel: StatusViewModel = viewModel(factory = StatusViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatusContent(state = state, onRetry = viewModel::retry)
}

/** The state of the back end, in the dark style of the sign-in screen of ramonage-web. */
@Composable
fun StatusContent(state: StatusUiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.widthIn(max = 400.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    // Decorative: the app name is just below.
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    text = stringResource(R.string.app_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.size(32.dp))
                StatusCard(state = state, onRetry = onRetry)
            }
        }
    }
}

@Composable
private fun StatusCard(state: StatusUiState, onRetry: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.status_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            when (state) {
                StatusUiState.Loading -> Loading()
                is StatusUiState.Reachable -> Reachable(state.version)
                is StatusUiState.Unreachable -> Unreachable(state.error, onRetry)
            }
        }
    }
}

@Composable
private fun Loading() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text = stringResource(R.string.status_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Reachable(version: String) {
    StatusLine(text = stringResource(R.string.status_reachable), color = SuccessOnDark)
    Text(
        text = stringResource(R.string.status_version, version),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 22.dp),
    )
}

@Composable
private fun Unreachable(error: ApiError, onRetry: () -> Unit) {
    StatusLine(text = stringResource(R.string.status_unreachable), color = MaterialTheme.colorScheme.error)
    Text(text = errorMessage(error), color = MaterialTheme.colorScheme.error)
    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
        Text(text = stringResource(R.string.status_retry), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StatusLine(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(modifier = Modifier.size(10.dp), shape = CircleShape, color = color) {}
        Text(text = text, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun errorMessage(error: ApiError): String = when (error) {
    ApiError.Network -> stringResource(R.string.status_error_network)
    is ApiError.Http -> stringResource(R.string.status_error_http, error.code)
    ApiError.InvalidResponse -> stringResource(R.string.status_error_invalid_response)
}

@Preview
@Composable
private fun ReachablePreview() {
    RamonageTheme { StatusContent(state = StatusUiState.Reachable("0.1.0"), onRetry = {}) }
}

@Preview
@Composable
private fun UnreachablePreview() {
    RamonageTheme { StatusContent(state = StatusUiState.Unreachable(ApiError.Network), onRetry = {}) }
}
