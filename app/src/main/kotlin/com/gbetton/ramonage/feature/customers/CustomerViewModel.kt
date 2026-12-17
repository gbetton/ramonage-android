package com.gbetton.ramonage.feature.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.httpCode
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The customer shown by the details, and by the screens they open: its form, its history, a new appointment for it.
 *
 * @param id the customer opened, null before one is.
 * @param customer the customer [id] as last loaded, null until it is.
 * @param loading whether a load runs: the first one, or a refresh while [customer] stays shown.
 * @param error why the last load failed, null when it succeeded.
 * @param gone whether the back end no longer has the customer: it was deleted meanwhile.
 */
data class CustomerUiState(
    val id: String? = null,
    val customer: Customer? = null,
    val loading: Boolean = false,
    val error: ApiError? = null,
    val gone: Boolean = false,
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired

    /** The customer [id] once loaded; never another one, even for a moment. */
    fun customer(id: String): Customer? = customer?.takeIf { it.id == id }
}

/** What the screens of a customer ask of it. */
interface CustomerCallbacks {
    /** Shows the customer [id], loaded unless it is the one already shown. */
    fun open(id: String)

    /** Loads the customer shown again. */
    fun refresh()
}

/** Loads one customer from the back end, again on each [refresh], keeping it shown while it runs. */
class CustomerViewModel(private val repository: CustomersRepository) :
    ViewModel(),
    CustomerCallbacks {
    private val state = MutableStateFlow(CustomerUiState())
    val uiState: StateFlow<CustomerUiState> = state.asStateFlow()
    private var load: Job? = null

    override fun open(id: String) {
        if (state.value.id == id) return
        load?.cancel()
        state.value = CustomerUiState(id = id)
        refresh()
    }

    override fun refresh() {
        val id = state.value.id
        if (id == null || state.value.loading) return
        state.update { it.copy(loading = true) }
        load =
            viewModelScope.launch {
                val result = repository.customer(id)
                state.update {
                    when {
                        result is ApiResult.Success ->
                            it.copy(customer = result.value, loading = false, error = null, gone = false)

                        result is ApiResult.Failure && result.error.httpCode == NOT_FOUND ->
                            it.copy(customer = null, loading = false, error = null, gone = true)

                        result is ApiResult.Failure -> it.copy(loading = false, error = result.error)

                        else -> it
                    }
                }
            }
    }

    /** Shows a customer just saved as the back end gave it; a load still running would show it as it was. */
    fun onCustomerSaved(customer: Customer) {
        load?.cancel()
        state.value = CustomerUiState(id = customer.id, customer = customer)
    }

    /** Forgets the customer, at sign-out. */
    fun clear() {
        load?.cancel()
        state.value = CustomerUiState()
    }

    companion object {
        private const val NOT_FOUND = 404

        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    CustomerViewModel(container.customersRepository)
                }
            }
    }
}
