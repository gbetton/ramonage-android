package com.gbetton.ramonage.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The colors of the app by what they are for, beside the ones of the Material color scheme.
 *
 * @param strong the text that stands out a little less than the main one.
 * @param secondary the text that completes the main one.
 * @param muted the labels, hints and icons in the background.
 * @param disabled what cannot be chosen.
 * @param accent the main buttons, the outlines and marks that stand out.
 * @param onAccent the text and icons on [accent].
 * @param accentText the text and icons that stand out, also on [accentBackground].
 * @param accentBackground the appointments and the insert tags.
 * @param accentBorder the outline of [accentBackground].
 * @param neutralBackground the heating system tags.
 * @param controlOutline the outline of the fields and of the chips.
 * @param strongOutline an outline seen on a card, whose own outline is the one of the color scheme.
 * @param gridLine the lines on the background of the screen.
 * @param quiet the break and the absences of the agenda, and a suggestion that cannot be given.
 * @param freeBackground the free time of the agenda.
 * @param freeBorder the outline of [freeBackground].
 * @param freeText the text on [freeBackground].
 * @param handledBackground what a card swiped to mark a request as handled uncovers.
 * @param onHandled the text and icon on [handledBackground].
 * @param alertTitle the title of a failure.
 * @param alertBackground the card of a failure.
 * @param alertBorder the outline of [alertBackground], and of the buttons that delete.
 */
@Immutable
data class RamonageColors(
    val strong: Color,
    val secondary: Color,
    val muted: Color,
    val disabled: Color,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val accentBackground: Color,
    val accentBorder: Color,
    val neutralBackground: Color,
    val controlOutline: Color,
    val strongOutline: Color,
    val gridLine: Color,
    val quiet: Color,
    val freeBackground: Color,
    val freeBorder: Color,
    val freeText: Color,
    val handledBackground: Color,
    val onHandled: Color,
    val alertTitle: Color,
    val alertBackground: Color,
    val alertBorder: Color,
)

internal val DarkColors =
    RamonageColors(
        strong = Stone200,
        secondary = Stone300,
        muted = Stone400,
        disabled = Stone600,
        accent = EmberBright,
        onAccent = Soot,
        accentText = EmberLight,
        accentBackground = EmberDeep,
        accentBorder = EmberDark,
        neutralBackground = SootBorder,
        controlOutline = SootBorder,
        strongOutline = Stone600,
        gridLine = SootRaised,
        quiet = SootDeep,
        freeBackground = LimeTint,
        freeBorder = Lime700,
        freeText = Lime300,
        handledBackground = Lime800,
        onHandled = Color.White,
        alertTitle = AlertOnDarkTitle,
        alertBackground = AlertOnDarkBackground,
        alertBorder = AlertOnDarkBorder,
    )

internal val LightColors =
    RamonageColors(
        strong = Stone700,
        secondary = Stone600,
        muted = Stone550,
        disabled = Stone400,
        accent = Ember,
        onAccent = Color.White,
        accentText = EmberDark,
        accentBackground = Ember100,
        accentBorder = EmberLight,
        neutralBackground = Stone100,
        controlOutline = Stone300,
        strongOutline = Stone300,
        gridLine = Stone200,
        quiet = Stone200,
        freeBackground = GreenWash,
        freeBorder = Green400,
        freeText = Green700,
        handledBackground = Green700,
        onHandled = Color.White,
        alertTitle = AlertOnLightTitle,
        alertBackground = AlertOnLightBackground,
        alertBorder = AlertOnLightBorder,
    )

internal val LocalRamonageColors = staticCompositionLocalOf { DarkColors }
