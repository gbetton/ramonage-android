package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.model.ServiceKind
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

// setMain and resetMain are still experimental in kotlinx-coroutines-test; they are the documented way to test
// code that runs on viewModelScope.
@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentFormViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<AppointmentsRepository>()
    private val travels = mockk<TravelsRepository>()
    private val monday = LocalDate.of(2026, 12, 14)
    private val changed = appointment("09:00", "10:00").copy(notes = "Portail")
    private val favre = appointment("10:30", "11:30", "Favre", "Lucien", "Sevrier")
    private val december =
        PeriodSchedule(workingHours, mapOf(monday to listOf(changed, favre)), emptyMap())

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { repository.travel() } returns ApiResult.Success(Travel.DISTANCE)
        coEvery { repository.serviceDurations() } returns ApiResult.Success(serviceDurations)
        coEvery { travels.roadsToNext(any()) } returns ApiResult.Success(emptyMap())
        coEvery { repository.period(any(), any()) } returns ApiResult.Success(december)
        coEvery { repository.roads(any(), any()) } returns
            ApiResult.Success(mapOf(favre.customer.id to Road(4_000, 300)))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun opened(): AppointmentFormViewModel {
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday, changed)
        return viewModel
    }

    @Test
    fun `opens with the appointment, then loads its month, the settings and the roads to the others`() =
        runTest(dispatcher) {
            val viewModel = opened()
            assertEquals(formValues(changed, monday), viewModel.uiState.value.values)
            assertNull(viewModel.uiState.value.isNear)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(YearMonth.of(2026, 12), state.month)
            assertEquals(listOf(favre), state.day(monday)?.appointments)
            assertEquals(Road(4_000, 300), state.roads[favre.customer.id])
            assertTrue(state.isNear!!(favre.customer.id))
            assertFalse(state.changed)
            coVerify { repository.period(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1)) }
            coVerify(exactly = 1) { repository.roads(changed.customer.id, listOf(favre.customer.id)) }
        }

    @Test
    fun `asks the roads of the day chosen before those of the calendar`() = runTest(dispatcher) {
        val martin = appointment("14:00", "15:00", "Martin", "Élise", "Talloires-Montmin")
        coEvery { repository.period(any(), any()) } returns
            ApiResult.Success(
                december.copy(
                    appointments =
                    december.appointments + (monday.plusDays(1) to listOf(martin)),
                ),
            )

        opened()
        advanceUntilIdle()

        coVerifyOrder {
            repository.roads(changed.customer.id, listOf(favre.customer.id))
            repository.roads(changed.customer.id, listOf(martin.customer.id))
        }
    }

    @Test
    fun `asks again the roads that could not be measured`() = runTest(dispatcher) {
        coEvery { repository.roads(any(), any()) } returns ApiResult.Failure(ApiError.Network)
        val viewModel = opened()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.roads[favre.customer.id])
        coEvery { repository.roads(any(), any()) } returns
            ApiResult.Success(mapOf(favre.customer.id to Road(4_000, 300)))

        viewModel.change(viewModel.uiState.value.values!!.copy(date = monday.plusDays(1)))
        advanceUntilIdle()

        assertEquals(Road(4_000, 300), viewModel.uiState.value.roads[favre.customer.id])
        assertFalse(viewModel.uiState.value.roadsLoading)
    }

    @Test
    fun `gives the roads to the next appointment, but not to the one changed`() = runTest(dispatcher) {
        val martin = appointment("08:00", "09:00", "Martin", "Élise")
        val roux = appointment("14:00", "15:00", "Roux", "Nadia")
        coEvery { repository.period(any(), any()) } returns
            ApiResult.Success(december.copy(appointments = mapOf(monday to listOf(martin, changed, favre, roux))))
        val road = Road(6_400, 540)
        coEvery { travels.roadsToNext(monday) } returns
            ApiResult.Success(listOf(martin, changed, favre).associate { it.id to road })
        val viewModel = opened()
        assertNull(viewModel.uiState.value.roadToNext(favre.id))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(road, state.roadToNext(favre.id))
        assertNull(state.roadToNext(martin.id))
        assertNull(state.roadToNext(roux.id))
    }

    @Test
    fun `asks the roads to the next appointment once for each day chosen, and again after a failure`() =
        runTest(dispatcher) {
            val tuesday = monday.plusDays(1)
            coEvery { travels.roadsToNext(tuesday) } returns ApiResult.Failure(ApiError.Http(401))
            val viewModel = opened()
            advanceUntilIdle()

            listOf(tuesday, monday, tuesday).forEach {
                viewModel.change(viewModel.uiState.value.values!!.copy(date = it))
                advanceUntilIdle()
            }

            assertTrue(viewModel.uiState.value.sessionExpired)
            assertEquals(setOf(monday), viewModel.uiState.value.roadsToNext.keys)
            coVerify(exactly = 1) { travels.roadsToNext(monday) }
            coVerify(exactly = 2) { travels.roadsToNext(tuesday) }
        }

    @Test
    fun `moves the end with the start until it is chosen, and keeps the notes short`() = runTest(dispatcher) {
        val viewModel = opened()
        advanceUntilIdle()

        viewModel.chooseStart(minutesOf("14:00"))
        assertEquals(minutesOf("15:00"), viewModel.uiState.value.values?.end)
        viewModel.change(viewModel.uiState.value.values!!.copy(end = minutesOf("16:00")))
        viewModel.chooseStart(minutesOf("14:30"))
        assertEquals(minutesOf("16:00"), viewModel.uiState.value.values?.end)
        viewModel.change(viewModel.uiState.value.values!!.copy(notes = "x".repeat(MAX_NOTES_LENGTH + 5)))

        assertEquals(MAX_NOTES_LENGTH, viewModel.uiState.value.values?.notes?.length)
        assertTrue(viewModel.uiState.value.changed)
    }

    @Test
    fun `loads another month when shown, and the month of a day chosen`() = runTest(dispatcher) {
        val viewModel = opened()
        advanceUntilIdle()

        viewModel.showMonth(YearMonth.of(2027, 1))
        viewModel.change(viewModel.uiState.value.values!!.copy(date = LocalDate.of(2027, 2, 3)))
        advanceUntilIdle()

        coVerify { repository.period(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1)) }
        coVerify { repository.period(LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 1)) }
        assertEquals(LocalDate.of(2027, 2, 3), viewModel.uiState.value.values?.date)
    }

    @Test
    fun `saves the appointment, or tells a slot already taken`() = runTest(dispatcher) {
        val viewModel = opened()
        advanceUntilIdle()
        coEvery { repository.update(any(), any()) } returns ApiResult.Failure(ApiError.Http(409))

        viewModel.save()
        advanceUntilIdle()
        assertEquals(SaveError.CONFLICT, viewModel.uiState.value.saveError)
        coEvery { repository.update(any(), any()) } returns ApiResult.Failure(ApiError.Network)
        viewModel.save()
        advanceUntilIdle()
        assertEquals(SaveError.OTHER, viewModel.uiState.value.saveError)
        coEvery { repository.update(changed.id, formValues(changed, monday)) } returns
            ApiResult.Success(Unit)
        viewModel.save()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.done)
        assertFalse(viewModel.uiState.value.deleted)
    }

    @Test
    fun `sends no form whose end is not after its start`() = runTest(dispatcher) {
        val viewModel = opened()
        advanceUntilIdle()

        viewModel.change(viewModel.uiState.value.values!!.copy(end = minutesOf("09:00")))
        viewModel.save()
        advanceUntilIdle()

        assertEquals(EndError.NOT_AFTER_START, viewModel.uiState.value.endError)
        coVerify(exactly = 0) { repository.update(any(), any()) }
    }

    @Test
    fun `opens a new appointment on a day, without proximity until a customer is chosen`() = runTest(dispatcher) {
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isNew)
        assertFalse(state.customerFixed)
        assertEquals(newFormValues(monday, null), state.values)
        assertEquals(listOf(changed, favre), state.day(monday)?.appointments)
        assertNull(state.isNear)
        assertFalse(state.changed)
        coVerify(exactly = 0) { repository.roads(any(), any()) }
    }

    @Test
    fun `opens a new appointment over a free half hour, whose end follows another start`() = runTest(dispatcher) {
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday, slot = DaySegment.Free(minutesOf("10:00"), minutesOf("10:30")))
        advanceUntilIdle()

        val values = viewModel.uiState.value.values!!
        assertEquals(monday, values.date)
        assertEquals(minutesOf("10:00") to minutesOf("10:30"), values.start to values.end)
        assertNull(values.customer)
        assertFalse(viewModel.uiState.value.changed)
        viewModel.save()
        advanceUntilIdle()
        coVerify(exactly = 0) { repository.create(any()) }

        viewModel.chooseStart(minutesOf("14:00"))
        assertEquals(minutesOf("15:00"), viewModel.uiState.value.values?.end)
    }

    @Test
    fun `tells when the free half hour was taken meanwhile, and keeps the form`() = runTest(dispatcher) {
        coEvery { repository.create(any()) } returns ApiResult.Failure(ApiError.Http(409))
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday, slot = DaySegment.Free(minutesOf("10:00"), minutesOf("10:30")))
        viewModel.change(viewModel.uiState.value.values!!.copy(customer = favre.customer))
        viewModel.save()
        advanceUntilIdle()

        assertEquals(SaveError.CONFLICT, viewModel.uiState.value.saveError)
        assertFalse(viewModel.uiState.value.done)
    }

    @Test
    fun `asks the roads from the customer chosen, and forgets those of the one before`() = runTest(dispatcher) {
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday)
        advanceUntilIdle()

        viewModel.searchCustomer("fav")
        assertTrue(viewModel.uiState.value.changed)
        viewModel.change(viewModel.uiState.value.values!!.copy(customer = favre.customer))
        advanceUntilIdle()
        coVerify { repository.roads(favre.customer.id, listOf(changed.customer.id)) }
        assertTrue(viewModel.uiState.value.isNear != null)
        viewModel.searchCustomer("")

        val state = viewModel.uiState.value
        assertNull(state.values?.customer)
        assertEquals(emptyMap<String, Road>(), state.roads)
        assertNull(state.isNear)
        assertFalse(state.changed)
    }

    @Test
    fun `opens a new appointment for a customer, who cannot be changed`() = runTest(dispatcher) {
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday, customer = favre.customer)
        advanceUntilIdle()

        viewModel.searchCustomer("dur")

        val state = viewModel.uiState.value
        assertTrue(state.customerFixed)
        assertEquals(favre.customer, state.values?.customer)
        assertEquals("", state.customerSearch)
        coVerify { repository.roads(favre.customer.id, listOf(changed.customer.id)) }
    }

    @Test
    fun `adds a new appointment once its customer and times are chosen`() = runTest(dispatcher) {
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday)
        advanceUntilIdle()
        coEvery { repository.create(any()) } returns ApiResult.Success(Unit)

        viewModel.save()
        assertTrue(viewModel.uiState.value.customerMissing)
        assertTrue(viewModel.uiState.value.startMissing)
        assertEquals(EndError.MISSING, viewModel.uiState.value.endError)
        coVerify(exactly = 0) { repository.create(any()) }
        viewModel.change(viewModel.uiState.value.values!!.copy(customer = favre.customer))
        viewModel.chooseStart(minutesOf("14:00"))
        viewModel.save()
        advanceUntilIdle()

        val values =
            newFormValues(monday, favre.customer).copy(start = minutesOf("14:00"), end = minutesOf("15:00"))
        coVerify { repository.create(values) }
        assertTrue(viewModel.uiState.value.done)
    }

    /** Chooses [services] in the form, and gives its end then. */
    private fun AppointmentFormViewModel.endFor(vararg services: ServiceKind): Int? {
        change(uiState.value.values!!.copy(services = services.toList()))
        return uiState.value.values?.end
    }

    @Test
    fun `moves the end with the time that the services take, until it is chosen`() = runTest(dispatcher) {
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday)
        advanceUntilIdle()
        assertNull(viewModel.endFor(ServiceKind.ROOF_CLEANING))

        viewModel.chooseStart(minutesOf("14:00"))
        assertEquals(minutesOf("16:00"), viewModel.uiState.value.values?.end)
        assertEquals(minutesOf("17:00"), viewModel.endFor(ServiceKind.CHIMNEY_SWEEPING, ServiceKind.ROOF_CLEANING))
        assertEquals(minutesOf("17:00"), viewModel.endFor())
        assertEquals(minutesOf("15:00"), viewModel.endFor(ServiceKind.CHIMNEY_SWEEPING))

        viewModel.change(viewModel.uiState.value.values!!.copy(end = minutesOf("14:30")))
        assertEquals(minutesOf("14:30"), viewModel.endFor(ServiceKind.ROOF_CLEANING))
    }

    @Test
    fun `proposes an hour when the time of the services cannot be read`() = runTest(dispatcher) {
        coEvery { repository.serviceDurations() } returns ApiResult.Failure(ApiError.Network)
        val viewModel = AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
        viewModel.open(monday)
        advanceUntilIdle()

        viewModel.chooseStart(minutesOf("14:00"))

        assertEquals(minutesOf("15:00"), viewModel.endFor(ServiceKind.ROOF_CLEANING))
        assertFalse(viewModel.uiState.value.sessionExpired)
    }

    @Test
    fun `deletes the appointment once confirmed, and tells a failure`() = runTest(dispatcher) {
        val viewModel = opened()
        advanceUntilIdle()
        coEvery { repository.delete(changed.id) } returns ApiResult.Failure(ApiError.Network)

        viewModel.confirmDelete(true)
        viewModel.delete()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.deleteFailed)
        coEvery { repository.delete(changed.id) } returns ApiResult.Success(Unit)
        viewModel.delete()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.deleted)
        assertTrue(viewModel.uiState.value.done)
        assertFalse(viewModel.uiState.value.confirmingDelete)
    }

    @Test
    fun `tells when the session expired, and forgets the form once closed`() = runTest(dispatcher) {
        coEvery { repository.period(any(), any()) } returns ApiResult.Failure(ApiError.Http(401))
        val viewModel = opened()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.sessionExpired)
        viewModel.close()
        assertEquals(AppointmentFormUiState(), viewModel.uiState.value)
    }
}
