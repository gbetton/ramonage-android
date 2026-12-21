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
import com.gbetton.ramonage.core.car.longWait
import com.gbetton.ramonage.core.car.messageTemplate
import com.gbetton.ramonage.core.car.signInTemplate
import com.gbetton.ramonage.core.car.waitingTemplate
import com.gbetton.ramonage.feature.appointments.AppointmentDates
import com.gbetton.ramonage.feature.appointments.AppointmentDatesViewModel
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.CustomerViewModel
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import com.gbetton.ramonage.feature.customers.customersErrorText
import com.gbetton.ramonage.feature.customers.fullName
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * The details of a customer in the car: its contact details, installation, appointments and notes, each on a line,
 * *Itinéraire* and *Appeler* below, and the history of its appointments at the top. A customer already shown stays
 * when it cannot be loaded again: the network is often lost on the road.
 *
 * @param opened the customer, as the list gave it: its name is the title until it is loaded.
 * @param onNewAppointment adds an appointment for the customer.
 */
class CustomerCarScreen(
    carContext: CarContext,
    private val opened: Customer,
    private val onHistory: () -> Unit,
    private val onNewAppointment: (Customer) -> Unit,
    createCustomer: () -> CustomerViewModel,
    createDates: () -> AppointmentDatesViewModel,
) : ViewModelCarScreen(carContext) {
    private val customer = viewModel(createCustomer)
    private val dates = viewModel(createDates)
    private val pane = CarCustomerPane(carContext)
    private var waking = false

    override val changes =
        combine(
            // Deleted meanwhile: back to the customers, as on the phone.
            customer.uiState.onEach { if (it.gone) finish() },
            dates.uiState,
            customer.uiState.map { it.customer == null && it.error == null }.longWait(LONG_WAIT_MS),
        ) { _, _, long -> waking = long }

    override fun refresh() {
        if (customer.uiState.value.id == null) customer.open(opened.id) else customer.refresh()
        dates.load(opened.id)
    }

    override fun onGetTemplate(): Template {
        val state = customer.uiState.value
        val shown = state.customer
        val error = state.error
        return when {
            state.sessionExpired || dates.uiState.value.sessionExpired -> carContext.signInTemplate(::refresh)
            shown != null -> details(shown, dates.uiState.value.dates)
            state.loading || error == null -> waiting()
            else -> carContext.messageTemplate(header(opened).build(), carContext.customersErrorText(error), ::refresh)
        }
    }

    private fun waiting(): Template {
        val header = header(opened).build()
        return carContext.waitingTemplate(header, waking) {
            PaneTemplate.Builder(Pane.Builder().setLoading(true).build()).setHeader(header).build()
        }
    }

    private fun header(customer: Customer) =
        Header.Builder().setStartHeaderAction(Action.BACK).setTitle(customer.fullName)

    private fun details(customer: Customer, dates: AppointmentDates?): Template {
        val header = header(customer).addEndHeaderAction(newAppointment(customer))
        // Without a past appointment, there is no history, as on the phone.
        if (dates == null || dates.last != null) header.addEndHeaderAction(history())
        return PaneTemplate.Builder(pane.of(customer, dates)).setHeader(header.build()).build()
    }

    private fun newAppointment(customer: Customer) = Action
        .Builder()
        .setIcon(carContext.emberIcon(R.drawable.ic_add))
        .setOnClickListener { onNewAppointment(customer) }
        .build()

    private fun history() = Action
        .Builder()
        .setIcon(carContext.emberIcon(R.drawable.ic_calendar))
        .setOnClickListener(onHistory)
        .build()
}
