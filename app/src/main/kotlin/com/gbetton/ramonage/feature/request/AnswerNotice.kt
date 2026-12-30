package com.gbetton.ramonage.feature.request

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.AppointmentStart
import com.gbetton.ramonage.feature.appointments.dayText

/**
 * What came of the last answer, as on the web: in green once saved, else in red.
 *
 * @param onShowAppointment opens the appointment made.
 */
@Composable
internal fun AnswerNotice(
    outcome: AnswerOutcome,
    modifier: Modifier = Modifier,
    onShowAppointment: (AppointmentStart) -> Unit = {},
) {
    val colors = RamonageTheme.colors
    val done = outcome.result.done
    val accepted = outcome.result as? AnswerResult.Accepted
    val color = if (done) colors.freeText else MaterialTheme.colorScheme.error
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(10.dp),
        color = if (done) colors.freeBackground else colors.alertBackground,
        border = BorderStroke(1.dp, if (done) colors.freeBorder else colors.alertBorder),
    ) {
        // The button already has room under its text.
        val bottom = if (accepted == null) 12.dp else 0.dp
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = bottom)) {
            Text(text = outcome.text(), style = MaterialTheme.typography.bodyMedium, color = color)
            if (accepted != null) {
                TextButton(
                    onClick = { onShowAppointment(accepted.appointment) },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.appointment_request_show_appointment),
                        style = MaterialTheme.typography.labelLarge,
                        color = color,
                        textDecoration = TextDecoration.Underline,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnswerOutcome.text(): String = when (result) {
    is AnswerResult.Accepted ->
        stringResource(
            R.string.appointment_request_accepted,
            name,
            dayText(result.appointment.date),
            hourText(result.appointment.start),
        )

    AnswerResult.Refused -> stringResource(R.string.appointment_request_refused, name)

    AnswerResult.SlotTaken -> stringResource(R.string.appointment_request_slot_taken, name)

    AnswerResult.NotWaiting -> stringResource(R.string.appointment_request_not_waiting, name)

    is AnswerResult.Failed -> stringResource(R.string.appointment_request_answer_failed, name)
}
