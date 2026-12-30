package com.gbetton.ramonage.feature.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import kotlinx.coroutines.delay

/**
 * A list before its first load: grey cards in the place of its own, and after a moment why it takes long. The server
 * sleeps when nobody uses it, and takes up to 20 seconds to answer again.
 *
 * @param loading what loads, for screen readers.
 */
@Composable
internal fun FirstLoad(loading: String, modifier: Modifier = Modifier) {
    var long by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LONG_WAIT_MS)
        long = true
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().semantics { contentDescription = loading },
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
    ) {
        if (long) item { WakingServer() }
        greyCards()
    }
}

/** The places of the cards to come, or that could not be loaded. */
private fun LazyListScope.greyCards() = items(GREY_CARDS) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GreyLine(NAME_WIDTH, MaterialTheme.colorScheme.outline)
            GreyLine(ADDRESS_WIDTH, MaterialTheme.colorScheme.outline.copy(alpha = ADDRESS_ALPHA))
        }
    }
}

@Composable
private fun GreyLine(width: Float, color: Color) {
    Surface(Modifier.fillMaxWidth(width).height(12.dp), shape = CircleShape, color = color) { Box(Modifier) }
}

@Composable
private fun WakingServer() {
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RamonageTheme.colors.strongOutline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(text = stringResource(R.string.server_waking), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The server did not answer at all, even after the time it takes to wake up: no network, most often. */
@Composable
private fun ServerUnreachableAlert(onRetry: () -> Unit) = AlertCard(
    title = stringResource(R.string.server_unreachable_title),
    text = stringResource(R.string.server_unreachable_text),
    action = stringResource(R.string.retry) to onRetry,
)

/** Why a list could not be loaded: the [alert], above what is shown if any; else, that the server is unreachable. */
internal fun LazyListScope.loadFailure(
    error: ApiError,
    nothingShown: Boolean,
    onRetry: () -> Unit,
    alert: @Composable () -> Unit,
) {
    if (nothingShown && error == ApiError.Network) {
        item { ServerUnreachableAlert(onRetry) }
        greyCards()
    } else {
        item { alert() }
    }
}

/** After this long without an answer, the server is said to be waking up. */
internal const val LONG_WAIT_MS = 3_000L
private const val GREY_CARDS = 6
private const val NAME_WIDTH = 0.55f
private const val ADDRESS_WIDTH = 0.8f
private const val ADDRESS_ALPHA = 0.6f
