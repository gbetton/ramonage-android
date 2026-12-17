package com.gbetton.ramonage.feature.route

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class DayRouteButtonTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val day = LocalDate.of(2026, 12, 14)
    private val asked = mutableListOf<LocalDate>()
    private val opened = mutableListOf<Boolean>()
    private var dismissed = 0

    private fun show(state: DayRouteUiState) = compose.setContent {
        RamonageTheme {
            DayRouteButton(day, state) { asked += it }
            DayRouteEffects(state, onOpened = { opened += it }, onDismiss = { dismissed++ })
        }
    }

    @Test
    fun `asks the route of the day shown`() {
        show(DayRouteUiState())

        compose.onNodeWithContentDescription("Itinéraire du lundi 14 décembre dans Google Maps").performClick()

        assertEquals(listOf(day), asked)
    }

    @Test
    fun `shows a progress indicator in place of the icon while the route is asked`() {
        show(DayRouteUiState(loading = day))

        compose.onNodeWithContentDescription("Itinéraire", substring = true).assertDoesNotExist()
    }

    @Test
    fun `opens the link in Google Maps, or the browser`() {
        // Robolectric records the activities started, without opening them.
        val activity = shadowOf(ApplicationProvider.getApplicationContext<Application>())

        show(DayRouteUiState(link = "https://www.google.com/maps/dir/?api=1"))

        compose.waitForIdle()
        val maps = activity.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, maps.action)
        assertEquals("https://www.google.com/maps/dir/?api=1", maps.data.toString())
        assertEquals(listOf(true), opened)
    }

    @Test
    fun `tells why the route does not open, in a dialog`() {
        show(DayRouteUiState(problem = RouteProblem.TOO_MANY_STOPS))

        compose.onNodeWithText("Itinéraire du jour").assertExists()
        compose.onNodeWithText("Plus de 9 rendez-vous ce jour-là : Google Maps ne prend que 9 étapes.").assertExists()
        compose.onNodeWithText("OK").performClick()

        assertEquals(1, dismissed)
    }

    @Test
    fun `tells a failure of the back end`() {
        show(DayRouteUiState(error = ApiError.Network))
        compose.onNodeWithText("L'itinéraire n'a pas pu être chargé. Le serveur ne répond pas.").assertExists()
    }

    @Test
    fun `says nothing of an expired session, which signs out`() {
        show(DayRouteUiState(error = ApiError.Http(401)))
        compose.onNodeWithText("Itinéraire du jour").assertDoesNotExist()
    }
}
