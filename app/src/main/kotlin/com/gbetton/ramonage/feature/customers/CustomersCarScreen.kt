package com.gbetton.ramonage.feature.customers

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import kotlinx.coroutines.launch

/** The customers in the car: the search field, by voice while driving, above the first customers found. */
class CustomersCarScreen(carContext: CarContext, createViewModel: () -> CarCustomersViewModel) : Screen(carContext) {
    private val rows = CarCustomerRows(carContext)
    private val store = ViewModelStore()
    private val viewModel =
        ViewModelProvider.create(store, viewModelFactory { initializer { createViewModel() } })[
            CarCustomersViewModel::class,
        ]

    init {
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onCreate(owner: LifecycleOwner) {
                    lifecycleScope.launch { viewModel.uiState.collect { invalidate() } }
                }

                override fun onStart(owner: LifecycleOwner) = viewModel.refresh()

                override fun onDestroy(owner: LifecycleOwner) = store.clear()
            },
        )
    }

    override fun onGetTemplate(): Template = when (val state = viewModel.uiState.value) {
        CarCustomersUiState.SignedOut -> signInMessage()

        is CarCustomersUiState.Loading ->
            if (state.long) search().setItemList(message(text(R.string.server_waking))).build() else loading()

        is CarCustomersUiState.Failed ->
            search()
                .setItemList(message(errorText(state.error)))
                .setActionStrip(ActionStrip.Builder().addAction(retry()).build())
                .build()

        is CarCustomersUiState.Shown -> search().setItemList(rows.list(state)).build()
    }

    private fun loading() = search().setLoading(true).build()

    private fun search() = SearchTemplate
        .Builder(
            object : SearchTemplate.SearchCallback {
                override fun onSearchTextChanged(searchText: String) = viewModel.onSearchChange(searchText)

                override fun onSearchSubmitted(searchText: String) = viewModel.onSearchChange(searchText)
            },
        ).setHeaderAction(Action.APP_ICON)
        .setSearchHint(text(R.string.customers_search_placeholder))
        // Without it, the car empties the field while the customers stay searched.
        .setInitialSearchText(viewModel.searchText)
        // The customers first: the keyboard would hide them.
        .setShowKeyboardByDefault(false)

    private fun signInMessage() = MessageTemplate
        .Builder(text(R.string.car_sign_in))
        .setHeader(
            Header
                .Builder()
                .setStartHeaderAction(Action.APP_ICON)
                .setTitle(text(R.string.app_name))
                .build(),
        ).addAction(retry())
        .build()

    private fun retry() = Action
        .Builder()
        .setTitle(text(R.string.retry))
        .setOnClickListener(viewModel::refresh)
        .build()

    /** A list without any line, which says why. */
    private fun message(text: String) = ItemList.Builder().setNoItemsMessage(text).build()

    private fun errorText(error: ApiError): String = when (error) {
        ApiError.Network -> text(R.string.customers_error_network)
        ApiError.InvalidResponse -> text(R.string.customers_error_invalid_response)
        is ApiError.Http -> carContext.getString(R.string.customers_error_http, error.code)
    }

    private fun text(id: Int): String = carContext.getString(id)
}
