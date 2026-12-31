package com.gbetton.ramonage.feature.appointments

import androidx.car.app.CarContext
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.inEmber
import com.gbetton.ramonage.feature.customers.sortName

/** What each line of [CarFormSummary] opens. */
internal class CarFormPicks(
    val customer: () -> Unit,
    val day: () -> Unit,
    val start: () -> Unit,
    val duration: () -> Unit,
)

/**
 * The lines of [AppointmentFormCarScreen]: the customer, the duration, the [suggestions], which last that long and set
 * the day and the start at once, then the day and the times, each with its value or *À choisir* in orange, opening its
 * choices. The times have the roads to the appointments around it. The customer of an appointment, or of one added from
 * its details, stays. The titles never change, or the car would count each change as one more screen.
 */
internal class CarFormSummary(
    private val carContext: CarContext,
    private val suggestions: CarFormSuggestions,
    private val duration: CarFormDuration,
    private val picks: CarFormPicks,
) {
    fun list(state: AppointmentFormUiState, values: AppointmentFormValues): ItemList {
        val customer = values.customer?.let { sortName(it.lastName, it.firstName) }
        val onCustomer = picks.customer.takeUnless { state.customerFixed }
        val start = values.start
        val roads =
            start?.let {
                state.day(values.date)?.let { day ->
                    CarFormRoads(carContext.resources, state).around(day.schedule, it)
                }
            }
        val length = carContext.resources.durationText(values.duration ?: duration.minutes)
        val list = ItemList.Builder()
        list.addItem(line(R.drawable.ic_customer, R.string.appointment_form_customer, customer, onCustomer))
        list.addItem(line(R.drawable.ic_clock, R.string.car_form_duration, length, picks.duration))
        list.addItem(suggestions.row(state, values))
        return list
            .addItem(line(R.drawable.ic_calendar, R.string.car_form_day, dayTitleText(values.date), picks.day))
            .addItem(line(R.drawable.ic_clock, R.string.car_form_time, timesText(values), picks.start, roads))
            .build()
    }

    /** "09:30 – 10:30", or null until a start is chosen. */
    private fun timesText(values: AppointmentFormValues): String? = values.start?.let { start ->
        values.end?.let { carContext.getString(R.string.car_form_times, timeText(start), timeText(it)) }
            ?: timeText(start)
    }

    /** A line titled [title], with [value] or *À choisir* in orange, then [more], opening its choices by [onClick]. */
    private fun line(icon: Int, title: Int, value: String?, onClick: (() -> Unit)?, more: CharSequence? = null): Row =
        Row
            .Builder()
            .setTitle(carContext.getString(title))
            .setImage(carContext.emberIcon(icon))
            .addText(value ?: inEmber(carContext.getString(R.string.car_form_to_choose)))
            .apply {
                if (more != null) addText(more)
                if (onClick != null) {
                    setBrowsable(true)
                    setOnClickListener(onClick)
                }
            }.build()
}
