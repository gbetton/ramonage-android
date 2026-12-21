package com.gbetton.ramonage.feature.appointments

import android.app.Application
import android.content.Intent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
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
class AppointmentsScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 12, 14)
    private val loads = mutableListOf<LocalDate>()
    private val opened = mutableListOf<String>()
    private val edited = mutableListOf<Pair<String, LocalDate>>()
    private val added = mutableListOf<Pair<LocalDate, DaySegment.Free?>>()

    private fun show(days: Map<LocalDate, DayUiState>) = compose.setContent {
        RamonageTheme {
            AppointmentsContent(
                state = AppointmentsUiState(days),
                today = monday,
                actions =
                AppointmentsActions(
                    onLoad = { loads += it },
                    onOpenCustomer = { opened += it },
                    onEdit = { appointment, date -> edited += appointment.id to date },
                    onNew = { date, slot -> added += date to slot },
                    routeButton = { date -> Text("Itinéraire du $date") },
                ),
                messages = remember { SnackbarHostState() },
            )
        }
    }

    @Test
    fun `shows the route button of the day shown`() {
        show(emptyMap())
        compose.onNodeWithText("Itinéraire du $monday").assertIsDisplayed()

        compose.onRoot().performTouchInput { swipeLeft() }

        compose.onNodeWithText("Itinéraire du ${monday.plusDays(1)}").assertIsDisplayed()
    }

    private fun showOne(appointment: Appointment) =
        show(mapOf(monday to DayUiState(schedule = DaySchedule(workingHours, listOf(appointment), emptyList()))))

    @Test
    fun `shows today's appointments, free half hours, break and absences, and loads the day`() {
        show(mapOf(monday to DayUiState(schedule = sampleDay)))

        compose.onNodeWithText("Aujourd'hui").assertIsDisplayed()
        compose.onNodeWithText("Lundi 14 décembre").assertIsDisplayed()
        compose.onNodeWithText("08:00 – 09:00").assertExists()
        compose.onNodeWithText("DURAND Camille").assertExists()
        compose.onNodeWithText("Annecy").assertExists()
        compose.onNodeWithText("MARTIN Élise").assertExists()
        compose.onNodeWithText("Talloires-Montmin").assertExists()
        compose.onNodeWithText("Libre · 09:00").assertExists()
        compose.onNodeWithText("Pause").assertExists()
        compose.onNodeWithText("Absent · 15:30 – 17:30").assertExists()
        compose.onNodeWithText("Formation").assertExists()
        compose.onNodeWithText("Aucun rendez-vous ce jour.").assertDoesNotExist()
        assertEquals(listOf(monday), loads)
    }

    @Test
    fun `shows the road to the next appointment after the town, when known`() {
        val travels = sampleTravels.copy(roads = sampleTravels.roads - "Favre-09:30")
        show(mapOf(monday to DayUiState(schedule = sampleDay, travels = travels)))

        compose.onNodeWithText(" · 6,4 km ↓").assertExists()
        compose.onNodeWithContentDescription("6,4 km jusqu'au rendez-vous suivant").assertExists()
        // Neither a road that is not known, nor one from the last appointment.
        compose.onAllNodesWithText("↓", substring = true).assertCountEquals(1)
    }

    @Test
    fun `shows the road as a driving time, and on a short appointment`() {
        val short = appointment("08:00", "08:30")
        val travels = TravelsToNext(Travel.TIME, mapOf(short.id to Road(13_800, 1_140)))
        val day = DaySchedule(workingHours, listOf(short, appointment("09:00", "10:00", "Favre")), emptyList())
        show(mapOf(monday to DayUiState(schedule = day, travels = travels)))

        compose.onNodeWithText(" · 19 min ↓").assertExists()
    }

    @Test
    fun `shows the next day, and comes back to today`() {
        show(emptyMap())

        compose.onRoot().performTouchInput { swipeLeft() }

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

        repeat(3) { compose.onRoot().performTouchInput { swipeRight() } }
        compose.onNodeWithText("Vendredi").assertIsDisplayed()
        compose.onNodeWithText("11 décembre").assertIsDisplayed()
        repeat(20) { compose.onRoot().performTouchInput { swipeLeft() } }
        compose.onNodeWithText("31 décembre").assertIsDisplayed()
        compose.onRoot().performTouchInput { swipeLeft() }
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
        showOne(short)

        compose.onNodeWithTag("appointment-${short.id}").assertHeightIsAtLeast(48.dp)
        // Its start before its customer, then its town.
        compose.onNodeWithText("08:00  DURAND Camille").assertExists()
        compose.onNodeWithText("Annecy").assertExists()
    }

    @Test
    fun `calls the customer of an appointment, opens its details and the directions to its address`() {
        showOne(appointment("08:00", "09:00"))
        // Robolectric records the activities started, without opening them.
        val activity = shadowOf(ApplicationProvider.getApplicationContext<Application>())

        compose.onNodeWithContentDescription("Appeler Camille Durand").performClick()
        val dial = activity.nextStartedActivity
        assertEquals(Intent.ACTION_DIAL, dial.action)
        assertEquals("tel:0612345678", dial.data.toString())

        compose.onNodeWithContentDescription("Itinéraire vers Camille Durand").performClick()
        val maps = activity.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, maps.action)
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=12%20Rue%20des%20Lilas%2074000%20Annecy",
            maps.data.toString(),
        )

        compose.onNodeWithContentDescription("Fiche de Camille Durand").performClick()
        assertEquals(listOf("customer-Durand"), opened)
    }

    @Test
    fun `opens the form of an appointment tapped beside its buttons`() {
        showOne(appointment("09:00", "10:00"))

        compose.onNodeWithTag("appointment-Durand-09:00").performClick()

        assertEquals(listOf("Durand-09:00" to monday), edited)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `adds an appointment on the free half hour tapped, or on the day alone`() {
        show(mapOf(monday to DayUiState(schedule = sampleDay)))

        compose.onNodeWithText("Libre · 09:00").performClick()
        compose.onNodeWithContentDescription("Nouveau rendez-vous le", substring = true).performClick()

        val slot = DaySegment.Free(minutesOf("09:00"), minutesOf("09:30"))
        assertEquals(listOf(monday to slot, monday to null), added)
        assertEquals(emptyList<Pair<String, LocalDate>>(), edited)
    }

    @Test
    fun `adds nothing when an appointment, the break or an absence is tapped`() {
        show(mapOf(monday to DayUiState(schedule = sampleDay)))

        compose.onNodeWithTag("appointment-Durand-08:00").performClick()
        compose.onNodeWithText("Pause").performScrollTo().performClick()
        compose.onNodeWithText("Formation").performScrollTo().performClick()

        assertEquals(emptyList<Pair<LocalDate, DaySegment.Free?>>(), added)
    }

    @Test
    fun `offers no call for a customer without a phone number`() {
        val perrin = appointment("08:00", "09:00", "Perrin", firstName = null)
        showOne(perrin.copy(customer = perrin.customer.copy(phone = "")))

        compose.onNodeWithContentDescription("Pas de numéro de téléphone pour Perrin").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Fiche de Perrin").assertIsEnabled()
    }

    @Test
    fun `says when no app of the device can open the phone or the map`() {
        // No app answers the intents: Robolectric then refuses to start them, as a device without a dialer does.
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)
        showOne(appointment("08:00", "09:00"))

        compose.onNodeWithContentDescription("Itinéraire vers Camille Durand").performClick()

        compose.onNodeWithText("Aucune application de cet appareil ne peut ouvrir ce lien.").assertIsDisplayed()
    }
}
