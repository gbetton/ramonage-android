package com.gbetton.ramonage.feature.address

import com.gbetton.ramonage.api.AddressesApi
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.apiCall
import com.gbetton.ramonage.core.network.map
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Suggests French addresses through the back end, which asks the Base Adresse Nationale. */
class AddressesRepository(
    private val addressesApi: AddressesApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * The whole addresses, as they should be stored, that start with or look like [typed], best first; none for a
     * text shorter than [MIN_LENGTH], which the back end would not look up.
     */
    suspend fun suggest(typed: String): ApiResult<List<String>> {
        val text = typed.trim()
        if (text.length < MIN_LENGTH) return ApiResult.Success(emptyList())
        return withContext(ioDispatcher) {
            apiCall { addressesApi.suggestAddresses(text.take(MAX_LENGTH)) }.map { found -> found.map { it.label } }
        }
    }

    companion object {
        const val MIN_LENGTH = 3
        private const val MAX_LENGTH = 200
    }
}
