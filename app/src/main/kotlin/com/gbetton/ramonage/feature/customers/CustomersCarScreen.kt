package com.gbetton.ramonage.feature.customers

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.ViewModelCarScreen
import com.gbetton.ramonage.core.car.retryAction
import com.gbetton.ramonage.core.car.signInTemplate
import com.gbetton.ramonage.core.network.ApiError

/**
 * The customers in the car: the search field, by voice while driving, above the first customers found; tapped, a
 * customer opens its details with [onOpen].
 */
class CustomersCarScreen(
    carContext: CarContext,
    onOpen: (Customer) -> Unit,
    createViewModel: () -> CarCustomersViewModel,
) : ViewModelCarScreen(carContext) {
    private val rows = CarCustomerRows(carContext, onOpen)
    private val viewModel = viewModel(createViewModel)
    override val changes get() = viewModel.uiState

    override fun refresh() = viewModel.refresh()

    override fun onGetTemplate(): Template = when (val state = viewModel.uiState.value) {
        CarCustomersUiState.SignedOut -> carContext.signInTemplate(viewModel::refresh)

        is CarCustomersUiState.Loading ->
            if (state.long) search().setItemList(message(text(R.string.server_waking))).build() else loading()

        is CarCustomersUiState.Failed ->
            search()
                .setItemList(message(carContext.customersErrorText(state.error)))
                .setActionStrip(ActionStrip.Builder().addAction(carContext.retryAction(viewModel::refresh)).build())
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

    /** A list without any line, which says why. */
    private fun message(text: String) = ItemList.Builder().setNoItemsMessage(text).build()

    private fun text(id: Int): String = carContext.getString(id)
}

/** Why the customers could not be loaded, as on the phone. */
internal fun CarContext.customersErrorText(error: ApiError): String = when (error) {
    ApiError.Network -> getString(R.string.customers_error_network)
    ApiError.InvalidResponse -> getString(R.string.customers_error_invalid_response)
    is ApiError.Http -> getString(R.string.customers_error_http, error.code)
}
