package com.gbetton.ramonage.feature.appointments

import androidx.car.app.CarContext
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SectionedItemList
import androidx.car.app.model.Template
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.ViewModelCarScreen
import com.gbetton.ramonage.core.car.longWait
import com.gbetton.ramonage.core.car.messageTemplate
import com.gbetton.ramonage.core.car.signInTemplate
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import com.gbetton.ramonage.feature.customers.fullName
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDateTime

/**
 * The appointment history of a customer in the car, as on the phone: grouped by year, the most recent first, as many
 * as the car allows.
 *
 * @param now the time in France: the appointments from it on are upcoming.
 */
class CustomerHistoryCarScreen(
    carContext: CarContext,
    private val customer: Customer,
    private val now: () -> LocalDateTime = { LocalDateTime.now(FRANCE) },
    createViewModel: () -> CustomerHistoryViewModel,
) : ViewModelCarScreen(carContext) {
    private val viewModel = viewModel(createViewModel)
    private var waking = false

    override val changes =
        combine(
            viewModel.uiState,
            viewModel.uiState.map { it.appointments == null && it.error == null }.longWait(LONG_WAIT_MS),
        ) { _, long -> waking = long }

    override fun refresh() = viewModel.open(customer.id)

    override fun onGetTemplate(): Template {
        val state = viewModel.uiState.value
        val appointments = state.appointments
        val error = state.error
        return when {
            state.sessionExpired -> carContext.signInTemplate(::refresh)

            state.unknownCustomer ->
                carContext.messageTemplate(header(), text(R.string.customer_history_unknown_customer))

            appointments != null -> history(appointments)

            state.loading || error == null -> waiting()

            else -> carContext.messageTemplate(header(), errorText(error), ::refresh)
        }
    }

    private fun waiting(): Template = if (waking) {
        MessageTemplate.Builder(text(R.string.server_waking)).setHeader(header()).setLoading(true).build()
    } else {
        ListTemplate.Builder().setHeader(header()).setLoading(true).build()
    }

    private fun header() = Header
        .Builder()
        .setStartHeaderAction(Action.BACK)
        .setTitle(carContext.getString(R.string.customer_history_title, customer.fullName))
        .build()

    private fun history(appointments: List<DatedAppointment>): Template {
        val template = ListTemplate.Builder().setHeader(header())
        if (appointments.isEmpty()) {
            val none = ItemList.Builder().setNoItemsMessage(text(R.string.customer_history_empty)).build()
            return template.setSingleList(none).build()
        }
        val limit =
            carContext
                .getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
        // The last line allowed tells how many older ones there are.
        val shown = if (appointments.size <= limit) appointments else appointments.take(limit - 1)
        val older = appointments.size - shown.size
        val now = now()
        val years = shown.groupBy { it.date.year }
        years.forEach { (year, ofYear) ->
            val list = ItemList.Builder()
            ofYear.forEach { list.addItem(row(it, now)) }
            if (older > 0 && year == years.keys.last()) list.addItem(olderRow(older))
            template.addSectionedList(SectionedItemList.create(list.build(), "$year"))
        }
        return template.build()
    }

    /** The car allows no color in the title of a line: *à venir* alone tells the upcoming ones. */
    private fun row(dated: DatedAppointment, now: LocalDateTime) = Row
        .Builder()
        .setTitle(historyText(dated, text(R.string.customer_history_upcoming).takeIf { dated.isUpcoming(now) }))
        .apply { dated.appointment.notes?.let { addText(it) } }
        .build()

    private fun olderRow(older: Int) = Row.Builder().setTitle(
        carContext.resources.getQuantityString(R.plurals.car_history_older, older, older),
    ).build()

    private fun errorText(error: ApiError): String = when (error) {
        ApiError.Network -> text(R.string.appointments_error_network)
        ApiError.InvalidResponse -> text(R.string.appointments_error_invalid_response)
        is ApiError.Http -> carContext.getString(R.string.appointments_error_http, error.code)
    }

    private fun text(id: Int): String = carContext.getString(id)
}
