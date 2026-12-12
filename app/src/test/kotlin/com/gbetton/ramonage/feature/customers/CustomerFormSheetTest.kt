package com.gbetton.ramonage.feature.customers

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.address.AddressesRepository
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerFormSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val customers = mockk<CustomersRepository>()
    private val addresses = mockk<AddressesRepository>()
    private val viewModel = CustomerFormViewModel(customers, addresses)
    private var saved: Customer? = null
    private var closes = 0

    @Before
    fun setUp() {
        coEvery { addresses.suggest(any()) } returns ApiResult.Success(emptyList())
        compose.setContent {
            RamonageTheme { CustomerFormSheet(viewModel, onSaved = { saved = it }, onClose = { closes++ }) }
        }
    }

    // The fields scroll: on a small screen, the last ones are below the fold.
    private fun field(text: String) = compose.onNodeWithText(text).performScrollTo()

    private fun shows(text: String) = field(text).assertIsDisplayed()

    @Test
    fun `shows the missing fields when saved empty`() {
        compose.onNodeWithText("Enregistrer").performClick()

        shows("Saisissez le nom du client.")
        shows("Saisissez le numéro de téléphone.")
        shows("Saisissez l'adresse du client.")
        assertEquals(null, saved)
    }

    @Test
    fun `formats the phone as it is typed`() {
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
    fun `explains a failed save and keeps the values`() {
        coEvery { customers.create(any()) } returns ApiResult.Failure(ApiError.Network)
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
}
