package com.gbetton.ramonage.feature.customers

import com.gbetton.ramonage.api.CustomerPagesApi
import com.gbetton.ramonage.api.CustomersApi
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The repository with the real HTTP client, against a fake back end. */
class CustomersRepositoryTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository() = CustomersRepository(
        customersApi = ApiClient.create(server.url("/").toString()).create(CustomersApi::class.java),
        pagesApi = ApiClient.create(server.url("/").toString()).create(CustomerPagesApi::class.java),
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun json(body: String, code: Int = 200) = MockResponse
        .Builder()
        .code(code)
        .addHeader("Content-Type", "application/json")
        .body(body)
        .build()

    @Test
    fun `gives the customers of the back end`() = runTest {
        val camille =
            """
            {"id":"6f1c1a52-0f5e-4c3e-9a57-7c1f2a0b3d4e","firstName":"Camille","lastName":"Durand",
             "phone":"06 12 34 56 78","email":"camille.durand@example.com","address":"12 Rue des Lilas 74000 Annecy",
             "notes":"Accès par le portail arrière, chien dans le jardin.","inserts":["wood"],"fluePipe":true,
             "heatingSystems":["insert","wood-stove"],"createdAt":"2026-11-02T09:00:00Z","updatedAt":"2026-11-02T09:00:00Z"}
            """
        val perrin =
            """
            {"id":"p","firstName":"","lastName":"Perrin","phone":"06 12 34 56 78","email":"","notes":"",
             "address":"12 Rue des Lilas 74000 Annecy","inserts":["oil","wood"],"fluePipe":false,"heatingSystems":[],
             "createdAt":"2026-11-02T09:00:00Z","updatedAt":"2026-11-02T09:00:00Z"}
            """
        server.enqueue(json("[$camille,$perrin]"))

        assertEquals(
            ApiResult.Success(
                listOf(
                    customer(),
                    customer().copy(
                        id = "p",
                        firstName = null,
                        lastName = "Perrin",
                        email = null,
                        notes = null,
                        inserts = listOf(InsertType.WOOD, InsertType.OIL),
                        heatingSystems = emptyList(),
                        fluePipe = false,
                    ),
                ),
            ),
            repository().customers(),
        )
        assertEquals("/api/customers", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `reports a session the back end no longer knows`() = runTest {
        server.enqueue(json("", code = 401))

        assertEquals(ApiResult.Failure(ApiError.Http(401)), repository().customers())
    }

    @Test
    fun `gives a page of the customers found by the back end, with how many there are`() = runTest {
        val perrin =
            """
            {"id":"p","lastName":"Perrin","phone":"04 50 00 00 00","address":"27 Route d'Albertville 74210 Faverges",
             "inserts":[],"fluePipe":false,"heatingSystems":[],
             "createdAt":"2026-11-02T09:00:00Z","updatedAt":"2026-11-02T09:00:00Z"}
            """
        server.enqueue(json("""{"customers":[$perrin],"total":11,"pageSize":10}"""))
        server.enqueue(json("""{"customers":[],"total":0,"pageSize":10}"""))

        val page = repository().page(2, " Élise Martin ")
        val all = repository().page(1, " ")

        assertEquals(
            ApiResult.Success(
                CustomerPage(
                    listOf(
                        customer().copy(
                            id = "p",
                            firstName = null,
                            lastName = "Perrin",
                            phone = "04 50 00 00 00",
                            email = null,
                            address = "27 Route d'Albertville 74210 Faverges",
                            notes = null,
                            inserts = emptyList(),
                            heatingSystems = emptyList(),
                            fluePipe = false,
                        ),
                    ),
                    total = 11,
                    pageSize = 10,
                ),
            ),
            page,
        )
        assertEquals(ApiResult.Success(CustomerPage(emptyList(), 0, 10)), all)
        val searched = server.takeRequest().url
        assertEquals("/api/customers/page", searched.encodedPath)
        assertEquals("2", searched.queryParameter("page"))
        assertEquals("Élise Martin", searched.queryParameter("search"))
        assertEquals(null, server.takeRequest().url.queryParameter("search"))
    }

    @Test
    fun `gives one customer, or the 404 of one deleted`() = runTest {
        server.enqueue(
            json(
                """
                {"id":"6f1c1a52-0f5e-4c3e-9a57-7c1f2a0b3d4e","firstName":"Camille","lastName":"Durand",
                 "phone":"06 12 34 56 78","email":"camille.durand@example.com",
                 "address":"12 Rue des Lilas 74000 Annecy","notes":"Accès par le portail arrière, chien dans le jardin.",
                 "inserts":["wood"],"fluePipe":true,"heatingSystems":["insert","wood-stove"],
                 "createdAt":"2026-11-02T09:00:00Z","updatedAt":"2026-11-02T09:00:00Z"}
                """,
            ),
        )
        server.enqueue(json("", code = 404))

        assertEquals(ApiResult.Success(customer()), repository().customer(customer().id))
        assertEquals("/api/customers/${customer().id}", server.takeRequest().url.encodedPath)
        assertEquals(ApiResult.Failure(ApiError.Http(404)), repository().customer("gone"))
    }

    @Test
    fun `names a customer as the list sorts it and as it is said`() {
        val customer = customer().copy(firstName = "Élise", lastName = "Martin")

        assertEquals("MARTIN Élise", customer.sortName)
        assertEquals("Élise Martin", customer.fullName)
        assertEquals("PERRIN", customer().copy(firstName = null, lastName = "Perrin").sortName)
        assertEquals("Perrin", customer().copy(firstName = null, lastName = "Perrin").fullName)
    }

    @Test
    fun `adds a customer and gives it as the back end saved it`() = runTest {
        server.enqueue(
            json(
                """
                {"id":"n","lastName":"Durand","phone":"06 12 34 56 78","address":"12 Rue des Lilas 74000 Annecy",
                 "inserts":["wood"],"fluePipe":true,"heatingSystems":["insert"],
                 "createdAt":"2026-12-12T09:00:00Z","updatedAt":"2026-12-12T09:00:00Z"}
                """,
                code = 201,
            ),
        )
        val form =
            CustomerFormValues(
                lastName = " Durand ",
                phone = "06 12 34 56 78",
                address = "12 Rue des Lilas 74000 Annecy",
                inserts = listOf(InsertType.WOOD),
                fluePipe = true,
                heatingSystems = listOf(HeatingSystemType.INSERT),
            )

        val result = repository().create(form)

        assertEquals("n", (result as ApiResult.Success).value.id)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/customers", request.url.encodedPath)
        val body = request.body?.utf8().orEmpty()
        listOf(
            "\"lastName\":\"Durand\"",
            "\"inserts\":[\"wood\"]",
            "\"heatingSystems\":[\"insert\"]",
            "\"fluePipe\":true",
        ).forEach { assertTrue(body, body.contains(it)) }
        assertFalse(body, body.contains("firstName"))
    }

    @Test
    fun `changes a customer and gives it as the back end saved it`() = runTest {
        server.enqueue(
            json(
                """
                {"id":"c","lastName":"Durand","phone":"06 12 34 56 79","address":"12 Rue des Lilas 74000 Annecy",
                 "inserts":["wood"],"fluePipe":false,"heatingSystems":["insert"],
                 "createdAt":"2026-12-12T09:00:00Z","updatedAt":"2026-12-12T10:00:00Z"}
                """,
            ),
        )
        val form = customer().toFormValues().copy(phone = "06 12 34 56 79")

        val result = repository().update("c", form)

        assertEquals("06 12 34 56 79", (result as ApiResult.Success).value.phone)
        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/api/customers/c", request.url.encodedPath)
        val body = request.body?.utf8().orEmpty()
        assertTrue(body, body.contains("\"phone\":\"06 12 34 56 79\""))
        assertTrue(body, body.contains("\"firstName\":\"Camille\""))
    }

    @Test
    fun `reports a customer the back end refuses`() = runTest {
        server.enqueue(json("", code = 400))

        assertEquals(ApiResult.Failure(ApiError.Http(400)), repository().create(CustomerFormValues()))
    }
}
