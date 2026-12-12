package com.gbetton.ramonage.feature.customers

import com.gbetton.ramonage.api.model.CustomerDetails
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType

/** The fields of the customer form, as typed or chosen; the same rules as the web app's form. */
data class CustomerFormValues(
    val firstName: String = "",
    val lastName: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    /** In the order of [InsertType.entries]. */
    val inserts: List<InsertType> = emptyList(),
    // No by default.
    val fluePipe: Boolean = false,
    /** In the order of [HeatingSystemType.entries]. */
    val heatingSystems: List<HeatingSystemType> = emptyList(),
)

/** The form filled with [this] customer, to change it. */
fun Customer.toFormValues() = CustomerFormValues(
    firstName = firstName.orEmpty(),
    lastName = lastName,
    phone = phone,
    email = email.orEmpty(),
    address = address,
    notes = notes.orEmpty(),
    inserts = inserts,
    fluePipe = fluePipe,
    heatingSystems = heatingSystems,
)

/** The fields of the form, in their order on screen: the focus goes to the first one in error. */
enum class CustomerField(val maxLength: Int? = null) {
    FIRST_NAME(NAME_MAX_LENGTH),
    LAST_NAME(NAME_MAX_LENGTH),
    PHONE(PHONE_MAX_LENGTH),
    EMAIL(EMAIL_MAX_LENGTH),
    ADDRESS(ADDRESS_MAX_LENGTH),
    INSERTS,
    HEATING_SYSTEMS,
    NOTES(NOTES_MAX_LENGTH),
}

// The longest texts the back end accepts.
private const val NAME_MAX_LENGTH = 100
private const val PHONE_MAX_LENGTH = 30
private const val EMAIL_MAX_LENGTH = 254
private const val ADDRESS_MAX_LENGTH = 300
private const val NOTES_MAX_LENGTH = 2000

/** Why a field is not valid. */
enum class FieldError {
    LAST_NAME_MISSING,
    PHONE_MISSING,
    PHONE_INVALID,
    EMAIL_INVALID,
    ADDRESS_MISSING,
    INSERTS_MISSING,
    HEATING_SYSTEMS_MISSING,
}

/** The fields that are missing or not valid; the lengths are already limited by the fields. */
fun CustomerFormValues.errors(): Map<CustomerField, FieldError> = buildMap {
    if (lastName.isBlank()) put(CustomerField.LAST_NAME, FieldError.LAST_NAME_MISSING)
    when {
        phone.isBlank() -> put(CustomerField.PHONE, FieldError.PHONE_MISSING)
        !isValidFrenchPhone(phone.trim()) -> put(CustomerField.PHONE, FieldError.PHONE_INVALID)
    }
    val email = email.trim()
    // Written in lower case: the address is not rewritten.
    if (email.isNotEmpty() && (email != email.lowercase() || !EMAIL.matches(email))) {
        put(CustomerField.EMAIL, FieldError.EMAIL_INVALID)
    }
    if (address.isBlank()) put(CustomerField.ADDRESS, FieldError.ADDRESS_MISSING)
    if (inserts.isEmpty()) put(CustomerField.INSERTS, FieldError.INSERTS_MISSING)
    if (heatingSystems.isEmpty()) put(CustomerField.HEATING_SYSTEMS, FieldError.HEATING_SYSTEMS_MISSING)
}

/** The details to send, from a valid form: trimmed, without the empty optional fields. */
fun CustomerFormValues.toDetails() = CustomerDetails(
    lastName = lastName.trim(),
    phone = phone.trim(),
    address = address.trim(),
    inserts = inserts.toSet(),
    fluePipe = fluePipe,
    heatingSystems = heatingSystems.toSet(),
    firstName = firstName.trim().ifEmpty { null },
    email = email.trim().ifEmpty { null },
    notes = notes.trim().ifEmpty { null },
)

/** The choices with [value] selected, or no longer selected if it was, in the order of [all]. */
fun <T> toggled(all: List<T>, selected: List<T>, value: T): List<T> =
    all.filter { if (it == value) it !in selected else it in selected }

/**
 * Whether the phone is a French number in its usual form, and no other: 10 digits starting with 0, in pairs separated
 * by spaces (`06 12 34 56 78`), or +33 and the 9 digits after the 0 (`+33 6 12 34 56 78`). The rule of the back end.
 */
fun isValidFrenchPhone(phone: String): Boolean = NATIONAL.matches(phone) || INTERNATIONAL.matches(phone)

/**
 * The phone as it is typed, put in its usual form at every key: only digits (and a + at the start) are kept, and the
 * spaces are added. "0123456789" becomes "01 23 45 67 89", "+33123456789" becomes "+33 1 23 45 67 89"; anything
 * longer than a French number is cut.
 */
fun formatPhoneInput(typed: String): String {
    val digits = typed.filter { it.isDigit() }
    if (!typed.trimStart().startsWith("+")) return inPairs(digits.take(NATIONAL_DIGITS))
    // +33, then the digit after the 0, then the other 8 digits in pairs.
    val international = digits.take(INTERNATIONAL_DIGITS)
    val parts =
        listOf(
            "+" + international.take(COUNTRY_CODE_DIGITS),
            international.drop(COUNTRY_CODE_DIGITS).take(1),
            inPairs(international.drop(COUNTRY_CODE_DIGITS + 1)),
        )
    return parts.filter { it.isNotEmpty() && it != "+" }.joinToString(" ").ifEmpty { "+" }
}

/**
 * Where the caret goes once the text typed is formatted: after the same digits as before, so that a digit corrected
 * in the middle of the number does not send the caret to the end.
 */
fun caretAfterFormat(typed: String, caret: Int, formatted: String): Int {
    val before = typed.take(caret)
    val kept = before.count { it.isDigit() } + if (before.trimStart().startsWith("+")) 1 else 0
    val after = formatted.indices.filter { formatted[it] != ' ' }.getOrNull(kept - 1)?.plus(1)
    return if (kept == 0) 0 else after ?: formatted.length
}

/** Splits digits in pairs separated by spaces: "012" → "01 2". */
private fun inPairs(digits: String): String = digits.chunked(2).joinToString(" ")

private const val NATIONAL_DIGITS = 10
private const val INTERNATIONAL_DIGITS = 11
private const val COUNTRY_CODE_DIGITS = 2
private val NATIONAL = Regex("^0[1-9]( \\d{2}){4}$")
private val INTERNATIONAL = Regex("^\\+33 [1-9]( \\d{2}){4}$")

/** A single address such as `name@domain.tld`, in lower case: the rule of the back end. */
private val EMAIL = Regex("^[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}$")
