package com.gbetton.ramonage.feature.customers

import com.gbetton.ramonage.api.CustomerPagesApi
import com.gbetton.ramonage.api.CustomersApi
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.gbetton.ramonage.api.model.Customer as ApiCustomer

/**
 * A customer, as the back end describes it.
 *
 * @param inserts and [heatingSystems] in the order of the web app's form; empty for the customers added before they
 *   were recorded.
 */
data class Customer(
    val id: String,
    val firstName: String?,
    val lastName: String,
    val phone: String,
    val email: String?,
    val address: String,
    val notes: String?,
    val inserts: List<InsertType>,
    val heatingSystems: List<HeatingSystemType>,
    val fluePipe: Boolean,
) {
    /** The texts the search looks into, simplified once: the list is filtered again at each letter typed. */
    internal val searchedTexts: List<String> by lazy {
        listOfNotNull(fullName, sortName, phone, email, address).map(::simplify)
    }
}

/** "DURAND Camille": the name as the list is sorted, the last name standing out. */
val Customer.sortName: String
    get() = sortName(lastName, firstName)

/** "DURAND Camille": a customer's name as the app shows it, in the list and in the agenda. */
fun sortName(lastName: String, firstName: String?): String =
    listOfNotNull(lastName.uppercase(), firstName?.takeIf { it.isNotBlank() }).joinToString(" ")

/** "Camille Durand": the name as it is said. */
val Customer.fullName: String
    get() = fullName(firstName, lastName)

/** "Camille Durand": a customer's name as it is said, for screen readers. */
fun fullName(firstName: String?, lastName: String): String =
    listOfNotNull(firstName?.takeIf { it.isNotBlank() }, lastName).joinToString(" ")

/** How long the typing pauses before a search of the customers is sent to the back end, as on the web. */
const val SEARCH_DELAY_MS = 300L

/**
 * A page of the customers, sorted like the list.
 *
 * @param total how many customers there are in all, or match the search.
 * @param pageSize how many customers a page holds at most.
 */
data class CustomerPage(val customers: List<Customer>, val total: Int, val pageSize: Int)

/** Reads and saves the customers through the back end. */
class CustomersRepository(
    private val customersApi: CustomersApi,
    private val pagesApi: CustomerPagesApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Every customer, in the order of the back end: by last name, then first name. */
    suspend fun customers(): ApiResult<List<Customer>> = withContext(ioDispatcher) {
        apiCall { customersApi.listCustomers() }.map { customers -> customers.map { it.toCustomer() } }
    }

    /**
     * The page [page] of the customers, from 1, searched by the back end: whose name, phone, e-mail or address contains
     * [search], ignoring case, accents and spaces; every customer when it is blank.
     */
    suspend fun page(page: Int, search: String): ApiResult<CustomerPage> = withContext(ioDispatcher) {
        apiCall { pagesApi.getCustomerPage(page, search.trim().ifEmpty { null }) }.map { found ->
            CustomerPage(found.customers.map { it.toCustomer() }, found.total, found.pageSize)
        }
    }

    /** The customer [id]; a 404 when the back end no longer has it, deleted meanwhile. */
    suspend fun customer(id: String): ApiResult<Customer> = withContext(ioDispatcher) {
        apiCall { customersApi.getCustomer(id) }.map { it.toCustomer() }
    }

    /** Adds a customer from a valid form; gives it as the back end saved it. */
    suspend fun create(values: CustomerFormValues): ApiResult<Customer> = withContext(ioDispatcher) {
        apiCall { customersApi.createCustomer(values.toDetails()) }.map { it.toCustomer() }
    }

    /** Replaces the details of customer [id] with a valid form; gives it as the back end saved it. */
    suspend fun update(id: String, values: CustomerFormValues): ApiResult<Customer> = withContext(ioDispatcher) {
        apiCall { customersApi.updateCustomer(id, values.toDetails()) }.map { it.toCustomer() }
    }
}

private fun ApiCustomer.toCustomer() = Customer(
    id = id,
    firstName = firstName?.takeIf { it.isNotBlank() },
    lastName = lastName,
    phone = phone,
    email = email?.takeIf { it.isNotBlank() },
    address = address,
    notes = notes?.takeIf { it.isNotBlank() },
    inserts = inserts.sortedBy { it.ordinal },
    heatingSystems = heatingSystems.sortedBy { it.ordinal },
    fluePipe = fluePipe,
)
