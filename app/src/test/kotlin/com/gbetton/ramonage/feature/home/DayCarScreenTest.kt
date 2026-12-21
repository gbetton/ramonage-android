package com.gbetton.ramonage.feature.home

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Application
import android.view.Display
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestAppManager
import androidx.car.app.testing.TestCarContext
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_PRIMARY
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.feature.appointments.Absence
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.appointments.AppointmentsViewModel
import com.gbetton.ramonage.feature.appointments.DatedAppointment
import com.gbetton.ramonage.feature.appointments.DaySchedule
import com.gbetton.ramonage.feature.appointments.TravelsRepository
import com.gbetton.ramonage.feature.appointments.minutesOf
import com.gbetton.ramonage.feature.appointments.sampleDay
import com.gbetton.ramonage.feature.appointments.sampleTravels
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import com.gbetton.ramonage.feature.route.DayMap
import com.gbetton.ramonage.feature.route.DayRouteRepository
import com.gbetton.ramonage.feature.route.DayStops
import com.gbetton.ramonage.feature.route.Place
import com.gbetton.ramonage.testing.MainDispatcherRule
import com.gbetton.ramonage.testing.tap
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

// advanceTimeBy and advanceUntilIdle are still experimental in kotlinx-coroutines-test; they are the documented way
// to test a delay.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class DayCarScreenTest {
    @get:Rule
    val main = MainDispatcherRule()
    private val dispatcher = main.dispatcher
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val repository = mockk<AppointmentsRepository>()
    private val travels = mockk<TravelsRepository>()
    private val routes = mockk<DayRouteRepository>()
    private val today = LocalDate.of(2026, 12, 20)
    private var customersOpened = 0
    private val opened = mutableListOf<DatedAppointment>()
    private val freeOpened = mutableListOf<Pair<LocalDate, Int>>()

    @Before
    fun setUp() {
        answer(ApiResult.Success(sampleDay))
        coEvery { travels.travelsToNext(any()) } returns ApiResult.Success(sampleTravels)
        coEvery { routes.map(any(), any()) } returns ApiResult.Success(DayMap(null, located("Durand-08:00")))
        coEvery { routes.tile(any()) } returns ApiResult.Failure(ApiError.Network)
        allowLines(20)
    }

    private fun located(vararg ids: String) = ids.associateWith { Place(45.9, 6.1) }

    private fun answer(result: ApiResult<DaySchedule>, date: LocalDate? = null) =
        coEvery { repository.day(date ?: any()) } returns result

    private fun allowLines(count: Int) = carContext.overrideCarService(
        ConstraintManager::class.java,
        mockk<ConstraintManager> { every { getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST) } returns count },
    )

    private fun open(): DayCarScreen {
        val screen =
            DayCarScreen(
                carContext,
                DayCarOpenings(
                    customers = { customersOpened++ },
                    appointment = opened::add,
                    free = { date, start -> freeOpened.add(date to start) },
                ),
                repository = routes,
                today = { today },
            ) {
                AppointmentsViewModel(repository, travels)
            }
        ScreenController(screen).moveToState(Lifecycle.State.RESUMED)
        return screen
    }

    private val DayCarScreen.template get() = onGetTemplate() as MapWithContentTemplate
    private val DayCarScreen.list get() = template.contentTemplate as ListTemplate
    private val DayCarScreen.message get() = template.contentTemplate as MessageTemplate
    private val DayCarScreen.rows get() = list.singleList!!.items.map { it as Row }
    private val DayCarScreen.lines
        get() = rows.map { row -> (listOf(row.title) + row.texts).joinToString(" | ") { it.toString() } }
    private val DayCarScreen.title get() = list.header!!.title.toString()
    private val DayCarScreen.buttons get() = template.actionStrip!!.actions
    private val DayCarScreen.buttonIcons get() = buttons.map { it.icon!!.icon!!.resId }
    private val DayCarScreen.mapButtons get() = template.mapController!!.mapActionStrip!!.actions

    private fun DayCarScreen.turn(button: Int) = list.header!!.endHeaderActions[button].tap()

    @Test
    fun `shows the whole day, the free time in as few lines as possible`() = runTest(dispatcher) {
        val screen = open()
        advanceUntilIdle()

        assertEquals("Aujourd'hui", screen.title)
        assertEquals(
            listOf(
                "08:00 · DURAND Camille | Annecy | 6,4 km jusqu'au suivant",
                "09:00 · Libre | 30 min",
                "09:30 · FAVRE Lucien | Sevrier · adresse non localisée | 14 km jusqu'au suivant",
                "10:30 · Libre | 1 h 30",
                "12:00 · Pause | 1 h 30",
                "13:30 · Libre | 30 min",
                "14:00 · MARTIN Élise | Talloires-Montmin · adresse non localisée",
                "15:30 · Absent | Formation",
            ),
            screen.lines,
        )
    }

    @Test
    fun `shows an absence of the whole day on one line, before the appointments left`() = runTest(dispatcher) {
        val away = listOf(Absence(null, null, "Congés"))
        answer(ApiResult.Success(sampleDay.copy(appointments = emptyList(), absences = away)))
        val screen = open()
        advanceUntilIdle()
        assertEquals(listOf("Absent toute la journée | Congés"), screen.lines)

        answer(ApiResult.Success(sampleDay.copy(absences = listOf(Absence(null, null, null)))))
        val busy = open()
        advanceUntilIdle()
        assertEquals("Absent toute la journée", busy.lines.first())
        assertEquals(4, busy.lines.size)
    }

    @Test
    fun `opens the rest of a day longer than the car allows, and comes back`() = runTest(dispatcher) {
        allowLines(6)
        val screen = open()
        advanceUntilIdle()
        assertEquals(6, screen.lines.size)
        assertEquals("Suite de la journée, à partir de 13:30", screen.lines.last())

        screen.rows.last().tap()
        assertEquals(listOf("13:30", "14:00", "15:30"), screen.lines.map { it.take(5) })
        assertEquals(Action.BACK, screen.list.header!!.startHeaderAction)

        carContext.onBackPressedDispatcher.onBackPressed()
        assertEquals(6, screen.lines.size)
        assertEquals(Action.APP_ICON, screen.list.header!!.startHeaderAction)
    }

    @Test
    fun `comes back to the start of a day that no longer has the rest shown`() = runTest(dispatcher) {
        allowLines(6)
        val screen = open()
        advanceUntilIdle()
        screen.rows.last().tap()

        val shorter = sampleDay.copy(appointments = sampleDay.appointments.take(1), absences = emptyList())
        answer(ApiResult.Success(shorter))
        // Away to another screen, then back.
        with(ScreenController(screen)) {
            moveToState(Lifecycle.State.CREATED)
            moveToState(Lifecycle.State.RESUMED)
        }
        advanceUntilIdle()
        assertTrue(screen.lines.first().startsWith("08:00 · DURAND Camille"))
        assertEquals(Action.APP_ICON, screen.list.header!!.startHeaderAction)
    }

    @Test
    fun `turns the days, and comes back to today`() = runTest(dispatcher) {
        val screen = open()
        advanceUntilIdle()
        assertEquals(listOf(R.drawable.ic_navigation, R.drawable.ic_customers), screen.buttonIcons)

        screen.turn(1)
        advanceUntilIdle()
        assertEquals("Demain", screen.title)
        screen.turn(1)
        advanceUntilIdle()
        assertEquals("Mar. 22 déc.", screen.title)
        assertEquals(listOf(R.drawable.ic_navigation, R.drawable.ic_customers), screen.buttonIcons)
        assertEquals(CAR_PRIMARY, screen.buttons.first().backgroundColor)
        assertEquals(3, screen.mapButtons.size)
        assertTrue((screen.buttons + screen.mapButtons.dropLast(1)).all { it.flags and Action.FLAG_IS_PERSISTENT != 0 })

        screen.mapButtons.first().tap()
        assertEquals(2, screen.mapButtons.size)
        screen.turn(0)
        advanceUntilIdle()
        assertEquals("Hier", screen.title)
    }

    @Test
    fun `opens the customers`() = runTest(dispatcher) {
        val screen = open()
        advanceUntilIdle()

        screen.buttons.last().tap()
        assertEquals(1, customersOpened)
    }

    @Test
    fun `opens an appointment of the day shown, and a new one at a free time`() = runTest(dispatcher) {
        val screen = open()
        screen.turn(1)
        advanceUntilIdle()

        screen.rows.filter { it.onClickDelegate != null }.forEach { it.tap() }
        assertEquals(sampleDay.appointments.map { DatedAppointment(today.plusDays(1), it) }, opened)
        val tomorrow = today.plusDays(1)
        assertEquals(
            listOf(tomorrow to minutesOf("09:00"), tomorrow to minutesOf("10:30"), tomorrow to minutesOf("13:30")),
            freeOpened,
        )
    }

    @Test
    fun `opens the directions to a customer in the car`() = runTest(dispatcher) {
        val screen = open()
        advanceUntilIdle()

        screen.rows.first().actions.single().tap()
        val intent = carContext.startCarAppIntents.single()
        assertEquals(CarContext.ACTION_NAVIGATE, intent.action)
        assertEquals("geo:0,0?q=12%20Rue%20des%20Lilas%2074000%20Annecy", intent.dataString)
        assertTrue(screen.rows.first { "Libre" in it.title.toString() }.actions.isEmpty())
    }

    @Test
    fun `opens the route of the day on the phone, only when parked, or says why not`() = runTest(dispatcher) {
        val stops = DayStops("Annecy", listOf("Sevrier"))
        coEvery { routes.stops(today) } returns ApiResult.Success(stops)
        val application = shadowOf(ApplicationProvider.getApplicationContext<Application>())
        application.checkActivities(false)
        val screen = open()
        advanceUntilIdle()
        val button = screen.buttons.first()
        assertTrue(button.onClickDelegate!!.isParkedOnly)

        button.tap()
        advanceUntilIdle()
        assertTrue(application.nextStartedActivity.dataString!!.startsWith("https://www.google.com/maps/dir/"))
        // The phone, not the display of the car: Robolectric keeps the options in a list of their own.
        val options = application.nextStartedActivityForResult.options!!
        assertEquals(Display.DEFAULT_DISPLAY, options.getInt("android.activity.launchDisplayId", -1))

        coEvery { routes.stops(today) } returns ApiResult.Success(stops.copy(departure = null))
        button.tap()
        advanceUntilIdle()
        assertNull(application.nextStartedActivity)
        val toasts = (carContext.getCarService(AppManager::class.java) as TestAppManager).toastsShown
        assertEquals("Itinéraire ouvert sur le téléphone.", toasts.first().toString())
        assertTrue(toasts.last().toString().startsWith("Aucune adresse de départ"))
    }

    @Test
    fun `keeps its buttons while the next day loads`() = runTest(dispatcher) {
        val screen = open()
        advanceUntilIdle()

        screen.list.header!!.endHeaderActions.last().tap()
        assertTrue(screen.list.isLoading)
        assertEquals(listOf(R.drawable.ic_navigation, R.drawable.ic_customers), screen.buttonIcons)
        assertEquals(3, screen.mapButtons.size)

        advanceUntilIdle()
        assertFalse(screen.list.isLoading)
        assertEquals(listOf(R.drawable.ic_navigation, R.drawable.ic_customers), screen.buttonIcons)
        assertEquals(3, screen.mapButtons.size)
    }

    @Test
    fun `offers no route on a day without appointments`() = runTest(dispatcher) {
        answer(ApiResult.Success(sampleDay.copy(appointments = emptyList())))
        val screen = open()
        advanceUntilIdle()

        assertEquals(listOf(R.drawable.ic_customers), screen.buttonIcons)

        screen.list.header!!.endHeaderActions.last().tap()
        advanceUntilIdle()
        assertEquals(listOf(R.drawable.ic_customers), screen.buttonIcons)
        assertEquals(3, screen.mapButtons.size)
    }

    @Test
    fun `asks for the position only when parked, then shows it`() = runTest(dispatcher) {
        val screen = open()
        advanceUntilIdle()
        val button = screen.mapButtons.first()
        assertTrue(button.onClickDelegate!!.isParkedOnly)
        button.tap()
        val request = carContext.lastPermissionRequestInfo!!
        assertEquals(listOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION), request.permissionsRequested)

        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(ACCESS_FINE_LOCATION)
        request.listener.onRequestPermissionsResult(listOf(ACCESS_FINE_LOCATION), listOf(ACCESS_COARSE_LOCATION))
        val allowed = screen.mapButtons.first()
        assertFalse(allowed.onClickDelegate!!.isParkedOnly)
        allowed.tap()
    }

    @Test
    fun `waits for the server, and says when it wakes up`() = runTest(dispatcher) {
        coEvery { repository.day(any()) } coAnswers { awaitCancellation() }
        val screen = open()
        assertTrue(screen.list.isLoading)

        advanceTimeBy(LONG_WAIT_MS + 1)
        assertEquals("Le serveur se réveille, encore quelques secondes.", screen.message.message.toString())
    }

    @Test
    fun `tells each failure and tries again, a day already shown staying`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Network))
        val screen = open()
        advanceUntilIdle()
        assertTrue(screen.message.message.toString().endsWith("Le serveur ne répond pas."))

        for ((error, text) in listOf(ApiError.Http(500) to "(code 500).", ApiError.InvalidResponse to "illisible.")) {
            answer(ApiResult.Failure(error))
            screen.message.actions.single().tap()
            advanceUntilIdle()
            assertTrue(screen.message.message.toString().endsWith(text))
        }

        answer(ApiResult.Success(sampleDay))
        screen.message.actions.single().tap()
        advanceUntilIdle()
        assertEquals(8, screen.lines.size)

        answer(ApiResult.Failure(ApiError.Network))
        screen.turn(1)
        screen.turn(0)
        advanceUntilIdle()
        assertEquals(8, screen.lines.size)
    }

    @Test
    fun `asks to sign in on the phone, then shows the day`() = runTest(dispatcher) {
        answer(ApiResult.Failure(ApiError.Http(401)))
        val screen = open()
        advanceUntilIdle()
        screen.let {
            val message = it.onGetTemplate() as MessageTemplate
            assertTrue(message.message.toString().startsWith("Connectez-vous sur le téléphone."))
            answer(ApiResult.Success(sampleDay))
            message.actions.single().tap()
        }
        advanceUntilIdle()

        assertEquals(8, screen.lines.size)
    }
}
