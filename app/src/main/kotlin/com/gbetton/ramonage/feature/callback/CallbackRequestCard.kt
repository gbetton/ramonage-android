package com.gbetton.ramonage.feature.callback

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.FRANCE
import com.gbetton.ramonage.feature.customers.AccentTag
import com.gbetton.ramonage.feature.customers.CallButton
import com.gbetton.ramonage.feature.customers.CallCard
import com.gbetton.ramonage.feature.customers.RoundButton
import com.gbetton.ramonage.feature.customers.dialIntent
import com.gbetton.ramonage.feature.customers.fullName
import com.gbetton.ramonage.feature.customers.label
import com.gbetton.ramonage.feature.customers.rememberOpener
import com.gbetton.ramonage.feature.customers.sortName
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A request: all that the visitor gave, the button that calls them, and the one that marks the request as handled, as
 * swiping the card to the left does.
 *
 * @param handling whether the request is being marked as handled: the button waits.
 * @param failed whether it could not be marked, true until the user is told.
 */
@Composable
internal fun RequestCard(
    request: CallbackRequest,
    handling: Boolean,
    failed: Boolean,
    onHandled: () -> Unit,
    messages: SnackbarHostState,
) = SwipeToHandle(handling, failed, onHandled) {
    val name = fullName(request.firstName, request.lastName)
    CallCard(
        buttons = {
            CallButton(name, request.phone, messages)
            RoundButton(
                icon = R.drawable.ic_check,
                label = stringResource(R.string.callback_request_mark_handled, name),
                tint = RamonageTheme.colors.freeText,
                enabled = !handling,
                onClick = onHandled,
            )
        },
        summary = { RequestSummary(request, messages, it) },
    )
}

/** What the visitor gave, and when. */
@Composable
private fun RequestSummary(request: CallbackRequest, messages: SnackbarHostState, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = sortName(request.lastName, request.firstName),
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        PhoneNumber(request.phone, messages)
        Text(
            text = request.town,
            style = MaterialTheme.typography.bodyMedium,
            color = RamonageTheme.colors.secondary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            request.services.forEach { AccentTag(stringResource(it.label())) }
        }
        if (request.inserts.isNotEmpty()) {
            Text(
                text = stringResource(R.string.callback_request_inserts, insertsText(request.inserts)),
                style = MaterialTheme.typography.bodySmall,
                color = RamonageTheme.colors.secondary,
            )
        }
        Text(
            text = stringResource(R.string.callback_request_sent, sentText(request.sentAt)),
            style = MaterialTheme.typography.bodySmall,
            color = RamonageTheme.colors.muted,
        )
    }
}

/** The number, which opens the dialer as the round button does. */
@Composable
private fun PhoneNumber(phone: String, messages: SnackbarHostState) {
    val open = rememberOpener(messages)
    Text(
        text = phone,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
        color = RamonageTheme.colors.accentText,
        modifier =
        Modifier.clickable(onClickLabel = stringResource(R.string.customer_call), role = Role.Button) {
            open(dialIntent(phone))
        },
    )
}

/** "bois, gaz": the insert types, in a sentence. */
@Composable
private fun insertsText(inserts: List<InsertType>): String =
    inserts.map { stringResource(it.label()).lowercase(Locale.FRENCH) }.joinToString(", ")

@StringRes
private fun ServiceKind.label(): Int = when (this) {
    ServiceKind.CHIMNEY_SWEEPING -> R.string.service_chimney_sweeping
    ServiceKind.ROOF_CLEANING -> R.string.service_roof_cleaning
}

/** "jeu. 24 déc. 2026, 11 h 30", or "9 h" on the hour: when a request was sent, in France, written as on the web. */
internal fun sentText(sentAt: OffsetDateTime): String {
    val inFrance = sentAt.atZoneSameInstant(FRANCE)
    return inFrance.format(if (inFrance.minute == 0) SENT_ON_THE_HOUR else SENT)
}

private val SENT = DateTimeFormatter.ofPattern("EEE d MMM yyyy, H 'h' mm", Locale.FRENCH)
private val SENT_ON_THE_HOUR = DateTimeFormatter.ofPattern("EEE d MMM yyyy, H 'h'", Locale.FRENCH)
