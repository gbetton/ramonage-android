package com.gbetton.ramonage.feature.callback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.gbetton.ramonage.feature.customers.NextPageSpinner
import com.gbetton.ramonage.feature.customers.RefreshableList
import com.gbetton.ramonage.feature.customers.ServerUnreachableAlert
import com.gbetton.ramonage.feature.customers.greyCards
import kotlinx.coroutines.launch

/**
 * The visitors to call back, those who have waited the longest first, as on the web: a card each, whose number and
 * button open the dialer, and whose check marks it as handled, as swiping it to the left does. The next
 * ones load as the list scrolls, as the customers do. Pulled down, the list is loaded again.
 *
 * @param messages the messages shown at the bottom of the list, such as a call no app can make.
 */
@Composable
fun CallbackRequestsContent(
    state: CallbackRequestsUiState,
    callbacks: CallbackRequestsCallbacks,
    messages: SnackbarHostState,
) {
    val requests = state.requests
    NotHandledMessage(state.notHandled, callbacks::notHandledTold, messages)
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
            requests?.toHandleCount?.takeIf { it > 0 }?.let { CountBadge(it.toString()) }
        }
        if (requests == null && (state.loading || state.error == null)) {
            FirstLoad(stringResource(R.string.callback_requests_loading), Modifier.weight(1f))
        } else {
            RefreshableList(
                firstLoad = false,
                refreshing = state.loading,
                onRefresh = callbacks::refresh,
                modifier = Modifier.weight(1f),
            ) {
                state.error?.let { failure(it, nothingShown = requests == null, callbacks::refresh) }
                requests?.let { requests(it, state, callbacks, messages) }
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
    callbacks: CallbackRequestsCallbacks,
    messages: SnackbarHostState,
) {
    if (requests.toHandleCount == 0) {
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
    itemsIndexed(requests.toHandle, key = { _, request -> request.id }) { index, request ->
        if (index >= requests.toHandle.size - PREFETCH) LoadNextWhenShown(state, callbacks)
        RequestCard(
            request = request,
            handling = request.id in state.handling,
            failed = request.id in state.notHandled,
            onHandled = { callbacks.markHandled(request.id) },
            messages = messages,
        )
    }
    if (requests.hasMore) {
        item(key = "next") {
            LoadNextWhenShown(state, callbacks)
            when (val error = state.nextError) {
                null -> NextPageSpinner(stringResource(R.string.callback_requests_loading_more))
                else -> RequestsErrorAlert(error, callbacks::loadNext, next = true)
            }
        }
    }
}

/** Loads the next requests when an item near the end of the list shows, as soon as they can be. */
@Composable
private fun LoadNextWhenShown(state: CallbackRequestsUiState, callbacks: CallbackRequestsCallbacks) =
    LaunchedEffect(state.canLoadNext, state.requests?.toHandle?.size) { if (state.canLoadNext) callbacks.loadNext() }

/** Why the requests could not be loaded, above those loaded before if any. */
private fun LazyListScope.failure(error: ApiError, nothingShown: Boolean, onRetry: () -> Unit) {
    if (nothingShown && error == ApiError.Network) {
        item { ServerUnreachableAlert(onRetry) }
        greyCards()
    } else {
        item { RequestsErrorAlert(error, onRetry) }
    }
}

/** Why the requests, or the [next] ones, could not be loaded, with a button to try again. */
@Composable
private fun RequestsErrorAlert(error: ApiError, onRetry: () -> Unit, next: Boolean = false) {
    val text =
        when (error) {
            ApiError.Network ->
                stringResource(
                    if (next) {
                        R.string.callback_requests_more_error_network
                    } else {
                        R.string.callback_requests_error_network
                    },
                )

            ApiError.InvalidResponse ->
                stringResource(
                    if (next) {
                        R.string.callback_requests_more_error_invalid_response
                    } else {
                        R.string.callback_requests_error_invalid_response
                    },
                )

            is ApiError.Http ->
                stringResource(
                    if (next) R.string.callback_requests_more_error_http else R.string.callback_requests_error_http,
                    error.code,
                )
        }
    AlertCard(
        title = stringResource(R.string.customers_error_title),
        text = text,
        action = stringResource(R.string.retry) to onRetry,
    )
}

/** The next requests are asked for when the list is this many requests from its end, as for the customers. */
private const val PREFETCH = 3
