package com.gbetton.ramonage.feature.request

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gbetton.ramonage.R
import com.gbetton.ramonage.feature.appointments.MINUTES_PER_HOUR
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "Mar. 19 janv.": the day of the slot. */
internal fun RequestedSlot.dayText(): String = date.format(DAY).replaceFirstChar { it.uppercase(Locale.FRENCH) }

/** "10 h – 12 h": from its start to its end. */
@Composable
internal fun RequestedSlot.timesText(): String =
    stringResource(R.string.appointment_request_times, hourText(start), hourText(end))

/** "1er choix" at the [place] 0, or why the slot can no longer be given. */
@Composable
internal fun RequestedSlot.stateText(place: Int): String = when (state) {
    SlotState.FREE -> pluralStringResource(R.plurals.appointment_request_choice, place + 1, place + 1)
    SlotState.TAKEN -> stringResource(R.string.appointment_request_taken)
    SlotState.PAST -> stringResource(R.string.appointment_request_past)
}

/** "10 h", or "9 h 30" with minutes, as the web writes the times of a request. */
@Composable
internal fun hourText(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return if (rest == 0) {
        stringResource(R.string.duration_hours, hours)
    } else {
        stringResource(R.string.duration_hours_minutes, hours, rest)
    }
}

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
