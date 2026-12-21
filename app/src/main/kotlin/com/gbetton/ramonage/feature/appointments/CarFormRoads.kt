package com.gbetton.ramonage.feature.appointments

import android.content.res.Resources
import android.text.SpannableString
import android.text.Spanned
import androidx.car.app.model.CarColor
import androidx.car.app.model.ForegroundCarColorSpan
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_EMBER
import com.gbetton.ramonage.core.car.CAR_FREE
import com.gbetton.ramonage.core.car.inColor

/**
 * The roads between the customer chosen and the appointments, as the form of the phone shows them: in green when near,
 * in orange when far. Nothing until the customer is chosen and the roads are known.
 */
internal class CarFormRoads(private val resources: Resources, private val state: AppointmentFormUiState) {
    private val customer = state.values?.customer?.id
    private val isNear: ((String) -> Boolean)? =
        customer?.let { id -> state.travel?.let { isNear(id, state.roads, it, state.nearness) } }

    /** "4,2 km du client choisi", or null when the road to the customer of [appointment] is not known. */
    fun toCustomer(appointment: Appointment): CharSequence? = road(appointment)?.let {
        inColor(resources.getString(R.string.day_slots_road_to_customer, it), color(appointment))
    }

    /** "Avant : 4,2 km · Après : 14 km" around [start] in [day], each in its color; null when no road is known. */
    fun around(day: DaySchedule, start: Int): CharSequence? {
        val (before, after) = neighbors(day.slots(), day.hours, start)
        val parts =
            listOfNotNull(
                before?.let { part(R.string.car_form_road_before, it) },
                after?.let { part(R.string.car_form_road_after, it) },
            )
        if (parts.isEmpty()) return null
        val text = SpannableString(parts.joinToString(SEPARATOR) { it.first })
        var from = 0
        parts.forEach { (part, color) ->
            val span = ForegroundCarColorSpan.create(color)
            text.setSpan(span, from, from + part.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            from += part.length + SEPARATOR.length
        }
        return text
    }

    /** Whether a free slot of [day] is near another appointment; null while a road it depends on is not known. */
    fun hasNearSlot(day: DaySchedule): Boolean? {
        val near = isNear ?: return null
        val slots = day.slots()
        val settled =
            customersBesideFreeSlots(slots, day.hours).all {
                it == customer || it in state.roads || it in state.searchSettled
            }
        return if (settled) periodsProximity(slots, day.hours, near).near else null
    }

    private fun part(id: Int, appointment: Appointment): Pair<String, CarColor>? =
        road(appointment)?.let { resources.getString(id, it) to color(appointment) }

    private fun road(appointment: Appointment): String? =
        state.travel?.let { travel -> state.roads[appointment.customer.id]?.let { resources.roadText(it, travel) } }

    private fun color(appointment: Appointment) =
        if (isNear?.invoke(appointment.customer.id) == true) CAR_FREE else CAR_EMBER

    private companion object {
        const val SEPARATOR = " · "
    }
}
