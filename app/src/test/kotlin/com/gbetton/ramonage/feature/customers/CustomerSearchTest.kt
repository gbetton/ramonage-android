package com.gbetton.ramonage.feature.customers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerSearchTest {
    private val elise =
        customer().copy(
            id = "e",
            firstName = "Élise",
            lastName = "Martin",
            address = "3 Avenue du Lac 74290 Talloires-Montmin",
        )

    @Test
    fun `finds a customer by first name, last name or address`() {
        assertTrue(elise.matches("Élise"))
        assertTrue(elise.matches("martin"))
        assertTrue(elise.matches("Avenue du Lac"))
        assertTrue(elise.matches("talloires"))
    }

    @Test
    fun `finds the name in either order`() {
        assertTrue(elise.matches("Élise Martin"))
        assertTrue(elise.matches("Martin Élise"))
    }

    @Test
    fun `ignores case, accents and spaces`() {
        assertTrue(elise.matches("ELISE"))
        assertTrue(elise.matches("elise"))
        assertTrue(elise.matches("  elisemartin "))
        assertTrue(elise.matches("avenuedulac"))
    }

    @Test
    fun `finds a customer by phone or e-mail, as the web does`() {
        val camille = customer()

        assertTrue(camille.matches(camille.phone.take(5)))
        assertTrue(camille.matches(camille.phone.filter { it.isDigit() }))
        assertTrue(camille.matches(checkNotNull(camille.email).substringAfter("@")))
        assertFalse(camille.matches("07 99"))
    }

    @Test
    fun `finds every customer with a blank search, and none with another text`() {
        val customers = listOf(customer(), elise)

        assertEquals(customers, customers.matching("  "))
        assertEquals(listOf(elise), customers.matching("lac"))
        assertEquals(emptyList<Customer>(), customers.matching("chamonix"))
    }
}
