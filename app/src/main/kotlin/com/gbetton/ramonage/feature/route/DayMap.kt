package com.gbetton.ramonage.feature.route

/** A point of the Earth, in degrees. */
data class Place(val latitude: Double, val longitude: Double)

/**
 * What the map of a day shows.
 *
 * @param departure where the administrator leaves from, null without an address or when it is not located.
 * @param customers where the customer of each appointment is, by the id of the appointment; one whose address is not
 *   located is missing.
 * @param road the road from the departure to each customer in order, and back; empty while it is not known.
 */
data class DayMap(val departure: Place?, val customers: Map<String, Place>, val road: List<Place> = emptyList())
