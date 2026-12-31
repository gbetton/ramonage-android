package com.gbetton.ramonage.userguide

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.address.AddressesRepository
import com.gbetton.ramonage.feature.appointments.AppointmentDates
import com.gbetton.ramonage.feature.appointments.AppointmentDatesUiState
import com.gbetton.ramonage.feature.appointments.AppointmentFormResult
import com.gbetton.ramonage.feature.appointments.AppointmentFormScreen
import com.gbetton.ramonage.feature.appointments.AppointmentFormViewModel
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.feature.appointments.AppointmentsActions
import com.gbetton.ramonage.feature.appointments.AppointmentsContent
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.appointments.AppointmentsUiState
import com.gbetton.ramonage.feature.appointments.CustomerAppointmentsCard
import com.gbetton.ramonage.feature.appointments.CustomerHistoryActions
import com.gbetton.ramonage.feature.appointments.CustomerHistoryContent
import com.gbetton.ramonage.feature.appointments.CustomerHistoryUiState
import com.gbetton.ramonage.feature.appointments.DatedAppointment
import com.gbetton.ramonage.feature.appointments.DayUiState
import com.gbetton.ramonage.feature.appointments.FreeDaysRepository
import com.gbetton.ramonage.feature.appointments.PeriodSchedule
import com.gbetton.ramonage.feature.appointments.Road
import com.gbetton.ramonage.feature.appointments.Travel
import com.gbetton.ramonage.feature.appointments.TravelsRepository
import com.gbetton.ramonage.feature.appointments.appointment
import com.gbetton.ramonage.feature.appointments.gives
import com.gbetton.ramonage.feature.appointments.sampleDay
import com.gbetton.ramonage.feature.appointments.sampleTravels
import com.gbetton.ramonage.feature.appointments.serviceDurations
import com.gbetton.ramonage.feature.appointments.workingHours
import com.gbetton.ramonage.feature.callback.CallbackRequests
import com.gbetton.ramonage.feature.callback.CallbackRequestsContent
import com.gbetton.ramonage.feature.callback.CallbackRequestsUiState
import com.gbetton.ramonage.feature.callback.sampleCallbackRequests
import com.gbetton.ramonage.feature.customers.CustomerFormScreen
import com.gbetton.ramonage.feature.customers.CustomerFormViewModel
import com.gbetton.ramonage.feature.customers.CustomerUiState
import com.gbetton.ramonage.feature.customers.CustomersRepository
import com.gbetton.ramonage.feature.customers.callbacks
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.feature.customers.customerCallbacks
import com.gbetton.ramonage.feature.customers.customerList
import com.gbetton.ramonage.feature.home.AppointmentFormRoute
import com.gbetton.ramonage.feature.home.AppointmentRequestsTab
import com.gbetton.ramonage.feature.home.HomeContent
import com.gbetton.ramonage.feature.home.HomeScreens
import com.gbetton.ramonage.feature.home.RequestsTab
import com.gbetton.ramonage.feature.home.RequestsTabs
import com.gbetton.ramonage.feature.phone.RequestKind
import com.gbetton.ramonage.feature.request.AppointmentRequestsActions
import com.gbetton.ramonage.feature.request.AppointmentRequestsContent
import com.gbetton.ramonage.feature.request.AppointmentRequestsUiState
import com.gbetton.ramonage.feature.request.RequestDayActions
import com.gbetton.ramonage.feature.request.RequestDayContent
import com.gbetton.ramonage.feature.request.RequestDayUiState
import com.gbetton.ramonage.feature.request.sampleAppointmentRequests
import com.gbetton.ramonage.feature.request.sampleRequestDay
import com.gbetton.ramonage.feature.request.sampleRequestRoads
import com.gbetton.ramonage.feature.route.DayRouteButton
import com.gbetton.ramonage.feature.route.DayRouteUiState
import com.gbetton.ramonage.feature.settings.NotificationsChoice
import com.gbetton.ramonage.feature.settings.SettingsChoices
import com.gbetton.ramonage.feature.settings.SettingsContent
import com.gbetton.ramonage.feature.settings.ThemeChoice
import com.gbetton.ramonage.feature.signin.Instance
import com.gbetton.ramonage.feature.signin.SessionState
import com.gbetton.ramonage.feature.signin.SignInContent
import com.gbetton.ramonage.feature.signin.SignInUiState
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.feature.update.updateState
import com.gbetton.ramonage.testing.MainLooperFlush
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * The screenshots of the user guide in README.md, from the real screens with made-up customers, at the size of a
 * Pixel 7. `./gradlew recordRoborazziDebug` writes them to `docs/images/`; the other test runs only check that the
 * screens can be shown.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class UserGuideScreenshots {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val customersRepository = mockk<CustomersRepository>()
    private val addresses = mockk<AddressesRepository>()
    private val form = CustomerFormViewModel(customersRepository, addresses)
    private val appointmentsRepository = mockk<AppointmentsRepository>()
    private val travelsRepository = mockk<TravelsRepository>()
    private val freeDaysRepository = mockk<FreeDaysRepository>()
    private val appointmentForm =
        AppointmentFormViewModel(appointmentsRepository, travelsRepository, freeDaysRepository) { MONDAY }

    private fun capture(name: String) {
        // Once the ripples and other animations have ended.
        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "../docs/images/$name.png",
            roborazziOptions = RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = SCALE)),
        )
    }

    private fun showApp(search: String = "", theme: AppTheme = AppTheme.DARK) {
        coEvery { addresses.suggest(any()) } returns ApiResult.Success(emptyList())
        coEvery { appointmentsRepository.travel() } returns ApiResult.Success(Travel.DISTANCE)
        coEvery { appointmentsRepository.serviceDurations() } returns ApiResult.Success(serviceDurations)
        appointmentsRepository.gives(freeDaysRepository, sampleMonth)
        coEvery { appointmentsRepository.roads(any(), any()) } returns ApiResult.Success(sampleRoads)
        coEvery { travelsRepository.roadsToNext(any()) } returns ApiResult.Success(sampleTravels.roads)
        compose.setContent {
            RamonageTheme(theme) {
                var opened by remember { mutableStateOf<String?>(null) }
                HomeContent(
                    customer = CustomerUiState(id = opened, customer = sampleCustomers.find { it.id == opened }),
                    callbacks = customerCallbacks(onOpen = { opened = it }),
                    settings = { SampleSettings(theme) },
                    requests = sampleRequests,
                    screens =
                    HomeScreens(
                        // As the back end finds them.
                        customerList =
                        customerList(sampleCustomers.filter { it.address.contains(search, ignoreCase = true) }, search),
                        customerForm = { id, onDone ->
                            form.open(sampleCustomers.firstOrNull { it.id == id })
                            CustomerFormScreen(form, isNew = id == null, onDone = onDone)
                        },
                        appointments = { navigation, messages ->
                            AppointmentsContent(
                                state =
                                AppointmentsUiState(
                                    mapOf(MONDAY to DayUiState(schedule = sampleDay, travels = sampleTravels)),
                                ),
                                today = MONDAY,
                                actions =
                                AppointmentsActions(
                                    onLoad = {},
                                    onOpenCustomer = navigation.onOpenCustomer,
                                    onEdit = navigation.onEdit,
                                    onNew = navigation.onNew,
                                    routeButton = { date -> DayRouteButton(date, DayRouteUiState()) {} },
                                ),
                                messages = messages,
                            )
                        },
                        customerHistory = { _, onBack -> SampleHistory(onBack) },
                        customerAppointments = { _, actions -> CustomerAppointmentsCard(sampleDates, actions) },
                        appointmentForm = { route, onDone -> SampleAppointmentForm(route, onDone) },
                    ),
                )
            }
        }
    }

    @Composable
    private fun SampleSettings(theme: AppTheme) = SettingsContent(
        admin = SignedInAdmin("alex.bernard@example.com", "Alex Bernard"),
        update = updateState("0.1.0", available = "0.2.0"),
        choices =
        SettingsChoices(
            ThemeChoice(theme) {},
            NotificationsChoice(RequestKind.entries.toSet()) {},
        ),
        onUpdate = {},
        onSignOut = {},
    )

    private val sampleRequests =
        RequestsTabs(
            appointments =
            AppointmentRequestsTab(
                sampleAppointmentRequests.size,
                content = { navigation, messages -> SampleAppointmentRequests(navigation.onShowDay, messages) },
                day = { _, onBack, messages -> SampleRequestDay(onBack, messages) },
            ),
            callbacks = RequestsTab(sampleCallbackRequests.size) { SampleCallbackRequests(it) },
        )

    @Composable
    private fun SampleRequestDay(onBack: () -> Unit, messages: SnackbarHostState) = RequestDayContent(
        RequestDayUiState(
            AppointmentRequestsUiState(sampleAppointmentRequests),
            sampleAppointmentRequests[0],
            sampleRequestDay,
            sampleRequestRoads,
        ),
        RequestDayActions(onBack, onRefresh = {}, onChoose = {}, onAccept = {}, onRefuse = {}),
        messages = messages,
    )

    @Composable
    private fun SampleAppointmentRequests(onShowDay: (String) -> Unit, messages: SnackbarHostState) =
        AppointmentRequestsContent(
            AppointmentRequestsUiState(sampleAppointmentRequests),
            AppointmentRequestsActions(
                onRefresh = {},
                onChoose = { _, _ -> },
                onShowDay,
                onAccept = {},
                onRefuse = {},
                onShowAppointment = {},
            ),
            messages = messages,
        )

    @Composable
    private fun SampleCallbackRequests(messages: SnackbarHostState) = CallbackRequestsContent(
        CallbackRequestsUiState(CallbackRequests(sampleCallbackRequests, someHandled = false)),
        callbacks = mockk(relaxed = true),
        messages = messages,
    )

    /** The form of [route], of an appointment of the sample day or of a new one. */
    @Composable
    private fun SampleAppointmentForm(route: AppointmentFormRoute, onDone: (AppointmentFormResult?) -> Unit) {
        val date = LocalDate.parse(route.date)
        if (route.id == null) {
            appointmentForm.open(date, slot = route.slot)
        } else {
            sampleDay.appointments.find { it.id == route.id }?.let { appointmentForm.open(date, it) }
        }
        val form by appointmentForm.uiState.collectAsState()
        AppointmentFormScreen(
            appointmentForm,
            today = MONDAY,
            // As the back end finds them.
            suggestions =
            sampleCustomers.filter {
                form.customerSearch.isNotBlank() && it.address.contains(form.customerSearch, ignoreCase = true)
            },
            onDone = onDone,
        )
    }

    /** The history of Camille Durand, on Monday at noon. */
    @Composable
    private fun SampleHistory(onBack: () -> Unit) = CustomerHistoryContent(
        state = CustomerHistoryUiState(customerId = "1", appointments = sampleHistory),
        name = "Camille Durand",
        now = MONDAY.atTime(12, 0),
        actions = CustomerHistoryActions(onRefresh = {}, onBack = onBack),
    )

    @Test
    fun `sign-in`() {
        compose.setContent {
            RamonageTheme { SignInContent(SignInUiState(Instance.TEST, SessionState.SignedOut()), onSignIn = {}) }
        }
        capture("sign-in")
    }

    @Test
    fun customers() {
        showApp()
        capture("customers")
    }

    @Test
    fun `customers-search`() {
        showApp(search = "annecy")
        capture("customers-search")
    }

    @Test
    fun `customer-details`() {
        showApp()
        compose.onNodeWithText("DURAND Camille").performClick()
        capture("customer-details")
    }

    @Test
    fun `customer-history`() {
        showApp()
        compose.onNodeWithText("DURAND Camille").performClick()
        // The button is after the details: composed once the list is scrolled to it.
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Historique des rendez-vous"))
        compose.onNodeWithText("Historique des rendez-vous").performClick()
        capture("customer-history")
    }

    @Test
    fun `customer-new`() {
        showApp()
        compose.onNodeWithContentDescription("Nouveau client").performClick()
        // As Enregistrer does, without its press effect, which Robolectric never releases.
        compose.runOnIdle { form.save() }
        capture("customer-new")
    }

    @Test
    fun `customer-edit`() {
        showApp()
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithText("Modifier").performClick()
        capture("customer-edit")
    }

    @Test
    fun appointments() {
        showApp()
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()
        capture("appointments")
    }

    @Test
    fun `appointment-edit`() {
        showApp()
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("appointment-Favre-09:30").performClick()
        capture("appointment-edit")
    }

    @Test
    fun `appointment-edit-times`() {
        showApp()
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("appointment-Favre-09:30").performClick()
        compose.onNodeWithTag("notes").performScrollTo()
        capture("appointment-edit-times")
    }

    @Test
    fun `appointment-new`() {
        showApp()
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription("Nouveau rendez-vous le lundi 14 décembre").performClick()
        compose.onNodeWithTag("customer").performTextInput("ann")
        capture("appointment-new")
    }

    @Test
    fun `appointment-requests`() {
        showApp()
        compose.onNodeWithText("Demandes", useUnmergedTree = true).performClick()
        capture("appointment-requests")
    }

    @Test
    fun `appointment-request-day`() {
        showApp()
        compose.onNodeWithText("Demandes", useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription("Voir dans le calendrier la demande de Camille Durand").performClick()
        capture("appointment-request-day")
    }

    @Test
    fun `callback-requests`() {
        showApp()
        compose.onNodeWithText("Rappels", useUnmergedTree = true).performClick()
        capture("callback-requests")
    }

    @Test
    fun `callback-request-swipe`() {
        showApp()
        compose.onNodeWithText("Rappels", useUnmergedTree = true).performClick()
        // The finger is still down, half way.
        compose.onNodeWithText("LAMBERT Théo").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(-16.dp.toPx(), 0f)) }
        }
        capture("callback-request-swipe")
    }

    @Test
    fun settings() {
        showApp()
        compose.onNodeWithText("Réglages", useUnmergedTree = true).performClick()
        capture("settings")
    }

    @Test
    fun `appointments-light`() {
        showApp(theme = AppTheme.LIGHT)
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()
        capture("appointments-light")
    }

    private companion object {
        // Half the size of the screen of a Pixel 7: sharp enough to read, light enough for the README.
        const val SCALE = 0.5
        const val SETTLE_MILLIS = 2_000L
        val MONDAY: LocalDate = LocalDate.of(2026, 12, 14)

        /** December 2026 around [sampleDay]: a full morning, a busy week, a day without appointments. */
        val sampleMonth =
            PeriodSchedule(
                hours = workingHours,
                appointments =
                mapOf(
                    MONDAY to sampleDay.appointments,
                    MONDAY.plusDays(1) to
                        listOf(appointment("08:00", "12:00", "Martin", "Élise", "Talloires-Montmin")),
                    MONDAY.plusDays(2) to
                        listOf(
                            appointment("09:00", "10:00", "Perrin", null, "Rumilly"),
                            appointment("14:00", "15:00", "Perrin", null, "Rumilly"),
                        ),
                    MONDAY.plusDays(3) to listOf(appointment("10:00", "11:00", "Durand", "Camille", "Annecy")),
                    MONDAY.plusDays(8) to
                        listOf(
                            appointment("08:00", "12:00", "Martin", "Élise", "Talloires-Montmin"),
                            appointment("13:30", "17:30", "Perrin", null, "Rumilly"),
                        ),
                ),
                absences = mapOf(MONDAY to sampleDay.absences),
            )

        /** The appointments of Camille Durand, the most recent first: two to come, three past. */
        val sampleHistory =
            listOf(
                DatedAppointment(LocalDate.of(2027, 1, 14), appointment("09:00", "10:00")),
                DatedAppointment(
                    LocalDate.of(2026, 12, 17),
                    appointment("14:00", "15:30").copy(notes = "Sonner au portail arrière."),
                ),
                DatedAppointment(MONDAY, appointment("08:00", "09:00")),
                DatedAppointment(
                    LocalDate.of(2025, 12, 9),
                    appointment("10:00", "11:00").copy(notes = "Ramonage de l'insert, tubage vérifié."),
                ),
                DatedAppointment(LocalDate.of(2024, 12, 13), appointment("09:30", "10:30")),
            )

        /** The next and last appointments of Camille Durand, as in [sampleHistory]. */
        val sampleDates =
            AppointmentDatesUiState(
                customerId = "1",
                dates =
                AppointmentDates(
                    next = AppointmentStart("Durand-14:00", LocalDate.of(2026, 12, 17), 14 * 60),
                    last = AppointmentStart("Durand-08:00", MONDAY, 8 * 60),
                ),
            )

        /** The roads from Lucien Favre, in Sevrier: Annecy is near, Talloires and Rumilly are farther. */
        val sampleRoads =
            mapOf(
                "customer-Durand" to Road(meters = 6_400, seconds = 540),
                "customer-Martin" to Road(meters = 13_800, seconds = 1_140),
                "customer-Perrin" to Road(meters = 27_000, seconds = 1_800),
            )

        private val camille = customer().copy(id = "1", phone = "06 12 34 56 71")
        val sampleCustomers =
            listOf(
                camille,
                camille.copy(
                    id = "2",
                    firstName = "Lucien",
                    lastName = "Favre",
                    phone = "06 12 34 56 72",
                    email = "lucien.favre@example.com",
                    address = "4 Chemin des Granges 74320 Sevrier",
                    notes = null,
                    inserts = listOf(InsertType.OIL),
                    heatingSystems = listOf(HeatingSystemType.OIL_BOILER),
                ),
                camille.copy(
                    id = "3",
                    firstName = "Élise",
                    lastName = "Martin",
                    phone = "06 12 34 56 73",
                    email = "elise.martin@example.com",
                    address = "3 Avenue du Lac 74290 Talloires-Montmin",
                    notes = null,
                    heatingSystems = listOf(HeatingSystemType.OPEN_FIREPLACE),
                ),
                camille.copy(
                    id = "4",
                    firstName = null,
                    lastName = "Perrin",
                    phone = "",
                    email = null,
                    address = "27 Route d'Albertville 74210 Faverges",
                    notes = null,
                    inserts = emptyList(),
                    heatingSystems = emptyList(),
                    fluePipe = false,
                ),
                camille.copy(
                    id = "5",
                    firstName = "Nadia",
                    lastName = "Roux",
                    phone = "06 12 34 56 75",
                    email = "nadia.roux@example.com",
                    address = "8 Impasse du Verger 74940 Annecy-le-Vieux",
                    notes = null,
                    heatingSystems = listOf(HeatingSystemType.INSERT),
                ),
            )
    }
}
