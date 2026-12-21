package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.Ember
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.EmberDeep
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.core.ui.theme.Stone50
import com.gbetton.ramonage.feature.customers.sortName

/**
 * What the blocks of the day do. [travelToNext] gives the road from an appointment to the next one, if known. In the
 * agenda: [actions] beside each appointment, which opens its form through [onEdit] when tapped elsewhere. In the form
 * of an appointment: [picking] the start among the free half hours.
 */
class DayGridActions(
    val actions: @Composable (Appointment) -> Unit = {},
    val onEdit: ((Appointment) -> Unit)? = null,
    val picking: SlotPicking? = null,
    val travelToNext: @Composable (Appointment) -> String? = { null },
)

/**
 * The start of an appointment picked among the free half hours of the day: [chosen], if any, and the starts [near]
 * another appointment, null while the roads are not known; a half hour during one of [absences] can still be picked.
 * [road] gives the road from an appointment to the customer chosen, if to be shown.
 */
class SlotPicking(
    val chosen: Int?,
    val near: Set<Int>?,
    val absences: List<Absence>,
    val onPick: (Int) -> Unit,
    val road: @Composable (Appointment) -> String?,
)

/**
 * The day as a column, like a day of ramonage-web's agenda: the hours on the left, then each appointment as an orange
 * block as tall as it lasts, each free half hour in green, the absences and the break in gray.
 */
@Composable
fun DayGrid(segments: List<DaySegment>, actions: DayGridActions, modifier: Modifier = Modifier) {
    if (segments.isEmpty()) return
    val first = segments.first().start
    val last = segments.last().end
    val y = { minutes: Int -> HALF_HOUR_HEIGHT * (minutes - first) / SLOT_MINUTES }
    Box(modifier = modifier.fillMaxWidth().height(y(last))) {
        var line = (first + SLOT_MINUTES - 1) / SLOT_MINUTES * SLOT_MINUTES
        while (line < last) {
            HourLine(line, everyHalfHour = actions.picking != null, Modifier.offset(y = y(line)))
            line += SLOT_MINUTES
        }
        segments.forEach { segment ->
            val top = y(segment.start)
            val height = y(segment.end) - top
            Box(
                modifier =
                Modifier.offset(y = top + BLOCK_GAP / 2)
                    .padding(start = HOURS_WIDTH + BLOCK_GAP)
                    .fillMaxWidth()
                    // Tall enough for two lines of text and the buttons, should a block last less than half an hour.
                    .height(maxOf(height - BLOCK_GAP, MIN_BLOCK_HEIGHT)),
            ) {
                Segment(segment, short = segment.end - segment.start <= SLOT_MINUTES, actions)
            }
        }
    }
}

/**
 * A line across the column each half hour, with the time at each hour, or [everyHalfHour] in the form, where the
 * blocks do not repeat their times.
 */
@Composable
private fun HourLine(minutes: Int, everyHalfHour: Boolean, modifier: Modifier) {
    Box(modifier = modifier.fillMaxWidth()) {
        if (everyHalfHour || minutes % (2 * SLOT_MINUTES) == 0) {
            Text(
                text = timeText(minutes),
                modifier = Modifier.width(HOURS_WIDTH),
                style = MaterialTheme.typography.labelSmall,
                color = RamonageTheme.colors.muted,
            )
        }
        HorizontalDivider(modifier = Modifier.padding(start = HOURS_WIDTH), color = RamonageTheme.colors.gridLine)
    }
}

@Composable
private fun Segment(segment: DaySegment, short: Boolean, actions: DayGridActions) {
    val picking = actions.picking
    val absence = picking?.absences?.find { it.covers(segment.start) }
    when (segment) {
        is DaySegment.Booked -> AppointmentBlock(segment.appointment, short, actions)

        is DaySegment.Free if picking != null && absence != null ->
            AbsenceBlock(DaySegment.Absent(segment.start, segment.end, absence), short = true, picking)

        is DaySegment.Free -> FreeSlot(segment.start, picking)

        is DaySegment.Absent -> AbsenceBlock(segment, short)

        is DaySegment.Break ->
            Box(
                modifier = Modifier.fillMaxSize().clip(BLOCK_SHAPE).background(RamonageTheme.colors.quiet),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.appointments_break),
                    style = MaterialTheme.typography.labelMedium,
                    color = RamonageTheme.colors.muted,
                )
            }

        is DaySegment.Outside -> Unit
    }
}

/**
 * An appointment: its time slot, or only its start when it lasts half an hour or less, its customer, then its town and
 * the road to the next one. On its right, the actions in the agenda, or the road to the customer chosen in the form.
 * Tapped elsewhere than on the actions, it opens its form.
 */
@Composable
private fun AppointmentBlock(appointment: Appointment, short: Boolean, actions: DayGridActions) {
    val customer = appointment.customer
    val edit = stringResource(R.string.appointment_edit_open, customer.sortName)
    val onEdit = actions.onEdit
    val road = actions.picking?.road(appointment)
    val travel = actions.travelToNext(appointment)
    // In the form, the times are on the left of the column.
    val timed = actions.picking == null
    Surface(
        modifier =
        Modifier
            .fillMaxSize()
            .clip(BLOCK_SHAPE)
            .then(if (onEdit == null) Modifier else Modifier.clickable(onClickLabel = edit) { onEdit(appointment) })
            .semantics { testTag = "appointment-${appointment.id}" },
        shape = BLOCK_SHAPE,
        color = RamonageTheme.colors.accentBackground,
        border = BorderStroke(1.dp, RamonageTheme.colors.accentBorder),
    ) {
        Row(modifier = Modifier.padding(start = 10.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = if (short) 2.dp else 6.dp),
                // In the middle of the block, however long, beside the icons.
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
            ) {
                val name = buildAnnotatedString {
                    if (short && timed) {
                        withStyle(SpanStyle(color = RamonageTheme.colors.accentText)) {
                            append(timeText(appointment.start))
                        }
                        append("  ")
                    }
                    append(customer.sortName)
                }
                if (!short && timed) {
                    Text(
                        text = "${timeText(appointment.start)} – ${timeText(appointment.end)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = RamonageTheme.colors.accentText,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TownLine(customer.town, travel)
            }
            if (road != null) RoadToCustomer(road)
            actions.actions(appointment)
        }
    }
}

/** The town, then [travel], the road to the next appointment, if known: a long town is cut, never the road. */
@Composable
private fun TownLine(town: String, travel: String?) {
    Row {
        Text(
            text = town,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodySmall,
            color = RamonageTheme.colors.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (travel != null) {
            val description = stringResource(R.string.appointments_travel_to_next, travel)
            Text(
                text = " · $travel ↓",
                modifier = Modifier.semantics { contentDescription = description },
                style = MaterialTheme.typography.bodySmall,
                color = RamonageTheme.colors.accentText,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** [road], the road to the customer chosen in the form, in a white pill. */
@Composable
private fun RoadToCustomer(road: String) {
    val description = stringResource(R.string.day_slots_road_to_customer, road)
    Text(
        text = "$road →",
        modifier =
        Modifier
            .padding(horizontal = 8.dp)
            .background(Stone50, RoundedCornerShape(percent = 50))
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .semantics { contentDescription = description },
        style = MaterialTheme.typography.labelMedium,
        color = EmberDeep,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

/**
 * A free half hour, in a dashed green frame. In the form, tapping it sets the start: it is pale orange when not near
 * another appointment, and orange when chosen.
 */
@Composable
private fun FreeSlot(start: Int, picking: SlotPicking?) {
    val chosen = picking?.chosen == start
    val far = picking?.near?.let { start !in it } == true
    val (background, frame, content) =
        when {
            chosen -> Triple(
                Ember.copy(alpha = CHOSEN_ALPHA),
                RamonageTheme.colors.accent,
                MaterialTheme.colorScheme.onSurface,
            )

            far -> Triple(
                EmberBright.copy(alpha = FAR_ALPHA),
                RamonageTheme.colors.accentBorder,
                RamonageTheme.colors.accentText,
            )

            else -> Triple(
                RamonageTheme.colors.freeBackground,
                RamonageTheme.colors.freeBorder,
                RamonageTheme.colors.freeText,
            )
        }
    Box(
        modifier =
        Modifier.fillMaxSize()
            .clip(BLOCK_SHAPE)
            .background(background)
            .drawBehind {
                drawRoundRect(
                    color = frame,
                    cornerRadius = CornerRadius(BLOCK_RADIUS.toPx()),
                    style = Stroke(
                        width = (if (chosen) 2.dp else 1.dp).toPx(),
                        pathEffect = if (chosen) null else PathEffect.dashPathEffect(floatArrayOf(DASH, DASH)),
                    ),
                )
            }
            .then(if (picking == null) Modifier else Modifier.pickable(start, picking, near = !far))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text =
            if (picking == null) {
                stringResource(R.string.appointments_free, timeText(start))
            } else {
                stringResource(R.string.appointments_free_short)
            },
            style = MaterialTheme.typography.labelMedium,
            color = content,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Sets the start at [start] when tapped, read out as such, and whether it is near another appointment. */
@Composable
private fun Modifier.pickable(start: Int, picking: SlotPicking, near: Boolean, absence: String? = null): Modifier {
    val time = timeText(start)
    val description =
        when {
            absence != null -> stringResource(R.string.day_slots_pick_absent, time, absence)
            near && picking.near != null -> stringResource(R.string.day_slots_pick_near, time)
            else -> stringResource(R.string.day_slots_pick, time)
        }
    return clickable { picking.onPick(start) }
        .clearAndSetSemantics {
            testTag = "slot-$time"
            contentDescription = description
            selected = picking.chosen == start
            onClick { picking.onPick(start).let { true } }
        }
}

/**
 * Working time taken by an absence, hatched in gray, with its time slot, or the whole day, and its text. In the form,
 * each of its half hours can still be picked as the start.
 */
@Composable
private fun AbsenceBlock(segment: DaySegment.Absent, short: Boolean, picking: SlotPicking? = null) {
    val title =
        when {
            // In the form, the times are on the left of the column.
            picking != null -> stringResource(R.string.appointments_absent_short)

            segment.absence.wholeDay -> stringResource(R.string.appointments_absent_day)

            else -> stringResource(R.string.appointments_absent, timeText(segment.start), timeText(segment.end))
        }
    val hatch = RamonageTheme.colors.quiet
    Column(
        modifier =
        Modifier.fillMaxSize()
            .clip(BLOCK_SHAPE)
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                val step = HATCH.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(hatch, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = step / 2)
                    x += step
                }
            }
            .then(
                if (picking?.chosen == segment.start) {
                    Modifier.border(2.dp, RamonageTheme.colors.accent, BLOCK_SHAPE)
                } else {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.outline, BLOCK_SHAPE)
                },
            )
            .then(
                if (picking == null) {
                    Modifier
                } else {
                    Modifier.pickable(segment.start, picking, near = false, absence = absenceText(segment.absence))
                },
            )
            .padding(horizontal = 10.dp, vertical = if (short) 2.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp, if (short) Alignment.CenterVertically else Alignment.Top),
    ) {
        val text = segment.absence.text
        Text(
            text = if (short && text != null) "$title · $text" else title,
            style = MaterialTheme.typography.labelMedium,
            color = RamonageTheme.colors.strong,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!short && text != null) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = RamonageTheme.colors.secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "absent · Formation", as the form reads out a half hour during an absence. */
@Composable
private fun absenceText(absence: Absence): String =
    absence.text?.let { stringResource(R.string.day_slots_absent_with, it) }
        ?: stringResource(R.string.day_slots_absent)

/** "DURAND Camille": the name as the customer list shows it. */
val AppointmentCustomer.sortName: String
    get() = sortName(lastName, firstName)

// Tall enough for the start, name and town of a 30-minute appointment, and for its buttons.
private val HALF_HOUR_HEIGHT = 52.dp
private val HOURS_WIDTH = 48.dp
private val BLOCK_GAP = 4.dp
private val MIN_BLOCK_HEIGHT = 48.dp
private val BLOCK_RADIUS = 10.dp
private val BLOCK_SHAPE = RoundedCornerShape(BLOCK_RADIUS)
private val HATCH = 12.dp
private const val DASH = 10f
private const val CHOSEN_ALPHA = 0.3f
private const val FAR_ALPHA = 0.1f
