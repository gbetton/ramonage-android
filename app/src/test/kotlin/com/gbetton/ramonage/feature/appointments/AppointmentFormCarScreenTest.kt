package com.gbetton.ramonage.feature.appointments

import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.CarColor
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.car.app.testing.TestScreenManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.car.CAR_EMBER
import com.gbetton.ramonage.core.car.CAR_FREE
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import com.gbetton.ramonage.feature.customers.customer
import com.gbetton.ramonage.testing.MainDispatcherRule
import com.gbetton.ramonage.testing.tap
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

// advanceUntilIdle is still experimental in kotlinx-coroutines-test; it is the documented way to run what the screen
// waits for.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class AppointmentFormCarScreenTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val screens = carContext.getCarService(TestScreenManager::class.java)
    private val repository = mockk<AppointmentsRepository>()
    private val travels = mockk<TravelsRepository>()

    /** Monday 14 December 2026, at 07:00. */
    private val monday = LocalDate.of(2026, 12, 14)
    private val changed = appointment("09:00", "10:00").copy(notes = "Portail")
    private val favre = appointment("10:30", "11:30", "Favre", "Lucien", "Sevrier")
    private val pickers = mutableListOf<(Customer) -> Unit>()

    @Before
    fun setUp() {
        coEvery { repository.travel() } returns ApiResult.Success(Travel.DISTANCE)
        coEvery { repository.serviceDurations() } returns ApiResult.Success(serviceDurations)
        coEvery { travels.roadsToNext(any()) } returns ApiResult.Success(emptyMap())
        coEvery { repository.period(any(), any()) } returns
            ApiResult.Success(PeriodSchedule(workingHours, mapOf(monday to listOf(changed, favre)), emptyMap()))
        coEvery { repository.roads(any(), any()) } returns ApiResult.Success(emptyMap())
        coEvery { repository.create(any()) } returns ApiResult.Success(Unit)
        coEvery { repository.update(any(), any()) } returns ApiResult.Success(Unit)
        coEvery { repository.delete(any()) } returns ApiResult.Success(Unit)
        allowLines(20)
    }

    private fun allowLines(count: Int) = carContext.overrideCarService(
        ConstraintManager::class.java,
        mockk<ConstraintManager> { every { getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST) } returns count },
    )

    /** Opens the form over another screen, as the car does: the car never closes the last one. */
    private fun open(opening: CarFormOpening): AppointmentFormCarScreen {
        screens.push(mockk<Screen>(relaxed = true))
        val form =
            AppointmentFormCarScreen(carContext, opening, onPickCustomer = pickers::add, today = { monday }) {
                AppointmentFormViewModel(repository, travels) { monday.atTime(7, 0) }
            }
        screens.push(form)
        ScreenController(form).moveToState(Lifecycle.State.RESUMED)
        started.add(form)
        return form
    }

    private fun new(start: Int? = minutesOf("10:00")) = open(CarFormOpening.New(monday, start = start))

    private fun change(appointment: Appointment = changed) =
        open(CarFormOpening.Change(DatedAppointment(monday, appointment)))

    private val Template.list get() = this as ListTemplate
    private val Template.rows get() = list.singleList!!.items.map { it as Row }

    /** Each line, its title and its texts: "Horaire | 10:00 – 10:30". */
    private val Template.lines get() = rows.map { row -> (listOf(row.title) + row.texts).joinToString(" | ") }

    /** The lines but the suggestions. */
    private val Template.fields get() = lines.filterNot { it.startsWith("Prochains créneaux") }

    /** The buttons of the suggestions: the earliest slot, then the near one. */
    private val Template.suggestions get() = row("Prochains créneaux").actions

    /** The buttons at the top: save, then delete. */
    private val Template.buttons get() = list.header!!.endHeaderActions

    private fun Template.row(title: String) = rows.first { it.title.toString() == title }

    private val started = mutableSetOf<Screen>()

    /** The screen shown last, opened by the one under it, started as the car does. */
    private val top: Screen
        get() = screens.top.also { if (started.add(it)) ScreenController(it).moveToState(Lifecycle.State.RESUMED) }

    @Test
    fun `opens a new appointment at the free time tapped, to save once a customer is chosen`() = runTest(dispatcher) {
        val form = new()
        advanceUntilIdle()

        val summary = form.onGetTemplate()
        assertEquals("Nouveau rendez-vous", summary.list.header!!.title.toString())
        assertEquals(
            listOf(
                "Client | À choisir",
                "Durée | 30 min",
                "Prochains créneaux | Lun. 14 déc. · 08:00 | Choisissez d'abord un client",
                "Jour | Lundi 14 décembre",
                "Horaire | 10:00 – 10:30",
            ),
            summary.lines,
        )
        val save = summary.buttons.single()
        assertFalse(save.isEnabled)

        summary.row("Client").tap()
        pickers.single()(customer())
        advanceUntilIdle()
        val picked = form.onGetTemplate()
        assertEquals("Client | DURAND Camille", picked.lines.first())
        assertTrue(picked.buttons.single().isEnabled)

        picked.buttons.single().tap()
        advanceUntilIdle()
        coVerify {
            repository.create(
                AppointmentFormValues(
                    customer().toAppointmentCustomer(),
                    listOf(ServiceKind.CHIMNEY_SWEEPING),
                    monday,
                    minutesOf("10:00"),
                    minutesOf("10:30"),
                    "",
                ),
            )
        }
        assertTrue(form in screens.screensRemoved)
    }

    @Test
    fun `keeps the customer of a new appointment added from its details`() = runTest(dispatcher) {
        val form = open(CarFormOpening.New(monday, customer = customer().toAppointmentCustomer()))
        advanceUntilIdle()

        val summary = form.onGetTemplate()
        assertEquals(
            listOf("Client | DURAND Camille", "Durée | 1 h", "Jour | Lundi 14 décembre", "Horaire | À choisir"),
            summary.fields,
        )
        assertTrue(summary.row("Client").onClickDelegate == null)
        assertFalse(summary.buttons.single().isEnabled)
    }

    @Test
    fun `chooses the start in the whole day`() = runTest(dispatcher) {
        val form = new(start = null)
        advanceUntilIdle()

        form.onGetTemplate().row("Horaire").tap()
        val starts = top.onGetTemplate()
        assertEquals("Horaire · Lun. 14 déc.", starts.list.header!!.title.toString())
        assertEquals(
            listOf(
                "08:00 · Libre",
                "08:30 · Libre",
                "09:00 · DURAND Camille | Annecy",
                "10:00 · Libre",
                "10:30 · FAVRE Lucien | Sevrier",
                "11:30 · Libre",
                "12:00 · Pause | 1 h 30",
                "13:30 · Libre",
            ),
            starts.lines.take(8),
        )
        // Only the free times can be chosen.
        assertTrue(starts.row("10:30 · FAVRE Lucien").onClickDelegate == null)

        starts.row("10:00 · Libre").tap()
        assertEquals("Horaire | 10:00 – 10:30", form.onGetTemplate().fields.last())
        assertEquals("Durée | 30 min", form.onGetTemplate().fields[1])
        assertTrue(starts !== top.onGetTemplate())
    }

    @Test
    fun `shows the roads to the customer chosen, near or far`() = runTest(dispatcher) {
        coEvery { repository.roads(any(), any()) } returns
            ApiResult.Success(mapOf(changed.customer.id to Road(4200, 480), favre.customer.id to Road(14_000, 1200)))
        val form = open(CarFormOpening.New(monday, minutesOf("10:00"), customer().toAppointmentCustomer()))
        advanceUntilIdle()

        assertEquals("Horaire | 10:00 – 10:30 | Avant : 4,2 km · Après : 14 km", form.onGetTemplate().fields.last())

        form.onGetTemplate().row("Horaire").tap()
        val lines = top.onGetTemplate().lines
        assertTrue("09:00 · DURAND Camille | 4,2 km du client choisi" in lines)
        assertTrue("10:30 · FAVRE Lucien | 14 km du client choisi" in lines)
    }

    @Test
    fun `sets the day and the start of a suggestion`() = runTest(dispatcher) {
        val form = new(start = null)
        advanceUntilIdle()

        form.onGetTemplate().suggestions.first().tap()
        assertEquals(
            listOf("Durée | 1 h", "Jour | Lundi 14 décembre", "Horaire | 08:00 – 09:00"),
            form.onGetTemplate().fields.drop(1),
        )
    }

    @Test
    fun `colors the button of each suggestion as its slot, and turns it off until the slot is known`() =
        runTest(dispatcher) {
            val form = new(start = null)
            advanceUntilIdle()

            val (earliest, near) = form.onGetTemplate().suggestions
            assertEquals(listOf("Le plus tôt", "À moins de 10 km"), listOf(earliest, near).map { it.title.toString() })
            assertTrue(earliest.isEnabled)
            assertEquals(CAR_EMBER, earliest.backgroundColor)
            assertFalse(near.isEnabled)
            assertEquals(CarColor.DEFAULT, near.backgroundColor)

            coEvery { repository.roads(any(), any()) } returns
                ApiResult.Success(
                    mapOf(changed.customer.id to Road(22_000, 1800), favre.customer.id to Road(4200, 480)),
                )
            form.onGetTemplate().row("Client").tap()
            pickers.single()(customer())
            advanceUntilIdle()

            val chosen = form.onGetTemplate()
            val slot = chosen.row("Prochains créneaux").texts.last().toString()
            assertEquals("Lun. 14 déc. · 13:30 · à moins de 10 km", slot)
            assertTrue(chosen.suggestions.last().isEnabled)
            assertEquals(CAR_FREE, chosen.suggestions.last().backgroundColor)
            chosen.suggestions.last().tap()
            assertEquals("Horaire | 13:30 – 14:30", form.onGetTemplate().fields.last())
        }

    @Test
    fun `suggests slots free for the duration chosen`() = runTest(dispatcher) {
        val form = new(start = null)
        advanceUntilIdle()

        form.onGetTemplate().row("Durée").tap()
        top.onGetTemplate().row("1 h 30").tap()
        advanceUntilIdle()
        assertEquals("Lun. 14 déc. · 13:30", form.onGetTemplate().row("Prochains créneaux").texts.first().toString())
    }

    @Test
    fun `chooses a start during an absence, as on the phone`() = runTest(dispatcher) {
        val away = Absence(minutesOf("13:30"), minutesOf("17:30"), "Formation")
        coEvery { repository.period(any(), any()) } returns
            ApiResult.Success(PeriodSchedule(workingHours, emptyMap(), mapOf(monday to listOf(away))))
        val form = new(start = null)
        advanceUntilIdle()

        form.onGetTemplate().row("Horaire").tap()
        val starts = top.onGetTemplate()
        assertEquals("13:30 · Absent | Formation", starts.lines.first { it.startsWith("13:30") })
        starts.row("13:30 · Absent").tap()
        assertEquals("Horaire | 13:30 – 14:30", form.onGetTemplate().fields.last())
    }

    @Test
    fun `chooses a duration within the free time of the start, and keeps it for another start`() = runTest(dispatcher) {
        val form = open(CarFormOpening.New(monday, start = minutesOf("13:30")))
        advanceUntilIdle()

        form.onGetTemplate().row("Durée").tap()
        val durations = top.onGetTemplate()
        assertEquals("Durée", durations.list.header!!.title.toString())
        assertEquals(
            listOf("30 min", "1 h", "1 h 30"),
            durations.lines.take(3),
        )
        assertEquals("4 h", durations.lines.last())

        durations.row("1 h 30").tap()
        assertEquals("Durée | 1 h 30", form.onGetTemplate().fields[1])
        assertEquals("Horaire | 13:30 – 15:00", form.onGetTemplate().fields.last())

        form.onGetTemplate().row("Horaire").tap()
        top.onGetTemplate().row("15:00 · Libre").tap()
        assertEquals("Durée | 1 h 30", form.onGetTemplate().fields[1])
        assertEquals("Horaire | 15:00 – 16:30", form.onGetTemplate().fields.last())

        // Until the end of the afternoon only.
        form.onGetTemplate().row("Horaire").tap()
        top.onGetTemplate().row("17:00 · Libre").tap()
        assertEquals("Durée | 30 min", form.onGetTemplate().fields[1])
        assertEquals("Horaire | 17:00 – 17:30", form.onGetTemplate().fields.last())
    }

    @Test
    fun `chooses a duration before the start`() = runTest(dispatcher) {
        val form = new(start = null)
        advanceUntilIdle()

        form.onGetTemplate().row("Durée").tap()
        val durations = top.onGetTemplate()
        assertEquals("Durée", durations.list.header!!.title.toString())
        assertEquals("30 min", durations.lines.first())
        durations.row("2 h").tap()
        assertEquals("Durée | 2 h", form.onGetTemplate().fields[1])

        form.onGetTemplate().row("Horaire").tap()
        top.onGetTemplate().row("13:30 · Libre").tap()
        assertEquals("Durée | 2 h", form.onGetTemplate().fields[1])
        assertEquals("Horaire | 13:30 – 15:30", form.onGetTemplate().fields.last())
    }

    @Test
    fun `asks for another start when the duration is too long for it`() = runTest(dispatcher) {
        val form = open(CarFormOpening.New(monday, start = minutesOf("08:00")))
        advanceUntilIdle()

        form.onGetTemplate().row("Durée").tap()
        val durations = top.onGetTemplate()
        val tooLong = "Trop long pour cet horaire, un autre sera à choisir"
        assertEquals(
            listOf("30 min", "1 h", "1 h 30 | $tooLong", "2 h | $tooLong"),
            durations.lines.take(4),
        )

        durations.row("2 h").tap()
        val fields = form.onGetTemplate().fields
        assertEquals(listOf("Durée | 2 h", "Horaire | À choisir"), listOf(fields[1], fields.last()))
    }

    @Test
    fun `tells the days with a near slot from those with far ones only`() = runTest(dispatcher) {
        val tuesday = monday.plusDays(1)
        val far =
            listOf(appointment("08:00", "09:00", "Favre"), appointment("14:00", "15:00", "Favre"))
        coEvery { repository.period(any(), any()) } returns
            ApiResult.Success(PeriodSchedule(workingHours, mapOf(tuesday to far), emptyMap()))
        coEvery { repository.roads(any(), any()) } returns
            ApiResult.Success(mapOf(favre.customer.id to Road(22_000, 1800)))
        val form = open(CarFormOpening.New(monday, customer = customer().toAppointmentCustomer()))
        advanceUntilIdle()

        form.onGetTemplate().row("Jour").tap()
        val days = top
        advanceUntilIdle()
        assertEquals(
            listOf("Lundi 14 décembre | 8 h libres · créneau proche", "Mardi 15 décembre | 6 h libres · tous éloignés"),
            days.onGetTemplate().lines.take(2),
        )
    }

    @Test
    fun `does not call a day far while its roads are not known`() = runTest(dispatcher) {
        coEvery { repository.roads(any(), any()) } coAnswers { awaitCancellation() }
        val form = open(CarFormOpening.New(monday, customer = customer().toAppointmentCustomer()))
        advanceUntilIdle()

        form.onGetTemplate().row("Jour").tap()
        assertEquals("Lundi 14 décembre | 6 h libres", top.onGetTemplate().lines.first())
    }

    @Test
    fun `chooses the day among the next ones but Sundays, with their free time`() = runTest(dispatcher) {
        val form = new()
        advanceUntilIdle()

        form.onGetTemplate().row("Jour").tap()
        val days = top.onGetTemplate()
        assertEquals(
            listOf(
                "Lundi 14 décembre | 6 h libres",
                "Mardi 15 décembre | 8 h libres",
            ),
            days.lines.take(2),
        )
        assertFalse(days.lines.any { it.startsWith("Dimanche") })

        days.row("Mardi 15 décembre").tap()
        assertEquals("Jour | Mardi 15 décembre", form.onGetTemplate().fields[2])
    }

    @Test
    fun `opens the next choices when the car allows fewer lines`() = runTest(dispatcher) {
        allowLines(6)
        val form = new(start = null)
        advanceUntilIdle()

        form.onGetTemplate().row("Horaire").tap()
        val starts = top.onGetTemplate()
        assertEquals(6, starts.rows.size)
        assertEquals("Plus tard, à partir de 11:30", starts.rows.last().title.toString())

        starts.rows.last().tap()
        assertEquals("11:30 · Libre", top.onGetTemplate().lines.first())
    }

    @Test
    fun `tells a slot taken, then opens the starts`() = runTest(dispatcher) {
        coEvery { repository.update(any(), any()) } returns ApiResult.Failure(ApiError.Http(409))
        val form = change()
        advanceUntilIdle()

        form.onGetTemplate().buttons.first().tap()
        advanceUntilIdle()
        val message = form.onGetTemplate() as MessageTemplate
        assertEquals(
            "Ce créneau est déjà pris par un autre rendez-vous. Choisissez un autre horaire.",
            message.message.toString(),
        )

        message.actions.single().tap()
        assertTrue(top is FormChoiceCarScreen)
        assertEquals("Modifier le rendez-vous", form.onGetTemplate().list.header!!.title.toString())
    }

    @Test
    fun `tells a failure to save and tries again`() = runTest(dispatcher) {
        coEvery { repository.update(any(), any()) } returns ApiResult.Failure(ApiError.Network)
        val form = change()
        advanceUntilIdle()

        form.onGetTemplate().buttons.first().tap()
        advanceUntilIdle()
        val message = form.onGetTemplate() as MessageTemplate
        assertEquals("L'enregistrement n'a pas abouti. Réessayez.", message.message.toString())

        coEvery { repository.update(any(), any()) } returns ApiResult.Success(Unit)
        message.actions.single().tap()
        advanceUntilIdle()
        assertTrue(form in screens.screensRemoved)
    }

    @Test
    fun `changes an appointment, its customer staying`() = runTest(dispatcher) {
        val form = change()
        advanceUntilIdle()

        val summary = form.onGetTemplate()
        assertEquals(
            listOf(
                "Client | DURAND Camille",
                "Durée | 1 h",
                "Jour | Lundi 14 décembre",
                "Horaire | 09:00 – 10:00",
            ),
            summary.fields,
        )
        assertTrue(summary.row("Client").onClickDelegate == null)
        // Save, then delete.
        assertEquals(2, summary.buttons.size)

        summary.buttons.first().tap()
        advanceUntilIdle()
        coVerify { repository.update(changed.id, formValues(changed, monday)) }
    }

    @Test
    fun `keeps the services of an appointment whose duration and start change`() = runTest(dispatcher) {
        val roof = changed.copy(services = listOf(ServiceKind.ROOF_CLEANING))
        val form = change(roof)
        advanceUntilIdle()

        form.onGetTemplate().row("Durée").tap()
        top.onGetTemplate().row("1 h 30").tap()
        form.onGetTemplate().row("Horaire").tap()
        top.onGetTemplate().row("14:00 · Libre").tap()
        form.onGetTemplate().buttons.first().tap()
        advanceUntilIdle()

        val saved =
            AppointmentFormValues(
                roof.customer,
                listOf(ServiceKind.ROOF_CLEANING),
                monday,
                minutesOf("14:00"),
                minutesOf("15:30"),
                "Portail",
            )
        coVerify { repository.update(roof.id, saved) }
    }

    @Test
    fun `deletes an appointment once confirmed, and closes with the confirmation`() = runTest(dispatcher) {
        val form = change()
        advanceUntilIdle()

        form.onGetTemplate().buttons.last().tap()
        val confirmation = top
        val question = confirmation.onGetTemplate() as MessageTemplate
        assertEquals("Supprimer ce rendez-vous ?", question.header!!.title.toString())
        assertEquals(
            "Le rendez-vous de DURAND Camille du lundi 14 décembre sera supprimé définitivement.",
            question.message.toString(),
        )
        assertEquals(listOf("Supprimer", "Annuler"), question.actions.map { it.title.toString() })

        question.actions.first().tap()
        advanceUntilIdle()
        coVerify { repository.delete(changed.id) }
        assertTrue(form in screens.screensRemoved)
        assertTrue(confirmation in screens.screensRemoved)
    }

    @Test
    fun `cancels a deletion`() = runTest(dispatcher) {
        val form = change()
        advanceUntilIdle()

        form.onGetTemplate().buttons.last().tap()
        (top.onGetTemplate() as MessageTemplate).actions.last().tap()
        assertEquals(form, top)
        coVerify(exactly = 0) { repository.delete(any()) }
    }

    @Test
    fun `tells that the days cannot be loaded, and tries again`() = runTest(dispatcher) {
        val loaded = repository.period(monday, monday)
        coEvery { repository.period(any(), any()) } returns ApiResult.Failure(ApiError.Network)
        val form = new()
        advanceUntilIdle()

        form.onGetTemplate().row("Jour").tap()
        val days = top
        advanceUntilIdle()
        val message = days.onGetTemplate() as MessageTemplate
        assertEquals("Les disponibilités n'ont pas pu être chargées.", message.message.toString())

        coEvery { repository.period(any(), any()) } returns loaded
        message.actions.single().tap()
        advanceUntilIdle()
        assertEquals("Lundi 14 décembre | 6 h libres", days.onGetTemplate().lines.first())
        // The free time tapped is chosen once the working hours are known.
        assertEquals("Durée | 30 min", form.onGetTemplate().fields[1])
    }

    @Test
    fun `says when the server wakes up`() = runTest(dispatcher) {
        coEvery { repository.period(any(), any()) } coAnswers { awaitCancellation() }
        coEvery { repository.update(any(), any()) } coAnswers { awaitCancellation() }
        val form = change()
        form.onGetTemplate().row("Horaire").tap()
        val starts = top
        assertTrue(starts.onGetTemplate().list.isLoading)

        form.onGetTemplate().buttons.first().tap()
        advanceTimeBy(LONG_WAIT_MS + 1)
        val waking = "Le serveur se réveille, encore quelques secondes."
        assertEquals(waking, (starts.onGetTemplate() as MessageTemplate).message.toString())
        assertEquals(waking, (form.onGetTemplate() as MessageTemplate).message.toString())
    }

    @Test
    fun `asks to sign in once the session has ended`() = runTest(dispatcher) {
        coEvery { repository.update(any(), any()) } returns ApiResult.Failure(ApiError.Http(401))
        val form = change()
        advanceUntilIdle()

        form.onGetTemplate().buttons.first().tap()
        advanceUntilIdle()
        assertTrue((form.onGetTemplate() as MessageTemplate).message.toString().startsWith("Connectez-vous"))
    }
}
