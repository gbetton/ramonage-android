package com.gbetton.ramonage.feature.request

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/**
 * A button on the whole width, outlined in orange, with an [icon] before its [text].
 *
 * @param description what is read out in place of [text].
 */
@Composable
internal fun AccentOutlinedButton(
    @DrawableRes icon: Int,
    text: String,
    description: String = text,
    onClick: () -> Unit,
) = OutlinedButton(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    border = BorderStroke(1.dp, RamonageTheme.colors.accent),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = RamonageTheme.colors.accentText),
) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(text = text, modifier = Modifier.semantics { contentDescription = description })
}
