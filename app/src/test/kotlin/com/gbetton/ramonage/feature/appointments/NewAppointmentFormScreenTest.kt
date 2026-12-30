package com.gbetton.ramonage.feature.appointments

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.testing.MainLooperFlush
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class NewAppointmentFormScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 12, 14)
    private val favre = appointment("10:30", "11:30", "Favre", "Lucien", "Sevrier")
    private val camille = customer()
    private val elise =
        customer().copy(id = "e", firstName = "Élise", lastName = "Martin", phone = "06 98 76 54 32", email = null)
    private val repository = mockk<AppointmentsRepository>()
    private val travels = mockk<TravelsRepository>()
    private val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
    private val results = mutableListOf<AppointmentFormResult?>()

    private val found = mapOf("0698" to listOf(elise), "durand" to listOf(camille))

    @Before
    fun setUp() {
        coEvery { repository.travel() } returns ApiResult.Success(Travel.DISTANCE)
        coEvery { repository.serviceDurations() } returns ApiResult.Success(serviceDurations)
        coEvery { travels.roadsToNext(any()) } returns ApiResult.Success(emptyMap())
        coEvery { repository.period(any(), any()) } returns
            ApiResult.Success(PeriodSchedule(workingHours, mapOf(monday to listOf(favre)), emptyMap()))
        coEvery { repository.roads(any(), any()) } returns
            ApiResult.Success(mapOf(favre.customer.id to Road(4_200, 300)))
        coEvery { repository.create(any()) } returns ApiResult.Success(Unit)
    }

    private fun show(customer: AppointmentCustomer? = null) {
        viewModel.open(monday, customer = customer)
        compose.setContent {
            RamonageTheme {
                val state by viewModel.uiState.collectAsState()
                AppointmentFormScreen(
                    viewModel,
                    today = monday,
                    // As the back end finds them.
                    suggestions = found[state.customerSearch].orEmpty(),
                    onDone = { results += it },
                )
            }
        }
    }

    @Test
    fun `suggests the earliest slot, and the near one only once a customer is chosen`() {
        show()

        compose.onNodeWithText("Lun. 14 déc. · 08:00").performScrollTo().assertHasClickAction()
        compose.onNodeWithText("Choisissez d'abord un client").performScrollTo().assertHasNoClickAction()
    }

    @Test
    fun `tells what is missing, without deletion`() {
        show()

        compose.onNodeWithText("Nouveau rendez-vous").assertIsDisplayed()
        compose.onNodeWithText("Supprimer").assertDoesNotExist()
        compose.onNodeWithText("Créer le rendez-vous").performClick()

        compose.onNodeWithText("Choisissez un client dans la liste.").assertIsDisplayed()
        compose.onNodeWithText("Choisissez l'heure de début.").performScrollTo().assertIsDisplayed()
        coVerify(exactly = 0) { repository.create(any()) }
    }

    @Test
    fun `finds a customer by phone, then adds the appointment`() {
        show()

        compose.onNodeWithTag("customer").performTextInput("0698")
        compose.onNodeWithText("MARTIN Élise").performClick()
        compose.onNodeWithText("MARTIN Élise – Annecy").assertIsDisplayed()
        compose.onNodeWithTag("slot-14:00").performScrollTo().performClick()
        compose.onNodeWithText("Créer le rendez-vous").performClick()
        compose.waitForIdle()

        coVerify {
            repository.create(
                AppointmentFormValues(
                    elise.toAppointmentCustomer(),
                    listOf(ServiceKind.CHIMNEY_SWEEPING),
                    monday,
                    minutesOf("14:00"),
                    minutesOf("15:00"),
                    "",
                ),
            )
        }
        assertEquals(listOf(AppointmentFormResult(deleted = false, monday, monday, created = true)), results)
    }

    @Test
    fun `is for a chimney sweeping at first, and asks for at least one service`() {
        show(camille.toAppointmentCustomer())
        compose.onNodeWithTag("slot-14:00").performScrollTo().performClick()

        compose.onNodeWithText("Nettoyage de toit").performScrollTo().assertIsNotSelected()
        compose.onNodeWithText("Ramonage").assertIsSelected().performClick()
        compose.onNodeWithText("Choisissez au moins une prestation.").assertIsDisplayed()
        compose.onNodeWithText("Créer le rendez-vous").performClick()
        compose.waitForIdle()
        coVerify(exactly = 0) { repository.create(any()) }

        compose.onNodeWithText("Nettoyage de toit").performClick()
        compose.onNodeWithText("Choisissez au moins une prestation.").assertDoesNotExist()
        compose.onNodeWithText("Créer le rendez-vous").performClick()
        compose.waitForIdle()
        coVerify { repository.create(match { it.services == listOf(ServiceKind.ROOF_CLEANING) }) }
    }

    @Test
    fun `lets another customer be searched once one is chosen`() {
        show()

        compose.onNodeWithTag("customer").performTextInput("durand")
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithContentDescription("Changer de client").performClick()

        compose.onNodeWithText("Rechercher un nom, un téléphone, une ville").assertIsDisplayed()
    }

    @Test
    fun `shows the customer it was opened for, who cannot be changed`() {
        show(camille.toAppointmentCustomer())

        compose.onNodeWithText("DURAND Camille – Annecy").assertIsDisplayed()
        compose.onNodeWithContentDescription("Changer de client").assertDoesNotExist()
        compose.onNodeWithText("4,2 km →", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }
}
