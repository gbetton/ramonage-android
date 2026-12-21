package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/**
 * The day chosen in the form, drawn as the agenda draws a day: each free half hour sets the start when tapped; it is
 * green when near another appointment of its half-day, pale orange otherwise. A half hour during an absence is hatched
 * in gray, with the text of the absence, and can still be chosen. Each appointment shows its customer, its town, the
 * road to the next appointment of the day, and, just before or after a free half hour, the road to the customer chosen.
 */
@Composable
fun DaySlots(state: AppointmentFormUiState, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val values = state.values ?: return
    val schedule = state.day(values.date) ?: return
    val segments = schedule.slots()
    // Without proximity, every free slot is shown as near: green, as before the roads are known.
    val near = state.isNear?.let { nearSlots(segments, schedule.hours, it) }
    val besideFree = besideFreeSlots(segments).map { it.id }.toSet()
    val text: @Composable (Road?) -> String? = { road ->
        val travel = state.travel
        if (road == null || travel == null) null else roadText(road, travel)
    }
    val picking =
        SlotPicking(
            chosen = values.start,
            near = near,
            absences = schedule.absences,
            onPick = onPick,
            road = { text(if (it.id in besideFree) state.roads[it.customer.id] else null) },
        )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = dayTitleText(values.date),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = RamonageTheme.colors.secondary,
        )
        DayGrid(segments, DayGridActions(picking = picking, travelToNext = { text(state.roadToNext(it.id)) }))
    }
}
