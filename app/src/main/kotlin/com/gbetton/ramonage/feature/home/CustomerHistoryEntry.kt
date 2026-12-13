package com.gbetton.ramonage.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbetton.ramonage.feature.appointments.CustomerHistoryActions
import com.gbetton.ramonage.feature.appointments.CustomerHistoryContent
import com.gbetton.ramonage.feature.appointments.CustomerHistoryViewModel
import com.gbetton.ramonage.feature.appointments.FRANCE
import com.gbetton.ramonage.feature.customers.CustomersUiState
import com.gbetton.ramonage.feature.customers.fullName
import java.time.LocalDateTime

/**
 * The appointment history of the customer [id], loaded again each time it is opened, so that it shows the changes
 * made since.
 */
@Composable
internal fun CustomerHistoryEntry(
    id: String,
    customers: CustomersUiState,
    history: CustomerHistoryViewModel,
    onBack: () -> Unit,
) {
    LaunchedEffect(id) { history.open(id) }
    val state by history.uiState.collectAsStateWithLifecycle()
    CustomerHistoryContent(
        // Another customer's history is never shown, even for a moment.
        state = if (state.customerId == id) state else state.copy(appointments = null, error = null),
        name = customers.customer(id)?.fullName,
        now = LocalDateTime.now(FRANCE),
        actions = CustomerHistoryActions(onRefresh = history::refresh, onBack = onBack),
    )
}
