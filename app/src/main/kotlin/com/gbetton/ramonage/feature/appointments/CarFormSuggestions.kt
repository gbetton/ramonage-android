package com.gbetton.ramonage.feature.appointments

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.Row
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_EMBER
import com.gbetton.ramonage.core.car.CAR_FREE
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.inColor
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * *Prochains créneaux*: the two suggestions of the phone, but free for the whole [duration], each with a button in the
 * color of its slot, which sets the day and the start: *Le plus tôt* in orange and *À moins de 10 km* in green. A
 * button is off, without its color, until its slot is known.
 */
internal class CarFormSuggestions(
    private val carContext: CarContext,
    private val form: AppointmentFormViewModel,
    private val duration: CarFormDuration,
) {
    fun row(state: AppointmentFormUiState, values: AppointmentFormValues): Row {
        val slots = form.nextSlots.value
        val lastDay = slots?.lastDay?.format(DAY_AND_MONTH).orEmpty()
        val nearness =
            carContext.getString(
                if (state.travel == Travel.TIME) {
                    R.string.appointment_form_nearness_time
                } else {
                    R.string.appointment_form_nearness_distance
                },
                state.nearness,
            )
        val earliest = slots?.earliest ?: Suggestion.Searching
        val near = slots?.near ?: Suggestion.Searching
        return Row
            .Builder()
            .setTitle(text(R.string.appointment_form_next_slots))
            .setImage(carContext.emberIcon(R.drawable.ic_calendar))
            .addText(
                line(earliest, CAR_EMBER, carContext.getString(R.string.appointment_form_next_none, lastDay)) { it },
            ).addText(
                line(near, CAR_FREE, carContext.getString(R.string.appointment_form_next_none_near, lastDay)) {
                    carContext.getString(R.string.car_form_next_within, it, nearness)
                },
            ).addAction(button(earliest, text(R.string.appointment_form_next_earliest), CAR_EMBER, values))
            .addAction(button(near, carContext.getString(R.string.car_form_within, nearness), CAR_FREE, values))
            .build()
    }

    /** The slot of [suggestion] in [color], written by [write], or [none], or why it is not known. */
    private fun line(suggestion: Suggestion, color: CarColor, none: String, write: (String) -> String): CharSequence =
        when (suggestion) {
            is Suggestion.Slot -> inColor(write(slotText(suggestion.slot)), color)
            Suggestion.None -> none
            Suggestion.NoCustomer -> text(R.string.appointment_form_next_no_customer)
            Suggestion.Searching -> write(text(R.string.appointment_form_next_searching))
        }

    private fun button(suggestion: Suggestion, title: String, color: CarColor, values: AppointmentFormValues): Action {
        val button = Action.Builder().setTitle(title)
        if (suggestion is Suggestion.Slot) {
            button.setBackgroundColor(color).setOnClickListener {
                form.change(values.copy(date = suggestion.slot.date))
                duration.chooseStart(suggestion.slot.start)
            }
        } else {
            button.setEnabled(false).setOnClickListener {}
        }
        return button.build()
    }

    private fun text(id: Int): String = carContext.getString(id)

    private companion object {
        val DAY_AND_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)
    }
}
