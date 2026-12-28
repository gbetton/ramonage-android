package com.gbetton.ramonage.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** The texts of both themes can be read on their backgrounds: a contrast of 4.5 at least (WCAG AA). */
class RamonageColorsTest {
    @Test
    fun `the texts of the dark theme can be read`() = check(DarkColors, screen = Soot, card = SootRaised)

    @Test
    fun `the texts of the light theme can be read`() = check(LightColors, screen = Stone100, card = Color.White)

    private fun check(colors: RamonageColors, screen: Color, card: Color) = with(colors) {
        listOf(screen, card).forEach { background ->
            readable("strong", strong, background)
            readable("secondary", secondary, background)
            readable("muted", muted, background)
            readable("accentText", accentText, background)
        }
        readable("onAccent", onAccent, accent)
        readable("accentText on its background", accentText, accentBackground)
        readable("strong on a tag", strong, neutralBackground)
        readable("muted on the break", muted, quiet)
        readable("freeText", freeText, freeBackground.compositeOver(screen))
        readable("onHandled", onHandled, handledBackground)
        readable("alertTitle", alertTitle, alertBackground)
    }

    private fun readable(name: String, text: Color, background: Color) {
        val lights = listOf(text.luminance(), background.luminance()).sortedDescending()
        val contrast = (lights[0] + FLARE) / (lights[1] + FLARE)
        assertTrue("$name: $contrast", contrast >= READABLE)
    }

    private companion object {
        const val FLARE = 0.05f
        const val READABLE = 4.5f
    }
}
