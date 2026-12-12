package com.gbetton.ramonage.feature.customers

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberLight
import com.gbetton.ramonage.core.ui.theme.Stone400
import kotlinx.coroutines.launch

/** What the details screen asks of the app: load the customers again, go back, change the customer. */
class CustomerDetailActions(val onRefresh: () -> Unit, val onBack: () -> Unit, val onEdit: () -> Unit)

/** *Appeler* and *Itinéraire*, each one off when its phone or address is missing. */
@Composable
internal fun QuickActions(customer: Customer, messages: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val unavailable = stringResource(R.string.customer_action_unavailable)
    val open = { intent: Intent ->
        if (!context.tryStart(intent)) scope.launch { messages.showSnackbar(unavailable) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
            tint = if (enabled) EmberLight else Stone400,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** The dialer, with [phone] ready to call: the call itself is left to the user. */
fun dialIntent(phone: String) = Intent(Intent.ACTION_DIAL, "tel:${phone.filter { it.isDigit() || it == '+' }}".toUri())

/** Google Maps, in directions mode from where the user is to [address]; a browser when the app is not installed. */
fun mapsIntent(address: String) =
    Intent(Intent.ACTION_VIEW, "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(address)}".toUri())

/** Opens [intent]; false when no app on the device can. */
fun Context.tryStart(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}
