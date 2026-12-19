package com.gbetton.ramonage.feature.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * How many customers the back end found for a search.
 *
 * @param search the search, blank for every customer.
 */
data class CustomerCount(val search: String, val total: Int)

/**
 * The list of the customers, besides its pages.
 *
 * @param search the text typed in the search field of the list.
 * @param count how many customers the last page loaded counts, null until one is.
 * @param sessionExpired whether the back end no longer knows the session: the administrator must sign in again.
 */
data class CustomersUiState(
    val search: String = "",
    val count: CustomerCount? = null,
    val sessionExpired: Boolean = false,
)

/** What the list asks of its customers. */
interface CustomersCallbacks {
    /** Loads the customers again, from the page shown. */
    fun refresh()

    fun onSearchChange(search: String)
}

/**
 * The customers of the list, loaded page by page as it scrolls, and searched by the back end once the typing pauses,
 * as on the web.
 */
// debounce and flatMapLatest are still marked as preview and experimental in kotlinx.coroutines; they are the
// documented way to search as the text is typed.
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CustomersViewModel(private val repository: CustomersRepository) :
    ViewModel(),
    CustomersCallbacks {
    private val state = MutableStateFlow(CustomersUiState())
    val uiState: StateFlow<CustomersUiState> = state.asStateFlow()

    /**
     * Whether an administrator is signed in. Without one, nothing is loaded: the back end would refuse, and its
     * refusal would end the session of the next administrator.
     */
    private val signedIn = MutableStateFlow(true)

    // Set where Paging creates the source, read on the main thread by refresh.
    @Volatile
    private var source: CustomerPagingSource? = null

    val pages: Flow<PagingData<Customer>> =
        combine(searched(), signedIn) { search, signedIn -> search.takeIf { signedIn } }
            .flatMapLatest { search ->
                if (search == null) return@flatMapLatest flowOf(NO_PAGES)
                Pager(PagingConfig(pageSize = PAGE_SIZE, initialLoadSize = PAGE_SIZE, prefetchDistance = PREFETCH)) {
                    CustomerPagingSource(
                        repository,
                        search,
                        onPage = { page -> state.update { it.copy(count = CustomerCount(search, page.total)) } },
                        onError = { error ->
                            if (error.isSessionExpired) state.update { it.copy(sessionExpired = true) }
                        },
                    ).also { source = it }
                }.flow
            }.cachedIn(viewModelScope)

    /** The search, sent once the typing pauses; at once when cleared. */
    private fun searched() = state
        .map { it.search.trim() }
        .distinctUntilChanged()
        .debounce { if (it.isEmpty()) 0L else SEARCH_DELAY_MS }

    /** Also starts loading again for the next administrator, as the app is refreshed each time it shows. */
    override fun refresh() {
        signedIn.value = true
        source?.invalidate()
    }

    override fun onSearchChange(search: String) = state.update { it.copy(search = search) }

    /** Shows a customer just saved, by loading the list again; a new one without the search that could hide it. */
    fun onCustomerSaved(isNew: Boolean) {
        if (isNew && state.value.search.isNotEmpty()) onSearchChange("") else refresh()
    }

    /** Forgets the customers, at sign-out or once the session has expired, and loads none until [refresh]. */
    fun clear() {
        state.value = CustomersUiState()
        signedIn.value = false
    }

    companion object {
        /** The size of the back end's pages. */
        const val PAGE_SIZE = 10

        /** The next page is asked when the list is this many customers from its end. */
        private const val PREFETCH = 3

        /** No customer, as before the first ones. */
        private val NO_PAGES =
            PagingData.empty<Customer>(
                LoadStates(
                    refresh = LoadState.Loading,
                    prepend = LoadState.NotLoading(endOfPaginationReached = false),
                    append = LoadState.NotLoading(endOfPaginationReached = false),
                ),
            )

        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    CustomersViewModel(container.customersRepository)
                }
            }
    }
}
