package com.gbetton.ramonage.feature.request

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.AppointmentsErrorAlert
import com.gbetton.ramonage.feature.appointments.AskedSlot
import com.gbetton.ramonage.feature.appointments.DayGrid
import com.gbetton.ramonage.feature.appointments.DayGridActions
import com.gbetton.ramonage.feature.appointments.DaySchedule
import com.gbetton.ramonage.feature.appointments.dayGridHeight
import com.gbetton.ramonage.feature.appointments.dayTitleText
import com.gbetton.ramonage.feature.appointments.roadText
import com.gbetton.ramonage.feature.appointments.segments
import com.gbetton.ramonage.feature.appointments.sortName
import com.gbetton.ramonage.feature.customers.CallButton
import com.gbetton.ramonage.feature.customers.fullName
import com.gbetton.ramonage.feature.customers.label

/**
 * The day of the slot chosen in a request, as the agenda draws it, to see what comes before and after: the slot is
 * filled in orange. Above it, the customer, then the slots of the request, to go from one to another. Below it, always
 * visible, what answers the request.
 */
@Composable
fun RequestDayContent(state: RequestDayUiState, actions: RequestDayActions, messages: SnackbarHostState) {
    val request = state.request
    val slot = state.slot
    Column(modifier = Modifier.fillMaxSize()) {
        RequestDayTop(request, slot, actions.onBack, messages)
        state.failure?.let { AnswerNotice(it, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                request != null -> RequestedDay(state, request, actions)

                state.error != null ->
                    Box(Modifier.padding(16.dp)) {
                        AppointmentRequestsErrorAlert(state.error ?: return@Box, actions.onRefresh)
                    }

                state.answered ->
                    Text(
                        text = stringResource(R.string.appointment_request_answered),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = RamonageTheme.colors.secondary,
                    )

                else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
        SnackbarHost(messages, Modifier.fillMaxWidth())
        if (request != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            AnswerButtons(
                request,
                state.requests,
                AnswerActions(actions.onAccept, actions.onRefuse),
                messages,
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

/**
 * What the day of a request asks of the app: go back to the requests, load them and the day again, choose another slot
 * of the request, by its place from 0, accept the slot chosen, refuse the request.
 */
class RequestDayActions(
    val onBack: () -> Unit,
    val onRefresh: () -> Unit,
    val onChoose: (slot: Int) -> Unit,
    val onAccept: () -> Unit,
    val onRefuse: () -> Unit,
)

/** The way back, the customer, the day with what they need, and the button that calls them. */
@Composable
private fun RequestDayTop(
    request: AppointmentRequest?,
    slot: RequestedSlot?,
    onBack: () -> Unit,
    messages: SnackbarHostState,
) {
    Row(
        modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(painter = painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = request?.customer?.sortName ?: stringResource(R.string.appointment_request_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            if (request != null && slot != null) {
                val services = request.services.map { stringResource(it.label()) }.joinToString(", ")
                Text(
                    text = stringResource(R.string.appointment_request_slot, dayTitleText(slot.date), services),
                    style = MaterialTheme.typography.bodyMedium,
                    color = RamonageTheme.colors.secondary,
                )
            }
        }
        request?.customer?.let { CallButton(fullName(it.firstName, it.lastName), it.phone, messages) }
    }
}

/** The slots of [request], then the day of the one chosen, once loaded. */
@Composable
private fun RequestedDay(state: RequestDayUiState, request: AppointmentRequest, actions: RequestDayActions) = Column {
    SlotTabs(request.slots, state.chosen, actions.onChoose)
    val scroll = rememberScrollState()
    val schedule = state.schedule()
    val top = state.top()
    if (schedule != null && top != null) {
        val above = with(LocalDensity.current) { dayGridHeight(schedule.segments().first().start, top).roundToPx() }
        LaunchedEffect(state.slot) { scroll.scrollTo(maxOf(0, above)) }
    }
    Column(
        modifier = Modifier.padding(top = 8.dp).fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.day.error?.let { AppointmentsErrorAlert(it, actions.onRefresh) }
        when {
            schedule != null -> AskedDay(state, schedule)

            state.day.error == null ->
                CircularProgressIndicator(Modifier.padding(top = 48.dp).align(Alignment.CenterHorizontally))
        }
    }
}

/** The day, whose roads go through the slot chosen. */
@Composable
private fun AskedDay(state: RequestDayUiState, schedule: DaySchedule) {
    val asked = state.chosen?.let { AskedSlot(RequestDayUiState.ASKED, state.request?.slots?.get(it)?.stateText(it)) }
    DayGrid(
        schedule.segments(),
        DayGridActions(
            asked = asked,
            travelToNext = { appointment ->
                state.day.travels?.let { travels ->
                    state.roadAfter(appointment.id)?.let { roadText(it, travels.travel) }
                }
            },
        ),
    )
}

/** The slots side by side, in order of preference; one that can no longer be given says why in place of its times. */
@Composable
private fun SlotTabs(slots: List<RequestedSlot>, chosen: Int?, onChoose: (Int) -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp).height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        slots.forEachIndexed { place, slot ->
            val selected = place == chosen
            Column(
                modifier =
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .slot(slot, selected) { onChoose(place) }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val color = slotColor(slot, selected)
                Text(
                    text = slot.dayText(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = color,
                )
                Text(
                    text = if (slot.free) slot.timesText() else slot.stateText(place),
                    style = MaterialTheme.typography.bodySmall,
                    color = color,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
