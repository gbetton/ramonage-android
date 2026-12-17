package com.gbetton.ramonage.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbetton.ramonage.feature.appointments.AppointmentDatesViewModel
import com.gbetton.ramonage.feature.appointments.AppointmentFormViewModel
import com.gbetton.ramonage.feature.appointments.AppointmentsViewModel
import com.gbetton.ramonage.feature.appointments.CustomerAppointmentsActions
import com.gbetton.ramonage.feature.appointments.CustomerAppointmentsCard
import com.gbetton.ramonage.feature.appointments.CustomerHistoryViewModel
import com.gbetton.ramonage.feature.appointments.CustomerSuggestionsViewModel
import com.gbetton.ramonage.feature.customers.CustomerUiState
import com.gbetton.ramonage.feature.route.DayRouteViewModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter

/**
 * The view models of the appointments, kept for the activity: the agenda, the form and its customer suggestions, the
 * history, the dates, the route of a day.
 */
internal class AppointmentViewModels(
    val agenda: AppointmentsViewModel,
    val form: AppointmentFormViewModel,
    val suggestions: CustomerSuggestionsViewModel,
    val history: CustomerHistoryViewModel,
    val dates: AppointmentDatesViewModel,
    val route: DayRouteViewModel,
) {
    /** Forgets what they hold, at sign-out: the next administrator must not see it. */
    fun clear() {
        form.close()
        suggestions.clear()
        agenda.clear()
        history.clear()
        dates.clear()
        route.clear()
    }
}

@Composable
internal fun rememberAppointmentViewModels() = AppointmentViewModels(
    agenda = viewModel(factory = AppointmentsViewModel.Factory),
    form = viewModel(factory = AppointmentFormViewModel.Factory),
    suggestions = viewModel(factory = CustomerSuggestionsViewModel.Factory),
    history = viewModel(factory = CustomerHistoryViewModel.Factory),
    dates = viewModel(factory = AppointmentDatesViewModel.Factory),
    route = viewModel(factory = DayRouteViewModel.Factory),
)

/** Whether one of them was told by the back end that the session is no longer known. */
@Composable
internal fun AppointmentViewModels.sessionExpired(): Boolean {
    val agendaState by agenda.uiState.collectAsStateWithLifecycle()
    val formState by form.uiState.collectAsStateWithLifecycle()
    val historyState by history.uiState.collectAsStateWithLifecycle()
    val datesState by dates.uiState.collectAsStateWithLifecycle()
    val routeState by route.uiState.collectAsStateWithLifecycle()
    val suggestionsState by suggestions.uiState.collectAsStateWithLifecycle()
    return agendaState.sessionExpired || formState.sessionExpired || historyState.sessionExpired ||
        datesState.sessionExpired || routeState.sessionExpired || suggestionsState.sessionExpired
}

/**
 * The card of the appointments of the customer [id] on its details, loaded again each time they are shown or pulled
 * down; the dates of another customer are never shown meanwhile.
 */
@Composable
internal fun CustomerAppointmentsEntry(
    id: String,
    customer: CustomerUiState,
    dates: AppointmentDatesViewModel,
    actions: CustomerAppointmentsActions,
) {
    val loading by rememberUpdatedState(customer.loading)
    LaunchedEffect(id) {
        dates.load(id)
        // Then on each new load of the customer, such as a pull down; not on one already running when shown.
        snapshotFlow { loading }.drop(1).filter { it }.collect { dates.load(id) }
    }
    val state by dates.uiState.collectAsStateWithLifecycle()
    CustomerAppointmentsCard(
        state = if (state.customerId == id) state else state.copy(dates = null, error = null),
        actions = actions,
    )
}
