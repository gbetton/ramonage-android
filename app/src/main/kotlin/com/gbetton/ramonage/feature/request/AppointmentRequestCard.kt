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
 * for, the button that shows the day of the one chosen, and when they sent it.
 *
 * @param chosen the place of the slot chosen, from 0; null without any.
 */
@Composable
internal fun AppointmentRequestCard(
    request: AppointmentRequest,
    requests: AppointmentRequestsUiState,
    actions: AppointmentRequestsActions,
    messages: SnackbarHostState,
) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
) {
    val customer = request.customer
    val name = fullName(customer.firstName, customer.lastName)
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RequestCustomer(request, messages, Modifier.weight(1f))
            CallButton(name, customer.phone, messages)
        }
        request.message?.let { Message(it) }
        SlotChoice(request.slots, requests.chosenSlot(request)) { actions.onChoose(request.id, it) }
        ShowDayButton(name) { actions.onShowDay(request.id) }
        AnswerButtons(
            request,
            requests,
            AnswerActions(onAccept = { actions.onAccept(request.id) }, onRefuse = { actions.onRefuse(request.id) }),
            messages,
        )
        Text(
            text = stringResource(R.string.callback_request_sent, sentText(request.sentAt)),
            style = MaterialTheme.typography.bodySmall,
            color = RamonageTheme.colors.muted,
        )
    }
}

/** Opens the day of the slot chosen in the request of [name]. */
@Composable
private fun ShowDayButton(name: String, onClick: () -> Unit) = AccentOutlinedButton(
    icon = R.drawable.ic_calendar,
    text = stringResource(R.string.appointment_request_show_day),
    description = stringResource(R.string.appointment_request_show_day_of, name),
    onClick = onClick,
)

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
