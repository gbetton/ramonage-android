package com.gbetton.ramonage.feature.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/** A chip of a [ChoiceGroup]: the value it stands for, its text, and whether it is chosen. */
internal data class Choice<T>(val value: T, val text: String, val chosen: Boolean)

/** The chips of a [ChoiceGroup], under their label and an optional hint. */
internal data class Choices<T>(val label: String, val items: List<Choice<T>>, val hint: String? = null)

/**
 * Chips to tap, as on the web; the chosen ones turn orange with a check mark. A focus requested on [modifier] goes
 * to the first chip.
 */
@Composable
internal fun <T> ChoiceGroup(
    choices: Choices<T>,
    error: FieldError?,
    modifier: Modifier = Modifier,
    onToggle: (T) -> Unit,
) {
    val outline = if (error != null) MaterialTheme.colorScheme.error else RamonageTheme.colors.controlOutline
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = choices.label, style = MaterialTheme.typography.labelLarge, color = RamonageTheme.colors.secondary)
        choices.hint?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = RamonageTheme.colors.muted)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.items.forEach { (value, text, chosen) ->
                FilterChip(
                    selected = chosen,
                    onClick = { onToggle(value) },
                    label = { Text(text) },
                    leadingIcon =
                    if (chosen) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(16.dp)) }
                    } else {
                        null
                    },
                    shape = CircleShape,
                    colors =
                    FilterChipDefaults.filterChipColors(
                        labelColor = RamonageTheme.colors.strong,
                        selectedContainerColor = EmberBright.copy(alpha = SELECTED_ALPHA),
                        selectedLabelColor = RamonageTheme.colors.accentText,
                        selectedLeadingIconColor = RamonageTheme.colors.accentText,
                    ),
                    border =
                    FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = chosen,
                        borderColor = outline,
                        selectedBorderColor = RamonageTheme.colors.accent,
                    ),
                )
            }
        }
        error?.let {
            Text(
                text = stringResource(it.message()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private const val SELECTED_ALPHA = 0.18f
