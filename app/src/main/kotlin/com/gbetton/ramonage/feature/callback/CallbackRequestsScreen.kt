package com.gbetton.ramonage.feature.callback

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.FRANCE
import com.gbetton.ramonage.feature.customers.AccentTag
import com.gbetton.ramonage.feature.customers.CallCard
import com.gbetton.ramonage.feature.customers.CountBadge
import com.gbetton.ramonage.feature.customers.FirstLoad
import com.gbetton.ramonage.feature.customers.RefreshableList
import com.gbetton.ramonage.feature.customers.ServerUnreachableAlert
import com.gbetton.ramonage.feature.customers.dialIntent
import com.gbetton.ramonage.feature.customers.fullName
import com.gbetton.ramonage.feature.customers.greyCards
import com.gbetton.ramonage.feature.customers.label
import com.gbetton.ramonage.feature.customers.rememberOpener
import com.gbetton.ramonage.feature.customers.sortName
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The visitors to call back, those who have waited the longest first, as on the web: a card each, whose number and
 * button open the dialer. Pulled down, the list is loaded again.
 *
 * @param messages the messages shown at the bottom of the list, such as a call no app can make.
 */
@Composable
fun CallbackRequestsContent(state: CallbackRequestsUiState, onRefresh: () -> Unit, messages: SnackbarHostState) {
    val requests = state.requests
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            // As high as the top of the customers, which has a button.
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.callback_requests_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            requests?.toHandle?.size?.takeIf { it > 0 }?.let { CountBadge(it.toString()) }
        }
        if (requests == null && (state.loading || state.error == null)) {
            FirstLoad(stringResource(R.string.callback_requests_loading), Modifier.weight(1f))
        } else {
            RefreshableList(
                firstLoad = false,
                refreshing = state.loading,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f),
            ) {
                state.error?.let { failure(it, nothingShown = requests == null, onRefresh) }
                requests?.let { requests(it, messages) }
            }
        }
        SnackbarHost(messages, Modifier.fillMaxWidth())
    }
}

/** The cards of the requests to handle, or that there is none. */
private fun LazyListScope.requests(requests: CallbackRequests, messages: SnackbarHostState) {
    if (requests.toHandle.isEmpty()) {
        item {
            Text(
                text =
                stringResource(
                    if (requests.someHandled) {
                        R.string.callback_requests_all_handled
                    } else {
                        R.string.callback_requests_empty
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = RamonageTheme.colors.secondary,
            )
        }
    }
    items(requests.toHandle, key = { it.id }) { RequestCard(it, messages) }
}

/** Why the requests could not be loaded, above those loaded before if any. */
private fun LazyListScope.failure(error: ApiError, nothingShown: Boolean, onRetry: () -> Unit) {
    if (nothingShown && error == ApiError.Network) {
        item { ServerUnreachableAlert(onRetry) }
        greyCards()
    } else {
        item { RequestsErrorAlert(error, onRetry) }
    }
}

@Composable
private fun RequestCard(request: CallbackRequest, messages: SnackbarHostState) =
    CallCard(fullName(request.firstName, request.lastName), request.phone, messages) {
        RequestSummary(request, messages, it)
    }

/** What the visitor gave, and when. */
@Composable
private fun RequestSummary(request: CallbackRequest, messages: SnackbarHostState, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = sortName(request.lastName, request.firstName),
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        PhoneNumber(request.phone, messages)
        Text(
            text = request.town,
            style = MaterialTheme.typography.bodyMedium,
            color = RamonageTheme.colors.secondary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            request.services.forEach { AccentTag(stringResource(it.label())) }
        }
        if (request.inserts.isNotEmpty()) {
            Text(
                text = stringResource(R.string.callback_request_inserts, insertsText(request.inserts)),
                style = MaterialTheme.typography.bodySmall,
                color = RamonageTheme.colors.secondary,
            )
        }
        Text(
            text = stringResource(R.string.callback_request_sent, sentText(request.sentAt)),
            style = MaterialTheme.typography.bodySmall,
            color = RamonageTheme.colors.muted,
        )
    }
}

/** The number, which opens the dialer as the round button does. */
@Composable
private fun PhoneNumber(phone: String, messages: SnackbarHostState) {
    val open = rememberOpener(messages)
    Text(
        text = phone,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
        color = RamonageTheme.colors.accentText,
        modifier =
        Modifier.clickable(onClickLabel = stringResource(R.string.customer_call), role = Role.Button) {
            open(dialIntent(phone))
        },
    )
}

/** "bois, gaz": the insert types, in a sentence. */
@Composable
private fun insertsText(inserts: List<InsertType>): String =
    inserts.map { stringResource(it.label()).lowercase(Locale.FRENCH) }.joinToString(", ")

@StringRes
private fun ServiceKind.label(): Int = when (this) {
    ServiceKind.CHIMNEY_SWEEPING -> R.string.service_chimney_sweeping
    ServiceKind.ROOF_CLEANING -> R.string.service_roof_cleaning
}

/** "jeu. 24 déc. 2026, 11 h 30", or "9 h" on the hour: when a request was sent, in France, written as on the web. */
internal fun sentText(sentAt: OffsetDateTime): String {
    val inFrance = sentAt.atZoneSameInstant(FRANCE)
    return inFrance.format(if (inFrance.minute == 0) SENT_ON_THE_HOUR else SENT)
}

private val SENT = DateTimeFormatter.ofPattern("EEE d MMM yyyy, H 'h' mm", Locale.FRENCH)
private val SENT_ON_THE_HOUR = DateTimeFormatter.ofPattern("EEE d MMM yyyy, H 'h'", Locale.FRENCH)

/** Why the requests could not be loaded, with a button to try again. */
@Composable
private fun RequestsErrorAlert(error: ApiError, onRetry: () -> Unit) {
    val text =
        when (error) {
            ApiError.Network -> stringResource(R.string.callback_requests_error_network)
            ApiError.InvalidResponse -> stringResource(R.string.callback_requests_error_invalid_response)
            is ApiError.Http -> stringResource(R.string.callback_requests_error_http, error.code)
        }
    AlertCard(
        title = stringResource(R.string.customers_error_title),
        text = text,
        action = stringResource(R.string.retry) to onRetry,
    )
}
