package com.gbetton.ramonage.feature.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbetton.ramonage.feature.callback.CallbackRequestsContent
import com.gbetton.ramonage.feature.callback.CallbackRequestsViewModel
import com.gbetton.ramonage.feature.request.AppointmentRequestsActions
import com.gbetton.ramonage.feature.request.AppointmentRequestsContent
import com.gbetton.ramonage.feature.request.AppointmentRequestsViewModel

/**
 * A tab of requests.
 *
 * @param toHandle the number of requests to handle, shown on the tab; none when 0.
 * @param content the requests to handle, which tells in `messages` a call that no app can make.
 */
class RequestsTab(val toHandle: Int, val content: @Composable (messages: SnackbarHostState) -> Unit)

/** The tabs of the requests: the customers who ask for an appointment, and the visitors to call back. */
class RequestsTabs(val appointments: RequestsTab, val callbacks: RequestsTab) {
    /** The number that [tab] shows; none when 0. */
    internal fun toHandle(tab: Tab): Int = when (tab) {
        Tab.APPOINTMENT_REQUESTS -> appointments.toHandle
        Tab.CALLBACK_REQUESTS -> callbacks.toHandle
        else -> 0
    }
}

/** The view models of the requests, kept for the activity. */
internal class RequestsViewModels(
    val appointments: AppointmentRequestsViewModel,
    val callbacks: CallbackRequestsViewModel,
) {
    fun refresh() {
        appointments.refresh()
        callbacks.refresh()
    }

    /** Forgets what they hold, at sign-out: the next administrator must not see it. */
    fun clear() {
        appointments.clear()
        callbacks.clear()
    }
}

@Composable
internal fun rememberRequestsViewModels() = RequestsViewModels(
    appointments = viewModel(factory = AppointmentRequestsViewModel.Factory),
    callbacks = viewModel(factory = CallbackRequestsViewModel.Factory),
)

/** Their tabs, with the number of requests to handle. */
@Composable
internal fun RequestsViewModels.tabs(): RequestsTabs {
    val appointmentsState by appointments.uiState.collectAsStateWithLifecycle()
    val callbacksState by callbacks.uiState.collectAsStateWithLifecycle()
    return RequestsTabs(
        appointments =
        RequestsTab(appointmentsState.waitingCount) { messages -> AppointmentRequestsEntry(appointments, messages) },
        callbacks = RequestsTab(callbacksState.toHandleCount) { messages ->
            CallbackRequestsEntry(callbacks, messages)
        },
    )
}

/** Whether the back end told them that the session is no longer known. */
@Composable
internal fun RequestsViewModels.sessionExpired(): Boolean {
    val appointmentsState by appointments.uiState.collectAsStateWithLifecycle()
    val callbacksState by callbacks.uiState.collectAsStateWithLifecycle()
    return appointmentsState.sessionExpired || callbacksState.sessionExpired
}

/** The callback requests, loaded again each time they show, also when the app comes back to the foreground on them. */
@Composable
private fun CallbackRequestsEntry(requests: CallbackRequestsViewModel, messages: SnackbarHostState) {
    val state by requests.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(requests) {
        requests.refresh()
        onStopOrDispose {}
    }
    CallbackRequestsContent(state, requests, messages)
}

/** The appointment requests, loaded again each time they show, as the callback requests are. */
@Composable
private fun AppointmentRequestsEntry(requests: AppointmentRequestsViewModel, messages: SnackbarHostState) {
    val state by requests.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(requests) {
        requests.refresh()
        onStopOrDispose {}
    }
    AppointmentRequestsContent(state, AppointmentRequestsActions(requests::refresh, requests::pick), messages)
}
