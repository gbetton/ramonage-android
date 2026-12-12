package com.gbetton.ramonage.feature.customers

import java.text.Normalizer

/**
 * Whether the customer's first name, last name or address contains [search], ignoring case, accents and spaces, as
 * the web app does: "elise martin" finds "Élise Martin", "durandcamille" finds "Camille Durand".
 */
fun Customer.matches(search: String): Boolean {
    val wanted = simplify(search)
    return wanted.isEmpty() || searchedTexts.any { it.contains(wanted) }
}

/** The customers that [search] finds, all of them when it is blank. */
fun List<Customer>.matching(search: String): List<Customer> = filter { it.matches(search) }

private val diacritics = Regex("\\p{Mn}+")
private val spaces = Regex("\\s+")

internal fun simplify(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(diacritics, "").lowercase().replace(spaces, "")
