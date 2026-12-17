package com.gbetton.ramonage.feature.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.SearchPlaceholder
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.core.ui.theme.Soot
import com.gbetton.ramonage.core.ui.theme.Stone300
import com.gbetton.ramonage.core.ui.theme.Stone400

/**
 * The customers, as cards with a button to call each one; pulled down, the list is loaded again.
 *
 * @param messages the messages shown at the bottom of the list, such as a call no app can make.
 */
@Composable
fun CustomerListContent(
    state: CustomersUiState,
    callbacks: CustomersCallbacks,
    actions: CustomerListActions,
    messages: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    // Filtered again only when the customers or the search change, not at each recomposition.
    val shown = remember(state.customers, state.search) { state.shown }
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = stringResource(R.string.customers_title), style = MaterialTheme.typography.headlineSmall)
            if (state.customers != null && shown != null) {
                CountBadge(
                    if (state.search.isBlank()) {
                        state.customers.size.toString()
                    } else {
                        stringResource(R.string.customers_count_matching, shown.size, state.customers.size)
                    },
                )
            }
            Spacer(Modifier.weight(1f))
            AddButton(actions.onAdd)
        }
        SearchField(
            state.search,
            callbacks::onSearchChange,
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        )
        RefreshableList(
            firstLoad = state.customers == null && state.error == null,
            refreshing = state.loading,
            onRefresh = callbacks::refresh,
            modifier = Modifier.weight(1f),
        ) {
            state.error?.let { error -> item { CustomersErrorAlert(error, callbacks::refresh) } }
            if (state.customers != null && shown != null) {
                val message =
                    when {
                        state.customers.isEmpty() -> R.string.customers_empty
                        shown.isEmpty() -> R.string.customers_no_match
                        else -> null
                    }
                message?.let {
                    item {
                        Text(
                            text = stringResource(it, state.search.trim()),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Stone300,
                        )
                    }
                }
                items(shown, key = { it.id }) { customer ->
                    CustomerCard(customer, messages) { actions.onOpen(customer.id) }
                }
            }
        }
        SnackbarHost(messages, Modifier.fillMaxWidth())
    }
}

/** The filled ember button that opens the form to add a customer. */
@Composable
private fun AddButton(onAdd: () -> Unit) {
    FilledIconButton(
        onClick = onAdd,
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = EmberBright, contentColor = Soot),
    ) {
        Icon(painter = painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.customer_new))
    }
}

/** The search field of the list, with a button to clear it once something is typed. */
@Composable
private fun SearchField(search: String, onSearchChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = search,
        onValueChange = onSearchChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyLarge,
        placeholder = { SearchPlaceholder(stringResource(R.string.customers_search_placeholder)) },
        // Decorative: the placeholder says what the field is for.
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = Stone400) },
        // Only once something is typed: an empty slot would still take its room from the placeholder.
        trailingIcon =
        if (search.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = { onSearchChange("") }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.customers_search_clear),
                        tint = Stone300,
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors =
        OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = EmberBright,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            cursorColor = EmberBright,
        ),
    )
}

/**
 * A list that a pull loads again; a spinner in its place during the first load.
 *
 * @param firstLoad whether nothing is loaded yet, nor failed to be.
 * @param refreshing whether a load runs while the list stays shown.
 * @param content the items, in a [LazyColumn] even when there is only a message, so that the pull works.
 */
// PullToRefreshBox is still experimental in Material 3; it is the documented pull-to-refresh of Compose.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RefreshableList(
    firstLoad: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    if (firstLoad) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
internal fun CountBadge(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = Stone300,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CustomerCard(customer: Customer, messages: SnackbarHostState, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CustomerSummary(customer, Modifier.weight(1f))
            CallButton(customer, messages)
        }
    }
}

/** The name, address and appliances of a card. */
@Composable
private fun CustomerSummary(customer: Customer, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = customer.sortName,
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(text = customer.address, style = MaterialTheme.typography.bodyMedium, color = Stone300)
        if (customer.inserts.isEmpty() && customer.heatingSystems.isEmpty()) {
            Text(
                text = stringResource(R.string.customer_no_appliance),
                style = MaterialTheme.typography.bodySmall,
                color = Stone400,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            ApplianceTags(customer.inserts, customer.heatingSystems, Modifier.padding(top = 4.dp))
        }
    }
}

/** Why the customers could not be loaded, with a button to try again. */
@Composable
internal fun CustomersErrorAlert(error: ApiError, onRetry: () -> Unit) {
    val text =
        when (error) {
            ApiError.Network -> stringResource(R.string.customers_error_network)
            ApiError.InvalidResponse -> stringResource(R.string.customers_error_invalid_response)
            is ApiError.Http -> stringResource(R.string.customers_error_http, error.code)
        }
    AlertCard(
        title = stringResource(R.string.customers_error_title),
        text = text,
        action = stringResource(R.string.retry) to onRetry,
    )
}

@Preview
@Composable
private fun CustomerListPreview() {
    RamonageTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CustomerListContent(
                state = CustomersUiState(customers = previewCustomers),
                callbacks =
                object : CustomersCallbacks {
                    override fun refresh() = Unit

                    override fun onSearchChange(search: String) = Unit
                },
                actions = CustomerListActions(onOpen = {}, onAdd = {}),
                messages = SnackbarHostState(),
            )
        }
    }
}

internal val previewCustomers =
    listOf(
        Customer(
            id = "1",
            firstName = "Camille",
            lastName = "Durand",
            phone = "06 12 34 56 78",
            email = "camille.durand@example.com",
            address = "12 Rue des Lilas 74000 Annecy",
            notes = "Accès par le portail arrière, chien dans le jardin.",
            inserts = listOf(InsertType.WOOD),
            heatingSystems =
            listOf(
                HeatingSystemType.WOOD_STOVE,
                HeatingSystemType.INSERT,
            ),
            fluePipe = true,
        ),
        Customer(
            id = "2",
            firstName = null,
            lastName = "Perrin",
            phone = "04 50 00 00 00",
            email = null,
            address = "27 Route d'Albertville 74210 Faverges",
            notes = null,
            inserts = emptyList(),
            heatingSystems = emptyList(),
            fluePipe = false,
        ),
    )
