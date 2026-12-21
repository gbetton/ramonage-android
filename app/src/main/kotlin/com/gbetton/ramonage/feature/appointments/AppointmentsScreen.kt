package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The agenda, one day at a time, today first: swiping left shows the next day, swiping right the day before. Each day
 * shown is loaded again from the back end.
 *
 * @param today the day in France, which [state] starts from.
 * @param messages where a phone or a map that cannot be opened is told.
 */
@Composable
fun AppointmentsContent(
    state: AppointmentsUiState,
    today: LocalDate,
    actions: AppointmentsActions,
    messages: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val onLoad = actions.onLoad
    val pager = rememberPagerState(initialPage = TODAY_PAGE) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val dateOf = { page: Int -> today.plusDays((page - TODAY_PAGE).toLong()) }
    LaunchedEffect(pager.settledPage, today) { onLoad(dateOf(pager.settledPage)) }
    val show: (Int) -> Unit = { page -> scope.launch { pager.animateScrollToPage(page) } }
    Column(modifier = modifier.fillMaxSize()) {
        DayHeader(
            date = dateOf(pager.currentPage),
            today = today,
            onShow = show,
            actions = actions,
        )
        HorizontalPager(state = pager, modifier = Modifier.weight(1f), key = { it }) { page ->
            val date = dateOf(page)
            DayPage(
                day = state.day(date),
                onRetry = { onLoad(date) },
                onEdit = { actions.onEdit(it, date) },
                onAdd = { actions.onNew(date, it) },
            ) { appointment ->
                AppointmentButtons(appointment, messages, actions.onOpenCustomer)
            }
        }
        SnackbarHost(messages, Modifier.fillMaxWidth())
    }
}

/**
 * What the agenda asks of the app: load a day again, open the details of the customer of this id, open the form of
 * an appointment of a day, open the form of a new appointment on a day, over a free half hour if one was tapped; the
 * button of the route of a day.
 */
class AppointmentsActions(
    val onLoad: (LocalDate) -> Unit,
    val onOpenCustomer: (String) -> Unit,
    val onEdit: (Appointment, LocalDate) -> Unit,
    val onNew: (LocalDate, DaySegment.Free?) -> Unit = { _, _ -> },
    val routeButton: @Composable (LocalDate) -> Unit = {},
)

/**
 * The day shown, the button of its route and the button to add an appointment on it; a way back to today from any
 * other day. The days change by swiping, without arrows: the header leaves the whole room to the day's name.
 */
@Composable
private fun DayHeader(date: LocalDate, today: LocalDate, onShow: (Int) -> Unit, actions: AppointmentsActions) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dayTitle(date, today),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = dayDate(date, today),
                style = MaterialTheme.typography.bodyMedium,
                color = RamonageTheme.colors.secondary,
            )
        }
        if (date != today) {
            OutlinedButton(onClick = { onShow(TODAY_PAGE) }, border = BorderStroke(1.dp, RamonageTheme.colors.accent)) {
                Text(
                    text = stringResource(R.string.appointments_back_to_today),
                    color = RamonageTheme.colors.accentText,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        actions.routeButton(date)
        FilledIconButton(
            onClick = { actions.onNew(date, null) },
            modifier = Modifier.size(40.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = RamonageTheme.colors.accent,
                contentColor = RamonageTheme.colors.onAccent,
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = stringResource(R.string.appointment_new_on, dayText(date)),
            )
        }
    }
}

/** A day: its agenda once loaded, a failure with a way to try again, or a wait. */
@Composable
private fun DayPage(
    day: DayUiState,
    onRetry: () -> Unit,
    onEdit: (Appointment) -> Unit,
    onAdd: (DaySegment.Free) -> Unit,
    actions: @Composable (Appointment) -> Unit,
) {
    val schedule = day.schedule
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        day.error?.let { AppointmentsErrorAlert(it, onRetry) }
        when {
            schedule != null -> {
                if (schedule.appointments.isEmpty()) {
                    Text(
                        text = stringResource(R.string.appointments_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = RamonageTheme.colors.muted,
                    )
                }
                DayGrid(
                    schedule.segments(),
                    DayGridActions(
                        actions,
                        onEdit,
                        onAdd,
                        travelToNext = { appointment ->
                            day.travels?.let { travels ->
                                travels.roads[appointment.id]?.let { roadText(it, travels.travel) }
                            }
                        },
                    ),
                )
            }

            day.error == null ->
                Box(modifier = Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
        }
    }
}

@Composable
internal fun AppointmentsErrorAlert(error: ApiError, onRetry: () -> Unit) {
    AlertCard(
        title = stringResource(R.string.appointments_error_title),
        text =
        when (error) {
            ApiError.Network -> stringResource(R.string.appointments_error_network)
            ApiError.InvalidResponse -> stringResource(R.string.appointments_error_invalid_response)
            is ApiError.Http -> stringResource(R.string.appointments_error_http, error.code)
        },
        action = stringResource(R.string.retry) to onRetry,
    )
}

/** "Aujourd'hui", "Demain", "Hier", or the day of the week. */
@Composable
private fun dayTitle(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.appointments_today)
    today.plusDays(1) -> stringResource(R.string.appointments_tomorrow)
    today.minusDays(1) -> stringResource(R.string.appointments_yesterday)
    else -> date.dayOfWeek.getDisplayName(TextStyle.FULL, FRENCH).replaceFirstChar { it.uppercase(FRENCH) }
}

/** "Lundi 14 décembre" under a relative title, "14 décembre" under a day of the week; with the year if not this one. */
private fun dayDate(date: LocalDate, today: LocalDate): String {
    val pattern = if (date.year == today.year) "d MMMM" else "d MMMM yyyy"
    val text = date.format(DateTimeFormatter.ofPattern(pattern, FRENCH))
    val relative = date in today.minusDays(1)..today.plusDays(1)
    return if (relative) {
        "${date.dayOfWeek.getDisplayName(TextStyle.FULL, FRENCH).replaceFirstChar { it.uppercase(FRENCH) }} $text"
    } else {
        text
    }
}

private val FRENCH = Locale.FRENCH

/** Days enough each way for years of agenda, the page of today in the middle. */
private const val PAGE_COUNT = 20_001
private const val TODAY_PAGE = PAGE_COUNT / 2
