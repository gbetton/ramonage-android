package com.gbetton.ramonage.feature.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.core.ui.theme.Stone300
import com.gbetton.ramonage.core.ui.theme.Stone400

/** The customers, as cards; pulled down, the list is loaded again. */
@Composable
fun CustomerListContent(
    state: CustomersUiState,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = stringResource(R.string.customers_title), style = MaterialTheme.typography.headlineSmall)
            state.customers?.let { CountBadge(it.size) }
        }
        RefreshableList(state, onRefresh, Modifier.weight(1f)) {
            state.error?.let { error -> item { CustomersErrorAlert(error, onRefresh) } }
            state.customers?.let { customers ->
                if (customers.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.customers_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Stone300,
                        )
                    }
                }
                items(customers, key = { it.id }) { customer -> CustomerCard(customer) { onOpen(customer.id) } }
            }
        }
    }
}

/**
 * A list that a pull loads again; a spinner in its place until the first load ends.
 *
 * @param content the items, in a [LazyColumn] even when there is only a message, so that the pull works.
 */
// PullToRefreshBox is still experimental in Material 3; it is the documented pull-to-refresh of Compose.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RefreshableList(
    state: CustomersUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val firstLoad = state.customers == null && state.error == null
    if (firstLoad) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun CountBadge(count: Int) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = Stone300,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CustomerCard(customer: Customer, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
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
                onRefresh = {},
                onOpen = {},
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
