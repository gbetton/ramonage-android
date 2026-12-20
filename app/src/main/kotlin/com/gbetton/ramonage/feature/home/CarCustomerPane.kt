package com.gbetton.ramonage.feature.home

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Pane
import androidx.car.app.model.Row
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.inEmber
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.feature.appointments.AppointmentDates
import com.gbetton.ramonage.feature.appointments.startText
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.appliancesText
import com.gbetton.ramonage.feature.customers.dialIntent
import java.util.Locale

/** The content of [CustomerCarScreen]: the four lines the car allows, *Itinéraire* and *Appeler*. */
internal class CarCustomerPane(private val carContext: CarContext) {
    /** @param dates the next and last appointments of [customer], null while they are not known. */
    fun of(customer: Customer, dates: AppointmentDates?): Pane = Pane
        .Builder()
        .addRow(contact(customer))
        .addRow(installation(customer))
        .addRow(appointments(dates))
        .apply { customer.notes?.let { addRow(row(R.string.customer_notes, R.drawable.ic_notes, listOf(it))) } }
        .addAction(directions(customer))
        .addAction(call(customer))
        .build()

    private fun contact(customer: Customer): Row {
        val phone = customer.phone.ifBlank { text(R.string.customer_missing) }
        return row(
            R.string.customer_contact,
            R.drawable.ic_phone,
            listOf(
                listOfNotNull(phone, customer.email).joinToString(" · "),
                customer.address.ifBlank { text(R.string.customer_missing) },
            ),
        )
    }

    private fun installation(customer: Customer): Row {
        val fluePipe = text(if (customer.fluePipe) R.string.yes else R.string.no).lowercase(Locale.FRENCH)
        return row(
            R.string.customer_installation,
            R.drawable.ic_flame,
            listOf(carContext.appliancesText(customer), labelled(R.string.customer_flue_pipe, fluePipe)),
        )
    }

    /** The next and last appointments; "—" while they are not known, and no line for one which does not exist. */
    private fun appointments(dates: AppointmentDates?): Row {
        val missing = text(R.string.customer_missing)
        val next = if (dates == null) missing else dates.next?.let(::startText)
        val last = if (dates == null) missing else dates.last?.let(::startText)
        val lines =
            listOfNotNull(
                next?.let { inEmber(labelled(R.string.customer_appointments_next, it)) },
                last?.let { labelled(R.string.customer_appointments_last, it) },
            ).ifEmpty { listOf(text(R.string.customer_history_empty)) }
        return row(R.string.customer_appointments, R.drawable.ic_calendar, lines)
    }

    private fun row(title: Int, icon: Int, lines: List<CharSequence>) = Row
        .Builder()
        .setTitle(text(title))
        .setImage(carContext.emberIcon(icon), Row.IMAGE_TYPE_ICON)
        .apply { lines.forEach { addText(it) } }
        .build()

    /** Opens the navigation app of the car; off without an address. */
    private fun directions(customer: Customer) = Action
        .Builder()
        .setTitle(text(R.string.customer_directions))
        .setIcon(icon(R.drawable.ic_map_pin))
        .setFlags(Action.FLAG_PRIMARY)
        .setBackgroundColor(PRIMARY)
        .setEnabled(customer.address.isNotBlank())
        .setOnClickListener { carContext.startCarApp(navigateIntent(customer.address)) }
        .build()

    /** Opens the dialer of the car; off without a phone number. */
    private fun call(customer: Customer) = Action
        .Builder()
        .setTitle(text(R.string.customer_call))
        .setIcon(icon(R.drawable.ic_phone))
        .setEnabled(customer.phone.isNotBlank())
        .setOnClickListener { carContext.startCarApp(dialIntent(customer.phone)) }
        .build()

    /** An icon in the color of the text of its button, chosen by the car. */
    private fun icon(id: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, id)).build()

    private fun labelled(label: Int, value: String) = carContext.getString(R.string.car_labelled, text(label), value)

    private fun text(id: Int): String = carContext.getString(id)

    private companion object {
        val PRIMARY: CarColor = CarColor.createCustom(EmberBright.toArgb(), EmberBright.toArgb())
    }
}

/** The navigation app of the car, with directions to [address]. */
private fun navigateIntent(address: String) =
    Intent(CarContext.ACTION_NAVIGATE, "geo:0,0?q=${Uri.encode(address)}".toUri())
