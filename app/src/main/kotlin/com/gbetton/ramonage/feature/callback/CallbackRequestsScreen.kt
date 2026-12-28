package com.gbetton.ramonage.feature.callback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.CountBadge
import com.gbetton.ramonage.feature.customers.FirstLoad
import com.gbetton.ramonage.feature.customers.RefreshableList
import com.gbetton.ramonage.feature.customers.ServerUnreachableAlert
import com.gbetton.ramonage.feature.customers.greyCards
import kotlinx.coroutines.launch

/**
 * The visitors to call back, those who have waited the longest first, as on the web: a card each, whose number and
 * button open the dialer, and whose check marks it as handled, as swiping it to the left does. Pulled down, the list
 * is loaded again.
 *
 * @param onHandled marks the request of this id as handled.
 * @param onNotHandledTold the user has been told that requests could not be marked as handled.
 * @param messages the messages shown at the bottom of the list, such as a call no app can make.
 */
@Composable
fun CallbackRequestsContent(
    state: CallbackRequestsUiState,
    onRefresh: () -> Unit,
    onHandled: (id: String) -> Unit,
    onNotHandledTold: () -> Unit,
    messages: SnackbarHostState,
) {
    val requests = state.requests
    NotHandledMessage(state.notHandled, onNotHandledTold, messages)
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            // As high as the top of the customers, which has a button.
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.callback_requests_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            requests?.toHandle?.size?.takeIf { it > 0 }?.let { CountBadge(it.toString()) }
        }
        if (requests == null && (state.loading || state.error == null)) {
            FirstLoad(stringResource(R.string.callback_requests_loading), Modifier.weight(1f))
        } else {
            RefreshableList(
                firstLoad = false,
                refreshing = state.loading,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f),
            ) {
                state.error?.let { failure(it, nothingShown = requests == null, onRefresh) }
                requests?.let { requests(it, state, onHandled, messages) }
            }
        }
        SnackbarHost(messages, Modifier.fillMaxWidth())
    }
}

/** Says that the requests [ids] could not be marked as handled, once. */
@Composable
private fun NotHandledMessage(ids: Set<String>, onTold: () -> Unit, messages: SnackbarHostState) {
    // Shown from a scope that outlives the effect, which ends as soon as the failure is told.
    val scope = rememberCoroutineScope()
    val text = stringResource(R.string.callback_request_not_handled)
    LaunchedEffect(ids) {
        if (ids.isNotEmpty()) {
            scope.launch { messages.showSnackbar(text) }
            onTold()
        }
    }
}

/** The cards of the requests to handle, or that there is none. */
private fun LazyListScope.requests(
    requests: CallbackRequests,
    state: CallbackRequestsUiState,
    onHandled: (id: String) -> Unit,
    messages: SnackbarHostState,
) {
    if (requests.toHandle.isEmpty()) {
        item {
            Text(
                text =
                stringResource(
                    if (requests.someHandled) {
                        R.string.callback_requests_all_handled
                    } else {
                        R.string.callback_requests_empty
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = RamonageTheme.colors.secondary,
            )
        }
    }
    items(requests.toHandle, key = { it.id }) { request ->
        RequestCard(
            request = request,
            handling = request.id in state.handling,
            failed = request.id in state.notHandled,
            onHandled = { onHandled(request.id) },
            messages = messages,
        )
    }
}

/** Why the requests could not be loaded, above those loaded before if any. */
private fun LazyListScope.failure(error: ApiError, nothingShown: Boolean, onRetry: () -> Unit) {
    if (nothingShown && error == ApiError.Network) {
        item { ServerUnreachableAlert(onRetry) }
        greyCards()
    } else {
        item { RequestsErrorAlert(error, onRetry) }
    }
}

/** Why the requests could not be loaded, with a button to try again. */
@Composable
private fun RequestsErrorAlert(error: ApiError, onRetry: () -> Unit) {
    val text =
        when (error) {
            ApiError.Network -> stringResource(R.string.callback_requests_error_network)
            ApiError.InvalidResponse -> stringResource(R.string.callback_requests_error_invalid_response)
            is ApiError.Http -> stringResource(R.string.callback_requests_error_http, error.code)
        }
    AlertCard(
        title = stringResource(R.string.customers_error_title),
        text = text,
        action = stringResource(R.string.retry) to onRetry,
    )
}
