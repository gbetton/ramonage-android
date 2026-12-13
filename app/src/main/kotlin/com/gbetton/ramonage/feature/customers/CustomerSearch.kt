package com.gbetton.ramonage.feature.customers

import java.text.Normalizer

/**
 * Whether the customer's first name, last name, phone, e-mail or address contains [search], ignoring case, accents and
 * spaces, as the web app does: "elise martin" finds "Élise Martin", "durandcamille" finds "Camille Durand", "0612"
 * finds "06 12 34 56 71".
 */
fun Customer.matches(search: String): Boolean = contains(simplify(search))

/** The customers that [search] finds, all of them when it is blank; [search] is simplified once for them all. */
fun List<Customer>.matching(search: String): List<Customer> {
    val wanted = simplify(search)
    return filter { it.contains(wanted) }
}

private fun Customer.contains(wanted: String) = wanted.isEmpty() || searchedTexts.any { it.contains(wanted) }

private val diacritics = Regex("\\p{Mn}+")
private val spaces = Regex("\\s+")

internal fun simplify(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(diacritics, "").lowercase().replace(spaces, "")
