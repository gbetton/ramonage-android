package com.gbetton.ramonage.feature.request

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.feature.customers.FirstLoad
import com.gbetton.ramonage.feature.customers.ListTitle
import com.gbetton.ramonage.feature.customers.RefreshableList
import com.gbetton.ramonage.feature.customers.loadFailure

/**
 * The appointments that customers ask for, those who have waited the longest first, as on the web: a card each. Pulled
 * down, the list is loaded again.
 *
 * @param messages the messages shown at the bottom of the list, such as a call no app can make.
 */
@Composable
fun AppointmentRequestsContent(
    state: AppointmentRequestsUiState,
    actions: AppointmentRequestsActions,
    messages: SnackbarHostState,
) {
    val requests = state.requests
    val list = rememberLazyListState()
    // The request answered may be far below what came of the answer.
    LaunchedEffect(state.outcome) { if (state.outcome != null) list.scrollToItem(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        ListTitle(stringResource(R.string.appointment_requests_title), count = requests?.size)
        if (requests == null && (state.loading || state.error == null)) {
            FirstLoad(stringResource(R.string.appointment_requests_loading), Modifier.weight(1f))
        } else {
            RefreshableList(
                refreshing = state.loading,
                onRefresh = actions.onRefresh,
                modifier = Modifier.weight(1f),
                list = list,
            ) {
                state.outcome?.let { item { AnswerNotice(it, onShowAppointment = actions.onShowAppointment) } }
                state.error?.let { error ->
                    loadFailure(error, nothingShown = requests == null, actions.onRefresh) {
                        AppointmentRequestsErrorAlert(error, actions.onRefresh)
                    }
                }
                requests?.let { requests(it, state, actions, messages) }
            }
        }
        SnackbarHost(messages, Modifier.fillMaxWidth())
    }
}

/**
 * What the list of requests asks of the app: load it again, choose a slot of the request of an id, by its place from
 * 0, show the day of the slot chosen in the request of an id, accept that slot, refuse the request, show the
 * appointment made.
 */
class AppointmentRequestsActions(
    val onRefresh: () -> Unit,
    val onChoose: (id: String, slot: Int) -> Unit,
    val onShowDay: (id: String) -> Unit,
    val onAccept: (id: String) -> Unit,
    val onRefuse: (id: String) -> Unit,
    val onShowAppointment: (AppointmentStart) -> Unit,
)

/** The cards of the [requests], or that there is none. */
private fun LazyListScope.requests(
    requests: List<AppointmentRequest>,
    state: AppointmentRequestsUiState,
    actions: AppointmentRequestsActions,
    messages: SnackbarHostState,
) {
    if (requests.isEmpty()) {
        item {
            Text(
                text = stringResource(R.string.appointment_requests_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = RamonageTheme.colors.secondary,
            )
        }
    }
    items(requests, key = { it.id }) { request ->
        AppointmentRequestCard(request, state, actions, messages)
    }
}

/** Why the requests could not be loaded, with a button to try again. */
@Composable
internal fun AppointmentRequestsErrorAlert(error: ApiError, onRetry: () -> Unit) = AlertCard(
    title = stringResource(R.string.customers_error_title),
    text =
    when (error) {
        ApiError.Network -> stringResource(R.string.appointment_requests_error_network)
        ApiError.InvalidResponse -> stringResource(R.string.appointment_requests_error_invalid_response)
        is ApiError.Http -> stringResource(R.string.appointment_requests_error_http, error.code)
    },
    action = stringResource(R.string.retry) to onRetry,
)
