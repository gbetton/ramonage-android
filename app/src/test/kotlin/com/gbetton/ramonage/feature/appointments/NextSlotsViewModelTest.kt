package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class NextSlotsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<AppointmentsRepository>()
    private val travels = mockk<TravelsRepository>()
    private val freeDays = mockk<FreeDaysRepository>()
    private val monday = LocalDate.of(2026, 12, 14)
    private val favre = appointment("10:30", "11:30", "Favre", "Lucien", "Sevrier")
    private val far = Road(50_000, 3_000)

    /** December full; from January on, the days given. */
    private fun agenda(days: Map<LocalDate, List<Appointment>>) {
        val december =
            generateSequence(monday) { it.plusDays(1) }
                .takeWhile { it.monthValue == 12 }
                .associateWith { listOf(appointment("08:00", "17:30", "Plein")) }
        repository.gives(freeDays, PeriodSchedule(workingHours, december + days, emptyMap()))
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { repository.travel() } returns ApiResult.Success(Travel.DISTANCE)
        coEvery { repository.serviceDurations() } returns ApiResult.Success(serviceDurations)
        coEvery { travels.roadsToNext(any()) } returns ApiResult.Success(emptyMap())
        coEvery { repository.roads(any(), any()) } answers
            { ApiResult.Success(secondArg<List<String>>().associateWith { far }) }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = AppointmentFormViewModel(repository, travels, freeDays) { monday }

    @Test
    fun `loads the 3 months to come, and suggests the earliest slot, the near one once a customer is chosen`() =
        runTest(dispatcher) {
            val january = LocalDate.of(2027, 1, 4)
            agenda(
                mapOf(
                    LocalDate.of(2027, 1, 1) to listOf(appointment("08:00", "17:30", "Plein")),
                    january to listOf(favre),
                ),
            )
            coEvery { repository.roads(any(), any()) } returns
                ApiResult.Success(mapOf(favre.customer.id to Road(4_000, 300)))
            val viewModel = viewModel()
            viewModel.open(monday)
            advanceUntilIdle()

            (0L..3L).forEach { months ->
                val month = FreeMonth(YearMonth.of(2026, 12).plusMonths(months))
                coVerify(exactly = 1) { freeDays.freeDays(month, null) }
            }
            // The agenda is only read for the month shown.
            coVerify(exactly = 1) { repository.period(any(), any()) }
            val slots = viewModel.nextSlots.value!!
            assertEquals(Suggestion.Slot(SuggestedSlot(LocalDate.of(2027, 1, 2), minutesOf("08:00"))), slots.earliest)
            assertEquals(Suggestion.NoCustomer, slots.near)
            assertEquals(LocalDate.of(2027, 3, 13), slots.lastDay)
            viewModel.change(viewModel.uiState.value.values!!.copy(customer = appointment("08:00", "09:00").customer))
            advanceUntilIdle()

            // Saturday 2 is all free, so near: the whole half-day is free for the visit.
            assertEquals(
                Suggestion.Slot(SuggestedSlot(LocalDate.of(2027, 1, 2), minutesOf("08:00"))),
                viewModel.nextSlots.value?.near,
            )
        }

    @Test
    fun `asks the roads of the near slot 10 at a time, in the order of the slots, until one is near`() =
        runTest(dispatcher) {
            // From Saturday 2 January, a customer each working day, beside the only free time, in the morning.
            val days =
                generateSequence(LocalDate.of(2027, 1, 2)) { it.plusDays(1) }
                    .filter { it.dayOfWeek != DayOfWeek.SUNDAY }
                    .take(12)
                    .toList()
            val customers = days.indices.map { "C$it" }
            agenda(days.mapIndexed { index, date -> date to listOf(appointment("09:00", "17:30", "C$index")) }.toMap())
            val viewModel = viewModel()
            viewModel.open(monday, customer = favre.customer)
            advanceUntilIdle()

            coVerifyOrder {
                repository.roads(favre.customer.id, customers.take(10).map { "customer-$it" })
                repository.roads(favre.customer.id, customers.drop(10).map { "customer-$it" })
            }
            val afterThem = generateSequence(days.last().plusDays(1)) { it.plusDays(1) }.first {
                it.dayOfWeek !=
                    DayOfWeek.SUNDAY
            }
            assertEquals(
                Suggestion.Slot(SuggestedSlot(afterThem, minutesOf("08:00"))),
                viewModel.nextSlots.value?.near,
            )
        }

    @Test
    fun `asks the slots again for another duration only`() = runTest(dispatcher) {
        agenda(mapOf(LocalDate.of(2027, 1, 2) to listOf(appointment("08:30", "17:30", "Plein"))))
        val viewModel = viewModel()
        viewModel.open(monday)
        advanceUntilIdle()
        assertEquals(LocalDate.of(2027, 1, 2), viewModel.earliest()?.date)

        viewModel.changeSearch(minutes = 60)
        assertEquals(Suggestion.Searching, viewModel.uiState.value.searchInputs?.result()?.slots?.earliest)
        advanceUntilIdle()
        assertEquals(LocalDate.of(2027, 1, 4), viewModel.earliest()?.date)

        viewModel.changeSearch(minutes = SLOT_MINUTES)
        advanceUntilIdle()
        assertEquals(LocalDate.of(2027, 1, 2), viewModel.earliest()?.date)
        coVerify(exactly = 8) { freeDays.freeDays(any(), any()) }
    }

    private fun AppointmentFormViewModel.earliest() = (nextSlots.value?.earliest as? Suggestion.Slot)?.slot

    @Test
    fun `tells that the slots could not be loaded, and asks them again with another month`() = runTest(dispatcher) {
        agenda(emptyMap())
        coEvery { freeDays.freeDays(any(), any()) } returns ApiResult.Failure(ApiError.Network)
        val viewModel = viewModel()
        viewModel.open(monday)
        advanceUntilIdle()
        assertEquals(ApiError.Network, viewModel.uiState.value.monthError)
        assertNull(viewModel.uiState.value.day(monday))
        assertEquals(Suggestion.Searching, viewModel.nextSlots.value?.earliest)

        agenda(emptyMap())
        viewModel.showMonth(YearMonth.of(2027, 1))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.monthError)
        assertEquals(LocalDate.of(2027, 1, 2), viewModel.earliest()?.date)
    }

    @Test
    fun `leaves out the slot of the appointment changed`() = runTest(dispatcher) {
        repository.gives(freeDays, PeriodSchedule(workingHours, mapOf(monday to listOf(favre)), emptyMap()))
        val viewModel = viewModel()
        viewModel.open(monday, favre)
        advanceUntilIdle()

        coVerify(exactly = 4) { freeDays.freeDays(any(), favre.id) }
        assertEquals(
            DayState(PeriodState.FREE, PeriodState.FREE),
            viewModel.uiState.value.freeDay(monday)?.availability,
        )
    }

    @Test
    fun `fills in the day and the start of a suggested slot, and shows its month`() = runTest(dispatcher) {
        agenda(emptyMap())
        val viewModel = viewModel()
        viewModel.open(monday, customer = favre.customer)
        advanceUntilIdle()
        val slot = (viewModel.nextSlots.value!!.earliest as Suggestion.Slot).slot

        viewModel.change(viewModel.uiState.value.values!!.copy(date = slot.date))
        viewModel.chooseStart(slot.start)

        val state = viewModel.uiState.value
        // Not Friday 1st, a public holiday, which the back end does not suggest.
        assertEquals(LocalDate.of(2027, 1, 2), state.values?.date)
        assertEquals(minutesOf("08:00"), state.values?.start)
        assertEquals(minutesOf("09:00"), state.values?.end)
        assertEquals(YearMonth.of(2027, 1), state.month)
    }
}
