package com.gbetton.ramonage.feature.appointments

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.testing.MainLooperFlush
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AppointmentFormScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 12, 14)
    private val changed = appointment("09:00", "10:00")
    private val favre = appointment("10:30", "11:30", "Favre", "Lucien", "Sevrier")

    // Between two appointments and the break: no free slot beside it.
    private val martin = appointment("11:30", "12:00", "Martin", "Élise", "Talloires-Montmin")
    private val repository = mockk<AppointmentsRepository>()
    private val travels = mockk<TravelsRepository>()
    private val freeDays = mockk<FreeDaysRepository>()
    private val results = mutableListOf<AppointmentFormResult?>()

    @Before
    fun setUp() {
        coEvery { repository.travel() } returns ApiResult.Success(Travel.DISTANCE)
        coEvery { repository.serviceDurations() } returns ApiResult.Success(serviceDurations)
        coEvery { travels.roadsToNext(any()) } returns
            ApiResult.Success(mapOf(favre.id to Road(9_600, 700)))
        repository.gives(
            freeDays,
            PeriodSchedule(workingHours, mapOf(monday to listOf(changed, favre, martin)), emptyMap()),
        )
        coEvery { repository.roads(any(), any()) } returns
            ApiResult.Success(
                mapOf(
                    favre.customer.id to Road(4_200, 300),
                    martin.customer.id to Road(13_000, 900),
                ),
            )
        val viewModel = AppointmentFormViewModel(repository, travels, freeDays) { monday }
        viewModel.open(monday, changed)
        compose.setContent {
            RamonageTheme {
                AppointmentFormScreen(viewModel, today = monday, suggestions = emptyList(), onDone = {
                    results +=
                        it
                })
            }
        }
    }

    @Test
    fun `suggests the next slots, and fills in the day and the times of the one tapped`() {
        compose.onNodeWithText("Prochains créneaux").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Le plus tôt à moins de 10 km").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Le plus tôt").performScrollTo().performClick()

        compose.onNodeWithTag("start").performScrollTo().assertTextEquals("Début *", "08:00")
        compose.onNodeWithTag("end").performScrollTo().assertTextEquals("Fin *", "09:00")
    }

    @Test
    fun `shows the customer, the nearness, the calendar and the day's slots with the roads`() {
        compose.onNodeWithText("Modifier le rendez-vous").assertIsDisplayed()
        compose.onNodeWithText("DURAND Camille – Annecy").assertIsDisplayed()
        compose.onNodeWithText("10 km").assertIsDisplayed()
        compose.onNodeWithText("Décembre 2026").performScrollTo().assertIsDisplayed()
        compose
            .onNodeWithContentDescription(
                "lundi 14 décembre 2026 : matin avec un créneau proche, après-midi avec un créneau proche",
            )
            .assertIsSelected()
        compose.onNodeWithContentDescription("dimanche 13 décembre 2026 : fermé").assertExists()
        compose.onNodeWithContentDescription("Commencer à 09:00, près d'un rendez-vous").assertIsSelected()
    }

    @Test
    fun `shows the road to the next appointment, and to the customer beside a free slot only`() {
        compose.onNodeWithText("4,2 km →", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("4,2 km du client choisi", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(" · 9,6 km ↓", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

        // Élise Martin has no free slot beside her appointment, the last of the day.
        compose.onNodeWithText("MARTIN Élise").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("→", substring = true, useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodesWithText("↓", substring = true, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun `picks a start among the day's slots, the end following it`() {
        compose.onNodeWithTag("slot-14:00").performScrollTo().performClick()

        compose.onNodeWithTag("start").performScrollTo().assertTextEquals("Début *", "14:00")
        compose.onNodeWithTag("end").assertTextEquals("Fin *", "15:00")
        compose.onNodeWithText("Durée : 1 h").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `tells a slot already taken`() {
        coEvery { repository.update(any(), any()) } returns ApiResult.Failure(ApiError.Http(409))

        compose.onNodeWithText("Enregistrer").performClick()

        compose
            .onNodeWithText("Ce créneau est déjà pris par un autre rendez-vous. Choisissez un autre horaire.")
            .assertIsDisplayed()
    }

    @Test
    fun `asks before deleting, then closes`() {
        coEvery { repository.delete(changed.id) } returns ApiResult.Success(Unit)

        compose.onNodeWithText("Supprimer").performClick()
        compose
            .onNodeWithText("Le rendez-vous de DURAND Camille du lundi 14 décembre sera supprimé définitivement.")
            .assertIsDisplayed()
        compose.onNodeWithTag("delete-confirm").performClick()
        compose.waitForIdle()

        assertEquals(listOf(AppointmentFormResult(deleted = true, monday, monday)), results)
    }

    @Test
    fun `cannot be closed while a save runs`() {
        val answer = CompletableDeferred<ApiResult<Unit>>()
        coEvery { repository.update(any(), any()) } coAnswers { answer.await() }

        compose.onNodeWithText("Enregistrer").performClick()
        compose.onNodeWithContentDescription("Fermer").assertIsNotEnabled().performClick()
        answer.complete(ApiResult.Success(Unit))
        compose.waitForIdle()

        assertEquals(listOf(AppointmentFormResult(deleted = false, monday, monday)), results)
    }

    @Test
    fun `asks before giving up a change`() {
        compose.onNodeWithTag("slot-14:00").performScrollTo().performClick()

        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.onNodeWithText("Abandonner les modifications ?").assertIsDisplayed()
        compose.onNodeWithText("Abandonner").performClick()

        assertEquals(listOf<AppointmentFormResult?>(null), results)
    }
}
