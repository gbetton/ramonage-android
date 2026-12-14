package com.gbetton.ramonage.feature.customers

import android.app.Application
import android.content.Intent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
class CustomerScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private var refreshes = 0
    private var opened: String? = null
    private var backs = 0
    private var adds = 0
    private var edits = 0

    private val camille = customer()
    private val perrin =
        customer().copy(
            id = "p",
            firstName = null,
            lastName = "Perrin",
            email = null,
            address = "27 Route d'Albertville 74210 Faverges",
            notes = null,
            inserts = emptyList(),
            heatingSystems = emptyList(),
            fluePipe = false,
        )

    private fun showList(state: CustomersUiState) = compose.setContent {
        RamonageTheme {
            CustomerListContent(
                state = state,
                callbacks = callbacks(onRefresh = { refreshes++ }),
                actions = CustomerListActions(onOpen = { opened = it }, onAdd = { adds++ }),
                messages = SnackbarHostState(),
            )
        }
    }

    @Test
    // The real fonts and the width of a phone: the legacy graphics of Robolectric do not measure text as a device does.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
    fun `shows the whole search placeholder on one line`() {
        showList(CustomersUiState(customers = listOf(camille)))

        val layouts = mutableListOf<TextLayoutResult>()
        val measured =
            compose
                .onNodeWithText("Rechercher un nom, un téléphone, une ville", useUnmergedTree = true)
                .fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult]
                .action
                ?.invoke(layouts)

        assertEquals(true, measured)
        assertEquals(1, layouts.single().lineCount)
        // Whole: no room is kept for the clear button before anything is typed.
        assertEquals(false, layouts.single().isLineEllipsized(0))
    }

    private fun showDetails(id: String, state: CustomersUiState) = compose.setContent {
        RamonageTheme {
            CustomerDetailContent(
                id = id,
                state = state,
                actions = CustomerDetailActions(onRefresh = {
                    refreshes++
                }, onBack = { backs++ }, onEdit = { edits++ }),
                messages = SnackbarHostState(),
            )
        }
    }

    // The lists scroll: on a small screen, the last cards are below the fold.
    private fun shows(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    // The titles above the lists do not scroll.
    private fun showsTitle(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    @Test
    fun `shows each customer with its name, address and appliances, and opens it`() {
        showList(CustomersUiState(customers = listOf(camille, perrin)))

        showsTitle("Clients")
        showsTitle("2")
        shows("DURAND Camille")
        shows("12 Rue des Lilas 74000 Annecy")
        shows("Bois")
        shows("Poêle à bois")
        shows("Insert")
        shows("PERRIN")
        shows("Appareils non renseignés")
        compose.onNodeWithText("DURAND Camille").performClick()
        assertEquals(camille.id, opened)
    }

    @Test
    fun `calls a customer from the list, without opening it`() {
        showList(CustomersUiState(customers = listOf(camille, perrin.copy(phone = ""))))
        // Robolectric records the activities started, without opening them.
        val activity = shadowOf(ApplicationProvider.getApplicationContext<Application>())

        compose.onNodeWithContentDescription("Appeler Camille Durand").performClick()

        val dial = activity.nextStartedActivity
        assertEquals(Intent.ACTION_DIAL, dial.action)
        assertEquals("tel:0612345678", dial.data.toString())
        assertEquals(null, opened)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("PERRIN"))
        compose.onNodeWithContentDescription("Pas de numéro de téléphone pour Perrin").assertIsNotEnabled()
    }

    @Test
    fun `says when no app of the device can call, on the list and on the details`() {
        // No app answers the intents: Robolectric then refuses to start them, as a device without a dialer does.
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)
        var showDetails by mutableStateOf(false)
        compose.setContent {
            RamonageTheme {
                val messages = remember { SnackbarHostState() }
                val state = CustomersUiState(customers = listOf(camille))
                if (showDetails) {
                    CustomerDetailContent(camille.id, state, CustomerDetailActions({}, {}, {}), messages)
                } else {
                    CustomerListContent(state, callbacks(), CustomerListActions({}, {}), messages)
                }
            }
        }

        compose.onNodeWithContentDescription("Appeler Camille Durand").performClick()
        compose.onNodeWithText("Aucune application de cet appareil ne peut ouvrir ce lien.").assertIsDisplayed()

        showDetails = true
        compose.onNodeWithText("Itinéraire").performClick()
        compose.onNodeWithText("Aucune application de cet appareil ne peut ouvrir ce lien.").assertIsDisplayed()
    }

    @Test
    fun `adds a customer from the list`() {
        showList(CustomersUiState(customers = listOf(camille)))

        compose.onNodeWithContentDescription("Nouveau client").performClick()

        assertEquals(1, adds)
    }

    @Test
    fun `filters the list as the search is typed, and clears it`() {
        var state by mutableStateOf(CustomersUiState(customers = listOf(camille, perrin)))
        compose.setContent {
            RamonageTheme {
                CustomerListContent(
                    state = state,
                    callbacks = callbacks(onSearch = { state = state.copy(search = it) }),
                    actions = CustomerListActions(onOpen = {}, onAdd = {}),
                    messages = SnackbarHostState(),
                )
            }
        }

        compose.onNodeWithText("Rechercher un nom, un téléphone, une ville").performTextInput("faverges")

        showsTitle("1 / 2")
        shows("PERRIN")
        compose.onNodeWithText("DURAND Camille").assertDoesNotExist()
        compose.onNodeWithContentDescription("Effacer la recherche").performClick()
        showsTitle("2")
        shows("DURAND Camille")
        compose.onNodeWithContentDescription("Effacer la recherche").assertDoesNotExist()
    }

    @Test
    fun `says when no customer matches the search`() {
        showList(CustomersUiState(customers = listOf(camille, perrin), search = " chamonix "))

        showsTitle("0 / 2")
        shows("Aucun client ne correspond à « chamonix ».")
    }

    @Test
    fun `names every insert type and heating system`() {
        showList(
            CustomersUiState(
                customers =
                listOf(customer().copy(inserts = InsertType.entries, heatingSystems = HeatingSystemType.entries)),
            ),
        )

        listOf(
            "Bois",
            "Gaz",
            "Mazout",
            "Poêle à bois",
            "Insert",
            "Cheminée ouverte",
            "Poêle à mazout",
            "Chaudière à mazout",
            "Fourneau",
            "CESA system",
        ).forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    fun `waits for the first load`() {
        showList(CustomersUiState(loading = true))

        compose.onNodeWithText("Aucun client pour le moment.").assertDoesNotExist()
    }

    @Test
    fun `says when there is no customer`() {
        showList(CustomersUiState(customers = emptyList()))

        shows("Aucun client pour le moment.")
    }

    @Test
    fun `explains why the list could not be loaded, and tries again`() {
        showList(CustomersUiState(error = ApiError.Network))

        shows("Liste indisponible")
        shows("La liste des clients n'a pas pu être chargée. Le serveur ne répond pas.")
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, refreshes)
    }

    @Test
    fun `explains each load failure`() {
        var state by mutableStateOf(CustomersUiState(error = ApiError.Http(500)))
        compose.setContent {
            RamonageTheme { CustomerListContent(state, callbacks(), CustomerListActions({}, {}), SnackbarHostState()) }
        }

        shows("La liste des clients n'a pas pu être chargée. Le serveur a répondu par une erreur (code 500).")
        state = CustomersUiState(customers = listOf(camille), error = ApiError.InvalidResponse)
        shows("La liste des clients n'a pas pu être chargée. La réponse du serveur est illisible.")
        shows("DURAND Camille")
    }

    @Test
    fun `shows the details of a customer, and goes back`() {
        showDetails(camille.id, CustomersUiState(customers = listOf(camille)))

        showsTitle("Camille Durand")
        shows("Coordonnées")
        shows("06 12 34 56 78")
        shows("camille.durand@example.com")
        shows("12 Rue des Lilas 74000 Annecy")
        shows("Installation")
        shows("Bois")
        shows("Poêle à bois")
        shows("Tuyau de raccordement")
        shows("Oui")
        shows("Notes")
        shows("Accès par le portail arrière, chien dans le jardin.")
        compose.onNodeWithContentDescription("Retour").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun `marks the empty fields of a customer`() {
        showDetails(perrin.id, CustomersUiState(customers = listOf(perrin)))

        showsTitle("Perrin")
        shows("Non")
        assertEquals(3, compose.onAllNodesWithText("—").fetchSemanticsNodes().size)
        compose.onNodeWithText("Notes").assertDoesNotExist()
    }

    @Test
    fun `explains why the customers could not be loaded on the details, and tries again`() {
        showDetails(camille.id, CustomersUiState(error = ApiError.Network))

        shows("Liste indisponible")
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, refreshes)
        assertEquals(0, backs)
    }

    @Test
    fun `keeps the details shown when a refresh fails`() {
        showDetails(camille.id, CustomersUiState(customers = listOf(camille), error = ApiError.Network))

        shows("Liste indisponible")
        shows("Coordonnées")
    }

    @Test
    fun `goes back to the list when the customer no longer exists`() {
        showDetails("gone", CustomersUiState(customers = listOf(camille)))

        compose.waitForIdle()
        assertEquals(1, backs)
    }

    @Test
    fun `waits for the customers loading again before looking up a customer the list does not have`() {
        showDetails("new", CustomersUiState(customers = listOf(camille), loading = true))

        compose.waitForIdle()
        assertEquals(0, backs)
    }

    @Test
    fun `stays on a customer the list does not have when the customers cannot be loaded, to try again`() {
        showDetails("new", CustomersUiState(customers = listOf(camille), error = ApiError.Network))

        compose.waitForIdle()
        assertEquals(0, backs)
        compose.onNodeWithText("Réessayer").assertIsDisplayed()
    }

    @Test
    fun `waits for the customers before looking the customer up`() {
        showDetails(camille.id, CustomersUiState(loading = true))

        compose.waitForIdle()
        assertEquals(0, backs)
    }

    @Test
    fun `calls the customer from the dialer, and opens the directions to its address in Google Maps`() {
        showDetails(camille.id, CustomersUiState(customers = listOf(camille)))
        // Robolectric records the activities started, without opening them.
        val activity = shadowOf(ApplicationProvider.getApplicationContext<Application>())

        compose.onNodeWithText("Appeler").performClick()
        val dial = activity.nextStartedActivity
        assertEquals(Intent.ACTION_DIAL, dial.action)
        assertEquals("tel:0612345678", dial.data.toString())

        compose.onNodeWithText("Itinéraire").performClick()
        val maps = activity.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, maps.action)
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=12%20Rue%20des%20Lilas%2074000%20Annecy",
            maps.data.toString(),
        )
    }

    @Test
    fun `offers no call without a phone, nor a route without an address`() {
        showDetails(camille.id, CustomersUiState(customers = listOf(camille.copy(phone = "", address = " "))))

        compose.onNodeWithText("Appeler").assertIsNotEnabled()
        compose.onNodeWithText("Itinéraire").assertIsNotEnabled()
    }

    @Test
    fun `opens the form of the customer`() {
        showDetails(camille.id, CustomersUiState(customers = listOf(camille)))

        compose.onNodeWithText("Modifier").performClick()

        assertEquals(1, edits)
    }
}
