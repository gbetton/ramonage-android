package com.gbetton.ramonage.feature.home

import androidx.car.app.CarContext
import androidx.car.app.model.Pane
import androidx.car.app.model.Row
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.inEmber
import com.gbetton.ramonage.feature.appointments.AppointmentDates
import com.gbetton.ramonage.feature.appointments.startText
import com.gbetton.ramonage.feature.customers.Customer

/** The content of [CustomerCarScreen]: the four lines the car allows, *Itinéraire* and *Appeler*. */
internal class CarCustomerPane(private val carContext: CarContext) {
    private val lines = CarCustomerLines(carContext)

    /** @param dates the next and last appointments of [customer], null while they are not known. */
    fun of(customer: Customer, dates: AppointmentDates?): Pane = Pane
        .Builder()
        .addRow(lines.contact(customer, reach(customer)))
        .addRow(lines.installation(customer))
        .addRow(appointments(dates))
        .apply { customer.notes?.let { addRow(lines.notes(it)) } }
        .addAction(lines.directions(customer))
        .addAction(lines.call(customer))
        .build()

    private fun reach(customer: Customer): String {
        val phone = customer.phone.ifBlank { text(R.string.customer_missing) }
        return listOfNotNull(phone, customer.email).joinToString(" · ")
    }

    /** The next and last appointments; "—" while they are not known, and no line for one which does not exist. */
    private fun appointments(dates: AppointmentDates?): Row {
        val missing = text(R.string.customer_missing)
        val next = if (dates == null) missing else dates.next?.let(::startText)
        val last = if (dates == null) missing else dates.last?.let(::startText)
        val texts =
            listOfNotNull(
                next?.let { inEmber(lines.labelled(R.string.customer_appointments_next, it)) },
                last?.let { lines.labelled(R.string.customer_appointments_last, it) },
            ).ifEmpty { listOf(text(R.string.customer_history_empty)) }
        return lines.row(text(R.string.customer_appointments), R.drawable.ic_calendar, texts)
    }

    private fun text(id: Int): String = carContext.getString(id)
}
