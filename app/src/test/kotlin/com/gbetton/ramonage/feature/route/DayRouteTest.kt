package com.gbetton.ramonage.feature.route

import org.junit.Assert.assertEquals
import org.junit.Test

class DayRouteTest {
    private val home = "20 Rue de la Paix 74000 Annecy"

    @Test
    fun `goes from the departure to each stop in their order, and back, by car`() {
        val link = DayStops(home, listOf("12 Rue des Lilas 74000 Annecy", "3 Chemin du Lac 74320 Sévrier")).link()

        assertEquals(
            RouteLink.Open(
                "https://www.google.com/maps/dir/?api=1" +
                    "&origin=20+Rue+de+la+Paix+74000+Annecy&destination=20+Rue+de+la+Paix+74000+Annecy" +
                    "&travelmode=driving" +
                    "&waypoints=12+Rue+des+Lilas+74000+Annecy%7C3+Chemin+du+Lac+74320+S%C3%A9vrier",
            ),
            link,
        )
    }

    @Test
    fun `opens a route of 9 stops, never one with a stop missing`() {
        assert(DayStops(home, List(MAX_STOPS) { "Annecy" }).link() is RouteLink.Open)
        assertEquals(refused(RouteProblem.TOO_MANY_STOPS), DayStops(home, List(MAX_STOPS + 1) { "Annecy" }).link())
        assertEquals(refused(RouteProblem.MISSING_ADDRESS), DayStops(home, listOf("Annecy", " ")).link())
    }

    @Test
    fun `needs an appointment, then a departure address`() {
        assertEquals(refused(RouteProblem.NO_APPOINTMENT), DayStops(null, emptyList()).link())
        assertEquals(refused(RouteProblem.NO_DEPARTURE), DayStops(null, listOf("Annecy")).link())
        assertEquals(refused(RouteProblem.NO_DEPARTURE), DayStops("", listOf("Annecy")).link())
    }

    private fun refused(problem: RouteProblem) = RouteLink.Refused(problem)
}
