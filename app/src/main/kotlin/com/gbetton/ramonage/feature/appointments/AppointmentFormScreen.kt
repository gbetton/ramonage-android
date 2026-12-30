package com.gbetton.ramonage.feature.appointments

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.DiscardDialog
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * The form to add or change an appointment, on a screen of its own, as in ramonage-web: its customer, its services,
 * the nearness of the other appointments, the calendar of the month, the slots of the day chosen, the start and the
 * end, then notes, with *Supprimer* and *Enregistrer* at its bottom, or *Créer le rendez-vous* for a new one. Closing
 * it after a change asks for a confirmation.
 *
 * @param suggestions the customers found for the search of the customer of a new appointment.
 * @param onDone called once the form is to close, with what was done, or null when given up.
 */
@Composable
fun AppointmentFormScreen(
    viewModel: AppointmentFormViewModel,
    today: LocalDate,
    suggestions: List<Customer>,
    onDone: (AppointmentFormResult?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    // Not while a save or a deletion runs: closing would drop it, though the back end may have done it.
    val busy = state.saving || state.deleting
    val close = {
        when {
            busy -> Unit
            state.changed -> confirmingDiscard = true
            else -> onDone(null)
        }
    }
    LaunchedEffect(state.done) {
        val date = state.date
        val values = state.values
        if (state.done && date != null && values != null) {
            onDone(AppointmentFormResult(deleted = state.deleted, date, values.date, created = state.isNew))
        }
    }
    BackHandler(onBack = close)
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        FormTop(title = stringResource(formTitle(state)), enabled = !busy, onClose = close)
        HorizontalDivider(color = RamonageTheme.colors.gridLine)
        if (state.values == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            FormFields(state, FormInputs(viewModel, today, suggestions))
            FormButtons(state, viewModel)
        }
    }
    if (confirmingDiscard) {
        DiscardDialog(
            onDiscard = {
                confirmingDiscard = false
                onDone(null)
            },
            onKeep = { confirmingDiscard = false },
        )
    }
    if (state.confirmingDelete) DeleteDialog(state, viewModel)
}

/** The title of the form; that of a change while an appointment to change is loaded. */
private fun formTitle(state: AppointmentFormUiState) =
    if (state.date != null && state.isNew) R.string.appointment_new else R.string.appointment_edit

@Composable
private fun FormTop(title: String, enabled: Boolean, onClose: () -> Unit) {
    Row(
        modifier = Modifier.padding(start = 8.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(onClick = onClose, enabled = enabled) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.close))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** What the fields of the form need besides its state. */
private class FormInputs(
    val viewModel: AppointmentFormViewModel,
    val today: LocalDate,
    val suggestions: List<Customer>,
)

@Composable
private fun ColumnScope.FormFields(state: AppointmentFormUiState, inputs: FormInputs) {
    val viewModel = inputs.viewModel
    val scroll = rememberScrollState()
    LaunchedEffect(state.saveError) { if (state.saveError != null) scroll.animateScrollTo(0) }
    Column(
        modifier = Modifier.weight(1f).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        state.saveError?.let {
            AlertCard(
                title = stringResource(formTitle(state)),
                text =
                stringResource(
                    if (it ==
                        SaveError.CONFLICT
                    ) {
                        R.string.appointment_form_conflict
                    } else {
                        R.string.appointment_form_save_error
                    },
                ),
            )
        }
        state.monthError?.let {
            AlertCard(
                title = stringResource(R.string.appointment_form_date),
                text = stringResource(R.string.appointment_form_month_error),
            )
        }
        CustomerField(state, inputs.suggestions, viewModel)
        ServicesField(state, viewModel)
        NearnessSlider(state, { viewModel.changeSearch(nearness = it) })
        val suggestions by viewModel.nextSlots.collectAsStateWithLifecycle()
        NextSlotsField(suggestions, state) { slot ->
            state.values?.let { viewModel.change(it.copy(date = slot.date)) }
            viewModel.chooseStart(slot.start)
        }
        Field(stringResource(R.string.appointment_form_date)) {
            AvailabilityCalendar(state, inputs.today, viewModel::showMonth) { date ->
                state.values?.let { viewModel.change(it.copy(date = date)) }
            }
        }
        DaySlots(state, viewModel::chooseStart)
        TimeFields(state, viewModel)
        NotesField(state) { notes -> state.values?.let { viewModel.change(it.copy(notes = notes)) } }
    }
}

/** A label above its field. */
@Composable
internal fun Field(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = RamonageTheme.colors.secondary,
        )
        content()
    }
}

@Composable
private fun NearnessSlider(state: AppointmentFormUiState, onChange: (Int) -> Unit) {
    val value = nearnessText(state.travel, state.nearness)
    val slider =
        remember {
            SliderState(
                value = state.nearness.toFloat(),
                steps = NEARNESS_STEPS,
                AppointmentFormUiState.MIN_NEARNESS.toFloat()..AppointmentFormUiState.MAX_NEARNESS.toFloat(),
            )
        }
    Field(stringResource(R.string.appointment_form_nearness)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Slider(
                state = slider,
                onValueChange = {
                    slider.value = it
                    onChange(it.roundToInt())
                },
                colors =
                SliderDefaults.colors(
                    thumbColor = RamonageTheme.colors.accent,
                    activeTrackColor = RamonageTheme.colors.accent,
                    inactiveTrackColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = RamonageTheme.colors.accentText,
                modifier = Modifier.width(64.dp),
            )
        }
    }
}

/** From 10 to 60 by tens: 4 values between the ends. */
private const val NEARNESS_STEPS = 4

@Composable
private fun FormButtons(state: AppointmentFormUiState, viewModel: AppointmentFormViewModel) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!state.isNew) DeleteButton(state, viewModel)
        Button(
            onClick = viewModel::save,
            enabled = !state.saving && !state.deleting,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RamonageTheme.colors.accent,
                contentColor = RamonageTheme.colors.onAccent,
            ),
            modifier = Modifier.weight(1f).height(52.dp),
        ) {
            if (state.saving) {
                CircularProgressIndicator(
                    color = RamonageTheme.colors.onAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.height(20.dp),
                )
            } else {
                Text(
                    stringResource(if (state.isNew) R.string.appointment_create else R.string.appointment_form_save),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun DeleteButton(state: AppointmentFormUiState, viewModel: AppointmentFormViewModel) {
    OutlinedButton(
        onClick = { viewModel.confirmDelete(true) },
        enabled = !state.saving && !state.deleting,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, RamonageTheme.colors.alertBorder),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.height(52.dp),
    ) {
        Text(stringResource(R.string.appointment_form_delete), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DeleteDialog(state: AppointmentFormUiState, viewModel: AppointmentFormViewModel) {
    val customer = state.appointment?.customer ?: return
    val date = state.date ?: return
    AlertDialog(
        onDismissRequest = { if (!state.deleting) viewModel.confirmDelete(false) },
        title = { Text(stringResource(R.string.appointment_delete_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.appointment_delete_text, customer.sortName, dayText(date)),
                )
                if (state.deleteFailed) {
                    Text(stringResource(R.string.appointment_delete_error), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = viewModel::delete,
                enabled = !state.deleting,
                modifier = Modifier.testTag("delete-confirm"),
            ) {
                Text(stringResource(R.string.appointment_form_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.confirmDelete(false) }, enabled = !state.deleting) {
                Text(stringResource(R.string.appointment_delete_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
