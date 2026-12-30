package com.gbetton.ramonage.feature.home

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.feature.appointments.AppointmentsViewModel
import com.gbetton.ramonage.feature.appointments.DayUiState
import com.gbetton.ramonage.feature.callback.CallbackRequestsContent
import com.gbetton.ramonage.feature.callback.CallbackRequestsViewModel
import com.gbetton.ramonage.feature.phone.RequestKind
import com.gbetton.ramonage.feature.phone.RequestToOpenViewModel
import com.gbetton.ramonage.feature.request.AppointmentRequestsActions
import com.gbetton.ramonage.feature.request.AppointmentRequestsContent
import com.gbetton.ramonage.feature.request.AppointmentRequestsViewModel
import com.gbetton.ramonage.feature.request.CustomersAround
import com.gbetton.ramonage.feature.request.RequestDayActions
import com.gbetton.ramonage.feature.request.RequestDayContent
import com.gbetton.ramonage.feature.request.RequestDayUiState
import com.gbetton.ramonage.feature.request.RequestRoads
import com.gbetton.ramonage.feature.request.RequestRoadsViewModel

/**
 * A tab of requests.
 *
 * @param toHandle the number of requests to handle, shown on the tab; none when 0.
 * @param content the requests to handle, which tells in `messages` a call that no app can make.
 */
class RequestsTab(val toHandle: Int, val content: @Composable (messages: SnackbarHostState) -> Unit)

/**
 * Where the appointment requests go: the day of the slot chosen in the request of an id, the appointment made of a
 * request.
 */
class RequestsNavigation(val onShowDay: (id: String) -> Unit, val onShowAppointment: (AppointmentStart) -> Unit)

/**
 * The tab of the appointment requests.
 *
 * @param toHandle the number of requests that wait, shown on the tab; none when 0.
 * @param content the requests, which go where `navigation` says.
 * @param day the day of the slot chosen in the request `id`, which goes back with `onBack`.
 */
class AppointmentRequestsTab(
    val toHandle: Int,
    val content: @Composable (navigation: RequestsNavigation, messages: SnackbarHostState) -> Unit,
    val day: @Composable (id: String, onBack: () -> Unit, messages: SnackbarHostState) -> Unit,
)

/**
 * The tabs of the requests: the customers who ask for an appointment, and the visitors to call back.
 *
 * @param toOpen the requests to show now, as a notification was touched; calls [onOpened] once done.
 */
class RequestsTabs(
    val appointments: AppointmentRequestsTab,
    val callbacks: RequestsTab,
    val toOpen: RequestKind? = null,
    val onOpened: () -> Unit = {},
) {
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
    val roads: RequestRoadsViewModel,
    val callbacks: CallbackRequestsViewModel,
    val toOpen: RequestToOpenViewModel,
) {
    fun refresh() {
        appointments.refresh()
        callbacks.refresh()
    }

    /** Forgets what they hold, at sign-out: the next administrator must not see it. */
    fun clear() {
        appointments.clear()
        roads.clear()
        callbacks.clear()
    }
}

@Composable
internal fun rememberRequestsViewModels() = RequestsViewModels(
    appointments = viewModel(factory = AppointmentRequestsViewModel.Factory),
    roads = viewModel(factory = RequestRoadsViewModel.Factory),
    callbacks = viewModel(factory = CallbackRequestsViewModel.Factory),
    toOpen = viewModel(),
)

/** Their tabs, with the number of requests to handle; [agenda] gives the day of a slot asked for. */
@Composable
internal fun RequestsViewModels.tabs(agenda: AppointmentsViewModel): RequestsTabs {
    val appointmentsState by appointments.uiState.collectAsStateWithLifecycle()
    val callbacksState by callbacks.uiState.collectAsStateWithLifecycle()
    val kind by toOpen.kind.collectAsStateWithLifecycle()
    return RequestsTabs(
        appointments =
        AppointmentRequestsTab(
            toHandle = appointmentsState.waitingCount,
            content = { navigation, messages -> AppointmentRequestsEntry(appointments, agenda, navigation, messages) },
            day = { id, onBack, messages -> RequestDayEntry(id, this, agenda, onBack, messages) },
        ),
        callbacks = RequestsTab(callbacksState.toHandleCount) { messages ->
            CallbackRequestsEntry(callbacks, messages)
        },
        toOpen = kind,
        onOpened = {
            // Their tab may already be shown, without the new request.
            refresh()
            toOpen.opened()
        },
    )
}

/** Whether the back end told them that the session is no longer known. */
@Composable
internal fun RequestsViewModels.sessionExpired(): Boolean {
    val appointmentsState by appointments.uiState.collectAsStateWithLifecycle()
    val roadsState by roads.uiState.collectAsStateWithLifecycle()
    val callbacksState by callbacks.uiState.collectAsStateWithLifecycle()
    return appointmentsState.sessionExpired || roadsState.sessionExpired || callbacksState.sessionExpired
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

/** Calls [onLeave] once the screen is left, not when it only turns with the phone. */
@Composable
private fun WhenLeft(onLeave: () -> Unit) {
    val activity = LocalActivity.current
    DisposableEffect(Unit) { onDispose { if (activity?.isChangingConfigurations != true) onLeave() } }
}

/**
 * The appointment requests, loaded again each time they show, as the callback requests are. The appointment made of one
 * is read in the [agenda].
 */
@Composable
internal fun AppointmentRequestsEntry(
    requests: AppointmentRequestsViewModel,
    agenda: AppointmentsViewModel,
    navigation: RequestsNavigation,
    messages: SnackbarHostState,
) {
    val state by requests.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(requests) {
        requests.refresh()
        onStopOrDispose {}
    }
    WhenLeft(requests::outcomeTold)
    AppointmentRequestsContent(
        state,
        AppointmentRequestsActions(
            onRefresh = requests::refresh,
            onChoose = requests::pick,
            onShowDay = navigation.onShowDay,
            onAccept = requests::accept,
            onRefuse = requests::refuse,
            onShowAppointment = {
                // The day may have been loaded before the appointment was made.
                agenda.load(it.date)
                navigation.onShowAppointment(it)
            },
        ),
        messages,
    )
}

/**
 * The day of the slot chosen in the request [id]. The requests and the day are loaded again each time it shows, also
 * when the app comes back to the foreground on it. Once the request is answered, goes back to the requests, which tell
 * it.
 */
@Composable
internal fun RequestDayEntry(
    id: String,
    requests: RequestsViewModels,
    agenda: AppointmentsViewModel,
    onBack: () -> Unit,
    messages: SnackbarHostState,
) {
    val requestsState by requests.appointments.uiState.collectAsStateWithLifecycle()
    val agendaState by agenda.uiState.collectAsStateWithLifecycle()
    val roads by requests.roads.uiState.collectAsStateWithLifecycle()
    val request = requestsState.requests?.find { it.id == id }
    val date = RequestDayUiState(requestsState, request).slot?.date
    LifecycleStartEffect(id) {
        requests.appointments.refresh()
        onStopOrDispose {}
    }
    LifecycleStartEffect(date) {
        date?.let(agenda::load)
        onStopOrDispose {}
    }
    val day = date?.let(agendaState::day) ?: DayUiState()
    val state = RequestDayUiState(requestsState, request, day)
    val (before, after) = state.around()
    val around = request?.let { CustomersAround(it.customer.id, before?.customer?.id, after?.customer?.id) }
    LifecycleStartEffect(around) {
        around?.let(requests.roads::load)
        onStopOrDispose {}
    }
    val answered = requestsState.outcome?.let { it.requestId == id && it.result.done } == true
    LaunchedEffect(answered) { if (answered) onBack() }
    // The slot may have been taken by an appointment that the day shown does not have.
    val failure = requestsState.outcome?.takeUnless { it.result.done }
    LaunchedEffect(failure) { if (failure != null) date?.let(agenda::load) }
    WhenLeft {
        val told = requests.appointments.uiState.value.outcome?.result?.done == false
        if (told) requests.appointments.outcomeTold()
    }
    RequestDayContent(
        // The roads of another slot are never shown, even for a moment.
        state = state.copy(roads = roads.takeIf { it.around == around } ?: RequestRoads()),
        actions =
        RequestDayActions(
            onBack = onBack,
            onRefresh = {
                requests.appointments.refresh()
                date?.let(agenda::load)
            },
            onChoose = { requests.appointments.pick(id, it) },
            onAccept = { requests.appointments.accept(id) },
            onRefuse = { requests.appointments.refuse(id) },
        ),
        messages = messages,
    )
}
