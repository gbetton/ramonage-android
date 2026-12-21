package com.gbetton.ramonage.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/** A failure, in the alert style of ramonage-web's sign-in screen, with a button to try again when given one. */
@Composable
fun AlertCard(title: String, text: String, modifier: Modifier = Modifier, action: Pair<String, () -> Unit>? = null) {
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(10.dp),
        color = RamonageTheme.colors.alertBackground,
        border = BorderStroke(1.dp, RamonageTheme.colors.alertBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = RamonageTheme.colors.alertTitle)
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            action?.let { (label, onClick) ->
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier.padding(top = 6.dp),
                    border = BorderStroke(1.dp, RamonageTheme.colors.alertBorder),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = RamonageTheme.colors.alertTitle,
                    )
                }
            }
        }
    }
}
