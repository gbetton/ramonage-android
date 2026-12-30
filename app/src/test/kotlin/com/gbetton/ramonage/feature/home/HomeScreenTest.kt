package com.gbetton.ramonage.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.AppointmentDates
import com.gbetton.ramonage.feature.appointments.AppointmentDatesUiState
import com.gbetton.ramonage.feature.appointments.AppointmentFormResult
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.feature.appointments.CustomerAppointmentsCard
import com.gbetton.ramonage.feature.appointments.DaySegment
import com.gbetton.ramonage.feature.appointments.appointment
import com.gbetton.ramonage.feature.appointments.today
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.feature.customers.customerCallbacks
import com.gbetton.ramonage.feature.customers.customerList
import com.gbetton.ramonage.feature.customers.shown
import com.gbetton.ramonage.feature.phone.RequestKind
import com.gbetton.ramonage.feature.settings.NotificationsChoice
import com.gbetton.ramonage.feature.settings.SettingsChoices
import com.gbetton.ramonage.feature.settings.SettingsContent
import com.gbetton.ramonage.feature.settings.ThemeChoice
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.feature.update.updateState
import com.gbetton.ramonage.testing.MainLooperFlush
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private var toHandle by mutableIntStateOf(0)
    private var toAnswer by mutableIntStateOf(0)
    private var toOpen by mutableStateOf<RequestKind?>(null)
    private var signOuts = 0
    private var refreshes = 0
    private val opened = mutableListOf<String>()
    private val appointmentDates =
        AppointmentDatesUiState(
            customerId = customer().id,
            dates =
            AppointmentDates(
                next = AppointmentStart("next", MONDAY.plusDays(3), 14 * 60),
                last = AppointmentStart("last", MONDAY, 8 * 60),
            ),
        )

    @Composable
    private fun Settings() = SettingsContent(
        admin = SignedInAdmin("admin@example.com", "Alex Bernard"),
        update = updateState(),
        choices = SettingsChoices(ThemeChoice(AppTheme.DARK) {}, NotificationsChoice(emptySet()) {}),
        onUpdate = {},
        onSignOut = { signOuts++ },
    )

    private fun requests() = RequestsTabs(
        appointments =
        AppointmentRequestsTab(
            toAnswer,
            content = { navigation, _ ->
                Column {
                    TextButton(onClick = { navigation.onShowDay("a1") }) { Text("Rendez-vous demandés") }
                    TextButton(onClick = { navigation.onShowAppointment(AppointmentStart("p1", MONDAY, 600)) }) {
                        Text("Rendez-vous validé")
                    }
                }
            },
            day = { id, onBack, _ -> TextButton(onClick = onBack) { Text("Journée de $id") } },
        ),
        callbacks = RequestsTab(toHandle) { Text("Visiteurs à rappeler") },
        toOpen = toOpen,
        onOpened = { toOpen = null },
    )

    @Before
    fun setUp() = compose.setContent {
        RamonageTheme {
            HomeContent(
                customer = shown(customer()),
                callbacks = customerCallbacks(onOpen = { opened += it }, onRefresh = { refreshes++ }),
                settings = { Settings() },
                requests = requests(),
                screens =
                HomeScreens(
                    customerList = customerList(listOf(customer())),
                    customerForm = { id, onDone ->
                        Column {
                            Text("Formulaire ${id ?: "nouveau"}")
                            TextButton(onClick = { onDone(null) }) { Text("Annuler") }
                            TextButton(onClick = { onDone(customer()) }) { Text("Valider") }
                        }
                    },
                    appointments = { navigation, messages ->
                        Column {
                            Text("Agenda")
                            SnackbarHost(messages)
                            TextButton(onClick = { navigation.onOpenCustomer(customer().id) }) { Text("Fiche") }
                            TextButton(onClick = { navigation.onOpenCustomer("new") }) { Text("Nouveau") }
                            TextButton(onClick = { navigation.onEdit(appointment("09:00", "10:00"), MONDAY) }) {
                                Text("Ouvrir le rendez-vous")
                            }
                            TextButton(onClick = { navigation.onNew(MONDAY, null) }) { Text("Ajouter") }
                            TextButton(onClick = { navigation.onNew(MONDAY, DaySegment.Free(540, 570)) }) {
                                Text("Libre")
                            }
                        }
                    },
                    customerHistory = { id, onBack ->
                        Column {
                            Text("Historique de $id")
                            TextButton(onClick = onBack) { Text("Revenir") }
                        }
                    },
                    customerAppointments = { _, actions -> CustomerAppointmentsCard(appointmentDates, actions) },
                    appointmentForm = { form, onDone ->
                        val date = LocalDate.parse(form.date)
                        Column {
                            Text("Formulaire ${form.id ?: "nouveau"} du $date pour ${form.customerId ?: "?"}")
                            form.slot?.let { Text("De ${it.start} à ${it.end}") }
                            TextButton(onClick = { onDone(null) }) { Text("Fermer") }
                            TextButton(onClick = {
                                onDone(AppointmentFormResult(false, date, date, form.id == null))
                            }) {
                                Text("Enregistrer")
                            }
                            TextButton(onClick = { onDone(AppointmentFormResult(true, date, date)) }) {
                                Text("Supprimer")
                            }
                        }
                    },
                ),
            )
        }
    }

    @Test
    fun `starts on the customers, opens one, and goes back`() {
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithText("Coordonnées").assertIsDisplayed()

        compose.onNodeWithContentDescription("Retour").performClick()

        compose.onNodeWithText("DURAND Camille").assertIsDisplayed()
    }

    private fun touchNotification(kind: RequestKind) {
        toOpen = kind
        compose.waitForIdle()
        assertEquals(null, toOpen)
    }

    @Test
    fun `opens the requests of the notification touched`() {
        touchNotification(RequestKind.APPOINTMENT)
        compose.onNodeWithText("Rendez-vous demandés").assertIsDisplayed()
        compose.onNode(hasText("Demandes") and isSelectable()).assertIsSelected()

        touchNotification(RequestKind.CALLBACK)
        compose.onNodeWithText("Visiteurs à rappeler").assertIsDisplayed()
        compose.onNode(hasText("Rappels") and isSelectable()).assertIsSelected()
    }

    @Test
    fun `opens the requests of the notification touched over a form`() {
        compose.onNodeWithContentDescription("Nouveau client").performClick()

        touchNotification(RequestKind.CALLBACK)
        compose.onNodeWithText("Visiteurs à rappeler").assertIsDisplayed()
        compose.onNode(hasText("Rappels") and isSelectable()).assertIsSelected()
    }

    @Test
    fun `opens the form of a new customer on the whole screen, and goes back to the list`() {
        compose.onNodeWithContentDescription("Nouveau client").performClick()

        compose.onNodeWithText("Formulaire nouveau").assertIsDisplayed()
        compose.onNodeWithText("Réglages", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Valider").performClick()

        compose.onNodeWithText("DURAND Camille").assertIsDisplayed()
        compose.onNodeWithText("Modifications enregistrées").assertDoesNotExist()
    }

    @Test
    fun `changes a customer from its details, and confirms it there`() {
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithText("Modifier").performClick()

        compose.onNodeWithText("Formulaire ${customer().id}").assertIsDisplayed()
        compose.onNodeWithText("Valider").performClick()

        compose.onNodeWithText("Coordonnées").assertIsDisplayed()
        compose.onNodeWithText("Modifications enregistrées").assertIsDisplayed()
    }

    @Test
    fun `gives up a change without a message`() {
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithText("Modifier").performClick()

        compose.onNodeWithText("Annuler").performClick()

        compose.onNodeWithText("Coordonnées").assertIsDisplayed()
        compose.onNodeWithText("Modifications enregistrées").assertDoesNotExist()
    }

    @Test
    fun `counts the callback requests to handle on their tab, whichever tab is open`() {
        compose.onNodeWithContentDescription("à traiter", substring = true).assertDoesNotExist()

        toHandle = 12

        compose.onNodeWithText("12", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Rappels, 12 à traiter").performClick()
        compose.onNodeWithText("Visiteurs à rappeler").assertIsDisplayed()
        compose.onNodeWithContentDescription("Rappels, 12 à traiter").assertIsSelected()

        toHandle = 0

        compose.onNodeWithContentDescription("à traiter", substring = true).assertDoesNotExist()
        compose.onNodeWithText("0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `counts the appointment requests on their own tab, apart from the callback requests`() {
        toAnswer = 3
        toHandle = 2

        compose.onNodeWithContentDescription("Rappels, 2 à traiter").assertIsDisplayed()
        compose.onNodeWithContentDescription("Demandes, 3 à traiter").performClick()

        compose.onNodeWithText("Rendez-vous demandés").assertIsDisplayed()
        compose.onNodeWithContentDescription("Demandes, 3 à traiter").assertIsSelected()
    }

    @Test
    fun `opens the day of an appointment request in its tab, and goes back to the requests`() {
        compose.onNodeWithText("Demandes", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Rendez-vous demandés").performClick()
        compose.onNodeWithText("Journée de a1").assertIsDisplayed()
        compose.onNode(hasText("Demandes") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("Journée de a1").performClick()

        compose.onNodeWithText("Rendez-vous demandés").assertIsDisplayed()
    }

    @Test
    fun `opens the appointment made of a request, and goes back to the requests`() {
        compose.onNodeWithText("Demandes", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Rendez-vous validé").performClick()
        compose.onNodeWithText("Formulaire p1 du 2026-12-14 pour ?").assertIsDisplayed()
        compose.onNodeWithText("Fermer").performClick()

        compose.onNodeWithText("Rendez-vous demandés").assertIsDisplayed()
    }

    @Test
    fun `never goes back past the screen of the tab`() {
        val backStack = mutableListOf(CustomersRoute, CustomerRoute("c"))

        backStack.goBack()
        backStack.goBack()

        assertEquals(listOf(CustomersRoute), backStack)
    }

    @Test
    fun `shows the account and the version in the settings, and signs out`() {
        compose.onNodeWithText("Réglages", useUnmergedTree = true).performClick()

        compose.onNodeWithText("COMPTE ET APPLICATION").assertIsDisplayed()
        compose.onNodeWithText("Alex Bernard").assertIsDisplayed()
        compose.onNodeWithText("admin@example.com").assertIsDisplayed()
        compose.onNodeWithText("0.1.0.57").assertIsDisplayed()
        compose.onNodeWithText("Se déconnecter").performScrollTo().performClick()
        assertEquals(1, signOuts)
    }

    @Test
    fun `starts each tab again from its own screen`() {
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithText("Réglages", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Clients", useUnmergedTree = true).performClick()

        compose.onNodeWithText("DURAND Camille").assertIsDisplayed()
    }

    @Test
    fun `shows the agenda, then the requests, between the customers and the settings`() {
        // The tab's label: the lowest of the texts, under a screen title that may say the same.
        val left = { label: String ->
            compose.onAllNodesWithText(label, useUnmergedTree = true).fetchSemanticsNodes()
                .maxBy { it.boundsInRoot.top }.boundsInRoot.left
        }
        val tabs = listOf("Clients", "Rendez-vous", "Demandes", "Rappels", "Réglages")
        assertEquals(tabs, tabs.sortedBy(left))

        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Agenda").assertIsDisplayed()
        compose.onNodeWithText("Demandes", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Rendez-vous demandés").assertIsDisplayed()
        compose.onNodeWithText("Rappels", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Visiteurs à rappeler").assertIsDisplayed()
    }

    @Test
    fun `opens a customer from the agenda in its tab, and goes back to the agenda`() {
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Fiche").performClick()
        compose.onNodeWithText("Coordonnées").assertIsDisplayed()
        compose.onNode(hasText("Rendez-vous") and isSelectable()).assertIsSelected()
        compose.onNodeWithContentDescription("Retour").performClick()

        compose.onNodeWithText("Agenda").assertIsDisplayed()
    }

    @Test
    fun `opens the form of an appointment on the whole screen, and confirms a change on the agenda`() {
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Ouvrir le rendez-vous").performClick()
        compose.onNodeWithText("Formulaire Durand-09:00 du 2026-12-14 pour ?").assertIsDisplayed()
        compose.onNodeWithText("Réglages", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Enregistrer").performClick()

        compose.onNodeWithText("Agenda").assertIsDisplayed()
        compose.onNodeWithText("Modifications enregistrées").assertIsDisplayed()
    }

    @Test
    fun `confirms the deletion of an appointment, and gives up the form without a message`() {
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Ouvrir le rendez-vous").performClick()
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Agenda").assertIsDisplayed()
        compose.onNodeWithText("Rendez-vous supprimé").assertDoesNotExist()
        compose.onNodeWithText("Ouvrir le rendez-vous").performClick()
        compose.onNodeWithText("Supprimer").performClick()

        compose.onNodeWithText("Rendez-vous supprimé").assertIsDisplayed()
    }

    @Test
    fun `adds an appointment from the agenda, and confirms it there`() {
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Ajouter").performClick()
        compose.onNodeWithText("Formulaire nouveau du 2026-12-14 pour ?").assertIsDisplayed()
        compose.onNodeWithText("Enregistrer").performClick()

        compose.onNodeWithText("Agenda").assertIsDisplayed()
        compose.onNodeWithText("Rendez-vous créé").assertIsDisplayed()
    }

    @Test
    fun `opens the form of a new appointment over a free half hour of the agenda`() {
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Libre").performClick()

        compose.onNodeWithText("Formulaire nouveau du 2026-12-14 pour ?").assertIsDisplayed()
        compose.onNodeWithText("De 540 à 570").assertIsDisplayed()
    }

    @Test
    fun `adds an appointment for a customer from its details, and goes back to them`() {
        compose.onNodeWithText("DURAND Camille").performClick()

        compose.onNodeWithContentDescription("Nouveau rendez-vous pour Camille Durand").performClick()
        compose.onNodeWithText("Formulaire nouveau du ${today()} pour ${customer().id}").assertIsDisplayed()
        compose.onNodeWithText("Réglages", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Enregistrer").performClick()

        compose.onNodeWithText("Coordonnées").assertIsDisplayed()
        compose.onNodeWithText("Rendez-vous créé").assertIsDisplayed()
    }

    @Test
    fun `opens the appointment history from the details, and goes back to them`() {
        compose.onNodeWithText("DURAND Camille").performClick()

        // The button is after the details: composed once the list is scrolled to it.
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Historique des rendez-vous"))
        compose.onNodeWithText("Historique des rendez-vous").performClick()
        compose.onNodeWithText("Historique de ${customer().id}").assertIsDisplayed()
        compose.onNodeWithText("Revenir").performClick()

        // Back where it was in the details.
        compose.onNodeWithText("Historique des rendez-vous").assertIsDisplayed()
    }

    @Test
    fun `opens the form of the next appointment from the details, and confirms the change there`() {
        compose.onNodeWithText("DURAND Camille").performClick()

        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Historique des rendez-vous"))
        compose.onNodeWithContentDescription("Modifier le rendez-vous du jeu. 17 déc. 2026 · 14:00").performClick()
        compose.onNodeWithText("Formulaire next du 2026-12-17 pour ?").assertIsDisplayed()
        compose.onNodeWithText("Enregistrer").performClick()

        compose.onNodeWithText("Modifications enregistrées").assertIsDisplayed()
    }

    @Test
    fun `opens the customer that the agenda shows`() {
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Fiche").performClick()
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.onNodeWithText("Nouveau").performClick()
        compose.waitForIdle()

        assertEquals(listOf(customer().id, "new"), opened)
    }

    private companion object {
        val MONDAY: LocalDate = LocalDate.of(2026, 12, 14)
    }
}
