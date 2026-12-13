package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.ScreenTopBar
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.EmberLight
import com.gbetton.ramonage.core.ui.theme.SootBorder
import com.gbetton.ramonage.core.ui.theme.Stone300
import com.gbetton.ramonage.core.ui.theme.Stone400
import com.gbetton.ramonage.core.ui.theme.Stone600
import com.gbetton.ramonage.feature.customers.CountBadge
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The appointment history of a customer: a timeline grouped by year, the most recent first, as the back end and the
 * web app give them. Each appointment shows its day, its times and, when upcoming, *à venir*, with its notes below.
 * Pulled down, the history is loaded again.
 *
 * @param name the customer's name, for the title; null while the customers are not known.
 * @param now the time in France: the appointments from it on are upcoming.
 */
@Composable
fun CustomerHistoryContent(
    state: CustomerHistoryUiState,
    name: String?,
    now: LocalDateTime,
    actions: CustomerHistoryActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        HistoryTop(state, name, actions.onBack)
        val appointments = state.appointments
        if (appointments == null && state.error == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        HistoryList(state, actions.onRefresh) {
            state.error?.let { error -> item { HistoryError(state, error, actions.onRefresh) } }
            when {
                appointments == null -> Unit
                appointments.isEmpty() -> item { EmptyHistory() }
                else -> timeline(appointments, now)
            }
        }
    }
}

/** What the history asks of the app: load it again, go back to the customer's details. */
class CustomerHistoryActions(val onRefresh: () -> Unit, val onBack: () -> Unit)

@Composable
private fun HistoryTop(state: CustomerHistoryUiState, name: String?, onBack: () -> Unit) {
    ScreenTopBar(
        title =
        if (name == null) {
            stringResource(R.string.customer_history_title_without_name)
        } else {
            stringResource(R.string.customer_history_title, name)
        },
        onBack = onBack,
    ) {
        state.appointments?.let { CountBadge(it.size.toString()) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryList(state: CustomerHistoryUiState, onRefresh: () -> Unit, content: LazyListScope.() -> Unit) {
    PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            content = content,
        )
    }
}

@Composable
private fun HistoryError(state: CustomerHistoryUiState, error: ApiError, onRetry: () -> Unit) {
    if (state.unknownCustomer) {
        AlertCard(
            title = stringResource(R.string.appointments_error_title),
            text = stringResource(R.string.customer_history_unknown_customer),
        )
    } else {
        AppointmentsErrorAlert(error, onRetry)
    }
}

@Composable
private fun EmptyHistory() {
    Text(
        text = stringResource(R.string.customer_history_empty),
        style = MaterialTheme.typography.bodyLarge,
        color = Stone400,
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        textAlign = TextAlign.Center,
    )
}

/** The appointments under the title of their year, the most recent first. */
private fun LazyListScope.timeline(appointments: List<DatedAppointment>, now: LocalDateTime) {
    appointments.groupBy { it.date.year }.forEach { (year, ofYear) ->
        item(key = "year-$year") { YearTitle(year) }
        items(ofYear, key = { it.appointment.id }) { dated ->
            TimelineItem(dated, upcoming = !dated.startsAt.isBefore(now), last = dated == ofYear.last())
        }
    }
}

@Composable
private fun YearTitle(year: Int) {
    Text(
        text = "$year",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = Stone400,
        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp).semantics { heading() },
    )
}

/**
 * An appointment of the timeline: an orange dot when upcoming, gray when past, joined to the next one of its year;
 * its day, its times, *à venir* when upcoming, then its notes.
 */
@Composable
private fun TimelineItem(dated: DatedAppointment, upcoming: Boolean, last: Boolean) {
    val appointment = dated.appointment
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.width(14.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.padding(
                    top = 5.dp,
                ).size(12.dp).background(if (upcoming) EmberBright else Stone600, CircleShape),
            )
            if (!last) Box(Modifier.weight(1f).width(2.dp).background(SootBorder))
        }
        Column(
            modifier = Modifier.weight(1f).padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text =
                listOfNotNull(
                    historyDayText(dated.date),
                    "${timeText(appointment.start)} – ${timeText(appointment.end)}",
                    stringResource(R.string.customer_history_upcoming).takeIf { upcoming },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (upcoming) EmberLight else MaterialTheme.colorScheme.onSurface,
            )
            appointment.notes?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Stone300) }
        }
    }
}

/** When the appointment starts, in France. */
private val DatedAppointment.startsAt: LocalDateTime
    get() = date.atStartOfDay().plusMinutes(appointment.start.toLong())

/** "jeu. 17 déc.": the day of an appointment of the history, its year being above it. */
internal fun historyDayText(date: LocalDate): String = date.format(HISTORY_DAY)

private val HISTORY_DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
