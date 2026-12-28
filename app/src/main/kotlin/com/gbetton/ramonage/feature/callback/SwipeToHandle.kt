package com.gbetton.ramonage.feature.callback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import kotlinx.coroutines.launch

/**
 * A [card] that marks its request as handled when swiped to the left. It then stays aside, which shows "Traitée",
 * until the request leaves the list; it comes back when the request could not be marked.
 *
 * @param handling whether the request is being marked as handled: the card no longer moves.
 * @param failed whether it could not be marked, true until the user is told.
 */
@Composable
internal fun SwipeToHandle(handling: Boolean, failed: Boolean, onHandled: () -> Unit, card: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { width -> width * SWIPED })
    // Outlives the effect below, which ends as soon as the failure is told.
    val scope = rememberCoroutineScope()
    LaunchedEffect(failed) { if (failed) scope.launch { state.reset() } }
    // The position is restored with the list: the card may have failed while it was out of the screen.
    LaunchedEffect(Unit) { if (!handling) state.snapTo(SwipeToDismissBoxValue.Settled) }
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) HandledBackground()
        },
        enableDismissFromStartToEnd = false,
        gesturesEnabled = !handling,
        onDismiss = { onHandled() },
    ) {
        card()
    }
}

/** What a swiped card uncovers. */
@Composable
private fun HandledBackground() {
    Row(
        modifier =
        Modifier
            .fillMaxSize()
            .background(RamonageTheme.colors.handledBackground, RoundedCornerShape(14.dp))
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = RamonageTheme.colors.onHandled,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(R.string.callback_request_handled),
            style = MaterialTheme.typography.labelLarge,
            color = RamonageTheme.colors.onHandled,
        )
    }
}

/** The part of its width a card is swiped by to mark its request: far enough not to do it by mistake. */
private const val SWIPED = 0.4f
