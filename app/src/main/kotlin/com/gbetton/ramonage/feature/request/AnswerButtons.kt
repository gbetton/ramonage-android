package com.gbetton.ramonage.feature.request

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.AppointmentCustomer
import com.gbetton.ramonage.feature.appointments.sortName
import com.gbetton.ramonage.feature.customers.dialIntent
import com.gbetton.ramonage.feature.customers.fullName
import com.gbetton.ramonage.feature.customers.rememberOpener

/**
 * Refuses [request], once confirmed, or accepts the slot chosen in it at once, without a confirmation, as on the web.
 * Nothing can be accepted when no slot is free, nor answered while a request is, as [requests] tells.
 */
@Composable
internal fun AnswerButtons(
    request: AppointmentRequest,
    requests: AppointmentRequestsUiState,
    actions: AnswerActions,
    messages: SnackbarHostState,
    modifier: Modifier = Modifier,
) = Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val name = fullName(request.customer.firstName, request.customer.lastName)
    val accept = stringResource(R.string.appointment_request_accept_of, name)
    RefuseButton(request, enabled = requests.answering == null, actions.onRefuse, messages, Modifier.weight(1f))
    Button(
        onClick = actions.onAccept,
        enabled = requests.answering == null && requests.chosenSlot(request) != null,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        colors =
        ButtonDefaults.buttonColors(
            containerColor = RamonageTheme.colors.accent,
            contentColor = RamonageTheme.colors.onAccent,
        ),
    ) {
        Text(
            text = stringResource(R.string.appointment_request_accept),
            modifier = Modifier.semantics { contentDescription = accept },
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun RefuseButton(
    request: AppointmentRequest,
    enabled: Boolean,
    onRefuse: () -> Unit,
    messages: SnackbarHostState,
    modifier: Modifier,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val refuse =
        stringResource(
            R.string.appointment_request_refuse_of,
            fullName(request.customer.firstName, request.customer.lastName),
        )
    OutlinedButton(
        onClick = { confirming = true },
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        border = BorderStroke(1.dp, RamonageTheme.colors.alertBorder),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) {
        Text(
            text = stringResource(R.string.appointment_request_refuse),
            modifier = Modifier.semantics { contentDescription = refuse },
            fontWeight = FontWeight.SemiBold,
        )
    }
    if (confirming) {
        RefuseDialog(
            request.customer,
            messages,
            onDismiss = { confirming = false },
            onRefuse = {
                confirming = false
                onRefuse()
            },
        )
    }
}

/** Asks to confirm the refusal, and offers to call [customer] first, to find another slot. */
@Composable
private fun RefuseDialog(
    customer: AppointmentCustomer,
    messages: SnackbarHostState,
    onDismiss: () -> Unit,
    onRefuse: () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.appointment_request_refuse_title, customer.sortName)) },
    text = {
        if (customer.phone.isBlank()) {
            Text(stringResource(R.string.appointment_request_refuse_text))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.appointment_request_refuse_call_text))
                CallFirstButton(customer.phone, messages)
            }
        }
    },
    confirmButton = {
        TextButton(onClick = onRefuse, modifier = Modifier.testTag("refuse-confirm")) {
            Text(stringResource(R.string.appointment_request_refuse), color = MaterialTheme.colorScheme.error)
        }
    },
    dismissButton = {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.appointment_request_refuse_cancel)) }
    },
    containerColor = MaterialTheme.colorScheme.surface,
)

/** Opens the dialer over the dialog, which waits for the answer. */
@Composable
private fun CallFirstButton(phone: String, messages: SnackbarHostState) {
    val open = rememberOpener(messages)
    AccentOutlinedButton(R.drawable.ic_phone, stringResource(R.string.appointment_request_call, phone)) {
        open(dialIntent(phone))
    }
}
