package com.gbetton.ramonage.feature.customers

import androidx.car.app.CarContext
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.inEmber

/** The lines of [CustomersCarScreen]: one for each customer, as many as the car allows. */
internal class CarCustomerRows(private val carContext: CarContext, private val onOpen: (Customer) -> Unit) {
    fun list(state: CarCustomersUiState.Shown): ItemList {
        val found = state.page.customers
        val limit =
            carContext
                .getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
        // The last line allowed tells how many others there are.
        val shown = if (state.page.total <= minOf(limit, found.size)) found else found.take(limit - 1)
        val others = state.page.total - shown.size
        val none =
            if (state.search.isEmpty()) {
                text(R.string.customers_empty)
            } else {
                carContext.getString(R.string.customers_no_match, state.search)
            }
        return ItemList
            .Builder()
            .setNoItemsMessage(none)
            .apply {
                shown.forEach { addItem(row(it)) }
                if (others > 0) addItem(othersRow(others, searching = state.search.isNotEmpty()))
            }.build()
    }

    private fun othersRow(others: Int, searching: Boolean): Row {
        val text = if (searching) R.plurals.car_customers_more_found else R.plurals.car_customers_more
        return Row.Builder().setTitle(carContext.resources.getQuantityString(text, others, others)).build()
    }

    private fun row(customer: Customer) = Row
        .Builder()
        .setTitle(customer.sortName)
        .addText(customer.address)
        .apply { carContext.appliancesText(customer)?.let { addText(it) } }
        .addAction(call(customer))
        .setOnClickListener { onOpen(customer) }
        .build()

    /** Opens the dialer of the car; off without a phone number. */
    private fun call(customer: Customer) = Action
        .Builder()
        .setIcon(carContext.emberIcon(R.drawable.ic_phone))
        .setEnabled(customer.phone.isNotBlank())
        .setOnClickListener { carContext.startCarApp(dialIntent(customer.phone)) }
        .build()

    private fun text(id: Int): String = carContext.getString(id)
}

/** "Bois · Poêle à bois, Insert", in orange; null without any appliance. */
internal fun CarContext.appliancesText(customer: Customer): CharSequence? {
    val inserts = customer.inserts.joinToString { getString(it.label()) }
    val heatingSystems = customer.heatingSystems.joinToString { getString(it.label()) }
    val all = listOf(inserts, heatingSystems).filter { it.isNotEmpty() }.joinToString(" · ")
    return if (all.isEmpty()) null else inEmber(all)
}
