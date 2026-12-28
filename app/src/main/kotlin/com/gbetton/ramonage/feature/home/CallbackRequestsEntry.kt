package com.gbetton.ramonage.feature.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbetton.ramonage.feature.callback.CallbackRequestsContent
import com.gbetton.ramonage.feature.callback.CallbackRequestsViewModel

/** The callback requests, loaded again each time they show, also when the app comes back to the foreground on them. */
@Composable
internal fun CallbackRequestsEntry(requests: CallbackRequestsViewModel, messages: SnackbarHostState) {
    val state by requests.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(requests) {
        requests.refresh()
        onStopOrDispose {}
    }
    CallbackRequestsContent(
        state = state,
        onRefresh = requests::refresh,
        onHandled = requests::markHandled,
        onNotHandledTold = requests::notHandledTold,
        messages = messages,
    )
}

/** Their tab, with the number of requests to handle. */
@Composable
internal fun CallbackRequestsViewModel.tab(): CallbackRequestsTab {
    val state by uiState.collectAsStateWithLifecycle()
    return CallbackRequestsTab(state.toHandleCount) { messages -> CallbackRequestsEntry(this, messages) }
}

/** Whether the back end told them that the session is no longer known. */
@Composable
internal fun CallbackRequestsViewModel.sessionExpired(): Boolean {
    val state by uiState.collectAsStateWithLifecycle()
    return state.sessionExpired
}
