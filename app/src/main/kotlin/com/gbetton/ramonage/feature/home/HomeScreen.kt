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
import com.gbetton.ramonage.BuildConfig
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.Stone400
import com.gbetton.ramonage.core.ui.theme.Stone50
import com.gbetton.ramonage.feature.appointments.Appointment
import com.gbetton.ramonage.feature.appointments.AppointmentFormResult
import com.gbetton.ramonage.feature.appointments.CustomerAppointmentsActions
import com.gbetton.ramonage.feature.appointments.today
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.CustomerDetailActions
import com.gbetton.ramonage.feature.customers.CustomerDetailContent
import com.gbetton.ramonage.feature.customers.CustomerFormScreen
import com.gbetton.ramonage.feature.customers.CustomerFormViewModel
import com.gbetton.ramonage.feature.customers.CustomerListActions
import com.gbetton.ramonage.feature.customers.CustomerListContent
import com.gbetton.ramonage.feature.customers.CustomersCallbacks
import com.gbetton.ramonage.feature.customers.CustomersUiState
import com.gbetton.ramonage.feature.customers.CustomersViewModel
import com.gbetton.ramonage.feature.settings.SettingsContent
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
 * on that day when [id] is null, for the customer [customerId] if given.
 */
@Serializable
data class AppointmentFormRoute(val id: String?, val date: String, val customerId: String? = null) : NavKey

@Serializable
data object SettingsRoute : NavKey

private enum class Tab(val route: NavKey, @StringRes val label: Int, @DrawableRes val icon: Int) {
    CUSTOMERS(CustomersRoute, R.string.tab_customers, R.drawable.ic_customers),
    APPOINTMENTS(AppointmentsRoute, R.string.tab_appointments, R.drawable.ic_calendar),
    SETTINGS(SettingsRoute, R.string.tab_settings, R.drawable.ic_settings),
}

/**
 * The screens that [HomeContent] shows but does not make.
 *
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
    val customerForm: @Composable (id: String?, onDone: (Customer?) -> Unit) -> Unit,
    val appointments: @Composable (navigation: AgendaNavigation, messages: SnackbarHostState) -> Unit,
    val appointmentForm: @Composable (form: AppointmentFormRoute, onDone: (AppointmentFormResult?) -> Unit) -> Unit,
    val customerHistory: @Composable (id: String, onBack: () -> Unit) -> Unit,
    val customerAppointments: @Composable (id: String, actions: CustomerAppointmentsActions) -> Unit,
)

/**
 * Where the agenda goes: the details of the customer of an id, the form of an appointment of a day, the form of a new
 * appointment on a day.
 */
class AgendaNavigation(
    val onOpenCustomer: (String) -> Unit,
    val onEdit: (Appointment, LocalDate) -> Unit,
    val onNew: (LocalDate) -> Unit = {},
)

/**
 * The app once signed in. The customers are loaded again each time the app comes back to the foreground, and a
 * session the back end no longer knows calls [onSessionExpired].
 */
@Composable
fun HomeScreen(
    admin: SignedInAdmin,
    customers: CustomersViewModel,
    onSignOut: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val state by customers.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(customers) {
        customers.refresh()
        onStopOrDispose {}
    }
    val form: CustomerFormViewModel = viewModel(factory = CustomerFormViewModel.Factory)
    val formState by form.uiState.collectAsStateWithLifecycle()
    val appointments = rememberAppointmentViewModels()
    val expired = state.sessionExpired || formState.sessionExpired || appointments.sessionExpired()
    // What the next administrator must not see.
    val forget = {
        form.close()
        appointments.clear()
    }
    LaunchedEffect(expired) {
        if (expired) {
            forget()
            onSessionExpired()
        }
    }
    HomeContent(
        customers = state,
        callbacks = customers,
        admin = admin,
        onSignOut = {
            forget()
            onSignOut()
        },
        screens = HomeScreens(
            customerForm = { id, onDone -> CustomerForm(id, state, customers, form, onDone) },
            appointments = { navigation, messages ->
                Agenda(appointments.agenda, appointments.route, navigation, messages)
            },
            appointmentForm = { route, onDone ->
                AppointmentFormEntry(route, state, AppointmentForms(appointments.agenda, appointments.form), onDone)
            },
            customerHistory = { id, onBack -> CustomerHistoryEntry(id, state, appointments.history, onBack) },
            customerAppointments = { id, actions -> CustomerAppointmentsEntry(id, state, appointments.dates, actions) },
        ),
    )
}

/** The form of the customer [id], or of a new one, opened in [form]. */
@Composable
private fun CustomerForm(
    id: String?,
    state: CustomersUiState,
    customers: CustomersViewModel,
    form: CustomerFormViewModel,
    onDone: (Customer?) -> Unit,
) {
    val customer = id?.let(state::customer)
    // Opened again after a rotation, the form keeps what was typed; a customer deleted meanwhile closes it.
    LaunchedEffect(id, customer == null) { if (id == null || customer != null) form.open(customer) }
    val gone = id != null && state.customers != null && customer == null
    LaunchedEffect(gone) { if (gone) onDone(null) }
    CustomerFormScreen(
        viewModel = form,
        isNew = id == null,
        onDone = { saved ->
            saved?.let { customers.onCustomerSaved(it, isNew = id == null) }
            form.close()
            onDone(saved)
        },
    )
}

/** The screens of the bottom bar's tabs, and the screens they open. */
@Composable
fun HomeContent(
    customers: CustomersUiState,
    callbacks: CustomersCallbacks,
    admin: SignedInAdmin,
    onSignOut: () -> Unit,
    screens: HomeScreens,
) {
    val messages = HomeMessages(remember { SnackbarHostState() }, rememberCoroutineScope())
    val saved = stringResource(R.string.customer_saved)
    val version = stringResource(R.string.settings_version_value, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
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
                entry<CustomersRoute> {
                    CustomerListContent(
                        state = customers,
                        callbacks = callbacks,
                        actions = backStack.listActions(),
                        messages = messages.host,
                    )
                }
                entry<CustomerRoute> { route ->
                    CustomerDetailContent(
                        id = route.id,
                        state = customers,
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
                appointmentEntries(backStack, screens, messages) { backStack.openFromAgenda(it, customers, callbacks) }
                entry<SettingsRoute> { SettingsContent(admin = admin, version = version, onSignOut = onSignOut) }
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
                onNew = { date -> backStack.add(AppointmentFormRoute(null, "$date")) },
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
private fun MutableList<NavKey>.detailActions(id: String, callbacks: CustomersCallbacks, screens: HomeScreens) =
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

/**
 * Opens the details of the customer [id] over the agenda, in its tab, as from the list. A customer the list does not
 * have yet, such as one added on the web since, is loaded first.
 */
private fun MutableList<NavKey>.openFromAgenda(id: String, customers: CustomersUiState, callbacks: CustomersCallbacks) {
    if (customers.customer(id) == null) callbacks.refresh()
    add(CustomerRoute(id))
}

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
                        selectedIconColor = EmberBright,
                        selectedTextColor = Stone50,
                        indicatorColor = EmberBright.copy(alpha = SELECTED_TAB_ALPHA),
                        unselectedIconColor = Stone400,
                        unselectedTextColor = Stone400,
                    ),
                )
            }
        }
    }
}

private const val SELECTED_TAB_ALPHA = 0.18f
private val NO_TRANSITION = EnterTransition.None togetherWith ExitTransition.None
