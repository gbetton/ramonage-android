package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.DetailField
import com.gbetton.ramonage.feature.customers.DetailSection
import com.gbetton.ramonage.feature.customers.DetailValue
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The card *Rendez-vous*, last of a customer's details: its next appointment, which opens its form, and its last one,
 * as on the web, then *Historique des rendez-vous*. Without a next appointment, its row stays empty; without a past
 * one, neither the last one nor the history are shown. While the dates are not known, the rows show "—" and the
 * history stays reachable.
 */
@Composable
fun CustomerAppointmentsCard(state: AppointmentDatesUiState, actions: CustomerAppointmentsActions) {
    val dates = state.dates
    val missing = stringResource(R.string.customer_missing)
    DetailSection(stringResource(R.string.customer_appointments)) {
        DetailField(stringResource(R.string.customer_appointments_next)) {
            when (val next = dates?.next) {
                null -> DetailValue(if (dates == null) missing else "")
                else -> NextAppointment(next) { actions.onEdit(next) }
            }
        }
        val last = dates?.last
        if (dates == null || last != null) {
            DetailField(stringResource(R.string.customer_appointments_last)) {
                DetailValue(last?.let(::startText) ?: missing)
            }
            HistoryButton(actions.onHistory)
        }
    }
}

/**
 * What the card asks of the app: open the form of the next appointment, open the history of the customer's
 * appointments.
 */
class CustomerAppointmentsActions(val onEdit: (AppointmentStart) -> Unit, val onHistory: () -> Unit)

/** The next appointment, in orange with a pencil: tapped, it opens its form. */
@Composable
private fun NextAppointment(next: AppointmentStart, onEdit: () -> Unit) {
    val text = startText(next)
    val label = stringResource(R.string.customer_appointments_edit, text)
    Row(
        modifier =
        Modifier
            // The touch target of Material and of the accessibility rules of Android.
            .heightIn(min = 48.dp)
            .clickable(onClick = onEdit)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { onEdit().let { true } }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = RamonageTheme.colors.accentText,
        )
        Icon(
            painterResource(R.drawable.ic_edit),
            contentDescription = null,
            tint = RamonageTheme.colors.accentText,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** *Historique des rendez-vous*, inside the card: opens the appointment history of the customer. */
@Composable
private fun HistoryButton(onHistory: () -> Unit) {
    OutlinedButton(
        onClick = onHistory,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors =
        ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(
            painterResource(R.drawable.ic_calendar),
            contentDescription = null,
            tint = RamonageTheme.colors.accentText,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.customer_history_open),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** "jeu. 17 déc. 2026 · 14:00": when an appointment starts. */
internal fun startText(start: AppointmentStart): String = "${start.date.format(START_DAY)} · ${timeText(start.start)}"

private val START_DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.FRENCH)
