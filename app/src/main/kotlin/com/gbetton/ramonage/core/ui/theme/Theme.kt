package com.gbetton.ramonage.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SootAndEmber =
    darkColorScheme(
        primary = EmberBright,
        onPrimary = Soot,
        secondary = EmberLight,
        onSecondary = Soot,
        background = Soot,
        onBackground = Stone50,
        surface = SootRaised,
        onSurface = Stone50,
        onSurfaceVariant = Stone300,
        outline = SootBorder,
        error = AlertOnDark,
        onError = AlertOnDarkBackground,
    )

/** The "Suie et braise" style of ramonage-web, dark like its sign-in screen. */
@Composable
fun RamonageTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SootAndEmber, typography = RamonageTypography, content = content)
}
