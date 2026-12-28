package com.gbetton.ramonage.feature.customers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/** Why no customer is shown: there is none yet, or none matches the search. */
internal fun LazyListScope.emptyMessage(count: CustomerCount?) {
    if (count?.total != 0) return
    item {
        Text(
            text =
            if (count.search.isEmpty()) {
                stringResource(R.string.customers_empty)
            } else {
                stringResource(R.string.customers_no_match, count.search)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = RamonageTheme.colors.secondary,
        )
    }
}

/** Under the last card: a spinner while the next page loads, or why it could not be, with a way to try again. */
internal fun LazyListScope.nextPage(append: LoadState, onRetry: () -> Unit) {
    when (append) {
        is LoadState.Loading ->
            item(key = "next-page") { NextPageSpinner(stringResource(R.string.customers_loading_more)) }

        is LoadState.Error ->
            append.pageError?.let { error -> item(key = "next-page") { NextPageErrorAlert(error, onRetry) } }

        is LoadState.NotLoading -> Unit
    }
}

/** The spinner under the last card while the next ones load, as [description] tells TalkBack. */
@Composable
internal fun NextPageSpinner(description: String) =
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp).semantics { contentDescription = description },
            strokeWidth = 3.dp,
        )
    }

/** Why a page could not be loaded, as the back end or the network told it. */
internal val LoadState.Error.pageError: ApiError?
    get() = (error as? CustomerPageException)?.error

/** Why the next customers could not be loaded, under those already shown, with a button to try again. */
@Composable
private fun NextPageErrorAlert(error: ApiError, onRetry: () -> Unit) {
    val text =
        when (error) {
            ApiError.Network -> stringResource(R.string.customers_more_error_network)
            ApiError.InvalidResponse -> stringResource(R.string.customers_more_error_invalid_response)
            is ApiError.Http -> stringResource(R.string.customers_more_error_http, error.code)
        }
    AlertCard(
        title = stringResource(R.string.customers_error_title),
        text = text,
        action = stringResource(R.string.retry) to onRetry,
    )
}
