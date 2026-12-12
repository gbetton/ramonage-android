package com.gbetton.ramonage.feature.appointments

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AppointmentsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 12, 14)
    private val loads = mutableListOf<LocalDate>()

    private fun show(days: Map<LocalDate, DayUiState>) = compose.setContent {
        RamonageTheme {
            AppointmentsContent(state = AppointmentsUiState(days), today = monday, onLoad = { loads += it })
        }
    }

    @Test
    fun `shows today's appointments, free half hours, break and absences, and loads the day`() {
        show(mapOf(monday to DayUiState(schedule = sampleDay)))

        compose.onNodeWithText("Aujourd'hui").assertIsDisplayed()
        compose.onNodeWithText("Lundi 14 décembre").assertIsDisplayed()
        compose.onNodeWithText("08:00 – 09:00").assertExists()
        compose.onNodeWithText("DURAND Camille · Annecy").assertExists()
        compose.onNodeWithText("MARTIN Élise · Talloires-Montmin").assertExists()
        compose.onNodeWithText("Libre · 09:00").assertExists()
        compose.onNodeWithText("Pause").assertExists()
        compose.onNodeWithText("Absent · 15:30 – 17:30").assertExists()
        compose.onNodeWithText("Formation").assertExists()
        compose.onNodeWithText("Aucun rendez-vous ce jour.").assertDoesNotExist()
        assertEquals(listOf(monday), loads)
    }

    @Test
    fun `shows the next day with the arrow, and comes back to today`() {
        show(emptyMap())

        compose.onNodeWithContentDescription("Jour suivant").performClick()

        compose.onNodeWithText("Demain").assertIsDisplayed()
        compose.onNodeWithText("Mardi 15 décembre").assertIsDisplayed()
        compose.onNodeWithText("Aujourd'hui").performClick()
        compose.onNodeWithText("Lundi 14 décembre").assertIsDisplayed()
        compose.onNodeWithText("Aujourd'hui").assertIsDisplayed()
        assertEquals(listOf(monday, monday.plusDays(1), monday), loads)
    }

    @Test
    fun `changes the day by swiping, left for the next one, right for the one before`() {
        show(emptyMap())

        compose.onRoot().performTouchInput { swipeLeft() }
        compose.onNodeWithText("Demain").assertIsDisplayed()
        compose.onRoot().performTouchInput { swipeRight() }
        compose.onRoot().performTouchInput { swipeRight() }

        compose.onNodeWithText("Hier").assertIsDisplayed()
        compose.onNodeWithText("Dimanche 13 décembre").assertIsDisplayed()
        assertEquals(listOf(monday, monday.plusDays(1), monday, monday.minusDays(1)), loads)
    }

    @Test
    fun `names a farther day by its weekday, and the year when it is not this one`() {
        show(emptyMap())

        repeat(3) { compose.onNodeWithContentDescription("Jour précédent").performClick() }
        compose.onNodeWithText("Vendredi").assertIsDisplayed()
        compose.onNodeWithText("11 décembre").assertIsDisplayed()
        repeat(20) { compose.onNodeWithContentDescription("Jour suivant").performClick() }
        compose.onNodeWithText("31 décembre").assertIsDisplayed()
        compose.onNodeWithContentDescription("Jour suivant").performClick()
        compose.onNodeWithText("1 janvier 2027").assertIsDisplayed()
    }

    @Test
    fun `shows a day without appointments with its free time`() {
        show(mapOf(monday to DayUiState(schedule = DaySchedule(workingHours, emptyList(), emptyList()))))

        compose.onNodeWithText("Aucun rendez-vous ce jour.").assertIsDisplayed()
        compose.onNodeWithText("Libre · 08:00").assertExists()
    }

    @Test
    fun `tells when the day cannot be loaded, and tries again`() {
        show(mapOf(monday to DayUiState(error = ApiError.Network)))

        compose.onNodeWithText(
            "Les rendez-vous n'ont pas pu être chargés. Le serveur ne répond pas.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Réessayer").performClick()

        assertEquals(listOf(monday, monday), loads)
    }

    @Test
    fun `keeps a short appointment tall enough for its line of text`() {
        val short = appointment("08:00", "08:15")
        show(mapOf(monday to DayUiState(schedule = DaySchedule(workingHours, listOf(short), emptyList()))))

        compose.onNodeWithTag("appointment-${short.id}").assertHeightIsAtLeast(28.dp)
        // On one line, after its start.
        compose.onNodeWithText("08:00  DURAND Camille · Annecy").assertExists()
    }
}
