package com.gbetton.ramonage.userguide

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.address.AddressesRepository
import com.gbetton.ramonage.feature.appointments.AppointmentsActions
import com.gbetton.ramonage.feature.appointments.AppointmentsContent
import com.gbetton.ramonage.feature.appointments.AppointmentsUiState
import com.gbetton.ramonage.feature.appointments.DayUiState
import com.gbetton.ramonage.feature.appointments.sampleDay
import com.gbetton.ramonage.feature.customers.CustomerFormScreen
import com.gbetton.ramonage.feature.customers.CustomerFormViewModel
import com.gbetton.ramonage.feature.customers.CustomersRepository
import com.gbetton.ramonage.feature.customers.CustomersUiState
import com.gbetton.ramonage.feature.customers.callbacks
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.feature.home.HomeContent
import com.gbetton.ramonage.feature.home.HomeScreens
import com.gbetton.ramonage.feature.signin.Instance
import com.gbetton.ramonage.feature.signin.SessionState
import com.gbetton.ramonage.feature.signin.SignInContent
import com.gbetton.ramonage.feature.signin.SignInUiState
import com.gbetton.ramonage.feature.signin.SignedInAdmin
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
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val customersRepository = mockk<CustomersRepository>()
    private val addresses = mockk<AddressesRepository>()
    private val form = CustomerFormViewModel(customersRepository, addresses)

    private fun capture(name: String) {
        // Once the ripples and other animations have ended.
        compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(
            filePath = "../docs/images/$name.png",
            roborazziOptions = RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = SCALE)),
        )
    }

    private fun showApp(search: String = "") {
        coEvery { addresses.suggest(any()) } returns ApiResult.Success(emptyList())
        compose.setContent {
            RamonageTheme {
                HomeContent(
                    customers = CustomersUiState(customers = sampleCustomers, search = search),
                    callbacks = callbacks(),
                    admin = SignedInAdmin("alex.bernard@example.com", "Alex Bernard"),
                    onSignOut = {},
                    screens =
                    HomeScreens(
                        customerForm = { id, onDone ->
                            form.open(sampleCustomers.firstOrNull { it.id == id })
                            CustomerFormScreen(form, isNew = id == null, onDone = onDone)
                        },
                        appointments = { onOpenCustomer, messages ->
                            AppointmentsContent(
                                state = AppointmentsUiState(mapOf(MONDAY to DayUiState(schedule = sampleDay))),
                                today = MONDAY,
                                actions = AppointmentsActions(onLoad = {}, onOpenCustomer = onOpenCustomer),
                                messages = messages,
                            )
                        },
                    ),
                )
            }
        }
    }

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
    fun settings() {
        showApp()
        compose.onNodeWithText("Configuration", useUnmergedTree = true).performClick()
        capture("settings")
    }

    private companion object {
        // Half the size of the screen of a Pixel 7: sharp enough to read, light enough for the README.
        const val SCALE = 0.5
        const val SETTLE_MILLIS = 2_000L
        val MONDAY: LocalDate = LocalDate.of(2026, 12, 14)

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
