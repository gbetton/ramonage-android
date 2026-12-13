package com.gbetton.ramonage.feature.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.EmberLight
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.core.ui.theme.Soot
import com.gbetton.ramonage.core.ui.theme.Stone300
import com.gbetton.ramonage.core.ui.theme.Stone400

/**
 * The details of a customer: buttons to call it, to open its address in Google Maps and to add an appointment for
 * it, its contact details, installation and notes, and *Modifier* at the bottom. Pulled down, the customers are
 * loaded again.
 *
 * @param id the customer shown, looked up in [state] at each load: once deleted, it goes back to the list. A customer
 *   not in the list yet, such as one added on the web since and opened from the agenda, is looked up again once the
 *   customers loading meanwhile are known.
 * @param messages the messages shown above *Modifier*, such as the confirmation of a change.
 */
@Composable
fun CustomerDetailContent(
    id: String,
    state: CustomersUiState,
    actions: CustomerDetailActions,
    messages: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val customer = state.customer(id)
    val onBack = actions.onBack
    val onRefresh = actions.onRefresh
    // Deleted meanwhile: back to the list, where it no longer is. After a failed load, the error stays shown instead,
    // with a way to try again.
    val gone = state.customers != null && customer == null && !state.loading && state.error == null
    LaunchedEffect(gone) { if (gone) onBack() }
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(painter = painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
            }
            Text(
                text = customer?.fullName.orEmpty(),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        }
        RefreshableList(state, onRefresh, Modifier.weight(1f)) {
            state.error?.let { error -> item { CustomersErrorAlert(error, onRefresh) } }
            customer?.let {
                item { QuickActions(it, messages, actions.onNewAppointment) }
                item { ContactCard(it) }
                item { InstallationCard(it) }
                it.notes?.let { notes -> item { NotesCard(notes) } }
            }
        }
        SnackbarHost(messages, Modifier.fillMaxWidth())
        if (customer != null) EditButton(actions.onEdit)
    }
}

@Composable
private fun EditButton(onEdit: () -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Button(
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmberBright, contentColor = Soot),
        ) {
            Icon(painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(R.string.customer_edit_button),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun ContactCard(customer: Customer) {
    Section(stringResource(R.string.customer_contact)) {
        Field(stringResource(R.string.customer_phone)) { Value(customer.phone) }
        Field(stringResource(R.string.customer_email)) {
            Value(customer.email ?: stringResource(R.string.customer_missing))
        }
        Field(stringResource(R.string.customer_address)) { Value(customer.address) }
    }
}

@Composable
private fun InstallationCard(customer: Customer) {
    Section(stringResource(R.string.customer_installation)) {
        Field(stringResource(R.string.customer_inserts)) {
            if (customer.inserts.isEmpty()) {
                Value(stringResource(R.string.customer_missing))
            } else {
                ApplianceTags(customer.inserts, emptyList())
            }
        }
        Field(stringResource(R.string.customer_heating_systems)) {
            if (customer.heatingSystems.isEmpty()) {
                Value(stringResource(R.string.customer_missing))
            } else {
                ApplianceTags(emptyList(), customer.heatingSystems)
            }
        }
        Field(stringResource(R.string.customer_flue_pipe)) {
            Value(stringResource(if (customer.fluePipe) R.string.yes else R.string.no), FontWeight.SemiBold)
        }
    }
}

@Composable
private fun NotesCard(notes: String) {
    Section(stringResource(R.string.customer_notes)) {
        Text(text = notes, style = MaterialTheme.typography.bodyMedium, color = Stone300)
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = EmberLight,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@Composable
private fun Field(label: String, value: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Stone400,
            modifier = Modifier.width(118.dp).padding(top = 2.dp),
        )
        Column(modifier = Modifier.weight(1f)) { value() }
    }
}

@Composable
private fun Value(text: String, fontWeight: FontWeight? = null) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, fontWeight = fontWeight)
}

@Preview
@Composable
private fun CustomerDetailPreview() {
    RamonageTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CustomerDetailContent(
                id = previewCustomers.first().id,
                state = CustomersUiState(customers = previewCustomers),
                actions = CustomerDetailActions(onRefresh = {}, onBack = {}, onEdit = {}),
                messages = SnackbarHostState(),
            )
        }
    }
}
