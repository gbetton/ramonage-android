package com.gbetton.ramonage.feature.request

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.fullName

/**
 * Accepts the slot chosen in [request] at once, without a confirmation, as on the web. Off when no slot is free, and
 * while a request is being answered, as [requests] tells.
 */
@Composable
internal fun AnswerButtons(
    request: AppointmentRequest,
    requests: AppointmentRequestsUiState,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier,
) = Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val name = fullName(request.customer.firstName, request.customer.lastName)
    val accept = stringResource(R.string.appointment_request_accept_of, name)
    Button(
        onClick = onAccept,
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
