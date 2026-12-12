package com.gbetton.ramonage.feature.address

import com.gbetton.ramonage.api.AddressesApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The repository with the real HTTP client, against a fake back end. */
class AddressesRepositoryTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository() = AddressesRepository(
        addressesApi = ApiClient.create(server.url("/").toString()).create(AddressesApi::class.java),
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `gives the whole addresses the back end suggests`() = runTest {
        server.enqueue(
            MockResponse
                .Builder()
                .addHeader("Content-Type", "application/json")
                .body(
                    """
                    [{"label":"12 Rue des Lilas 74000 Annecy","street":"12 Rue des Lilas","postcode":"74000",
                      "city":"Annecy"},{"label":"12 Rue des Lilas 73100 Aix-les-Bains"}]
                    """,
                ).build(),
        )

        assertEquals(
            ApiResult.Success(listOf("12 Rue des Lilas 74000 Annecy", "12 Rue des Lilas 73100 Aix-les-Bains")),
            repository().suggest(" 12 rue des lilas "),
        )
        val request = server.takeRequest()
        assertEquals("/api/addresses", request.url.encodedPath)
        assertEquals("12 rue des lilas", request.url.queryParameter("q"))
    }

    @Test
    fun `asks nothing for a text too short to look up`() = runTest {
        assertEquals(ApiResult.Success(emptyList<String>()), repository().suggest(" 12 "))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `reports an address service that does not answer`() = runTest {
        server.enqueue(MockResponse.Builder().code(502).build())

        assertEquals(ApiResult.Failure(ApiError.Http(502)), repository().suggest("12 rue"))
    }
}
