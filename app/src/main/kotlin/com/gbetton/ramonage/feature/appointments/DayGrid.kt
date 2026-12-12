package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.EmberDark
import com.gbetton.ramonage.core.ui.theme.EmberDeep
import com.gbetton.ramonage.core.ui.theme.EmberLight
import com.gbetton.ramonage.core.ui.theme.Lime300
import com.gbetton.ramonage.core.ui.theme.Lime700
import com.gbetton.ramonage.core.ui.theme.LimeTint
import com.gbetton.ramonage.core.ui.theme.SootBorder
import com.gbetton.ramonage.core.ui.theme.SootDeep
import com.gbetton.ramonage.core.ui.theme.SootRaised
import com.gbetton.ramonage.core.ui.theme.Stone200
import com.gbetton.ramonage.core.ui.theme.Stone300
import com.gbetton.ramonage.core.ui.theme.Stone400
import com.gbetton.ramonage.feature.customers.sortName

/**
 * The day as a column, like a day of ramonage-web's agenda: the hours on the left, then each appointment as an orange
 * block as tall as it lasts, each free half hour in green, the absences and the break in gray.
 */
@Composable
fun DayGrid(segments: List<DaySegment>, actions: @Composable (Appointment) -> Unit, modifier: Modifier = Modifier) {
    if (segments.isEmpty()) return
    val first = segments.first().start
    val last = segments.last().end
    val y = { minutes: Int -> HALF_HOUR_HEIGHT * (minutes - first) / SLOT_MINUTES }
    Box(modifier = modifier.fillMaxWidth().height(y(last))) {
        var line = (first + SLOT_MINUTES - 1) / SLOT_MINUTES * SLOT_MINUTES
        while (line < last) {
            HourLine(line, Modifier.offset(y = y(line)))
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

/** A line across the column each half hour, with the time at each hour. */
@Composable
private fun HourLine(minutes: Int, modifier: Modifier) {
    Box(modifier = modifier.fillMaxWidth()) {
        if (minutes % (2 * SLOT_MINUTES) == 0) {
            Text(
                text = timeText(minutes),
                modifier = Modifier.width(HOURS_WIDTH),
                style = MaterialTheme.typography.labelSmall,
                color = Stone400,
            )
        }
        HorizontalDivider(modifier = Modifier.padding(start = HOURS_WIDTH), color = SootRaised)
    }
}

@Composable
private fun Segment(segment: DaySegment, short: Boolean, actions: @Composable (Appointment) -> Unit) {
    when (segment) {
        is DaySegment.Booked -> AppointmentBlock(segment.appointment, short, actions)

        is DaySegment.Free -> FreeSlot(segment.start)

        is DaySegment.Absent -> AbsenceBlock(segment, short)

        is DaySegment.Break ->
            Box(
                modifier = Modifier.fillMaxSize().clip(BLOCK_SHAPE).background(SootDeep),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.appointments_break),
                    style = MaterialTheme.typography.labelMedium,
                    color = Stone400,
                )
            }

        is DaySegment.Outside -> Unit
    }
}

/**
 * An appointment: its time slot, or only its start when it lasts half an hour or less, its customer, then its town,
 * with [actions] on its right.
 */
@Composable
private fun AppointmentBlock(appointment: Appointment, short: Boolean, actions: @Composable (Appointment) -> Unit) {
    val customer = appointment.customer
    Surface(
        modifier = Modifier.fillMaxSize().semantics { testTag = "appointment-${appointment.id}" },
        shape = BLOCK_SHAPE,
        color = EmberDeep,
        border = BorderStroke(1.dp, EmberDark),
    ) {
        Row(modifier = Modifier.padding(start = 10.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = if (short) 2.dp else 6.dp),
                // In the middle of the block, however long, beside the icons.
                verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
            ) {
                val name = buildAnnotatedString {
                    if (short) {
                        withStyle(SpanStyle(color = EmberLight)) { append(timeText(appointment.start)) }
                        append("  ")
                    }
                    append(customer.sortName)
                }
                if (!short) {
                    Text(
                        text = "${timeText(appointment.start)} – ${timeText(appointment.end)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmberLight,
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
                Text(
                    text = customer.town,
                    style = MaterialTheme.typography.bodySmall,
                    color = Stone300,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            actions(appointment)
        }
    }
}

/** A free half hour, in a dashed green frame. */
@Composable
private fun FreeSlot(start: Int) {
    Box(
        modifier =
        Modifier.fillMaxSize()
            .clip(BLOCK_SHAPE)
            .background(LimeTint)
            .drawBehind {
                drawRoundRect(
                    color = Lime700,
                    cornerRadius = CornerRadius(BLOCK_RADIUS.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH, DASH)),
                    ),
                )
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = stringResource(R.string.appointments_free, timeText(start)),
            style = MaterialTheme.typography.labelMedium,
            color = Lime300,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Working time taken by an absence, hatched in gray, with its time slot, or the whole day, and its text. */
@Composable
private fun AbsenceBlock(segment: DaySegment.Absent, short: Boolean) {
    val title =
        if (segment.absence.wholeDay) {
            stringResource(R.string.appointments_absent_day)
        } else {
            stringResource(R.string.appointments_absent, timeText(segment.start), timeText(segment.end))
        }
    Column(
        modifier =
        Modifier.fillMaxSize()
            .clip(BLOCK_SHAPE)
            .background(SootRaised)
            .drawBehind {
                val step = HATCH.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(SootDeep, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = step / 2)
                    x += step
                }
            }
            .border(1.dp, SootBorder, BLOCK_SHAPE)
            .padding(horizontal = 10.dp, vertical = if (short) 2.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp, if (short) Alignment.CenterVertically else Alignment.Top),
    ) {
        val text = segment.absence.text
        Text(
            text = if (short && text != null) "$title · $text" else title,
            style = MaterialTheme.typography.labelMedium,
            color = Stone200,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!short && text != null) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = Stone300,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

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
