package com.gbetton.ramonage.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/** The bar at the bottom of the screens, which leads to the tabs. */
@Composable
internal fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    // Decorative: the label names the tab.
                    icon = { Icon(painter = painterResource(tab.icon), contentDescription = null) },
                    label = {
                        Text(
                            text = stringResource(tab.label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (tab == selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    },
                    colors =
                    NavigationBarItemDefaults.colors(
                        selectedIconColor = RamonageTheme.colors.accent,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = EmberBright.copy(alpha = SELECTED_TAB_ALPHA),
                        unselectedIconColor = RamonageTheme.colors.muted,
                        unselectedTextColor = RamonageTheme.colors.muted,
                    ),
                )
            }
        }
    }
}

private const val SELECTED_TAB_ALPHA = 0.18f
