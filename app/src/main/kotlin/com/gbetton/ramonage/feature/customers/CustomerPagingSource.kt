package com.gbetton.ramonage.feature.customers

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult

/** Why a page of the customers could not be loaded, as Paging carries it. */
class CustomerPageException(val error: ApiError) : Exception()

/**
 * The pages of the customers that the back end finds for [search], from 1, each of the back end's own size.
 *
 * @param onPage told of each page loaded, with how many customers there are in all.
 * @param onError told of each failure, such as a session the back end no longer knows.
 */
class CustomerPagingSource(
    private val repository: CustomersRepository,
    private val search: String,
    private val onPage: (CustomerPage) -> Unit,
    private val onError: (ApiError) -> Unit,
) : PagingSource<Int, Customer>() {
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Customer> {
        val page = params.key ?: FIRST_PAGE
        return when (val result = repository.page(page, search)) {
            is ApiResult.Success -> {
                val found = result.value
                onPage(found)
                LoadResult.Page(
                    data = found.customers,
                    prevKey = if (page > FIRST_PAGE) page - 1 else null,
                    nextKey = if (found.customers.isNotEmpty() &&
                        page * found.pageSize < found.total
                    ) {
                        page + 1
                    } else {
                        null
                    },
                )
            }

            is ApiResult.Failure -> {
                onError(result.error)
                LoadResult.Error(CustomerPageException(result.error))
            }
        }
    }

    /** Loaded again, the list starts from the page shown, so that it stays where it was. */
    override fun getRefreshKey(state: PagingState<Int, Customer>): Int? = state.anchorPosition?.let { position ->
        state.closestPageToPosition(position)?.let { it.prevKey?.plus(1) ?: it.nextKey?.minus(1) }
    }

    companion object {
        const val FIRST_PAGE = 1
    }
}
