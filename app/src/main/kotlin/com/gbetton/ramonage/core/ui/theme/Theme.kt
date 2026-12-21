package com.gbetton.ramonage.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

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
    CompositionLocalProvider(LocalRamonageColors provides DarkColors) {
        MaterialTheme(colorScheme = SootAndEmber, typography = RamonageTypography, content = content)
    }
}

/** What [RamonageTheme] adds to `MaterialTheme`. */
object RamonageTheme {
    val colors: RamonageColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRamonageColors.current
}
