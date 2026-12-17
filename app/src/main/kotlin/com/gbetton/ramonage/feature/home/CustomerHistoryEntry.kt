package com.gbetton.ramonage.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbetton.ramonage.feature.appointments.CustomerHistoryActions
import com.gbetton.ramonage.feature.appointments.CustomerHistoryContent
import com.gbetton.ramonage.feature.appointments.CustomerHistoryViewModel
import com.gbetton.ramonage.feature.appointments.FRANCE
import com.gbetton.ramonage.feature.customers.CustomerViewModel
import com.gbetton.ramonage.feature.customers.fullName
import java.time.LocalDateTime

/**
 * The appointment history of the customer [id], named after it as [customer] reads it, loaded again each time it is
 * opened, so that it shows the changes made since.
 */
@Composable
internal fun CustomerHistoryEntry(
    id: String,
    customer: CustomerViewModel,
    history: CustomerHistoryViewModel,
    onBack: () -> Unit,
) {
    val customerState by customer.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(id) {
        customer.open(id)
        history.open(id)
    }
    val state by history.uiState.collectAsStateWithLifecycle()
    CustomerHistoryContent(
        // Another customer's history is never shown, even for a moment.
        state = if (state.customerId == id) state else state.copy(appointments = null, error = null),
        name = customerState.customer(id)?.fullName,
        now = LocalDateTime.now(FRANCE),
        actions = CustomerHistoryActions(onRefresh = history::refresh, onBack = onBack),
    )
}
