package com.gbetton.ramonage.feature.customers

import com.gbetton.ramonage.api.model.CustomerDetails
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerFormTest {
    private val valid =
        CustomerFormValues(
            firstName = " Camille ",
            lastName = " Durand ",
            phone = "06 12 34 56 78",
            email = "camille.durand@example.com",
            address = "12 Rue des Lilas 74000 Annecy",
            inserts = listOf(InsertType.WOOD),
            heatingSystems = listOf(HeatingSystemType.WOOD_STOVE),
        )

    @Test
    fun `finds no error in a valid form`() {
        assertEquals(emptyMap<CustomerField, FieldError>(), valid.errors())
        assertEquals(emptyMap<CustomerField, FieldError>(), valid.copy(email = "", firstName = "").errors())
    }

    @Test
    fun `accepts a customer without any insert or heating system`() {
        val roofOnly = valid.copy(inserts = emptyList(), heatingSystems = emptyList())

        assertEquals(emptyMap<CustomerField, FieldError>(), roofOnly.errors())
        assertEquals(emptySet<InsertType>(), roofOnly.toDetails().inserts)
        assertEquals(emptySet<HeatingSystemType>(), roofOnly.toDetails().heatingSystems)
    }

    @Test
    fun `names each missing field`() {
        assertEquals(
            mapOf(
                CustomerField.LAST_NAME to FieldError.LAST_NAME_MISSING,
                CustomerField.PHONE to FieldError.PHONE_MISSING,
                CustomerField.ADDRESS to FieldError.ADDRESS_MISSING,
            ),
            CustomerFormValues(lastName = " ", phone = " ", address = " ").errors(),
        )
    }

    @Test
    fun `refuses a phone or an e-mail that the back end would refuse`() {
        assertEquals(FieldError.PHONE_INVALID, valid.copy(phone = "06 12 34").errors()[CustomerField.PHONE])
        assertEquals(FieldError.EMAIL_INVALID, valid.copy(email = "Camille@Example.com").errors()[CustomerField.EMAIL])
        assertEquals(FieldError.EMAIL_INVALID, valid.copy(email = "camille@").errors()[CustomerField.EMAIL])
    }

    @Test
    fun `accepts the two usual forms of a French phone`() {
        assertTrue(isValidFrenchPhone("06 12 34 56 78"))
        assertTrue(isValidFrenchPhone("+33 6 12 34 56 78"))
        assertFalse(isValidFrenchPhone("0612345678"))
        assertFalse(isValidFrenchPhone("00 12 34 56 78"))
        assertFalse(isValidFrenchPhone("+33 0 12 34 56 78"))
    }

    @Test
    fun `puts the phone in its usual form as it is typed`() {
        assertEquals("01 23 45 67 89", formatPhoneInput("0123456789"))
        assertEquals("01 2", formatPhoneInput("012"))
        assertEquals("06 12 34 56 78", formatPhoneInput("06.12.34.56.78.99"))
        assertEquals("+33 1 23 45 67 89", formatPhoneInput("+33123456789"))
        assertEquals("+33 6", formatPhoneInput("+336"))
        assertEquals("+", formatPhoneInput("+"))
        assertEquals("", formatPhoneInput("abc"))
    }

    @Test
    fun `keeps the caret after the same digits once the phone is formatted`() {
        // "06 12 4| 56 78": the 3 just removed.
        val typed = "06 12 4 56 78"
        assertEquals(5 + 2, caretAfterFormat(typed, 7, formatPhoneInput(typed)))
        assertEquals(0, caretAfterFormat("06", 0, "06"))
        assertEquals(14, caretAfterFormat("0612345678", 10, "06 12 34 56 78"))
        assertEquals(2, caretAfterFormat("+3", 2, "+3"))
    }

    @Test
    fun `toggles a choice and keeps the order of all choices`() {
        val all = InsertType.entries.toList()

        assertEquals(listOf(InsertType.WOOD, InsertType.OIL), toggled(all, listOf(InsertType.OIL), InsertType.WOOD))
        assertEquals(listOf(InsertType.OIL), toggled(all, listOf(InsertType.WOOD, InsertType.OIL), InsertType.WOOD))
    }

    @Test
    fun `sends the details trimmed, without the empty optional fields`() {
        assertEquals(
            CustomerDetails(
                lastName = "Durand",
                phone = "06 12 34 56 78",
                address = "12 Rue des Lilas 74000 Annecy",
                inserts = setOf(InsertType.WOOD),
                fluePipe = false,
                heatingSystems = setOf(HeatingSystemType.WOOD_STOVE),
                firstName = "Camille",
                email = null,
                notes = null,
            ),
            valid.copy(email = " ", notes = "").toDetails(),
        )
    }
}
