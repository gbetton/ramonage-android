package com.gbetton.ramonage.feature.home

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Template
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.ViewModelCarScreen
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.inEmber
import com.gbetton.ramonage.core.car.longWait
import com.gbetton.ramonage.core.car.messageTemplate
import com.gbetton.ramonage.core.car.signInTemplate
import com.gbetton.ramonage.core.car.waitingTemplate
import com.gbetton.ramonage.feature.appointments.CustomerHistoryUiState
import com.gbetton.ramonage.feature.appointments.CustomerHistoryViewModel
import com.gbetton.ramonage.feature.appointments.DatedAppointment
import com.gbetton.ramonage.feature.appointments.appointmentsErrorText
import com.gbetton.ramonage.feature.appointments.dayTitleText
import com.gbetton.ramonage.feature.appointments.durationText
import com.gbetton.ramonage.feature.appointments.timeText
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.CustomerViewModel
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import com.gbetton.ramonage.feature.customers.fullName
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * The details of an appointment in the car: its date, the contact details and the installation of its customer, and
 * its notes, each on a line, *Itinéraire* and *Appeler* below, and the details of the customer at the top. What is
 * already shown stays when it cannot be loaded again: the network is often lost on the road.
 *
 * @param opened the appointment, as the day gave it: shown so until its last version is loaded.
 * @param onCustomer opens the details of the customer.
 * @param onEdit opens the form of the appointment, as last loaded.
 */
class AppointmentCarScreen(
    carContext: CarContext,
    private val opened: DatedAppointment,
    private val onCustomer: (Customer) -> Unit,
    private val onEdit: (DatedAppointment) -> Unit,
    createCustomer: () -> CustomerViewModel,
    createAppointments: () -> CustomerHistoryViewModel,
) : ViewModelCarScreen(carContext) {
    private val customer = viewModel(createCustomer)

    /** The appointments of the customer, where this one is found even when it was moved to another day. */
    private val appointments = viewModel(createAppointments)
    private val lines = CarCustomerLines(carContext)
    private var waking = false

    override val changes =
        combine(
            // The customer or the appointment deleted meanwhile: back to the day.
            customer.uiState.onEach { if (it.gone) finish() },
            appointments.uiState.onEach { if (it.appointments != null && it.current() == null) finish() },
            customer.uiState.map { it.customer == null && it.error == null }.longWait(LONG_WAIT_MS),
        ) { _, _, long -> waking = long }

    override fun refresh() {
        val id = opened.appointment.customer.id
        if (customer.uiState.value.id == null) customer.open(id) else customer.refresh()
        appointments.open(id)
    }

    /** The appointment as last loaded, null until it is. */
    private fun CustomerHistoryUiState.current() = appointments?.find { it.appointment.id == opened.appointment.id }

    override fun onGetTemplate(): Template {
        val state = customer.uiState.value
        val shown = state.customer
        val error = state.error
        return when {
            state.sessionExpired || appointments.uiState.value.sessionExpired -> carContext.signInTemplate(::refresh)
            shown != null -> details(shown, appointments.uiState.value.current() ?: opened)
            state.loading || error == null -> waiting()
            else -> carContext.messageTemplate(header().build(), carContext.appointmentsErrorText(error), ::refresh)
        }
    }

    private fun waiting(): Template {
        val header = header().build()
        return carContext.waitingTemplate(header, waking) {
            PaneTemplate.Builder(Pane.Builder().setLoading(true).build()).setHeader(header).build()
        }
    }

    private fun header(name: String = opened.appointment.customer.let { fullName(it.firstName, it.lastName) }) =
        Header.Builder().setStartHeaderAction(Action.BACK).setTitle(name)

    private fun details(customer: Customer, dated: DatedAppointment): Template {
        val pane =
            Pane
                .Builder()
                .addRow(lines.row(dayTitleText(dated.date), R.drawable.ic_calendar, listOf(times(dated))))
                .addRow(lines.contact(customer, customer.phone))
                .addRow(lines.installation(customer))
                .apply { dated.appointment.notes?.let { addRow(lines.notes(it)) } }
                .addAction(lines.directions(customer))
                .addAction(lines.call(customer))
                .build()
        val open =
            Action
                .Builder()
                .setIcon(carContext.emberIcon(R.drawable.ic_customer))
                .setOnClickListener { onCustomer(customer) }
                .build()
        val edit =
            Action
                .Builder()
                .setIcon(carContext.emberIcon(R.drawable.ic_edit))
                .setOnClickListener { onEdit(dated) }
                .build()
        val header = header(customer.fullName).addEndHeaderAction(edit).addEndHeaderAction(open).build()
        return PaneTemplate.Builder(pane).setHeader(header).build()
    }

    /** "09:30 – 10:30 · 1 h", in orange. */
    private fun times(dated: DatedAppointment): CharSequence {
        val (start, end) = with(dated.appointment) { start to end }
        val duration = carContext.resources.durationText(end - start)
        return inEmber(carContext.getString(R.string.car_appointment_times, timeText(start), timeText(end), duration))
    }
}
