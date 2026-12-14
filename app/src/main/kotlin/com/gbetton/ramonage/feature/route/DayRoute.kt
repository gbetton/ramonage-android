package com.gbetton.ramonage.feature.route

import java.net.URLEncoder

/**
 * The route of a day, as the back end gives it: from the departure address of the administrator, to the customer of
 * each appointment of the day in their order, and back.
 *
 * @param departure the departure address, null when the administrator has none.
 * @param stops the address of the customer of each appointment, in the order of their times.
 */
data class DayStops(val departure: String?, val stops: List<String>)

/** Why the route of a day is not opened: a route with a stop missing is never opened. */
enum class RouteProblem {
    /** No appointment that day. */
    NO_APPOINTMENT,

    /** The administrator has no departure address: it is set on the web. */
    NO_DEPARTURE,

    /** The customer of an appointment has no address. */
    MISSING_ADDRESS,

    /** More appointments than a Google Maps link takes stops. */
    TOO_MANY_STOPS,

    /** No app on the device opens the link: neither Google Maps nor a browser. */
    NO_APP,
}

/** What the route button opens: the Google Maps link of the route, or why there is none. */
sealed interface RouteLink {
    data class Open(val url: String) : RouteLink

    data class Refused(val problem: RouteProblem) : RouteLink
}

/**
 * The Google Maps link of the route, by car, from the departure address to each stop in order and back to it; Google
 * Maps shows it without starting the navigation, and a browser opens it without the app. Its origin and destination
 * are both the departure address, so every appointment is a waypoint: at most [MAX_STOPS] of them.
 */
fun DayStops.link(): RouteLink {
    val problem =
        when {
            stops.isEmpty() -> RouteProblem.NO_APPOINTMENT
            departure.isNullOrBlank() -> RouteProblem.NO_DEPARTURE
            stops.any { it.isBlank() } -> RouteProblem.MISSING_ADDRESS
            stops.size > MAX_STOPS -> RouteProblem.TOO_MANY_STOPS
            else -> null
        }
    if (problem != null || departure == null) return RouteLink.Refused(problem ?: RouteProblem.NO_DEPARTURE)
    val home = encode(departure)
    return RouteLink.Open(
        "https://www.google.com/maps/dir/?api=1&origin=$home&destination=$home&travelmode=driving" +
            "&waypoints=${encode(stops.joinToString("|"))}",
    )
}

/** The most waypoints a Google Maps link takes, when it opens in the app. */
const val MAX_STOPS = 9

private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")
