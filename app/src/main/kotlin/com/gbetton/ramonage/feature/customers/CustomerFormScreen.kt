package com.gbetton.ramonage.feature.customers

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gbetton.ramonage.R
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/**
 * The form to add a customer, or to change one, on a screen of its own: contact details, installation, then notes,
 * with *Enregistrer* at its bottom. Closing it after a change asks for a confirmation, as on the web.
 *
 * @param isNew whether the form adds a customer, or changes one.
 * @param onDone called once the form is to close, with the customer saved, or null when given up.
 */
@Composable
fun CustomerFormScreen(
    viewModel: CustomerFormViewModel,
    isNew: Boolean,
    onDone: (Customer?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    val close = { if (state.changed) confirmingDiscard = true else onDone(null) }
    LaunchedEffect(state.saved) { state.saved?.let(onDone) }
    // The back gesture acts as the close button: it asks first after a change, and always closes the form, so that
    // the next opening starts again from the customer.
    BackHandler(onBack = close)
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = close) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.close))
            }
            Text(
                text = stringResource(if (isNew) R.string.customer_new else R.string.customer_edit),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        }
        if (state.opened == null) {
            // The customer changed is still loading, after the app was restarted on its form.
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            CustomerFormContent(state, viewModel)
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
}

/** The fields of the form and its button; [viewModel] takes every change. */
@Composable
private fun ColumnScope.CustomerFormContent(state: CustomerFormUiState, viewModel: CustomerFormViewModel) {
    val scroll = rememberScrollState()
    val focus = remember { CustomerField.entries.associateWith { FocusRequester() } }
    LaunchedEffect(state.saveError) { if (state.saveError != null) scroll.animateScrollTo(0) }
    Column(
        modifier = Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        state.saveError?.let {
            AlertCard(
                title = stringResource(R.string.customer_form_save_error_title),
                text = stringResource(R.string.customer_form_save_error),
            )
        }
        ContactFields(state, viewModel, focus)
        InstallationFields(state, viewModel, focus)
        SectionTitle(R.string.customer_notes)
        TextInput(
            value = state.values.notes,
            onValueChange = { viewModel.change(CustomerField.NOTES, state.values.copy(notes = it)) },
            field = CustomerField.NOTES,
            error = null,
            focus = focus,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Button(
        onClick = { viewModel.save()?.let { focus.getValue(it).requestFocus() } },
        enabled = !state.saving,
        modifier =
        Modifier
            .imePadding()
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = RamonageTheme.colors.accent,
            contentColor = RamonageTheme.colors.onAccent,
        ),
    ) {
        if (state.saving) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = RamonageTheme.colors.onAccent,
            )
        } else {
            Text(text = stringResource(R.string.customer_form_save), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ContactFields(
    state: CustomerFormUiState,
    viewModel: CustomerFormViewModel,
    focus: Map<CustomerField, FocusRequester>,
) {
    val values = state.values
    SectionTitle(R.string.customer_contact)
    TextInput(
        value = values.firstName,
        onValueChange = { viewModel.change(CustomerField.FIRST_NAME, values.copy(firstName = it)) },
        field = CustomerField.FIRST_NAME,
        error = state.errors[CustomerField.FIRST_NAME],
        focus = focus,
    )
    TextInput(
        value = values.lastName,
        onValueChange = { viewModel.change(CustomerField.LAST_NAME, values.copy(lastName = it)) },
        field = CustomerField.LAST_NAME,
        error = state.errors[CustomerField.LAST_NAME],
        focus = focus,
    )
    PhoneInput(values.phone, state.errors[CustomerField.PHONE], focus) {
        viewModel.change(CustomerField.PHONE, values.copy(phone = it))
    }
    TextInput(
        value = values.email,
        onValueChange = { viewModel.change(CustomerField.EMAIL, values.copy(email = it)) },
        field = CustomerField.EMAIL,
        error = state.errors[CustomerField.EMAIL],
        focus = focus,
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextInput(
            value = values.address,
            onValueChange = viewModel::changeAddress,
            field = CustomerField.ADDRESS,
            error = state.errors[CustomerField.ADDRESS],
            focus = focus,
        )
        if (state.suggestions.isNotEmpty()) AddressSuggestions(state.suggestions, viewModel::pickAddress)
    }
}

@Composable
private fun InstallationFields(
    state: CustomerFormUiState,
    viewModel: CustomerFormViewModel,
    focus: Map<CustomerField, FocusRequester>,
) {
    val values = state.values
    SectionTitle(R.string.customer_installation)
    ChoiceGroup(
        Choices(
            label = stringResource(CustomerField.INSERTS.label()),
            hint = stringResource(R.string.customer_form_inserts_hint),
            items = InsertType.entries.map { Choice(it, stringResource(it.label()), it in values.inserts) },
        ),
        error = state.errors[CustomerField.INSERTS],
        modifier = Modifier.focusRequester(focus.getValue(CustomerField.INSERTS)),
    ) {
        viewModel.change(CustomerField.INSERTS, values.copy(inserts = toggled(InsertType.entries, values.inserts, it)))
    }
    ChoiceGroup(
        Choices(
            label = stringResource(R.string.customer_flue_pipe),
            items =
            listOf(
                Choice(true, stringResource(R.string.yes), values.fluePipe),
                Choice(false, stringResource(R.string.no), !values.fluePipe),
            ),
        ),
        error = null,
    ) { viewModel.change(null, values.copy(fluePipe = it)) }
    ChoiceGroup(
        Choices(
            label = stringResource(CustomerField.HEATING_SYSTEMS.label()),
            items =
            HeatingSystemType.entries.map { Choice(it, stringResource(it.label()), it in values.heatingSystems) },
        ),
        error = state.errors[CustomerField.HEATING_SYSTEMS],
        modifier = Modifier.focusRequester(focus.getValue(CustomerField.HEATING_SYSTEMS)),
    ) {
        viewModel.change(
            CustomerField.HEATING_SYSTEMS,
            values.copy(heatingSystems = toggled(HeatingSystemType.entries, values.heatingSystems, it)),
        )
    }
}

@Composable
private fun SectionTitle(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        color = RamonageTheme.colors.accentText,
        modifier = Modifier.padding(top = 6.dp).semantics { heading() },
    )
}

@Composable
private fun TextInput(
    field: CustomerField,
    value: String,
    onValueChange: (String) -> Unit,
    error: FieldError?,
    focus: Map<CustomerField, FocusRequester>,
) {
    // Only the notes take several lines.
    val singleLine = field != CustomerField.NOTES
    val keyboardType = if (field == CustomerField.EMAIL) KeyboardType.Email else KeyboardType.Text
    OutlinedTextField(
        value = value,
        onValueChange = { typed -> onValueChange(field.maxLength?.let { typed.take(it) } ?: typed) },
        modifier = Modifier.fillMaxWidth().focusRequester(focus.getValue(field)),
        label = { Text(stringResource(field.label())) },
        isError = error != null,
        supportingText = error?.let { { Text(stringResource(it.message())) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else NOTES_LINES,
        keyboardOptions =
        KeyboardOptions(
            capitalization =
            if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            keyboardType = keyboardType,
        ),
        shape = RoundedCornerShape(10.dp),
        colors = fieldColors(),
    )
}

/** The phone, given its spaces as it is typed, the caret staying after the same digits. */
@Composable
private fun PhoneInput(
    phone: String,
    error: FieldError?,
    focus: Map<CustomerField, FocusRequester>,
    onPhoneChange: (String) -> Unit,
) {
    var field by remember { mutableStateOf(TextFieldValue(phone, TextRange(phone.length))) }
    if (field.text != phone) field = TextFieldValue(phone, TextRange(phone.length))
    OutlinedTextField(
        value = field,
        onValueChange = { typed ->
            val formatted = formatPhoneInput(typed.text)
            field = TextFieldValue(formatted, TextRange(caretAfterFormat(typed.text, typed.selection.end, formatted)))
            onPhoneChange(formatted)
        },
        modifier = Modifier.fillMaxWidth().focusRequester(focus.getValue(CustomerField.PHONE)),
        label = { Text(stringResource(CustomerField.PHONE.label())) },
        isError = error != null,
        supportingText = error?.let { { Text(stringResource(it.message())) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        shape = RoundedCornerShape(10.dp),
        colors = fieldColors(),
    )
}

@Composable
private fun AddressSuggestions(suggestions: List<String>, onPick: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column {
            Text(
                text = stringResource(R.string.customer_form_address_suggestions),
                style = MaterialTheme.typography.labelSmall,
                color = RamonageTheme.colors.muted,
                modifier = Modifier.padding(start = 14.dp, top = 8.dp, end = 14.dp),
            )
            suggestions.forEach { suggestion ->
                Text(
                    text = suggestion,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onPick(suggestion) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }
    }
}

/** Asks whether to give up the changes of a form. */
@Composable
internal fun DiscardDialog(onDiscard: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.discard_title)) },
        text = { Text(stringResource(R.string.discard_text)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.discard_confirm)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.discard_cancel)) } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
internal fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RamonageTheme.colors.accent,
    unfocusedBorderColor = RamonageTheme.colors.controlOutline,
    focusedLabelColor = RamonageTheme.colors.accentText,
    cursorColor = RamonageTheme.colors.accent,
    errorBorderColor = MaterialTheme.colorScheme.error,
    errorLabelColor = MaterialTheme.colorScheme.error,
    errorSupportingTextColor = MaterialTheme.colorScheme.error,
)

private const val NOTES_LINES = 3
