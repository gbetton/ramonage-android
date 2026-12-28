package com.gbetton.ramonage.feature.customers

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import kotlinx.coroutines.launch

/**
 * What the list asks of the app besides the customers: open the details of the customer of this id, open the form to
 * add one.
 */
class CustomerListActions(val onOpen: (String) -> Unit, val onAdd: () -> Unit)

/**
 * What the details screen asks of the app: load the customers again, go back, change the customer, add an
 * appointment for it, and the card of its appointments, last of its details.
 */
class CustomerDetailActions(
    val onRefresh: () -> Unit,
    val onBack: () -> Unit,
    val onEdit: () -> Unit,
    val onNewAppointment: () -> Unit = {},
    val appointments: @Composable () -> Unit = {},
)

/**
 * *Appeler* and *Itinéraire*, each one off when its phone or address is missing, and *Rendez-vous*, which adds an
 * appointment for the customer.
 */
@Composable
internal fun QuickActions(customer: Customer, messages: SnackbarHostState, onNewAppointment: () -> Unit) {
    val open = rememberOpener(messages)
    val newAppointment = stringResource(R.string.appointment_new_for, customer.fullName)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickAction(R.string.customer_call, R.drawable.ic_phone, customer.phone.isNotBlank(), Modifier.weight(1f)) {
            open(dialIntent(customer.phone))
        }
        QuickAction(
            R.string.customer_directions,
            R.drawable.ic_map_pin,
            customer.address.isNotBlank(),
            Modifier.weight(1f),
        ) {
            open(mapsIntent(customer.address))
        }
        QuickAction(
            R.string.appointment_new_short,
            R.drawable.ic_calendar,
            true,
            Modifier.weight(1f).semantics { contentDescription = newAppointment },
            onNewAppointment,
        )
    }
}

@Composable
private fun QuickAction(
    @StringRes label: Int,
    @DrawableRes icon: Int,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(12.dp),
        // Three side by side: less room around their texts.
        contentPadding = PaddingValues(horizontal = 4.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors =
        ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (enabled) RamonageTheme.colors.accentText else RamonageTheme.colors.muted,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/**
 * Opens an intent of another app, such as the dialer; when no app on the device can, [messages] says so.
 */
@Composable
internal fun rememberOpener(messages: SnackbarHostState): (Intent) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val unavailable = stringResource(R.string.customer_action_unavailable)
    return { intent -> if (!context.tryStart(intent)) scope.launch { messages.showSnackbar(unavailable) } }
}

/**
 * The round button of a card of a list that calls [name] at [phone]; greyed out when it has no phone number. Its label
 * says the name, as the list shows several of them.
 */
@Composable
internal fun CallButton(name: String, phone: String, messages: SnackbarHostState) {
    val open = rememberOpener(messages)
    val enabled = phone.isNotBlank()
    RoundButton(
        icon = R.drawable.ic_phone,
        label = stringResource(if (enabled) R.string.customer_call_named else R.string.customer_call_no_phone, name),
        tint = RamonageTheme.colors.accentText,
        enabled = enabled,
    ) {
        open(dialIntent(phone))
    }
}

/** A round button of a card of a list, greyed out when not [enabled]. */
@Composable
internal fun RoundButton(
    @DrawableRes icon: Int,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OutlinedIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        border = BorderStroke(
            1.dp,
            if (enabled) RamonageTheme.colors.strongOutline else MaterialTheme.colorScheme.outline,
        ),
        colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = MaterialTheme.colorScheme.background),
    ) {
        Icon(
            painterResource(icon),
            contentDescription = label,
            tint = if (enabled) tint else RamonageTheme.colors.muted.copy(alpha = DISABLED_ALPHA),
            modifier = Modifier.size(20.dp),
        )
    }
}

private const val DISABLED_ALPHA = 0.45f

/** The dialer, with [phone] ready to call: the call itself is left to the user. */
fun dialIntent(phone: String) = Intent(Intent.ACTION_DIAL, "tel:${phone.filter { it.isDigit() || it == '+' }}".toUri())

/** Google Maps, in directions mode from where the user is to [address]; a browser when the app is not installed. */
fun mapsIntent(address: String) =
    Intent(Intent.ACTION_VIEW, "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(address)}".toUri())

/** Opens [intent], with the [options] of `ActivityOptions`; false when no app on the device can. */
fun Context.tryStart(intent: Intent, options: Bundle? = null): Boolean = try {
    startActivity(intent, options)
    true
} catch (_: ActivityNotFoundException) {
    false
}
