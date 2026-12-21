package com.gbetton.ramonage.feature.home

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbetton.ramonage.feature.appointments.AppointmentFormResult
import com.gbetton.ramonage.feature.appointments.AppointmentFormScreen
import com.gbetton.ramonage.feature.appointments.AppointmentFormViewModel
import com.gbetton.ramonage.feature.appointments.AppointmentsActions
import com.gbetton.ramonage.feature.appointments.AppointmentsContent
import com.gbetton.ramonage.feature.appointments.AppointmentsViewModel
import com.gbetton.ramonage.feature.appointments.CustomerSuggestionsViewModel
import com.gbetton.ramonage.feature.appointments.toAppointmentCustomer
import com.gbetton.ramonage.feature.appointments.today
import com.gbetton.ramonage.feature.customers.CustomerViewModel
import com.gbetton.ramonage.feature.route.DayRouteButton
import com.gbetton.ramonage.feature.route.DayRouteEffects
import com.gbetton.ramonage.feature.route.DayRouteViewModel
import java.time.LocalDate

/** The agenda of [appointments], which goes where [navigation] says, and tells in [messages] what it could not open. */
@Composable
internal fun Agenda(
    appointments: AppointmentsViewModel,
    route: DayRouteViewModel,
    navigation: AgendaNavigation,
    messages: SnackbarHostState,
) {
    val state by appointments.uiState.collectAsStateWithLifecycle()
    val routeState by route.uiState.collectAsStateWithLifecycle()
    DayRouteEffects(routeState, onOpened = route::opened, onDismiss = route::dismiss)
    AppointmentsContent(
        state = state,
        today = today(),
        actions =
        AppointmentsActions(
            onLoad = appointments::load,
            onOpenCustomer = navigation.onOpenCustomer,
            onEdit = navigation.onEdit,
            onNew = navigation.onNew,
            routeButton = { date -> DayRouteButton(date, routeState, route::open) },
        ),
        messages = messages,
    )
}

/**
 * The customers of a new appointment.
 *
 * @param suggestions searches the customer on the back end.
 * @param customer the customer it is added for, from its details.
 */
internal class AppointmentCustomers(val suggestions: CustomerSuggestionsViewModel, val customer: CustomerViewModel)

/** The form of [route]: of an appointment of the agenda, or of a new one, for one of [customers]. */
@Composable
internal fun AppointmentFormEntry(
    route: AppointmentFormRoute,
    customers: AppointmentCustomers,
    forms: AppointmentForms,
    onDone: (AppointmentFormResult?) -> Unit,
) {
    val date = LocalDate.parse(route.date)
    if (route.id == null) {
        NewAppointmentForm(route, customers, forms, onDone)
    } else {
        AppointmentForm(route.id, date, forms, onDone)
    }
}

/** The agenda, and the form of its appointments. */
internal class AppointmentForms(val appointments: AppointmentsViewModel, val form: AppointmentFormViewModel) {
    /** Closes the form; once something was done, loads again the days the appointment was and is on. */
    fun done(result: AppointmentFormResult?) {
        result?.let {
            appointments.load(it.date)
            appointments.load(it.newDate)
        }
        form.close()
    }
}

/**
 * The form of the appointment [id] of the day [date]. Once saved or deleted, the days it was and is on are loaded
 * again.
 */
@Composable
private fun AppointmentForm(
    id: String,
    date: LocalDate,
    forms: AppointmentForms,
    onDone: (AppointmentFormResult?) -> Unit,
) {
    val appointments = forms.appointments
    val form = forms.form
    val state by appointments.uiState.collectAsStateWithLifecycle()
    val day = state.day(date)
    val appointment = day.schedule?.appointments?.find { it.id == id }
    // After the app was restarted on the form, its day is loaded again; an appointment deleted meanwhile closes it.
    LaunchedEffect(date) { if (day.schedule == null) appointments.load(date) }
    LaunchedEffect(appointment) { appointment?.let { form.open(date, it) } }
    val gone = day.schedule != null && appointment == null && !day.loading && day.error == null
    LaunchedEffect(gone) { if (gone) onDone(null) }
    AppointmentFormScreen(
        viewModel = form,
        today = today(),
        suggestions = emptyList(),
        onDone = { done ->
            forms.done(done)
            onDone(done)
        },
    )
}

/**
 * The form of the new appointment of [route], for its customer if given, searched otherwise among [customers]. Once
 * added, its day is loaded again.
 */
@Composable
private fun NewAppointmentForm(
    route: AppointmentFormRoute,
    customers: AppointmentCustomers,
    forms: AppointmentForms,
    onDone: (AppointmentFormResult?) -> Unit,
) {
    val date = LocalDate.parse(route.date)
    val customerId = route.customerId
    val state by customers.customer.uiState.collectAsStateWithLifecycle()
    // After the app was restarted on the form, the customer is loaded again.
    LaunchedEffect(customerId) { customerId?.let(customers.customer::open) }
    val customer = customerId?.let(state::customer)
    val formState by forms.form.uiState.collectAsStateWithLifecycle()
    val found by customers.suggestions.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(formState.customerSearch) { customers.suggestions.search(formState.customerSearch) }
    LaunchedEffect(customer) {
        if (customerId == null || customer != null) {
            forms.form.open(date, customer = customer?.toAppointmentCustomer(), slot = route.slot)
        }
    }
    AppointmentFormScreen(
        viewModel = forms.form,
        today = today(),
        suggestions = found.customers,
        onDone = { done ->
            forms.done(done)
            onDone(done)
        },
    )
}
