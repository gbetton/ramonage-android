package com.gbetton.ramonage.feature.home

import androidx.activity.OnBackPressedCallback
import androidx.car.app.CarContext
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapController
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.lifecycle.lifecycleScope
import com.gbetton.ramonage.core.car.ViewModelCarScreen
import com.gbetton.ramonage.core.car.longWait
import com.gbetton.ramonage.core.car.messageTemplate
import com.gbetton.ramonage.core.car.signInTemplate
import com.gbetton.ramonage.core.car.waitingTemplate
import com.gbetton.ramonage.feature.appointments.AppointmentsViewModel
import com.gbetton.ramonage.feature.appointments.DatedAppointment
import com.gbetton.ramonage.feature.appointments.DayUiState
import com.gbetton.ramonage.feature.appointments.FRANCE
import com.gbetton.ramonage.feature.appointments.appointmentsErrorText
import com.gbetton.ramonage.feature.appointments.periods
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import com.gbetton.ramonage.feature.route.CarDayRoute
import com.gbetton.ramonage.feature.route.CarMap
import com.gbetton.ramonage.feature.route.CarPosition
import com.gbetton.ramonage.feature.route.DayMapViewModel
import com.gbetton.ramonage.feature.route.DayRouteRepository
import com.gbetton.ramonage.feature.route.DayRouteViewModel
import com.gbetton.ramonage.feature.route.MapContent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate

/** Opens the customers, the details of an appointment, or a new one on a day, at the start of a free time. */
class DayCarOpenings(
    val customers: () -> Unit,
    val appointment: (DatedAppointment) -> Unit,
    val free: (LocalDate, Int) -> Unit,
)

/**
 * The first screen of the car: a day, today first, with its appointments, free time, break and absences beside the map
 * of its customers. A day already shown stays when it cannot be loaded again: the network is often lost on the road.
 *
 * @param openings the screens opened from this one.
 * @param today the day in France.
 */
class DayCarScreen(
    carContext: CarContext,
    private val openings: DayCarOpenings,
    repository: DayRouteRepository,
    private val today: () -> LocalDate = { LocalDate.now(FRANCE) },
    createAppointments: () -> AppointmentsViewModel,
) : ViewModelCarScreen(carContext) {
    private val appointments = viewModel(createAppointments)
    private val maps = viewModel { DayMapViewModel(repository) }
    private val routes = viewModel { DayRouteViewModel(repository) }
    private val route = CarDayRoute(carContext, routes)
    private val map = CarMap(carContext, repository, lifecycleScope)
    private val position = CarPosition(carContext) { map.position = it }
    private val buttons = CarDayButtons(carContext, ::show)

    /** The day chosen; null for today, which then follows the date. */
    private val chosen = MutableStateFlow<LocalDate?>(null)
    private val date get() = chosen.value ?: today()
    private var mapped: LocalDate? = null
    private var waking = false

    /** Whether the last day known has a route: its button stays while the next day loads, rather than blink. */
    private var routed = false

    /** The line the list starts at, after the first ones when the car cannot list the whole day. */
    private var first = 0

    /** From the rest of the day, back to its start. */
    private val backToStart =
        object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() = startAt(0)
        }

    override val changes =
        combine(
            appointments.uiState,
            maps.uiState,
            routes.uiState.onEach(route::handle),
            combine(appointments.uiState, chosen) { _, _ -> day.schedule == null && day.error == null }
                .longWait(LONG_WAIT_MS),
        ) { _, _, _, long ->
            waking = long
            // The same day again, now too short for the rest of it that was shown.
            if (first > 0 && day.schedule?.let { first >= it.periods().size } == true) startAt(0)
            showMap()
        }

    private val day: DayUiState get() = appointments.uiState.value.day(date)

    init {
        lifecycle.addObserver(map.whileShown)
        lifecycle.addObserver(position)
        carContext.onBackPressedDispatcher.addCallback(this, backToStart)
    }

    override fun refresh() {
        // The days of the session that has ended, which would stay refused.
        if (appointments.uiState.value.sessionExpired) appointments.clear()
        appointments.load(date)
        maps.load(date)
    }

    private fun show(day: LocalDate) {
        chosen.value = day.takeIf { it != today() }
        startAt(0)
        refresh()
    }

    private fun startAt(line: Int) {
        first = line
        backToStart.isEnabled = line > 0
        invalidate()
    }

    private fun showMap() {
        val places = maps.uiState.value[date]
        val numbered =
            day.schedule?.appointments.orEmpty().mapIndexedNotNull { index, appointment ->
                places?.customers?.get(appointment.id)?.let { index + 1 to it }
            }
        map.show(
            MapContent(places?.departure, numbered.toMap(), places?.road.orEmpty()),
            newDay = mapped != date,
        )
        mapped = date
    }

    private fun showPosition() = if (position.allowed) {
        map.centerOnPosition()
    } else {
        position.ask {
            map.centerOnPosition()
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        if (appointments.uiState.value.sessionExpired) return carContext.signInTemplate(::refresh)
        val onToday = { show(today()) }.takeIf { chosen.value != null }
        day.schedule?.let { routed = it.appointments.isNotEmpty() }
        val onRoute = { routes.open(date) }.takeIf { routed }
        val mapStrip =
            buttons.mapStrip(onToday, position.allowed, ::showPosition)
        return MapWithContentTemplate
            .Builder()
            .setContentTemplate(content())
            .setActionStrip(buttons.strip(onRoute, openings.customers))
            .setMapController(MapController.Builder().setMapActionStrip(mapStrip).build())
            .build()
    }

    private fun header() = buttons.header(date, today(), rest = first > 0)

    private fun content(): Template {
        val schedule = day.schedule
        val error = day.error
        return when {
            schedule != null -> {
                val limit =
                    carContext
                        .getCarService(ConstraintManager::class.java)
                        .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
                val shown = date
                val rows =
                    CarDayRows(
                        carContext,
                        map.painter,
                        schedule,
                        day.travels,
                        maps.uiState.value[shown],
                        CarDayTaps(
                            onOpen = { openings.appointment(DatedAppointment(shown, it)) },
                            onFree = { openings.free(shown, it) },
                        ),
                    )
                ListTemplate.Builder().setHeader(header()).setSingleList(rows.list(first, limit, ::startAt)).build()
            }

            day.loading || error == null -> carContext.waitingTemplate(header(), waking)

            else -> carContext.messageTemplate(header(), carContext.appointmentsErrorText(error), ::refresh)
        }
    }
}
