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
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/** A chip of a [ChoiceGroup]: the value it stands for, its text, and whether it is chosen. */
internal data class Choice<T>(val value: T, val text: String, val chosen: Boolean)

/** The chips of a [ChoiceGroup], under their label. */
internal data class Choices<T>(val label: String, val items: List<Choice<T>>)

/** Chips to tap, as on the web; the chosen ones turn orange with a check mark. */
@Composable
internal fun <T> ChoiceGroup(choices: Choices<T>, onToggle: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = choices.label, style = MaterialTheme.typography.labelLarge, color = RamonageTheme.colors.secondary)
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
                        borderColor = RamonageTheme.colors.controlOutline,
                        selectedBorderColor = RamonageTheme.colors.accent,
                    ),
                )
            }
        }
    }
}

private const val SELECTED_ALPHA = 0.18f
