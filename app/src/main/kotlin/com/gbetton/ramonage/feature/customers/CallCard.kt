package com.gbetton.ramonage.feature.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * A card of a list of people to call: its [summary], then the round button that calls [name] at [phone].
 *
 * @param onClick what a tap elsewhere than on the button does; nothing when null.
 * @param summary what the card says, which takes the width left by the button through its modifier.
 */
@Composable
internal fun CallCard(
    name: String,
    phone: String,
    messages: SnackbarHostState,
    onClick: (() -> Unit)? = null,
    summary: @Composable (Modifier) -> Unit,
) {
    val modifier = Modifier.fillMaxWidth()
    val shape = RoundedCornerShape(14.dp)
    val color = MaterialTheme.colorScheme.surface
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    val content = @Composable {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            summary(Modifier.weight(1f))
            CallButton(name, phone, messages)
        }
    }
    if (onClick == null) {
        Surface(modifier, shape, color, border = border, content = content)
    } else {
        Surface(onClick, modifier, shape = shape, color = color, border = border, content = content)
    }
}
