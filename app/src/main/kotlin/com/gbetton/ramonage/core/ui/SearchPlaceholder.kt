package com.gbetton.ramonage.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/**
 * The placeholder of a search field, such as the customer list's and the appointment form's: smaller than the text
 * typed, on one line, cut with "…" when it does not fit.
 */
@Composable
fun SearchPlaceholder(text: String) {
    Text(
        text = text,
        color = RamonageTheme.colors.muted,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
