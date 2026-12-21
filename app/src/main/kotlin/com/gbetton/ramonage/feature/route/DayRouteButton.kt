package com.gbetton.ramonage.feature.route

import android.content.Intent
import android.content.res.Resources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.dayText
import com.gbetton.ramonage.feature.customers.tryStart
import java.time.LocalDate

/**
 * The button of the agenda's header that opens the route of the day [date] in Google Maps: round, with an orange
 * outline; a small progress indicator while the route is asked.
 */
@Composable
fun DayRouteButton(date: LocalDate, state: DayRouteUiState, onOpen: (LocalDate) -> Unit) {
    OutlinedIconButton(
        onClick = { onOpen(date) },
        modifier = Modifier.size(40.dp),
        border = BorderStroke(1.dp, RamonageTheme.colors.accent),
    ) {
        if (state.loading == date) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = RamonageTheme.colors.accentText,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_route),
                contentDescription = stringResource(R.string.day_route_open, dayText(date)),
                tint = RamonageTheme.colors.accentText,
            )
        }
    }
}

/**
 * Opens the link of [state] once it is known, and tells in a dialog why the route did not open.
 *
 * @param onOpened told whether an app opened the link.
 */
@Composable
fun DayRouteEffects(state: DayRouteUiState, onOpened: (Boolean) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(state.link) {
        state.link?.let { onOpened(context.tryStart(Intent(Intent.ACTION_VIEW, it.toUri()))) }
    }
    val text = LocalResources.current.refusalText(state)
    if (text != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.day_route_title)) },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

/** Why the route did not open; null when nothing went wrong, or when the session has ended, told elsewhere. */
internal fun Resources.refusalText(state: DayRouteUiState): String? =
    state.problem?.let { problemText(it) } ?: state.error?.takeUnless { state.sessionExpired }?.let { errorText(it) }

private fun Resources.problemText(problem: RouteProblem): String = when (problem) {
    RouteProblem.NO_APPOINTMENT -> getString(R.string.day_route_no_appointment)
    RouteProblem.NO_DEPARTURE -> getString(R.string.day_route_no_departure)
    RouteProblem.MISSING_ADDRESS -> getString(R.string.day_route_missing_address)
    RouteProblem.TOO_MANY_STOPS -> getString(R.string.day_route_too_many, MAX_STOPS)
    RouteProblem.NO_APP -> getString(R.string.day_route_no_app)
}

private fun Resources.errorText(error: ApiError): String = when (error) {
    ApiError.Network -> getString(R.string.day_route_error_network)
    ApiError.InvalidResponse -> getString(R.string.day_route_error_invalid_response)
    is ApiError.Http -> getString(R.string.day_route_error_http, error.code)
}
