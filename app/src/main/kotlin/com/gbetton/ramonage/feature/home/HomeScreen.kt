package com.gbetton.ramonage.feature.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.paging.compose.collectAsLazyPagingItems
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.Appointment
import com.gbetton.ramonage.feature.appointments.AppointmentFormResult
import com.gbetton.ramonage.feature.appointments.CustomerAppointmentsActions
import com.gbetton.ramonage.feature.appointments.DaySegment
import com.gbetton.ramonage.feature.appointments.today
import com.gbetton.ramonage.feature.callback.CallbackRequestsViewModel
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.CustomerCallbacks
import com.gbetton.ramonage.feature.customers.CustomerDetailActions
import com.gbetton.ramonage.feature.customers.CustomerDetailContent
import com.gbetton.ramonage.feature.customers.CustomerFormScreen
import com.gbetton.ramonage.feature.customers.CustomerFormViewModel
import com.gbetton.ramonage.feature.customers.CustomerListActions
import com.gbetton.ramonage.feature.customers.CustomerListContent
import com.gbetton.ramonage.feature.customers.CustomerUiState
import com.gbetton.ramonage.feature.customers.CustomerViewModel
import com.gbetton.ramonage.feature.customers.CustomersViewModel
import com.gbetton.ramonage.feature.settings.ThemeChoice
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data object CustomersRoute : NavKey

@Serializable
data class CustomerRoute(val id: String) : NavKey

/** The appointment history of the customer [id]. */
@Serializable
data class CustomerHistoryRoute(val id: String) : NavKey

/** The form of the customer [id], or of a new customer when null. */
@Serializable
data class CustomerFormRoute(val id: String?) : NavKey

@Serializable
data object AppointmentsRoute : NavKey

/**
 * The form of the appointment [id], on the day [date] ("2026-12-14") where the agenda showed it; of a new appointment
 * on that day when [id] is null, for the customer [customerId] if given, from [start] to [end], in minutes of the day,
 * when a free half hour was tapped.
 */
@Serializable
data class AppointmentFormRoute(
    val id: String?,
    val date: String,
    val customerId: String? = null,
    val start: Int? = null,
    val end: Int? = null,
) : NavKey {
    /** The free half hour tapped in the agenda, if any. */
    val slot: DaySegment.Free?
        get() = if (start == null || end == null) null else DaySegment.Free(start, end)
}

@Serializable
data object CallbackRequestsRoute : NavKey

@Serializable
data object SettingsRoute : NavKey

private enum class Tab(val route: NavKey, @StringRes val label: Int, @DrawableRes val icon: Int) {
    CUSTOMERS(CustomersRoute, R.string.tab_customers, R.drawable.ic_customers),
    APPOINTMENTS(AppointmentsRoute, R.string.tab_appointments, R.drawable.ic_calendar),
    CALLBACK_REQUESTS(CallbackRequestsRoute, R.string.tab_callback_requests, R.drawable.ic_phone_incoming),
    SETTINGS(SettingsRoute, R.string.tab_settings, R.drawable.ic_settings),
}

/**
 * The screens that [HomeContent] shows but does not make.
 *
 * @param customerList the list of the customers, which opens the details of a customer or the form of a new one, and
 *   shows `messages`.
 * @param customerForm the form of the customer `id`, or of a new customer when null, which calls `onDone` once
 *   closed, with the customer saved if any.
 * @param appointments the agenda of the Rendez-vous tab, which opens the details of the customer of an id, or the form
 *   of an appointment, and tells in `messages` what it could not open.
 * @param appointmentForm the form of an appointment, or of a new one, which calls `onDone` once closed, with what was
 *   done if anything.
 * @param customerHistory the appointment history of the customer `id`, which goes back with `onBack`.
 * @param customerAppointments the card of the appointments of the customer `id`, last of its details.
 */
class HomeScreens(
    val customerList: @Composable (actions: CustomerListActions, messages: SnackbarHostState) -> Unit,
    val customerForm: @Composable (id: String?, onDone: (Customer?) -> Unit) -> Unit,
    val appointments: @Composable (navigation: AgendaNavigation, messages: SnackbarHostState) -> Unit,
    val appointmentForm: @Composable (form: AppointmentFormRoute, onDone: (AppointmentFormResult?) -> Unit) -> Unit,
    val customerHistory: @Composable (id: String, onBack: () -> Unit) -> Unit,
    val customerAppointments: @Composable (id: String, actions: CustomerAppointmentsActions) -> Unit,
)

/**
 * Where the agenda goes: the details of the customer of an id, the form of an appointment of a day, the form of a new
 * appointment on a day, over a free half hour if one was tapped.
 */
class AgendaNavigation(
    val onOpenCustomer: (String) -> Unit,
    val onEdit: (Appointment, LocalDate) -> Unit,
    val onNew: (LocalDate, DaySegment.Free?) -> Unit = { _, _ -> },
)

/**
 * The app once signed in. The customers, and the customer shown, are loaded again each time the app comes back to the
 * foreground, and a session the back end no longer knows calls [onSessionExpired].
 */
@Composable
fun HomeScreen(
    admin: SignedInAdmin,
    customers: CustomersViewModel,
    theme: ThemeChoice,
    onSignOut: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val state by customers.uiState.collectAsStateWithLifecycle()
    val customer: CustomerViewModel = viewModel(factory = CustomerViewModel.Factory)
    val customerState by customer.uiState.collectAsStateWithLifecycle()
    RefreshWhenShown(customers, customer)
    val form: CustomerFormViewModel = viewModel(factory = CustomerFormViewModel.Factory)
    val formState by form.uiState.collectAsStateWithLifecycle()
    val appointments = rememberAppointmentViewModels()
    val callbackRequests: CallbackRequestsViewModel = viewModel(factory = CallbackRequestsViewModel.Factory)
    val expired =
        state.sessionExpired || customerState.sessionExpired || formState.sessionExpired ||
            appointments.sessionExpired() || callbackRequests.sessionExpired()
    // What the next administrator must not see.
    val forget = {
        customer.clear()
        form.close()
        appointments.clear()
        callbackRequests.clear()
    }
    LaunchedEffect(expired) {
        if (expired) {
            forget()
            onSessionExpired()
        }
    }
    HomeContent(
        customer = customerState,
        callbacks = customer,
        settings = {
            SettingsEntry(admin, theme) {
                forget()
                onSignOut()
            }
        },
        callbackRequests = { messages -> CallbackRequestsEntry(callbackRequests, messages) },
        screens = HomeScreens(
            customerList = { actions, messages ->
                val pages = customers.pages.collectAsLazyPagingItems()
                CustomerListContent(state, pages, customers, actions, messages)
            },
            customerForm = { id, onDone -> CustomerForm(id, customers, customer, form, onDone) },
            appointments = { navigation, messages ->
                Agenda(appointments.agenda, appointments.route, navigation, messages)
            },
            appointmentForm = { route, onDone ->
                AppointmentFormEntry(
                    route,
                    AppointmentCustomers(appointments.suggestions, customer),
                    AppointmentForms(appointments.agenda, appointments.form),
                    onDone,
                )
            },
            customerHistory = { id, onBack -> CustomerHistoryEntry(id, customer, appointments.history, onBack) },
            customerAppointments = { id, actions ->
                CustomerAppointmentsEntry(id, customerState, appointments.dates, actions)
            },
        ),
    )
}

/** Loads the customers, and the customer shown, again each time the app comes back to the foreground. */
@Composable
private fun RefreshWhenShown(customers: CustomersViewModel, customer: CustomerViewModel) =
    LifecycleStartEffect(customers, customer) {
        customers.refresh()
        customer.refresh()
        onStopOrDispose {}
    }

/**
 * The form of the customer [id], read by [customer], or of a new one, opened in [form]. The customer saved is shown by
 * [customer] and in the list of [customers].
 */
@Composable
private fun CustomerForm(
    id: String?,
    customers: CustomersViewModel,
    customer: CustomerViewModel,
    form: CustomerFormViewModel,
    onDone: (Customer?) -> Unit,
) {
    val state by customer.uiState.collectAsStateWithLifecycle()
    // After the app was restarted on the form, its customer is loaded again.
    LaunchedEffect(id) { id?.let(customer::open) }
    val edited = id?.let(state::customer)
    // Opened again after a rotation, the form keeps what was typed; a customer deleted meanwhile closes it.
    LaunchedEffect(id, edited == null) { if (id == null || edited != null) form.open(edited) }
    val gone = id != null && state.id == id && state.gone
    LaunchedEffect(gone) { if (gone) onDone(null) }
    CustomerFormScreen(
        viewModel = form,
        isNew = id == null,
        onDone = { saved ->
            saved?.let {
                customers.onCustomerSaved(isNew = id == null)
                customer.onCustomerSaved(it)
            }
            form.close()
            onDone(saved)
        },
    )
}

/**
 * The screens of the bottom bar's tabs, and the screens they open.
 *
 * @param callbackRequests the visitors to call back, of the Rappels tab, which tells in `messages` a call that no app
 *   can make.
 */
@Composable
fun HomeContent(
    customer: CustomerUiState,
    callbacks: CustomerCallbacks,
    settings: @Composable () -> Unit,
    callbackRequests: @Composable (messages: SnackbarHostState) -> Unit,
    screens: HomeScreens,
) {
    val messages = HomeMessages(remember { SnackbarHostState() }, rememberCoroutineScope())
    val saved = stringResource(R.string.customer_saved)
    val backStack = rememberNavBackStack(CustomersRoute)
    val tab = Tab.entries.first { it.route == backStack.first() }
    // The forms take the whole screen: no bottom bar under them.
    val inForm = backStack.last() is CustomerFormRoute || backStack.last() is AppointmentFormRoute
    Scaffold(
        bottomBar = {
            if (!inForm) {
                BottomBar(tab) { backStack.showTab(it.route) }
            }
        },
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            onBack = { backStack.goBack() },
            // The screens change at once, without the fade of Navigation 3, going forward or back.
            transitionSpec = { NO_TRANSITION },
            popTransitionSpec = { NO_TRANSITION },
            predictivePopTransitionSpec = { NO_TRANSITION },
            entryProvider =
            entryProvider {
                entry<CustomersRoute> { screens.customerList(backStack.listActions(), messages.host) }
                entry<CustomerRoute> { route ->
                    LaunchedEffect(route.id) { callbacks.open(route.id) }
                    CustomerDetailContent(
                        id = route.id,
                        state = customer,
                        actions = backStack.detailActions(route.id, callbacks, screens),
                        messages = messages.host,
                    )
                }
                entry<CustomerHistoryRoute> { route -> screens.customerHistory(route.id) { backStack.goBack() } }
                entry<CustomerFormRoute> { route ->
                    screens.customerForm(route.id) { done ->
                        backStack.goBack()
                        // A change is confirmed on the details; a new customer shows in the list.
                        if (done != null && route.id != null) messages.show(saved)
                    }
                }
                appointmentEntries(backStack, screens, messages) { backStack.add(CustomerRoute(it)) }
                entry<CallbackRequestsRoute> { callbackRequests(messages.host) }
                entry<SettingsRoute> { settings() }
            },
        )
    }
}

/** The messages at the bottom of the screens, which stay shown when the screen that sent them closes. */
private class HomeMessages(val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(text: String) {
        scope.launch { host.showSnackbar(text) }
    }
}

/**
 * The agenda, which opens the details of a customer through [onOpenCustomer], and the form of an appointment over
 * itself; once the form is closed, [messages] tells what was done.
 */
private fun EntryProviderScope<NavKey>.appointmentEntries(
    backStack: MutableList<NavKey>,
    screens: HomeScreens,
    messages: HomeMessages,
    onOpenCustomer: (String) -> Unit,
) {
    entry<AppointmentsRoute> {
        val navigation =
            AgendaNavigation(
                onOpenCustomer = onOpenCustomer,
                onEdit = { appointment, date -> backStack.add(AppointmentFormRoute(appointment.id, "$date")) },
                onNew = { date, slot ->
                    backStack.add(AppointmentFormRoute(null, "$date", start = slot?.start, end = slot?.end))
                },
            )
        screens.appointments(navigation, messages.host)
    }
    entry<AppointmentFormRoute> { route ->
        val saved = stringResource(R.string.appointment_saved)
        val deleted = stringResource(R.string.appointment_deleted)
        val created = stringResource(R.string.appointment_created)
        screens.appointmentForm(route) { done ->
            backStack.goBack()
            done?.let {
                messages.show(
                    when {
                        it.deleted -> deleted
                        it.created -> created
                        else -> saved
                    },
                )
            }
        }
    }
}

/** The details of the customer [id] open its form, a new appointment and its appointments, over themselves. */
private fun MutableList<NavKey>.detailActions(id: String, callbacks: CustomerCallbacks, screens: HomeScreens) =
    CustomerDetailActions(
        onRefresh = callbacks::refresh,
        onBack = { goBack() },
        onEdit = { add(CustomerFormRoute(id)) },
        onNewAppointment = { add(AppointmentFormRoute(null, "${today()}", id)) },
        // Its appointments card opens the form of the next one, or the history.
        appointments = {
            screens.customerAppointments(
                id,
                CustomerAppointmentsActions(
                    onEdit = { add(AppointmentFormRoute(it.id, "${it.date}")) },
                    onHistory = { add(CustomerHistoryRoute(id)) },
                ),
            )
        },
    )

/** The list opens the details of a customer, or the form of a new one, over itself. */
private fun MutableList<NavKey>.listActions() =
    CustomerListActions(onOpen = { add(CustomerRoute(it)) }, onAdd = { add(CustomerFormRoute(null)) })

/** Shows the tab of [route], starting again from its own screen, as the bottom bars of Android apps do. */
private fun MutableList<NavKey>.showTab(route: NavKey) {
    if (toList() != listOf(route)) {
        add(route)
        subList(0, size - 1).clear()
    }
}

/**
 * Closes the screen on top, never the tab's own screen below it: a second back, from a double tap, is ignored.
 */
internal fun MutableList<NavKey>.goBack() {
    if (size > 1) removeAt(lastIndex)
}

@Composable
private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    // Decorative: the label names the tab.
                    icon = { Icon(painter = painterResource(tab.icon), contentDescription = null) },
                    label = {
                        Text(
                            text = stringResource(tab.label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (tab == selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    },
                    colors =
                    NavigationBarItemDefaults.colors(
                        selectedIconColor = RamonageTheme.colors.accent,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = EmberBright.copy(alpha = SELECTED_TAB_ALPHA),
                        unselectedIconColor = RamonageTheme.colors.muted,
                        unselectedTextColor = RamonageTheme.colors.muted,
                    ),
                )
            }
        }
    }
}

private const val SELECTED_TAB_ALPHA = 0.18f
private val NO_TRANSITION = EnterTransition.None togetherWith ExitTransition.None
