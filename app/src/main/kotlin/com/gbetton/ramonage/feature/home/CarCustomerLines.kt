package com.gbetton.ramonage.feature.home

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_PRIMARY
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.navigateIntent
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.appliancesText
import com.gbetton.ramonage.feature.customers.dialIntent
import java.util.Locale

/** The lines and the buttons about a customer, on the sheets of the car: its own and those of its appointments. */
internal class CarCustomerLines(private val carContext: CarContext) {
    /** Under *Coordonnées*, [reach], how to reach the customer, then its address; "—" for a missing one. */
    fun contact(customer: Customer, reach: String): Row = row(
        text(R.string.customer_contact),
        R.drawable.ic_phone,
        listOf(reach, customer.address).map { it.ifBlank { text(R.string.customer_missing) } },
    )

    /** The appliances, if any, then the flue pipe. */
    fun installation(customer: Customer): Row {
        val fluePipe = text(if (customer.fluePipe) R.string.yes else R.string.no).lowercase(Locale.FRENCH)
        return row(
            text(R.string.customer_installation),
            R.drawable.ic_flame,
            listOfNotNull(carContext.appliancesText(customer), labelled(R.string.customer_flue_pipe, fluePipe)),
        )
    }

    fun notes(notes: String): Row = row(text(R.string.customer_notes), R.drawable.ic_notes, listOf(notes))

    fun row(title: String, icon: Int, lines: List<CharSequence>): Row = Row
        .Builder()
        .setTitle(title)
        .setImage(carContext.emberIcon(icon), Row.IMAGE_TYPE_ICON)
        .apply { lines.forEach { addText(it) } }
        .build()

    /** *Itinéraire*, which opens the navigation app of the car; off without an address. */
    fun directions(customer: Customer): Action = Action
        .Builder()
        .setTitle(text(R.string.customer_directions))
        .setIcon(icon(R.drawable.ic_map_pin))
        .setFlags(Action.FLAG_PRIMARY)
        .setBackgroundColor(CAR_PRIMARY)
        .setEnabled(customer.address.isNotBlank())
        .setOnClickListener { carContext.startCarApp(navigateIntent(customer.address)) }
        .build()

    /** *Appeler*, which opens the dialer of the car; off without a phone number. */
    fun call(customer: Customer): Action = Action
        .Builder()
        .setTitle(text(R.string.customer_call))
        .setIcon(icon(R.drawable.ic_phone))
        .setEnabled(customer.phone.isNotBlank())
        .setOnClickListener { carContext.startCarApp(dialIntent(customer.phone)) }
        .build()

    fun labelled(label: Int, value: String): String = carContext.getString(R.string.car_labelled, text(label), value)

    /** An icon in the color of the text of its button, chosen by the car. */
    private fun icon(id: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, id)).build()

    private fun text(id: Int): String = carContext.getString(id)
}
