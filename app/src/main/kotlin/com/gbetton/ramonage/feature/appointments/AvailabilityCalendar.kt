package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.Ember
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.Lime700
import com.gbetton.ramonage.core.ui.theme.SootBorder
import com.gbetton.ramonage.core.ui.theme.SootRaised
import com.gbetton.ramonage.core.ui.theme.Stone200
import com.gbetton.ramonage.core.ui.theme.Stone400
import com.gbetton.ramonage.core.ui.theme.Stone50
import com.gbetton.ramonage.core.ui.theme.Stone600
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val DAY_HEIGHT = 44.dp
private val BAR_WIDTH = 10.dp
private val BAR_HEIGHT = 3.dp
private const val DAYS_PER_WEEK = 7

// The bars of the calendar, as in ramonage-web: green when free or near, orange when busy or far.
private val BAR_GREEN = Color(0xFF84CC16)
private val BAR_ORANGE = EmberBright
private const val CHOSEN_ALPHA = 0.18f

/**
 * The days of a month, to choose the day of the appointment, as in ramonage-web: under each day, a bar for its morning
 * and one for its afternoon, green when a free slot is near another appointment, orange when the free slots are not;
 * until the roads are known, green when free and orange with appointments. A day with a near slot is circled in green,
 * a day without free time in gray. The days gone by and Sundays show no bars; Sundays cannot be chosen, unless it is
 * the day of the appointment.
 */
@Composable
fun AvailabilityCalendar(
    state: AppointmentFormUiState,
    today: LocalDate,
    onShowMonth: (YearMonth) -> Unit,
    onChoose: (LocalDate) -> Unit,
) {
    val month = state.month ?: return
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SootRaised,
        border = BorderStroke(1.dp, SootBorder),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onShowMonth(month.minusMonths(1)) }) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_left),
                        contentDescription = stringResource(R.string.calendar_previous_month),
                    )
                }
                Text(
                    text = monthText(month),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onShowMonth(month.plusMonths(1)) }) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_right),
                        contentDescription = stringResource(R.string.calendar_next_month),
                    )
                }
            }
            Row(Modifier.clearAndSetSemantics {}) {
                DayOfWeek.entries.forEach {
                    Text(
                        text = it.getDisplayName(TextStyle.NARROW, Locale.FRENCH),
                        style = MaterialTheme.typography.labelSmall,
                        color = Stone400,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            // Monday first: the days of the previous month are left blank.
            val days = List(month.atDay(1).dayOfWeek.ordinal) { null } + (1..month.lengthOfMonth()).map(month::atDay)
            days.chunked(DAYS_PER_WEEK).forEach { week ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    week.forEach { day ->
                        Box(Modifier.weight(1f)) { if (day != null) CalendarDay(day, state, today, onChoose) }
                    }
                    repeat(DAYS_PER_WEEK - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** How a day of the calendar shows, or null for a day gone by, a Sunday, or one whose month is not loaded. */
private fun AppointmentFormUiState.stateOf(day: LocalDate, today: LocalDate): DayState? {
    val schedule = day(day)?.takeIf { day.dayOfWeek != DayOfWeek.SUNDAY && !day.isBefore(today) } ?: return null
    return isNear?.let { periodsProximity(schedule.slots(), schedule.hours, it) } ?: schedule.availability()
}

/** The color of the number of a day: dim on Sundays and days gone by, bright when chosen. */
private fun dayColor(day: LocalDate, today: LocalDate, chosen: Boolean): Color = when {
    day.dayOfWeek == DayOfWeek.SUNDAY -> Stone600
    day.isBefore(today) -> Stone400
    chosen -> Stone50
    else -> Stone200
}

/** The ring of a day: orange when chosen, gray when full, green with a near slot. */
private fun dayBorder(dayState: DayState?, chosen: Boolean): BorderStroke? = when {
    chosen -> BorderStroke(2.dp, EmberBright)
    dayState?.full == true -> BorderStroke(1.dp, Stone600)
    dayState?.near == true -> BorderStroke(1.dp, Lime700)
    else -> null
}

@Composable
private fun CalendarDay(
    day: LocalDate,
    state: AppointmentFormUiState,
    today: LocalDate,
    onChoose: (LocalDate) -> Unit,
) {
    val chosen = day == state.values?.date
    val sunday = day.dayOfWeek == DayOfWeek.SUNDAY
    val dayState = state.stateOf(day, today)
    val description =
        when {
            sunday -> stringResource(R.string.calendar_closed, longDateText(day))
            dayState == null -> longDateText(day)
            else -> stringResource(R.string.calendar_day, longDateText(day), availabilityText(dayState))
        }
    Surface(
        onClick = { onChoose(day) },
        enabled = !sunday || chosen,
        shape = RoundedCornerShape(10.dp),
        color = if (chosen) Ember.copy(alpha = CHOSEN_ALPHA) else Color.Transparent,
        border = dayBorder(dayState, chosen),
        modifier =
        Modifier.fillMaxWidth().height(DAY_HEIGHT).testTag("day-$day").semantics {
            contentDescription = description
            selected = chosen
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = dayColor(day, today, chosen),
            )
            if (dayState != null && !dayState.full) {
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Bar(dayState.morning)
                    Bar(dayState.afternoon)
                }
            }
        }
    }
}

@Composable
private fun Bar(period: PeriodState) {
    val color =
        when (period) {
            PeriodState.FREE, PeriodState.NEAR -> BAR_GREEN
            PeriodState.BUSY, PeriodState.FAR -> BAR_ORANGE
            PeriodState.FULL -> Stone600
        }
    Box(Modifier.size(BAR_WIDTH, BAR_HEIGHT).background(color, RoundedCornerShape(2.dp)))
}

/** "matin libre, après-midi complet", or "complet". */
@Composable
private fun availabilityText(day: DayState): String {
    if (day.full) return stringResource(R.string.calendar_full)
    val morning =
        when (day.morning) {
            PeriodState.FREE -> R.string.calendar_morning_free
            PeriodState.BUSY -> R.string.calendar_morning_busy
            PeriodState.FULL -> R.string.calendar_morning_full
            PeriodState.NEAR -> R.string.calendar_morning_near
            PeriodState.FAR -> R.string.calendar_morning_far
        }
    val afternoon =
        when (day.afternoon) {
            PeriodState.FREE -> R.string.calendar_afternoon_free
            PeriodState.BUSY -> R.string.calendar_afternoon_busy
            PeriodState.FULL -> R.string.calendar_afternoon_full
            PeriodState.NEAR -> R.string.calendar_afternoon_near
            PeriodState.FAR -> R.string.calendar_afternoon_far
        }
    return stringResource(R.string.calendar_periods, stringResource(morning), stringResource(afternoon))
}
