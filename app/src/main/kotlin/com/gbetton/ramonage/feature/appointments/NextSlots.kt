package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * *Prochains créneaux*, as on the web: the earliest free slot, in orange like a free slot, and the earliest near
 * another appointment, in green like a near slot, one under the other. Tapping one fills in the day and the start;
 * when a suggestion cannot be given, its place says why, in gray, and cannot be tapped.
 */
@Composable
internal fun NextSlotsField(suggestions: NextSlots?, state: AppointmentFormUiState, onPick: (SuggestedSlot) -> Unit) {
    suggestions ?: return
    val lastDay = suggestions.lastDay.format(DAY_AND_MONTH)
    Field(stringResource(R.string.appointment_form_next_slots)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Suggestion(
                suggestion = suggestions.earliest,
                label = stringResource(R.string.appointment_form_next_earliest),
                none = stringResource(R.string.appointment_form_next_none, lastDay),
                colors = SuggestionColors(
                    RamonageTheme.colors.accentBackground,
                    RamonageTheme.colors.accent,
                    RamonageTheme.colors.accentText,
                ),
                onPick = onPick,
            )
            Suggestion(
                suggestion = suggestions.near,
                label = stringResource(R.string.appointment_form_next_near, nearnessText(state.travel, state.nearness)),
                none = stringResource(R.string.appointment_form_next_none_near, lastDay),
                colors = SuggestionColors(
                    RamonageTheme.colors.freeBackground,
                    RamonageTheme.colors.freeBorder,
                    RamonageTheme.colors.freeText,
                ),
                onPick = onPick,
            )
        }
    }
}

/** "10 km" or "10 min", as the planning settings compare the roads: the distance until they are known. */
@Composable
internal fun nearnessText(travel: Travel?, nearness: Int): String = stringResource(
    if (travel == Travel.TIME) R.string.appointment_form_nearness_time else R.string.appointment_form_nearness_distance,
    nearness,
)

private class SuggestionColors(val background: Color, val border: Color, val content: Color)

@Composable
private fun Suggestion(
    suggestion: Suggestion,
    label: String,
    none: String,
    colors: SuggestionColors,
    onPick: (SuggestedSlot) -> Unit,
) {
    val modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
    if (suggestion is Suggestion.Slot) {
        Surface(
            onClick = { onPick(suggestion.slot) },
            modifier = modifier,
            shape = SHAPE,
            color = colors.background,
            border = BorderStroke(1.dp, colors.border),
        ) {
            Lines(label, slotText(suggestion.slot), colors.content, FontWeight.Bold)
        }
    } else {
        val status =
            when (suggestion) {
                Suggestion.None -> none
                Suggestion.NoCustomer -> stringResource(R.string.appointment_form_next_no_customer)
                else -> stringResource(R.string.appointment_form_next_searching)
            }
        val frame = RamonageTheme.colors.strongOutline
        Column(
            modifier =
            modifier
                .clip(SHAPE)
                .background(RamonageTheme.colors.quiet)
                .drawBehind {
                    drawRoundRect(
                        color = frame,
                        cornerRadius = CornerRadius(RADIUS.toPx()),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(DASHES)),
                    )
                }
                .semantics(mergeDescendants = true) {},
        ) {
            Lines(
                label,
                status,
                RamonageTheme.colors.secondary,
                FontWeight.Normal,
                labelColor = RamonageTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun Lines(label: String, value: String, color: Color, weight: FontWeight, labelColor: Color = color) {
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = color, fontWeight = weight)
    }
}

/** "Mar. 15 déc. · 08:30": the day and the start of a suggested slot. */
internal fun slotText(slot: SuggestedSlot): String =
    "${slot.date.format(SUGGESTED_DAY).replaceFirstChar { it.uppercase(Locale.FRENCH) }} · ${timeText(slot.start)}"

private val SUGGESTED_DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
private val DAY_AND_MONTH = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)
private val RADIUS = 12.dp
private val SHAPE = RoundedCornerShape(RADIUS)
private val DASHES = floatArrayOf(12f, 8f)
