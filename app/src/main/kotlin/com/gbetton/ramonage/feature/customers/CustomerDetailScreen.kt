package com.gbetton.ramonage.feature.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.gbetton.ramonage.core.ui.ScreenTopBar
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/**
 * The details of a customer: buttons to call it, to open its address in Google Maps and to add an appointment for
 * it, its contact details, installation and notes, then its appointments, and *Modifier* at the bottom.
 * Pulled down, the customer is loaded again.
 *
 * @param id the customer shown, as [state] last loaded it: once deleted, it goes back to the screen below.
 * @param messages the messages shown above *Modifier*, such as the confirmation of a change.
 */
@Composable
fun CustomerDetailContent(
    id: String,
    state: CustomerUiState,
    actions: CustomerDetailActions,
    messages: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val customer = state.customer(id)
    val onBack = actions.onBack
    val onRefresh = actions.onRefresh
    // Deleted meanwhile: back to the screen below. After a failed load, the error stays shown instead, with a way to
    // try again.
    val gone = state.id == id && state.gone
    LaunchedEffect(gone) { if (gone) onBack() }
    val error = state.error.takeIf { state.id == id }
    Column(modifier = modifier.fillMaxSize()) {
        ScreenTopBar(title = customer?.fullName.orEmpty(), onBack = onBack)
        if (customer == null && error == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { CircularProgressIndicator() }
        } else {
            RefreshableList(
                refreshing = state.loading,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f),
            ) {
                error?.let { item { CustomersErrorAlert(it, onRefresh) } }
                customer?.let {
                    item { QuickActions(it, messages, actions.onNewAppointment) }
                    item { ContactCard(it) }
                    item { InstallationCard(it) }
                    it.notes?.let { notes -> item { NotesCard(notes) } }
                    item { actions.appointments() }
                }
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
            colors = ButtonDefaults.buttonColors(
                containerColor = RamonageTheme.colors.accent,
                contentColor = RamonageTheme.colors.onAccent,
            ),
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
    DetailSection(stringResource(R.string.customer_contact)) {
        DetailField(stringResource(R.string.customer_phone)) { DetailValue(customer.phone) }
        DetailField(stringResource(R.string.customer_email)) {
            DetailValue(customer.email ?: stringResource(R.string.customer_missing))
        }
        DetailField(stringResource(R.string.customer_address)) { DetailValue(customer.address) }
    }
}

@Composable
private fun InstallationCard(customer: Customer) {
    DetailSection(stringResource(R.string.customer_installation)) {
        DetailField(stringResource(R.string.customer_inserts)) {
            if (customer.inserts.isEmpty()) {
                DetailValue(stringResource(R.string.customer_missing))
            } else {
                ApplianceTags(customer.inserts, emptyList())
            }
        }
        DetailField(stringResource(R.string.customer_heating_systems)) {
            if (customer.heatingSystems.isEmpty()) {
                DetailValue(stringResource(R.string.customer_missing))
            } else {
                ApplianceTags(emptyList(), customer.heatingSystems)
            }
        }
        DetailField(stringResource(R.string.customer_flue_pipe)) {
            DetailValue(stringResource(if (customer.fluePipe) R.string.yes else R.string.no), FontWeight.SemiBold)
        }
    }
}

@Composable
private fun NotesCard(notes: String) {
    DetailSection(stringResource(R.string.customer_notes)) {
        Text(text = notes, style = MaterialTheme.typography.bodyMedium, color = RamonageTheme.colors.secondary)
    }
}

@Composable
internal fun DetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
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
                color = RamonageTheme.colors.accentText,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@Composable
internal fun DetailField(label: String, value: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = RamonageTheme.colors.muted,
            // On the first line of its value, even when the value is taller, such as a button.
            modifier = Modifier.width(118.dp).alignByBaseline(),
        )
        Column(modifier = Modifier.weight(1f).alignByBaseline()) { value() }
    }
}

@Composable
internal fun DetailValue(text: String, fontWeight: FontWeight? = null) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, fontWeight = fontWeight)
}

@Preview
@Composable
private fun CustomerDetailPreview() {
    RamonageTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CustomerDetailContent(
                id = previewCustomers.first().id,
                state = CustomerUiState(id = previewCustomers.first().id, customer = previewCustomers.first()),
                actions = CustomerDetailActions(onRefresh = {}, onBack = {}, onEdit = {}),
                messages = SnackbarHostState(),
            )
        }
    }
}
