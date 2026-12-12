package com.gbetton.ramonage.feature.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.gbetton.ramonage.BuildConfig
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.Stone400
import com.gbetton.ramonage.core.ui.theme.Stone50
import com.gbetton.ramonage.feature.customers.CustomerDetailContent
import com.gbetton.ramonage.feature.customers.CustomerFormSheet
import com.gbetton.ramonage.feature.customers.CustomerFormViewModel
import com.gbetton.ramonage.feature.customers.CustomerListContent
import com.gbetton.ramonage.feature.customers.CustomersCallbacks
import com.gbetton.ramonage.feature.customers.CustomersUiState
import com.gbetton.ramonage.feature.customers.CustomersViewModel
import com.gbetton.ramonage.feature.settings.SettingsContent
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import kotlinx.serialization.Serializable

@Serializable
data object CustomersRoute : NavKey

@Serializable
data class CustomerRoute(val id: String) : NavKey

@Serializable
data object SettingsRoute : NavKey

private enum class Tab(val route: NavKey, @StringRes val label: Int, @DrawableRes val icon: Int) {
    CUSTOMERS(CustomersRoute, R.string.tab_customers, R.drawable.ic_customers),
    SETTINGS(SettingsRoute, R.string.tab_settings, R.drawable.ic_settings),
}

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
    LaunchedEffect(state.sessionExpired, formState.sessionExpired) {
        if (state.sessionExpired || formState.sessionExpired) {
            form.reset()
            onSessionExpired()
        }
    }
    HomeContent(
        customers = state,
        callbacks = customers,
        admin = admin,
        onSignOut = {
            form.reset()
            onSignOut()
        },
        addCustomer = { close -> CustomerFormSheet(form, onSaved = customers::onCustomerAdded, onClose = close) },
    )
}

/** The screens of the bottom bar's tabs, and the screens they open. */
@Composable
fun HomeContent(
    customers: CustomersUiState,
    callbacks: CustomersCallbacks,
    admin: SignedInAdmin,
    onSignOut: () -> Unit,
    addCustomer: @Composable (close: () -> Unit) -> Unit,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    val version = stringResource(R.string.settings_version_value, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
    val backStack = rememberNavBackStack(CustomersRoute)
    val tab = Tab.entries.first { it.route == backStack.first() }
    Scaffold(
        bottomBar = {
            BottomBar(tab) { selected ->
                // Each tab starts again from its own screen, as the bottom bars of Android apps do.
                if (backStack.toList() != listOf(selected.route)) {
                    backStack.add(selected.route)
                    backStack.subList(0, backStack.size - 1).clear()
                }
            }
        },
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.padding(padding),
            onBack = { backStack.goBack() },
            entryProvider =
            entryProvider {
                entry<CustomersRoute> {
                    CustomerListContent(
                        state = customers,
                        callbacks = callbacks,
                        onOpen = { backStack.add(CustomerRoute(it)) },
                        onAdd = { adding = true },
                    )
                }
                entry<CustomerRoute> { route ->
                    CustomerDetailContent(
                        id = route.id,
                        state = customers,
                        onRefresh = callbacks::refresh,
                        onBack = { backStack.goBack() },
                    )
                }
                entry<SettingsRoute> { SettingsContent(admin = admin, version = version, onSignOut = onSignOut) }
            },
        )
    }
    if (adding) addCustomer { adding = false }
}

/**
 * Closes the screen on top, never the tab's own screen below it: a second back, during the closing animation or from
 * a double tap, is ignored.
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
