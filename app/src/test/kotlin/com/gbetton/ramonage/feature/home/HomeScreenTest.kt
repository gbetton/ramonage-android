package com.gbetton.ramonage.feature.home

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.customers.CustomersUiState
import com.gbetton.ramonage.feature.customers.callbacks
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var signOuts = 0

    @Before
    fun setUp() = compose.setContent {
        RamonageTheme {
            HomeContent(
                customers = CustomersUiState(customers = listOf(customer())),
                admin = SignedInAdmin("admin@example.com", "Alex Bernard"),
                callbacks = callbacks(),
                onSignOut = { signOuts++ },
                addCustomer = { close -> TextButton(onClick = close) { Text("Formulaire") } },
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

    @Test
    fun `opens the form to add a customer over the list, and closes it`() {
        compose.onNodeWithContentDescription("Nouveau client").performClick()
        compose.onNodeWithText("Formulaire").performClick()

        compose.onNodeWithText("Formulaire").assertDoesNotExist()
        compose.onNodeWithText("DURAND Camille").assertIsDisplayed()
    }

    @Test
    fun `never goes back past the screen of the tab`() {
        val backStack = mutableListOf(CustomersRoute, CustomerRoute("c"))

        backStack.goBack()
        backStack.goBack()

        assertEquals(listOf(CustomersRoute), backStack)
    }

    @Test
    fun `shows the account and the version in the configuration, and signs out`() {
        compose.onNodeWithText("Configuration", useUnmergedTree = true).performClick()

        compose.onNodeWithText("COMPTE ET APPLICATION").assertIsDisplayed()
        compose.onNodeWithText("Alex Bernard").assertIsDisplayed()
        compose.onNodeWithText("admin@example.com").assertIsDisplayed()
        compose.onNodeWithText("0.1.0 (1)").assertIsDisplayed()
        compose.onNodeWithText("Se déconnecter").performClick()
        assertEquals(1, signOuts)
    }

    @Test
    fun `starts each tab again from its own screen`() {
        compose.onNodeWithText("DURAND Camille").performClick()
        compose.onNodeWithText("Configuration", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Clients", useUnmergedTree = true).performClick()

        compose.onNodeWithText("DURAND Camille").assertIsDisplayed()
    }
}
