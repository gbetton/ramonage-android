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
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.testing.MainLooperFlush
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
class CustomerScreensTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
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

    private fun showList(
        customers: List<Customer>,
        state: CustomersUiState = CustomersUiState(count = CustomerCount("", customers.size)),
        refresh: LoadState = LoadState.NotLoading(endOfPaginationReached = false),
    ) = compose.setContent {
        RamonageTheme {
            CustomerListContent(
                state = state,
                customers = pagesOf(customers, refresh),
                callbacks = callbacks(onRefresh = { refreshes++ }),
                actions = CustomerListActions(onOpen = { opened = it }, onAdd = { adds++ }),
                messages = SnackbarHostState(),
            )
        }
    }

    private val repository = mockk<CustomersRepository>()
    private val tenCustomers = (0..9).map { camille.copy(id = "c$it", firstName = "Camille $it") }

    /** The list of the pages that [repository] gives, as the app loads them. */
    private fun showPages() = compose.setContent {
        RamonageTheme {
            val pages =
                remember {
                    Pager(PagingConfig(pageSize = 10, initialLoadSize = 10, prefetchDistance = 3)) {
                        CustomerPagingSource(repository, "", onPage = {}, onError = {})
                    }.flow
                }
            CustomerListContent(
                CustomersUiState(),
                pages.collectAsLazyPagingItems(),
                callbacks(),
                CustomerListActions({}, {}),
                SnackbarHostState(),
            )
        }
    }

    @Test
    // The real fonts and the width of a phone: the legacy graphics of Robolectric do not measure text as a device does.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
    fun `shows the whole search placeholder on one line`() {
        showList(listOf(camille))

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

    private fun showDetails(id: String, state: CustomerUiState) = compose.setContent {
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
        showList(listOf(camille, perrin))

        showsTitle("Clients")
        showsTitle("2")
        shows("DURAND Camille")
        shows("12 Rue des Lilas 74000 Annecy")
        shows("Bois")
        shows("Poêle à bois")
        shows("Insert")
        shows("PERRIN")
        // Nothing under the address without any appliance.
        shows(perrin.address)
        compose.onNodeWithText("Appareils", substring = true).assertDoesNotExist()
        compose.onNodeWithText("DURAND Camille").performClick()
        assertEquals(camille.id, opened)
    }

    @Test
    fun `calls a customer from the list, without opening it`() {
        showList(listOf(camille, perrin.copy(phone = "")))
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
                if (showDetails) {
                    CustomerDetailContent(camille.id, shown(camille), CustomerDetailActions({}, {}, {}), messages)
                } else {
                    customerList(listOf(camille))(CustomerListActions({}, {}), messages)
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
        showList(listOf(camille))

        compose.onNodeWithContentDescription("Nouveau client").performClick()

        assertEquals(1, adds)
    }

    @Test
    fun `sends the search as it is typed, counts the customers found, and clears it`() {
        var state by mutableStateOf(CustomersUiState(count = CustomerCount("", 2)))
        compose.setContent {
            RamonageTheme {
                CustomerListContent(
                    state = state,
                    customers = pagesOf(if (state.search.isEmpty()) listOf(camille, perrin) else listOf(perrin)),
                    callbacks =
                    callbacks(onSearch = {
                        state = state.copy(search = it, count = CustomerCount(it, if (it.isEmpty()) 2 else 1))
                    }),
                    actions = CustomerListActions(onOpen = {}, onAdd = {}),
                    messages = SnackbarHostState(),
                )
            }
        }

        compose.onNodeWithText("Rechercher un nom, un téléphone, une ville").performTextInput("faverges")

        showsTitle("1")
        shows("PERRIN")
        compose.onNodeWithText("DURAND Camille").assertDoesNotExist()
        compose.onNodeWithContentDescription("Effacer la recherche").performClick()
        assertEquals("", state.search)
        showsTitle("2")
        shows("DURAND Camille")
        compose.onNodeWithContentDescription("Effacer la recherche").assertDoesNotExist()
    }

    @Test
    fun `says when no customer matches the search`() {
        showList(emptyList(), CustomersUiState(search = " chamonix ", count = CustomerCount("chamonix", 0)))

        showsTitle("0")
        shows("Aucun client ne correspond à « chamonix ».")
    }

    @Test
    fun `names every insert type and heating system`() {
        showList(listOf(customer().copy(inserts = InsertType.entries, heatingSystems = HeatingSystemType.entries)))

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
        showList(emptyList(), CustomersUiState(), refresh = LoadState.Loading)

        compose.onNodeWithContentDescription("Chargement des clients").assertIsDisplayed()
        compose.onNodeWithText("Aucun client pour le moment.").assertDoesNotExist()
        compose.onNodeWithText("Le serveur se réveille, encore quelques secondes.").assertDoesNotExist()
    }

    @Test
    fun `says that the server wakes up when the first load is long`() {
        showList(emptyList(), CustomersUiState(), refresh = LoadState.Loading)

        compose.mainClock.advanceTimeBy(3_100)

        showsTitle("Le serveur se réveille, encore quelques secondes.")
    }

    @Test
    fun `says when there is no customer`() {
        showList(emptyList())

        shows("Aucun client pour le moment.")
    }

    @Test
    fun `explains why the list could not be loaded, and tries again`() {
        coEvery { repository.page(1, "") } returnsMany
            listOf(ApiResult.Failure(ApiError.Network), ApiResult.Success(CustomerPage(listOf(camille), 1, 10)))
        showPages()

        shows("Serveur injoignable")
        shows("Vérifiez la connexion du téléphone, puis réessayez.")
        compose.onNodeWithText("Réessayer").performClick()

        shows("DURAND Camille")
        compose.onNodeWithText("Serveur injoignable").assertDoesNotExist()
    }

    @Test
    fun `explains each load failure`() {
        var refresh: LoadState by mutableStateOf(LoadState.Error(CustomerPageException(ApiError.Http(500))))
        compose.setContent {
            RamonageTheme {
                CustomerListContent(
                    CustomersUiState(),
                    pagesOf(if (refresh is LoadState.Error) emptyList() else listOf(camille), refresh),
                    callbacks(),
                    CustomerListActions({}, {}),
                    SnackbarHostState(),
                )
            }
        }

        shows("La liste des clients n'a pas pu être chargée. Le serveur a répondu par une erreur (code 500).")
        refresh = LoadState.Error(CustomerPageException(ApiError.InvalidResponse))
        shows("La liste des clients n'a pas pu être chargée. La réponse du serveur est illisible.")
    }

    @Test
    fun `loads the next customers at the bottom of the list, then nothing more past the last one`() {
        coEvery { repository.page(1, "") } returns ApiResult.Success(CustomerPage(tenCustomers, 11, 10))
        coEvery { repository.page(2, "") } returns ApiResult.Success(CustomerPage(listOf(perrin), 11, 10))
        showPages()

        shows("PERRIN")

        coVerify(exactly = 1) { repository.page(2, "") }
        coVerify(exactly = 0) { repository.page(3, any()) }
        compose.onNodeWithContentDescription("Chargement des clients suivants").assertDoesNotExist()
        compose.onNodeWithText("Réessayer").assertDoesNotExist()
    }

    @Test
    fun `shows a spinner under the last customer while the next ones load`() {
        compose.setContent {
            RamonageTheme {
                CustomerListContent(
                    CustomersUiState(count = CustomerCount("", 11)),
                    pagesOf(listOf(camille), append = LoadState.Loading),
                    callbacks(),
                    CustomerListActions({}, {}),
                    SnackbarHostState(),
                )
            }
        }

        compose.onNodeWithContentDescription("Chargement des clients suivants").assertExists()
    }

    @Test
    fun `keeps the customers loaded when the next ones cannot be, and tries again`() {
        coEvery { repository.page(1, "") } returns ApiResult.Success(CustomerPage(tenCustomers, 11, 10))
        coEvery { repository.page(2, "") } returnsMany
            listOf(ApiResult.Failure(ApiError.Http(503)), ApiResult.Success(CustomerPage(listOf(perrin), 11, 10)))
        showPages()

        shows("Les clients suivants n'ont pas pu être chargés. Le serveur a répondu par une erreur (code 503).")
        shows("DURAND Camille 9")
        compose.onNodeWithText("Réessayer").performClick()

        shows("PERRIN")
        compose.onNodeWithText("Réessayer").assertDoesNotExist()
    }

    @Test
    fun `shows the details of a customer, and goes back`() {
        showDetails(camille.id, shown(camille))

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
        showDetails(perrin.id, shown(perrin))

        showsTitle("Perrin")
        shows("Non")
        assertEquals(3, compose.onAllNodesWithText("—").fetchSemanticsNodes().size)
        compose.onNodeWithText("Notes").assertDoesNotExist()
    }

    @Test
    fun `explains why the customer could not be loaded on the details, and tries again`() {
        showDetails(camille.id, CustomerUiState(id = camille.id, error = ApiError.Network))

        shows("Liste indisponible")
        compose.onNodeWithText("Réessayer").performClick()
        assertEquals(1, refreshes)
        assertEquals(0, backs)
    }

    @Test
    fun `keeps the details shown when a refresh fails`() {
        showDetails(camille.id, shown(camille).copy(error = ApiError.Network))

        shows("Liste indisponible")
        shows("Coordonnées")
    }

    @Test
    fun `goes back when the customer no longer exists`() {
        showDetails(camille.id, CustomerUiState(id = camille.id, gone = true))

        compose.waitForIdle()
        assertEquals(1, backs)
    }

    @Test
    fun `waits for the customer, and never shows another one meanwhile`() {
        showDetails(perrin.id, shown(camille).copy(id = perrin.id, loading = true))

        compose.waitForIdle()
        assertEquals(0, backs)
        compose.onNodeWithText("Coordonnées").assertDoesNotExist()
    }

    @Test
    fun `does not go back for another customer that no longer exists`() {
        showDetails(camille.id, CustomerUiState(id = perrin.id, gone = true))

        compose.waitForIdle()
        assertEquals(0, backs)
    }

    @Test
    fun `calls the customer from the dialer, and opens the directions to its address in Google Maps`() {
        showDetails(camille.id, shown(camille))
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
        showDetails(camille.id, shown(camille.copy(phone = "", address = " ")))

        compose.onNodeWithText("Appeler").assertIsNotEnabled()
        compose.onNodeWithText("Itinéraire").assertIsNotEnabled()
    }

    @Test
    fun `opens the form of the customer`() {
        showDetails(camille.id, shown(camille))

        compose.onNodeWithText("Modifier").performClick()

        assertEquals(1, edits)
    }
}
