package com.gbetton.ramonage.feature.home

import androidx.navigation3.runtime.NavKey
import com.gbetton.ramonage.feature.phone.RequestKind

/** Shows the requests of a notification: over the form open if any, not to lose what was typed there. */
internal fun MutableList<NavKey>.openRequests(kind: RequestKind) {
    val route =
        when (kind) {
            RequestKind.APPOINTMENT -> AppointmentRequestsRoute
            RequestKind.CALLBACK -> CallbackRequestsRoute
        }
    when {
        none { it is CustomerFormRoute || it is AppointmentFormRoute } -> showTab(route)
        last() != route -> add(route)
    }
}

/** Shows the tab of [route], starting again from its own screen, as the bottom bars of Android apps do. */
internal fun MutableList<NavKey>.showTab(route: NavKey) {
    if (toList() != listOf(route)) {
        add(route)
        subList(0, size - 1).clear()
    }
}

/**
 * Closes the screen on top, never the tab's own screen below it: a second back, from a double tap, is ignored.
 */
internal fun MutableList<NavKey>.goBack() {
    if (size > 1) removeAt(lastIndex)
}
