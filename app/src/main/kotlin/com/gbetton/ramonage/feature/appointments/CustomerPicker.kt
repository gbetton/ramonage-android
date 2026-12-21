package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.SearchPlaceholder
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.fieldColors
import com.gbetton.ramonage.feature.customers.sortName

/**
 * The customer of the appointment: fixed, for an appointment changed or added from the customer's details; otherwise
 * searched by the back end as it is typed, as on the web, by name, phone, e-mail or address, the first page of the
 * customers found being [suggestions], just below the field. Once chosen, ✕ lets another one be searched.
 */
@Composable
internal fun CustomerField(
    state: AppointmentFormUiState,
    suggestions: List<Customer>,
    viewModel: AppointmentFormViewModel,
) {
    val values = state.values ?: return
    val customer = values.customer
    when {
        state.customerFixed && customer != null ->
            Field(stringResource(R.string.appointment_form_customer)) { FixedCustomer(customer) }

        customer != null ->
            Field(stringResource(R.string.appointment_form_customer_required)) {
                ChosenCustomer(customer) { viewModel.searchCustomer("") }
            }

        else ->
            Field(stringResource(R.string.appointment_form_customer_required)) {
                CustomerSearch(state, suggestions, viewModel)
            }
    }
}

@Composable
private fun FixedCustomer(customer: AppointmentCustomer) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = customerLabel(customer),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

/** The customer chosen, and ✕ to search another one. */
@Composable
private fun ChosenCustomer(customer: AppointmentCustomer, onClear: () -> Unit) {
    OutlinedTextField(
        value = customerLabel(customer),
        onValueChange = {},
        readOnly = true,
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = onClear) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.appointment_form_customer_change),
                    tint = RamonageTheme.colors.secondary,
                )
            }
        },
        shape = RoundedCornerShape(10.dp),
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth().testTag("customer"),
    )
}

@Composable
private fun CustomerSearch(state: AppointmentFormUiState, found: List<Customer>, viewModel: AppointmentFormViewModel) {
    val search = state.customerSearch
    val suggestions = if (search.isBlank()) emptyList() else found
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = viewModel::searchCustomer,
            singleLine = true,
            placeholder = { SearchPlaceholder(stringResource(R.string.appointment_form_customer_placeholder)) },
            // Decorative: the placeholder says what the field is for.
            leadingIcon = {
                Icon(
                    painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = RamonageTheme.colors.muted,
                )
            },
            isError = state.customerMissing,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("customer"),
        )
        if (state.customerMissing) {
            Text(
                text = stringResource(R.string.appointment_form_customer_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (suggestions.isNotEmpty()) {
            Suggestions(suggestions) { picked ->
                state.values?.let { viewModel.change(it.copy(customer = picked.toAppointmentCustomer())) }
            }
        }
    }
}

/** The customers found, each with its address, the one tapped being chosen. */
@Composable
private fun Suggestions(customers: List<Customer>, onPick: (Customer) -> Unit) {
    val label = stringResource(R.string.appointment_form_customer_suggestions)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
    ) {
        Column {
            customers.forEachIndexed { index, customer ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(
                    modifier =
                    Modifier.fillMaxWidth().clickable { onPick(customer) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        customer.sortName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        customer.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = RamonageTheme.colors.muted,
                    )
                }
            }
        }
    }
}

/** "DURAND Camille – Annecy": the customer chosen. */
@Composable
private fun customerLabel(customer: AppointmentCustomer) =
    stringResource(R.string.appointment_form_customer_chosen, customer.sortName, customer.town)

/** What an appointment needs of a customer. */
fun Customer.toAppointmentCustomer() = AppointmentCustomer(
    id = id,
    firstName = firstName,
    lastName = lastName,
    phone = phone,
    address = address,
)
