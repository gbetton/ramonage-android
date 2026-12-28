package com.gbetton.ramonage.feature.customers

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigationevent.DirectNavigationEventInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.address.AddressesRepository
import com.gbetton.ramonage.testing.MainLooperFlush
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerFormScreenTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val customers = mockk<CustomersRepository>()
    private val addresses = mockk<AddressesRepository>()
    private val viewModel = CustomerFormViewModel(customers, addresses)
    private var saved: Customer? = null
    private var closes = 0

    @Before
    fun setUp() {
        coEvery { addresses.suggest(any()) } returns ApiResult.Success(emptyList())
    }

    private fun show(customer: Customer? = null) {
        viewModel.open(customer)
        compose.setContent {
            RamonageTheme {
                CustomerFormScreen(viewModel, isNew = customer == null, onDone = {
                    saved = it
                    closes++
                })
            }
        }
    }

    // The fields scroll: on a small screen, the last ones are below the fold.
    private fun field(text: String) = compose.onNodeWithText(text).performScrollTo()

    private fun shows(text: String) = field(text).assertIsDisplayed()

    @Test
    fun `shows the missing fields when saved empty`() {
        show()
        compose.onNodeWithText("Nouveau client").assertIsDisplayed()
        compose.onNodeWithText("Enregistrer").performClick()

        shows("Saisissez le nom du client.")
        shows("Saisissez le numéro de téléphone.")
        shows("Saisissez l'adresse du client.")
        assertEquals(null, saved)
    }

    @Test
    fun `formats the phone as it is typed`() {
        show()
        field("Téléphone *").performTextInput("0612345678")

        shows("06 12 34 56 78")
    }

    @Test
    fun `saves the customer filled in, and closes`() {
        val values =
            CustomerFormValues(
                lastName = "Durand",
                phone = "06 12 34 56 78",
                address = "12 Rue des Lilas 74000 Annecy",
                inserts = listOf(InsertType.WOOD),
                heatingSystems = listOf(HeatingSystemType.WOOD_STOVE),
            )
        coEvery { customers.create(values) } returns ApiResult.Success(customer())
        show()

        field("Nom *").performTextInput("Durand")
        field("Téléphone *").performTextInput("0612345678")
        field("Adresse *").performTextInput("12 Rue des Lilas 74000 Annecy")
        field("Bois").performClick()
        field("Poêle à bois").performClick()
        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitForIdle()

        assertEquals(customer(), saved)
        assertEquals(1, closes)
    }

    @Test
    fun `adds a customer without choosing any insert or heating system`() {
        val roofOnly = customer().copy(inserts = emptyList(), heatingSystems = emptyList())
        val values =
            CustomerFormValues(
                lastName = "Durand",
                phone = "06 12 34 56 78",
                address = "12 Rue des Lilas 74000 Annecy",
            )
        coEvery { customers.create(values) } returns ApiResult.Success(roofOnly)
        show()

        field("Nom *").performTextInput("Durand")
        field("Téléphone *").performTextInput("0612345678")
        field("Adresse *").performTextInput("12 Rue des Lilas 74000 Annecy")
        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitForIdle()

        assertEquals(roofOnly, saved)
    }

    @Test
    fun `changes a customer without any insert or heating system, or takes the last ones away`() {
        val camille = customer()
        val roofOnly = camille.copy(inserts = emptyList(), heatingSystems = emptyList())
        coEvery { customers.update(camille.id, any()) } returns ApiResult.Success(roofOnly)
        show(camille)

        listOf("Bois", "Poêle à bois", "Insert").forEach { field(it).performClick() }
        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitForIdle()
        assertEquals(roofOnly, saved)
        coVerify { customers.update(camille.id, roofOnly.toFormValues()) }

        compose.runOnIdle {
            viewModel.close()
            viewModel.open(roofOnly)
        }
        field("Nom *").performTextClearance()
        field("Nom *").performTextInput("Roux")
        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitForIdle()
        coVerify { customers.update(camille.id, roofOnly.toFormValues().copy(lastName = "Roux")) }
    }

    @Test
    fun `explains a failed save and keeps the values`() {
        coEvery { customers.create(any()) } returns ApiResult.Failure(ApiError.Network)
        show()
        viewModel.change(
            null,
            CustomerFormValues(
                lastName = "Durand",
                phone = "06 12 34 56 78",
                address = "12 Rue des Lilas 74000 Annecy",
                inserts = listOf(InsertType.WOOD),
                heatingSystems = listOf(HeatingSystemType.WOOD_STOVE),
            ),
        )

        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitForIdle()

        shows("Enregistrement impossible")
        shows("Durand")
        assertEquals(0, closes)
    }

    @Test
    fun `says under the email that it is another customer's, until it is changed`() {
        val camille = customer()
        coEvery { customers.update(camille.id, any()) } returns ApiResult.Failure(ApiError.Http(409, "email_used"))
        show(camille)

        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Cette adresse est déjà celle d'un autre client.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("camille.durand@example.com").assertIsFocused()
        compose.onNodeWithText("Enregistrement impossible").assertDoesNotExist()
        assertEquals(0, closes)

        // Without any address, the customer can be saved.
        coEvery { customers.update(camille.id, any()) } returns ApiResult.Success(camille.copy(email = null))
        field("camille.durand@example.com").performTextClearance()
        compose.onNodeWithText("Cette adresse est déjà celle d'un autre client.").assertDoesNotExist()
        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitForIdle()

        assertEquals(1, closes)
        coVerify { customers.update(camille.id, camille.toFormValues().copy(email = "")) }
    }

    @Test
    fun `changes a customer filled in`() {
        val camille = customer()
        coEvery { customers.update(camille.id, any()) } returns ApiResult.Success(camille.copy(lastName = "Roux"))
        show(camille)

        compose.onNodeWithText("Modifier le client").assertIsDisplayed()
        shows("Camille")
        shows("06 12 34 56 78")
        field("Nom *").performTextClearance()
        field("Nom *").performTextInput("Roux")
        compose.onNodeWithText("Enregistrer").performClick()
        compose.waitForIdle()

        assertEquals("Roux", saved?.lastName)
        coVerify { customers.update(camille.id, camille.toFormValues().copy(lastName = "Roux")) }
    }

    @Test
    fun `closes at once when nothing was changed`() {
        show(customer())

        compose.onNodeWithContentDescription("Fermer").performClick()

        assertEquals(1, closes)
        assertNull(saved)
    }

    @Test
    fun `asks before giving up a change`() {
        show(customer())
        field("Nom *").performTextInput("x")

        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.onNodeWithText("Abandonner les modifications ?").assertIsDisplayed()
        compose.onNodeWithText("Continuer la saisie").performClick()
        assertEquals(0, closes)

        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.onNodeWithText("Abandonner").performClick()
        assertEquals(1, closes)
        assertNull(saved)
    }

    @Test
    fun `closes the form with the back gesture, so that it opens again from the customer`() {
        viewModel.open(customer())
        // Set on the activity, as the app does: only then does the content receive the back gesture.
        compose.runOnUiThread {
            compose.activity.setContent {
                RamonageTheme {
                    CustomerFormScreen(viewModel, isNew = false, onDone = {
                        closes++
                        viewModel.close()
                    })
                }
            }
        }
        compose.waitForIdle()

        compose.runOnUiThread {
            val back = DirectNavigationEventInput()
            compose.activity.navigationEventDispatcher.addInput(back)
            back.backCompleted()
        }
        compose.waitForIdle()

        assertEquals(1, closes)
        assertNull(viewModel.uiState.value.opened)
    }

    @Test
    fun `waits for the customer before showing its form`() {
        compose.setContent {
            RamonageTheme { CustomerFormScreen(viewModel, isNew = false, onDone = { closes++ }) }
        }

        compose.onNodeWithText("Modifier le client").assertIsDisplayed()
        compose.onNodeWithText("Enregistrer").assertDoesNotExist()
    }
}
