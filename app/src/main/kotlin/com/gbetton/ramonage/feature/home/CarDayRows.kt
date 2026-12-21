package com.gbetton.ramonage.feature.home

import androidx.annotation.DrawableRes
import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_ABSENT
import com.gbetton.ramonage.core.car.CAR_FREE
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.icon
import com.gbetton.ramonage.core.car.inColor
import com.gbetton.ramonage.core.car.inEmber
import com.gbetton.ramonage.core.car.navigateIntent
import com.gbetton.ramonage.feature.appointments.Appointment
import com.gbetton.ramonage.feature.appointments.DaySchedule
import com.gbetton.ramonage.feature.appointments.DaySegment
import com.gbetton.ramonage.feature.appointments.TravelsToNext
import com.gbetton.ramonage.feature.appointments.durationText
import com.gbetton.ramonage.feature.appointments.periods
import com.gbetton.ramonage.feature.appointments.roadText
import com.gbetton.ramonage.feature.appointments.timeText
import com.gbetton.ramonage.feature.customers.sortName
import com.gbetton.ramonage.feature.route.DayMap
import com.gbetton.ramonage.feature.route.MapPainter

/** Opens the details of an appointment, or adds one at the start of a free time. */
internal class CarDayTaps(val onOpen: (Appointment) -> Unit, val onFree: (Int) -> Unit)

/**
 * The lines of a day in the car: its appointments, free time, break and absences.
 *
 * @param map null until it is known: every customer then looks located.
 * @param taps what tapping a line opens.
 */
internal class CarDayRows(
    private val carContext: CarContext,
    private val painter: MapPainter,
    private val schedule: DaySchedule,
    private val travels: TravelsToNext?,
    private val map: DayMap?,
    private val taps: CarDayTaps,
) {
    private val periods = schedule.periods()

    /**
     * The lines from the one at [first], at most [limit] of them: the last one then opens the rest of the day, by
     * [onRest] with the line it starts at.
     */
    fun list(first: Int, limit: Int, onRest: (Int) -> Unit): ItemList {
        val left = periods.drop(first)
        val shown = if (left.size <= limit) left else left.take(limit - 1)
        val list = ItemList.Builder().setNoItemsMessage(carContext.getString(R.string.appointments_empty))
        shown.forEach { list.addItem(row(it)) }
        left.getOrNull(shown.size)?.let { next ->
            val title = carContext.getString(R.string.car_day_rest, timeText(next.start))
            list.addItem(
                Row.Builder().setTitle(title).setOnClickListener { onRest(first + shown.size) }.build(),
            )
        }
        return list.build()
    }

    private fun row(segment: DaySegment): Row = when (segment) {
        is DaySegment.Booked -> appointment(segment.appointment)

        is DaySegment.Free ->
            line(segment, R.string.appointments_free_short, inColor(duration(segment), CAR_FREE))
                .setImage(icon(R.drawable.ic_clock, CAR_FREE))
                .setOnClickListener { taps.onFree(segment.start) }
                .build()

        is DaySegment.Absent -> absence(segment)

        is DaySegment.Break, is DaySegment.Outside ->
            line(segment, R.string.appointments_break, duration(segment))
                .setImage(icon(R.drawable.ic_coffee, CarColor.SECONDARY))
                .build()
    }

    private fun line(segment: DaySegment, title: Int, text: CharSequence) = Row
        .Builder()
        .setTitle(carContext.getString(R.string.car_day_line, timeText(segment.start), carContext.getString(title)))
        .addText(text)

    private fun absence(segment: DaySegment.Absent): Row {
        val reason = segment.absence.text?.takeIf { it.isNotBlank() }
        val row =
            if (segment.absence.wholeDay) {
                val day = Row.Builder().setTitle(carContext.getString(R.string.appointments_absent_day))
                reason?.let { day.addText(inColor(it, CAR_ABSENT)) }
                day
            } else {
                line(segment, R.string.appointments_absent_short, inColor(reason ?: duration(segment), CAR_ABSENT))
            }
        return row.setImage(icon(R.drawable.ic_ban, CAR_ABSENT)).build()
    }

    private fun appointment(appointment: Appointment): Row {
        val located = map == null || appointment.id in map.customers
        val customer = appointment.customer
        val name = sortName(customer.lastName, customer.firstName)
        val number = schedule.appointments.indexOf(appointment) + 1
        val marker = CarIcon.Builder(IconCompat.createWithBitmap(painter.marker(number, located))).build()
        val town = if (located) customer.town else carContext.getString(R.string.car_not_located, customer.town)
        val row =
            Row
                .Builder()
                .setTitle(carContext.getString(R.string.car_day_line, timeText(appointment.start), name))
                .setImage(marker)
                .addText(town)
                .addAction(directions(customer.address))
                .setOnClickListener { taps.onOpen(appointment) }
        travels?.roads?.get(appointment.id)?.let { road ->
            val text = carContext.resources.roadText(road, travels.travel)
            row.addText(inEmber(carContext.getString(R.string.car_travel_to_next, text)))
        }
        return row.build()
    }

    /** Opens the navigation app of the car; off without an address. */
    private fun directions(address: String) = Action
        .Builder()
        .setIcon(carContext.emberIcon(R.drawable.ic_navigation))
        .setEnabled(address.isNotBlank())
        .setOnClickListener { carContext.startCarApp(navigateIntent(address)) }
        .build()

    private fun duration(segment: DaySegment) = carContext.resources.durationText(segment.end - segment.start)

    private fun icon(@DrawableRes id: Int, color: CarColor) = carContext.icon(id, color)
}
