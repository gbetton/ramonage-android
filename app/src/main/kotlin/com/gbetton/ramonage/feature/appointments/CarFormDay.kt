package com.gbetton.ramonage.feature.appointments

import androidx.car.app.CarContext
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Row
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_ABSENT
import com.gbetton.ramonage.core.car.CAR_EMBER
import com.gbetton.ramonage.core.car.CAR_FREE
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.icon
import com.gbetton.ramonage.core.car.inColor
import com.gbetton.ramonage.feature.customers.sortName

/**
 * The whole [day] chosen in the form, as the phone shows it, to choose the start: each free half hour calls [onPick],
 * in green when near another appointment of its half-day or until the roads are known, in orange otherwise; one during
 * an absence can be chosen too. Between them, the break and the appointments, with the road to the customer chosen
 * beside a free half hour, or their town.
 */
internal class CarFormDay(
    private val carContext: CarContext,
    private val state: AppointmentFormUiState,
    private val day: FormDay,
    private val onPick: (Int) -> Unit,
) {
    private val segments = day.segments.filterNot { it is DaySegment.Outside }
    private val near = state.isNear?.let { nearSlots(day.free, it) }
    private val besideFree = besideFreeSlots(segments).map { it.id }.toSet()
    private val absences = day.free.absences
    private val roads = CarFormRoads(carContext.resources, state)

    fun lines() = ChoiceLines(segments.map(::row)) {
        carContext.getString(R.string.car_form_later, timeText(segments[it].start))
    }

    private fun row(segment: DaySegment): Row = when (segment) {
        is DaySegment.Free -> free(segment)

        is DaySegment.Booked -> {
            val appointment = segment.appointment
            val name = sortName(appointment.customer.lastName, appointment.customer.firstName)
            val road = if (appointment.id in besideFree) roads.toCustomer(appointment) else null
            line(segment, name, carContext.icon(R.drawable.ic_customer, CarColor.SECONDARY))
                .addText(road ?: appointment.customer.town)
                .build()
        }

        is DaySegment.Absent, is DaySegment.Break, is DaySegment.Outside ->
            line(segment, text(R.string.appointments_break), carContext.icon(R.drawable.ic_coffee, CarColor.SECONDARY))
                .addText(carContext.resources.durationText(segment.end - segment.start))
                .build()
    }

    private fun free(segment: DaySegment.Free): Row {
        val absence = absences[segment.start]
        val color = if (near == null || segment.start in near) CAR_FREE else CAR_EMBER
        val image =
            when {
                segment.start == state.values?.start -> carContext.emberIcon(R.drawable.ic_check)
                absence != null -> carContext.icon(R.drawable.ic_ban, CAR_ABSENT)
                else -> carContext.icon(R.drawable.ic_clock, color)
            }
        val title = if (absence == null) R.string.appointments_free_short else R.string.appointments_absent_short
        val row = line(segment, text(title), image).setOnClickListener { onPick(segment.start) }
        absence?.text?.takeIf { it.isNotBlank() }?.let { row.addText(inColor(it, CAR_ABSENT)) }
        return row.build()
    }

    private fun line(segment: DaySegment, title: String, image: CarIcon) = Row
        .Builder()
        .setTitle(carContext.getString(R.string.car_day_line, timeText(segment.start), title))
        .setImage(image)

    private fun text(id: Int): String = carContext.getString(id)
}
