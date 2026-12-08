package com.gbetton.ramonage

import com.gbetton.ramonage.api.StatusApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.feature.status.StatusRepository

/**
 * Creates the objects shared by the screens, by hand: the app is small enough not to need a dependency injection
 * library.
 *
 * @param backendUrl the root URL of the Ramonage back end, ending with a slash.
 */
class AppContainer(backendUrl: String) {
    private val retrofit by lazy { ApiClient.create(backendUrl) }

    val statusRepository: StatusRepository by lazy { StatusRepository(retrofit.create(StatusApi::class.java)) }
}
