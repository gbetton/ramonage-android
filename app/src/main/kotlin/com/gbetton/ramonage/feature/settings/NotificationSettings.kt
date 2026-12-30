package com.gbetton.ramonage.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.phone.RequestKind

/** A row for each kind of request, which opens the settings of Android. */
@Composable
internal fun NotificationSettings(notifications: NotificationsChoice) = Group {
    RequestKind.entries.forEachIndexed { index, kind ->
        if (index > 0) {
            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = MaterialTheme.colorScheme.outline)
        }
        val enabled = kind in notifications.enabled
        Row(
            modifier = Modifier.clickable(role = Role.Button) { notifications.onOpen(kind) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Setting(
                kind.icon,
                stringResource(kind.label),
                stringResource(if (enabled) R.string.notifications_on else R.string.notifications_off),
                Modifier.weight(1f),
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.padding(end = 16.dp),
                tint = RamonageTheme.colors.muted,
            )
        }
    }
}
