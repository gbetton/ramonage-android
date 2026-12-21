package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.fieldColors

/** The start and the end of the appointment, each in a menu of half hours, and how long it lasts. */
@Composable
internal fun TimeFields(state: AppointmentFormUiState, viewModel: AppointmentFormViewModel) {
    val values = state.values ?: return
    val hours = state.months.values.firstOrNull()?.hours ?: return
    val error = state.endError
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) {
                TimeMenu(
                    label = stringResource(R.string.appointment_form_start),
                    choice = TimeChoice(values.start, startOptions(hours, values.start)),
                    onChoose = viewModel::chooseStart,
                    modifier = Modifier.testTag("start"),
                    isError = state.startMissing,
                )
            }
            Box(Modifier.weight(1f)) {
                TimeMenu(
                    label = stringResource(R.string.appointment_form_end),
                    choice = TimeChoice(values.end, endOptions(hours, values.start, values.end)),
                    onChoose = { viewModel.change(values.copy(end = it)) },
                    modifier = Modifier.testTag("end"),
                    isError = error != null,
                )
            }
        }
        val duration = values.duration
        when {
            state.startMissing ->
                Text(
                    text = stringResource(R.string.appointment_form_start_missing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )

            error != null ->
                Text(
                    text =
                    stringResource(
                        if (error == EndError.MISSING) {
                            R.string.appointment_form_end_missing
                        } else {
                            R.string.appointment_form_end_not_after_start
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )

            duration != null ->
                Text(
                    text = stringResource(R.string.appointment_form_duration, durationText(duration)),
                    style = MaterialTheme.typography.bodySmall,
                    color = RamonageTheme.colors.muted,
                )
        }
    }
}

/** The time chosen in a menu, null for none, and the times it offers. */
private class TimeChoice(val value: Int?, val options: List<Int>)

/** A menu of times; [modifier] goes to its field. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeMenu(
    label: String,
    choice: TimeChoice,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = choice.value?.let(::timeText) ?: stringResource(R.string.appointment_form_choose_time),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            isError = isError,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors(),
            modifier = modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.exposedDropdownSize(),
        ) {
            choice.options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(timeText(option)) },
                    onClick = {
                        expanded = false
                        onChoose(option)
                    },
                )
            }
        }
    }
}

/** The notes of the appointment, at most [MAX_NOTES_LENGTH] characters. */
@Composable
internal fun NotesField(state: AppointmentFormUiState, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = state.values?.notes.orEmpty(),
        onValueChange = onChange,
        label = { Text(stringResource(R.string.appointment_form_notes)) },
        minLines = NOTES_LINES,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = RoundedCornerShape(10.dp),
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth().testTag("notes"),
    )
}

private const val NOTES_LINES = 3
