package com.gbetton.ramonage.feature.appointments

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class CustomerHistoryScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 12, 14)
    private var refreshes = 0
    private var backs = 0

    private fun show(state: CustomerHistoryUiState) = compose.setContent {
        RamonageTheme {
            CustomerHistoryContent(
                state = state,
                name = "Camille Durand",
                now = monday.atTime(12, 0),
                actions = CustomerHistoryActions(onRefresh = { refreshes++ }, onBack = { backs++ }),
            )
        }
    }

    @Test
    fun `shows the appointments by year, the upcoming ones told, with their notes`() {
        show(
            CustomerHistoryUiState(
                customerId = "c1",
                appointments =
                listOf(
                    DatedAppointment(LocalDate.of(2027, 1, 14), appointment("09:00", "10:00")),
                    DatedAppointment(monday, appointment("08:00", "09:00").copy(notes = "Portail")),
                ),
            ),
        )

        compose.onNodeWithText("Rendez-vous de Camille Durand").assertIsDisplayed()
        compose.onNodeWithText("2").assertIsDisplayed()
        compose.onNodeWithText("2027").assertIsDisplayed()
        compose.onNodeWithText("jeu. 14 janv. · 09:00 – 10:00 · à venir").assertIsDisplayed()
        compose.onNodeWithText("2026").assertIsDisplayed()
        compose.onNodeWithText("lun. 14 déc. · 08:00 – 09:00").assertIsDisplayed()
        compose.onNodeWithText("Portail").assertIsDisplayed()
    }

    @Test
    fun `tells a customer without appointments, and goes back`() {
        show(CustomerHistoryUiState(customerId = "c1", appointments = emptyList()))

        compose.onNodeWithText("Aucun rendez-vous pour ce client.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour").performClick()

        assertEquals(1, backs)
    }

    @Test
    fun `tells a failure, and tries again`() {
        show(CustomerHistoryUiState(customerId = "c1", error = ApiError.Network))

        compose.onNodeWithText("Réessayer").performClick()

        assertEquals(1, refreshes)
    }

    @Test
    fun `tells a customer deleted meanwhile`() {
        show(CustomerHistoryUiState(customerId = "c1", error = ApiError.Http(404)))

        compose.onNodeWithText("Ce client n'existe pas ou a été supprimé.").assertIsDisplayed()
    }
}
