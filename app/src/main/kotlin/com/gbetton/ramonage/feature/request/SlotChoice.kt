package com.gbetton.ramonage.feature.request

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/**
 * The slots of a request, one under the other in order of preference: tapping one that is still free chooses it, the
 * others are struck out.
 *
 * @param chosen the place of the slot chosen, from 0; null without any.
 */
@Composable
internal fun SlotChoice(slots: List<RequestedSlot>, chosen: Int?, onChoose: (Int) -> Unit) {
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        slots.forEachIndexed { place, slot ->
            SlotLine(slot, slot.stateText(place), selected = place == chosen) { onChoose(place) }
        }
    }
}

@Composable
private fun SlotLine(slot: RequestedSlot, state: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .slot(slot, selected, onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.appointment_request_slot, slot.dayText(), slot.timesText()),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = slotColor(slot, selected),
            textDecoration = if (slot.free) null else TextDecoration.LineThrough,
        )
        Text(
            text = state,
            style = MaterialTheme.typography.bodySmall,
            color = if (slot.free) RamonageTheme.colors.secondary else RamonageTheme.colors.muted,
        )
    }
}

/** The text of [slot]: orange once chosen, gray once it cannot be. */
@Composable
internal fun slotColor(slot: RequestedSlot, selected: Boolean) = when {
    selected -> RamonageTheme.colors.accentText
    slot.free -> MaterialTheme.colorScheme.onSurface
    else -> RamonageTheme.colors.muted
}

/** The frame of [slot], which chooses it when tapped, unless it can no longer be given. */
@Composable
internal fun Modifier.slot(slot: RequestedSlot, selected: Boolean, onClick: () -> Unit): Modifier {
    val colors = RamonageTheme.colors
    val framed =
        when {
            selected -> background(colors.accentBackground, SLOT_SHAPE).border(2.dp, colors.accent, SLOT_SHAPE)

            slot.free ->
                background(MaterialTheme.colorScheme.background, SLOT_SHAPE)
                    .border(1.dp, colors.strongOutline, SLOT_SHAPE)

            else -> background(colors.quiet, SLOT_SHAPE)
        }
    return framed.clip(SLOT_SHAPE)
        .selectable(selected, enabled = slot.free, role = Role.RadioButton, onClick = onClick)
}

private val SLOT_SHAPE = RoundedCornerShape(10.dp)
