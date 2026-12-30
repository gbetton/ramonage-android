package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.feature.customers.Choice
import com.gbetton.ramonage.feature.customers.ChoiceGroup
import com.gbetton.ramonage.feature.customers.Choices
import com.gbetton.ramonage.feature.customers.label
import com.gbetton.ramonage.feature.customers.toggled

/** What the appointment is for: one service or both, as on the web. Without any, it says at once that one is needed. */
@Composable
internal fun ServicesField(state: AppointmentFormUiState, viewModel: AppointmentFormViewModel) {
    val values = state.values ?: return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChoiceGroup(
            Choices(
                label = stringResource(R.string.appointment_form_services),
                items = ServiceKind.entries.map { Choice(it, stringResource(it.label()), it in values.services) },
            ),
        ) { viewModel.change(values.copy(services = toggled(ServiceKind.entries, values.services, it))) }
        if (values.services.isEmpty()) {
            Text(
                text = stringResource(R.string.appointment_form_services_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
