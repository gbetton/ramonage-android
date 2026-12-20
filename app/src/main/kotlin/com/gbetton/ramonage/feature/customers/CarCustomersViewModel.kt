package com.gbetton.ramonage.feature.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.isSessionExpired
import com.gbetton.ramonage.feature.signin.SignInRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the car shows of the customers. */
sealed interface CarCustomersUiState {
    /** @param long whether it takes long enough to say that the server is waking up. */
    data class Loading(val long: Boolean = false) : CarCustomersUiState

    /** The first customers found for [search], every customer when it is blank. */
    data class Shown(val search: String, val page: CustomerPage) : CarCustomersUiState

    data class Failed(val error: ApiError) : CarCustomersUiState

    /** Nobody is signed in: it is done on the phone. */
    data object SignedOut : CarCustomersUiState
}

/**
 * The customers in the car: the first page only, as the car limits how many it lists, and the search of the phone app
 * to find the others.
 */
class CarCustomersViewModel(private val customers: CustomersRepository, private val signIn: SignInRepository) :
    ViewModel() {
    private val state = MutableStateFlow<CarCustomersUiState>(CarCustomersUiState.Loading())
    val uiState: StateFlow<CarCustomersUiState> = state.asStateFlow()

    /** The text of the search field, as typed. */
    var searchText = ""
        private set
    private val search get() = searchText.trim()
    private var loading: Job? = null

    /** Loads the customers again, those already shown staying meanwhile. */
    fun refresh() {
        if (state.value !is CarCustomersUiState.Shown) state.value = CarCustomersUiState.Loading()
        load()
    }

    /**
     * Searches [text] once it pauses, as on the phone; at once when cleared. The customers shown stay meanwhile: a
     * loading screen at each letter would disturb the typing.
     */
    fun onSearchChange(text: String) {
        val before = search
        searchText = text
        if (search == before) return
        if (state.value !is CarCustomersUiState.Shown) state.value = CarCustomersUiState.Loading()
        load(if (search.isEmpty()) 0 else SEARCH_DELAY_MS)
    }

    private fun load(wait: Long = 0) {
        loading?.cancel()
        loading =
            viewModelScope.launch {
                delay(wait)
                if (signIn.lastAdmin() == null) {
                    state.value = CarCustomersUiState.SignedOut
                    return@launch
                }
                val long =
                    launch {
                        delay(LONG_WAIT_MS)
                        // The customers of this search may stay while they are loaded again, not those of another.
                        if ((state.value as? CarCustomersUiState.Shown)?.search != search) {
                            state.value = CarCustomersUiState.Loading(long = true)
                        }
                    }
                val result = customers.page(CustomerPagingSource.FIRST_PAGE, search)
                long.cancel()
                state.value =
                    when {
                        result is ApiResult.Success -> CarCustomersUiState.Shown(search, result.value)

                        result is ApiResult.Failure && !result.error.isSessionExpired ->
                            CarCustomersUiState.Failed(result.error)

                        else -> CarCustomersUiState.SignedOut
                    }
            }
    }
}
