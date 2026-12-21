package com.gbetton.ramonage.feature.appointments

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.dialIntent
import com.gbetton.ramonage.feature.customers.fullName
import com.gbetton.ramonage.feature.customers.mapsIntent
import com.gbetton.ramonage.feature.customers.rememberOpener

/**
 * The icon buttons of an appointment of the agenda: call its customer, open the customer's details, get the
 * directions to the address. The call is greyed out without a phone number, and the directions without an address; a
 * phone or a map that cannot be opened is told in [messages]. Each label names the customer, as the agenda shows
 * several of them.
 */
@Composable
fun AppointmentButtons(appointment: Appointment, messages: SnackbarHostState, onOpenCustomer: (String) -> Unit) {
    val customer = appointment.customer
    val name = fullName(customer.firstName, customer.lastName)
    val open = rememberOpener(messages)
    val hasPhone = customer.phone.isNotBlank()
    // Narrower than the usual 48 dp, so that the icons stay close together; still 48 dp tall.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides ICON_WIDTH) {
        Row {
            IconAction(
                icon = R.drawable.ic_phone,
                label =
                stringResource(if (hasPhone) R.string.customer_call_named else R.string.customer_call_no_phone, name),
                enabled = hasPhone,
            ) { open(dialIntent(customer.phone)) }
            IconAction(
                icon = R.drawable.ic_customer,
                label = stringResource(R.string.appointment_open_customer, name),
                enabled = true,
            ) { onOpenCustomer(customer.id) }
            IconAction(
                icon = R.drawable.ic_map_pin,
                label = stringResource(R.string.appointment_directions, name),
                enabled = customer.address.isNotBlank(),
            ) { open(mapsIntent(customer.address)) }
        }
    }
}

/** An icon of 20 dp, without a frame, in a touch target of 36 by 48 dp. */
@Composable
private fun IconAction(@DrawableRes icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(width = ICON_WIDTH, height = 48.dp)) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            tint =
            if (enabled) {
                RamonageTheme.colors.accentText
            } else {
                RamonageTheme.colors.muted.copy(alpha = DISABLED_ALPHA)
            },
            modifier = Modifier.size(20.dp),
        )
    }
}

private const val DISABLED_ALPHA = 0.45f
private val ICON_WIDTH = 36.dp
