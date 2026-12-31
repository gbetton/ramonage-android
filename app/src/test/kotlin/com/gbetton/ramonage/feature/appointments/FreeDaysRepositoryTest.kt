package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.FreeSlotsApi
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
import java.time.LocalDate
import java.time.YearMonth

/** The repository with the real HTTP client, against a fake back end. */
class FreeDaysRepositoryTest {
    private val server = MockWebServer()
    private val december = YearMonth.of(2026, 12)

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun TestScope.repository() = FreeDaysRepository(
        ApiClient.create(server.url("/").toString()).create(FreeSlotsApi::class.java),
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun answer(body: String, code: Int = 200) = server.enqueue(
        MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build(),
    )

    @Test
    fun `gives the free slots of a month, as long as asked, without the appointment changed`() = runTest {
        answer(FREE_SLOTS)

        val days = repository().freeDays(FreeMonth(december, minutes = 90), exceptId = "a")

        assertEquals(
            "/api/free-slots?from=2026-12-01&to=2027-01-01&durationMinutes=90&except=a",
            server.takeRequest().target,
        )
        val absent = Absence(8 * 60 + 30, 9 * 60, "Formation")
        val morning =
            listOf(FreeStart(8 * 60, listOf("c2"), true), FreeStart(8 * 60 + 30, listOf("c2"), false, absent))
        val monday = FreeDay(FreePeriod(PeriodState.BUSY, morning), FreePeriod(PeriodState.FULL, emptyList()))
        assertEquals(ApiResult.Success(mapOf(LocalDate.of(2026, 12, 14) to monday)), days)
    }

    @Test
    fun `asks for half an hour, and tells a failure`() = runTest {
        answer("{}", 500)

        val days = repository().freeDays(FreeMonth(december), exceptId = null)

        assertEquals(ApiResult.Failure(ApiError.Http(500)), days)
        assertEquals("/api/free-slots?from=2026-12-01&to=2027-01-01&durationMinutes=30", server.takeRequest().target)
    }

    private companion object {
        const val FREE_SLOTS =
            """[{"date":"2026-12-14","morning":{"availability":"busy","slots":[
               {"time":"08:00","besideCustomerIds":["c2"],"suggested":true},
               {"time":"08:30","besideCustomerIds":["c2"],"suggested":false,"absence":{"text":"Formation"}}]},
               "afternoon":{"availability":"full","slots":[]}}]"""
    }
}
