package com.gbetton.ramonage.feature.request

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.sortName
import com.gbetton.ramonage.feature.callback.PhoneNumber
import com.gbetton.ramonage.feature.callback.sentText
import com.gbetton.ramonage.feature.customers.CallButton
import com.gbetton.ramonage.feature.customers.ServiceTags
import com.gbetton.ramonage.feature.customers.fullName

/**
 * A request: the customer, with the button that calls them, what they need, their message if any, the slots they ask
 * for, and when they sent it.
 *
 * @param chosen the place of the slot chosen, from 0; null without any.
 */
@Composable
internal fun AppointmentRequestCard(
    request: AppointmentRequest,
    chosen: Int?,
    onChoose: (Int) -> Unit,
    messages: SnackbarHostState,
) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RequestCustomer(request, messages, Modifier.weight(1f))
            val customer = request.customer
            CallButton(fullName(customer.firstName, customer.lastName), customer.phone, messages)
        }
        request.message?.let { Message(it) }
        SlotChoice(request.slots, chosen, onChoose)
        Text(
            text = stringResource(R.string.callback_request_sent, sentText(request.sentAt)),
            style = MaterialTheme.typography.bodySmall,
            color = RamonageTheme.colors.muted,
        )
    }
}

/** Who asks, and for what. */
@Composable
private fun RequestCustomer(request: AppointmentRequest, messages: SnackbarHostState, modifier: Modifier) {
    val customer = request.customer
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = customer.sortName,
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (customer.phone.isNotBlank()) PhoneNumber(customer.phone, messages)
        Text(
            text = customer.address,
            style = MaterialTheme.typography.bodyMedium,
            color = RamonageTheme.colors.secondary,
        )
        ServiceTags(request.services)
    }
}

/** What the customer wrote, whole. */
@Composable
private fun Message(text: String) = Text(
    text = stringResource(R.string.appointment_request_message, text),
    modifier =
    Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp),
    style = MaterialTheme.typography.bodyMedium,
)
