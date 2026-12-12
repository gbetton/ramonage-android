package com.gbetton.ramonage.feature.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The customers shown by the list and the details screens.
 *
 * @param customers the last list loaded, null until one is.
 * @param loading whether a load runs: the first one, or a refresh while [customers] stay shown.
 * @param error why the last load failed, null when it succeeded.
 * @param search the text typed in the search field of the list.
 */
data class CustomersUiState(
    val customers: List<Customer>? = null,
    val loading: Boolean = false,
    val error: ApiError? = null,
    val search: String = "",
) {
    /** The customers the list shows: those [search] finds. */
    val shown: List<Customer>?
        get() = customers?.matching(search)

    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = (error as? ApiError.Http)?.code == UNAUTHORIZED

    fun customer(id: String): Customer? = customers?.find { it.id == id }

    private companion object {
        const val UNAUTHORIZED = 401
    }
}

/** What the customer screens ask of their list. */
interface CustomersCallbacks {
    /** Loads the customers again. */
    fun refresh()

    fun onSearchChange(search: String)
}

/** Loads the customers from the back end, again on each [refresh], keeping the last list while it runs. */
class CustomersViewModel(private val repository: CustomersRepository) :
    ViewModel(),
    CustomersCallbacks {
    private val state = MutableStateFlow(CustomersUiState())
    val uiState: StateFlow<CustomersUiState> = state.asStateFlow()
    private var load: Job? = null

    override fun refresh() {
        if (state.value.loading) return
        state.update { it.copy(loading = true) }
        load =
            viewModelScope.launch {
                val result = repository.customers()
                state.update {
                    when (result) {
                        is ApiResult.Success -> it.copy(customers = result.value, loading = false, error = null)
                        is ApiResult.Failure -> it.copy(loading = false, error = result.error)
                    }
                }
            }
    }

    override fun onSearchChange(search: String) = state.update { it.copy(search = search) }

    /**
     * Shows a customer just saved, at its place in the list; a new one without the search that could hide it. The
     * list is then loaded again, for the changes made meanwhile. A load still running started before the customer was
     * saved: it is dropped, or its answer would show the customer as it was.
     */
    fun onCustomerSaved(customer: Customer, isNew: Boolean) {
        load?.cancel()
        state.update { current ->
            val customers = (current.customers.orEmpty().filter { it.id != customer.id } + customer)
            current.copy(
                customers = customers.sortedBy { it.sortName.lowercase() },
                search = if (isNew) "" else current.search,
                loading = false,
            )
        }
        refresh()
    }

    /** Forgets the customers, at sign-out: the next administrator starts from a new load. */
    fun clear() {
        load?.cancel()
        state.value = CustomersUiState()
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    CustomersViewModel(container.customersRepository)
                }
            }
    }
}
