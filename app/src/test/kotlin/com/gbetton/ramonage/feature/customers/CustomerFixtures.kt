package com.gbetton.ramonage.feature.customers

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType

/** A made-up customer, with every field filled: change some with `copy`. */
fun customer() = Customer(
    id = "6f1c1a52-0f5e-4c3e-9a57-7c1f2a0b3d4e",
    firstName = "Camille",
    lastName = "Durand",
    phone = "06 12 34 56 78",
    email = "camille.durand@example.com",
    address = "12 Rue des Lilas 74000 Annecy",
    notes = "Accès par le portail arrière, chien dans le jardin.",
    inserts = listOf(InsertType.WOOD),
    heatingSystems = listOf(HeatingSystemType.WOOD_STOVE, HeatingSystemType.INSERT),
    fluePipe = true,
)

/** Another made-up customer, sorted after [customer]. */
fun elise() = customer().copy(id = "e1", firstName = "Élise", lastName = "Martin")

/** The actions of the list, each one counted or followed by the test. */
fun callbacks(onRefresh: () -> Unit = {}, onSearch: (String) -> Unit = {}) = object : CustomersCallbacks {
    override fun refresh() = onRefresh()

    override fun onSearchChange(search: String) = onSearch(search)
}

fun customerCallbacks(onOpen: (String) -> Unit = {}, onRefresh: () -> Unit = {}) = object : CustomerCallbacks {
    override fun open(id: String) = onOpen(id)

    override fun refresh() = onRefresh()
}

/** The details of [customer], once loaded. */
fun shown(customer: Customer) = CustomerUiState(id = customer.id, customer = customer)

/** The list of [customers] found by [search], as the tests of the screens that open it show it. */
fun customerList(
    customers: List<Customer>,
    search: String = "",
): @Composable (CustomerListActions, SnackbarHostState) -> Unit = { actions, messages ->
    CustomerListContent(CustomersUiState(customers = customers, search = search), callbacks(), actions, messages)
}
