package com.gbetton.ramonage.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var signOuts = 0
    private var refreshes = 0

    @Before
    fun setUp() = compose.setContent {
        RamonageTheme {
            HomeContent(
                customers = CustomersUiState(customers = listOf(customer())),
                admin = SignedInAdmin("admin@example.com", "Alex Bernard"),
                callbacks = callbacks(onRefresh = { refreshes++ }),
                onSignOut = { signOuts++ },
                screens =
                HomeScreens(
                    customerForm = { id, onDone ->
                        Column {
                            Text("Formulaire ${id ?: "nouveau"}")
                            TextButton(onClick = { onDone(null) }) { Text("Annuler") }
                            TextButton(onClick = { onDone(customer()) }) { Text("Valider") }
                        }
                    },
                    appointments = { onOpenCustomer, _ ->
                        Column {
                            Text("Agenda")
                            TextButton(onClick = { onOpenCustomer(customer().id) }) { Text("Fiche") }
                            TextButton(onClick = { onOpenCustomer("new") }) { Text("Nouveau") }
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

    @Test
    fun `opens the form of a new customer on the whole screen, and goes back to the list`() {
        compose.onNodeWithContentDescription("Nouveau client").performClick()

        compose.onNodeWithText("Formulaire nouveau").assertIsDisplayed()
        compose.onNodeWithText("Configuration", useUnmergedTree = true).assertDoesNotExist()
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

    @Test
    fun `shows the agenda from the Rendez-vous tab, between the customers and the configuration`() {
        // The tab's label: the lowest of the texts, under a screen title that may say the same.
        val left = { label: String ->
            compose.onAllNodesWithText(label, useUnmergedTree = true).fetchSemanticsNodes()
                .maxBy { it.boundsInRoot.top }.boundsInRoot.left
        }
        assertTrue(left("Clients") < left("Rendez-vous") && left("Rendez-vous") < left("Configuration"))

        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Agenda").assertIsDisplayed()
    }

    @Test
    fun `opens a customer from the agenda in its tab, and goes back to the agenda`() {
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Fiche").performClick()
        compose.onNodeWithText("Coordonnées").assertIsDisplayed()
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour").performClick()

        compose.onNodeWithText("Agenda").assertIsDisplayed()
    }

    @Test
    fun `loads the customers again to open one the list does not have yet`() {
        compose.onNodeWithText("Rendez-vous", useUnmergedTree = true).performClick()

        compose.onNodeWithText("Fiche").performClick()
        assertEquals(0, refreshes)
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.onNodeWithText("Nouveau").performClick()

        assertEquals(1, refreshes)
    }
}
