package com.gbetton.ramonage.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.Ember
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/** The bar at the bottom of the screens, which leads to the tabs; each shows its number [toHandle], unless it is 0. */
@Composable
internal fun BottomBar(selected: Tab, toHandle: (Tab) -> Int, onSelect: (Tab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            Tab.entries.forEach { tab ->
                val count = toHandle(tab)
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = { TabIcon(tab, count) },
                    label = { TabLabel(tab, count, tab == selected) },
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

/** The icon of [tab], with [count] in a badge as in the web menu, unless it is 0. Decorative: the label says both. */
@Composable
private fun TabIcon(tab: Tab, count: Int) = BadgedBox(
    badge = {
        if (count > 0) {
            Badge(
                // Beside the icon more than over it, so that the arrow of the incoming call can be seen.
                modifier = Modifier.offset(x = 11.dp, y = (-3).dp).sizeIn(minWidth = 18.dp, minHeight = 18.dp),
                containerColor = Ember,
                contentColor = Color.White,
            ) {
                Text(text = "$count", fontWeight = FontWeight.Bold)
            }
        }
    },
) {
    Icon(painter = painterResource(tab.icon), contentDescription = null)
}

/** The name of [tab]; TalkBack also says what [count] means. */
@Composable
private fun TabLabel(tab: Tab, count: Int, selected: Boolean) {
    val name = stringResource(tab.label)
    val described = if (count > 0) stringResource(R.string.tab_to_handle, name, count) else null
    Text(
        text = name,
        // Five names side by side: without the space that Material 3 adds between the letters.
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        // On a narrow phone, over the space between the tabs rather than on two lines.
        softWrap = false,
        overflow = TextOverflow.Visible,
        modifier = Modifier.semantics { described?.let { contentDescription = it } },
    )
}

private const val SELECTED_TAB_ALPHA = 0.18f
