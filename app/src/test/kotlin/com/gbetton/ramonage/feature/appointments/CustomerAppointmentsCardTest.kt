package com.gbetton.ramonage.feature.appointments

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class CustomerAppointmentsCardTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val next = AppointmentStart("n", LocalDate.of(2026, 12, 17), 14 * 60)
    private val last = AppointmentStart("l", LocalDate.of(2026, 12, 14), 8 * 60)
    private val edited = mutableListOf<AppointmentStart>()
    private var histories = 0

    private fun show(dates: AppointmentDates?) = compose.setContent {
        RamonageTheme {
            CustomerAppointmentsCard(
                AppointmentDatesUiState(customerId = "c1", dates = dates),
                CustomerAppointmentsActions(onEdit = { edited += it }, onHistory = { histories++ }),
            )
        }
    }

    @Test
    fun `opens the next appointment, shows the last one, and opens the history`() {
        show(AppointmentDates(next, last))

        compose.onNodeWithContentDescription("Modifier le rendez-vous du jeu. 17 déc. 2026 · 14:00").performClick()
        compose.onNodeWithText("lun. 14 déc. 2026 · 08:00").assertIsDisplayed()
        compose.onNodeWithText("Historique des rendez-vous").performClick()

        assertEquals(listOf(next), edited)
        assertEquals(1, histories)
    }

    @Test
    fun `leaves the next row empty without a next appointment`() {
        show(AppointmentDates(next = null, last = last))

        compose.onNodeWithText("Prochain").assertIsDisplayed()
        compose.onNodeWithContentDescription("Modifier le rendez-vous", substring = true).assertDoesNotExist()
        compose.onNodeWithText("lun. 14 déc. 2026 · 08:00").assertIsDisplayed()
    }

    @Test
    fun `shows neither the last one nor the history without a past appointment`() {
        show(AppointmentDates(next = next, last = null))

        compose.onNodeWithText("Dernier").assertDoesNotExist()
        compose.onNodeWithText("Historique des rendez-vous").assertDoesNotExist()
    }

    @Test
    fun `shows dashes and keeps the history while the dates are not known`() {
        show(null)

        compose.onNodeWithText("Dernier").assertIsDisplayed()
        compose.onNodeWithText("Historique des rendez-vous").assertIsDisplayed()
    }
}
