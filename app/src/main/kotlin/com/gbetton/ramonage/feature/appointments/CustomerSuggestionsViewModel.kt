package com.gbetton.ramonage.feature.appointments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.isSessionExpired
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.CustomersRepository
import com.gbetton.ramonage.feature.customers.SEARCH_DELAY_MS
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The customers suggested for a new appointment.
 *
 * @param search the text last asked for.
 * @param customers the first page of the customers that the back end found for the last search answered, kept shown
 *   while the next one waits for the typing to pause.
 * @param error why the last search failed, null when it succeeded.
 */
data class CustomerSuggestionsUiState(
    val search: String = "",
    val customers: List<Customer> = emptyList(),
    val error: ApiError? = null,
) {
    /** Whether the back end no longer knows the session: the administrator must sign in again. */
    val sessionExpired: Boolean
        get() = error.isSessionExpired
}

/**
 * Searches the customer of a new appointment on the back end, as on the web: once the typing pauses, the first page of
 * the customers found, [SEARCH_DELAY_MS] after the last letter.
 */
class CustomerSuggestionsViewModel(private val repository: CustomersRepository) : ViewModel() {
    private val state = MutableStateFlow(CustomerSuggestionsUiState())
    val uiState: StateFlow<CustomerSuggestionsUiState> = state.asStateFlow()
    private var searching: Job? = null

    /**
     * Searches [search], dropping the search still running; nothing is suggested while it is blank. The same search
     * is sent again only after it failed.
     */
    fun search(search: String) {
        val wanted = search.trim()
        if (wanted == state.value.search && state.value.error == null) return
        searching?.cancel()
        state.update { if (wanted.isEmpty()) CustomerSuggestionsUiState() else it.copy(search = wanted, error = null) }
        if (wanted.isEmpty()) return
        searching =
            viewModelScope.launch {
                delay(SEARCH_DELAY_MS)
                state.value =
                    when (val result = repository.page(1, wanted)) {
                        is ApiResult.Success -> CustomerSuggestionsUiState(wanted, result.value.customers)
                        is ApiResult.Failure -> CustomerSuggestionsUiState(wanted, error = result.error)
                    }
            }
    }

    /** Forgets the suggestions, at sign-out. */
    fun clear() {
        searching?.cancel()
        state.value = CustomerSuggestionsUiState()
    }

    companion object {
        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    CustomerSuggestionsViewModel(container.customersRepository)
                }
            }
    }
}
