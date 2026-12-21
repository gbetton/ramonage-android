package com.gbetton.ramonage.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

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

private val StoneAndEmber =
    lightColorScheme(
        primary = Ember,
        onPrimary = Color.White,
        secondary = EmberDark,
        onSecondary = Color.White,
        background = Stone100,
        onBackground = Soot,
        surface = Color.White,
        onSurface = Soot,
        surfaceVariant = Stone100,
        onSurfaceVariant = Stone600,
        // The menus and the pull-to-refresh indicator, which are lavender by default.
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White,
        outline = Stone200,
        error = AlertOnLight,
        onError = Color.White,
    )

/** The appearance of the app, chosen by each administrator. */
enum class AppTheme { DARK, LIGHT }

/**
 * The "Suie et braise" style of ramonage-web: dark like its sign-in screen, or light like its pages when [theme] says
 * so.
 */
@Composable
fun RamonageTheme(theme: AppTheme = AppTheme.DARK, content: @Composable () -> Unit) {
    val light = theme == AppTheme.LIGHT
    CompositionLocalProvider(LocalRamonageColors provides if (light) LightColors else DarkColors) {
        MaterialTheme(
            colorScheme = if (light) StoneAndEmber else SootAndEmber,
            typography = RamonageTypography,
            content = content,
        )
    }
}

/** What [RamonageTheme] adds to `MaterialTheme`. */
object RamonageTheme {
    val colors: RamonageColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRamonageColors.current
}
