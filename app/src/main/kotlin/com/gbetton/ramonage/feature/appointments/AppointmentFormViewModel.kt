package com.gbetton.ramonage.feature.appointments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.network.httpCode
import com.gbetton.ramonage.core.network.isSessionExpired
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

/**
 * What the form ends with: the appointment added, saved or deleted, from the day [date] to the day [newDate].
 *
 * @param created whether the appointment is a new one.
 */
data class AppointmentFormResult(
    val deleted: Boolean,
    val date: LocalDate,
    val newDate: LocalDate,
    val created: Boolean = false,
)

/** Why the last save of the form failed. */
enum class SaveError {
    /** The slot is taken by another appointment (409 Conflict). */
    CONFLICT,
    OTHER,
}

/**
 * The form to add an appointment, or to change or delete one.
 *
 * @param appointment the appointment changed, null for a new one.
 * @param date the day the appointment was on when the form opened, or the day a new one was proposed on; null before
 *   the form is opened.
 * @param customerFixed whether the customer cannot be changed: that of an appointment, or of a new one added from the
 *   customer's details.
 * @param customerSearch the text typed to find the customer of a new appointment.
 * @param initial the values the form opened with: closing it once they are changed asks for a confirmation.
 * @param endChosen whether the end was chosen: a new start or other services then keep it while they can.
 * @param submitted whether *Enregistrer* was tapped: the end then shows its error.
 * @param nearness up to how many kilometers or minutes another appointment is near.
 * @param month the month shown by the calendar.
 * @param months the agenda of each month loaded, with the appointment changed in it.
 * @param freeDays the free slots of each month loaded, by how long they last, without the appointment changed.
 * @param monthError why a month, or its free slots, could not be loaded.
 * @param durations how long each service takes, in minutes, null while not known: the end proposed is then an hour
 *   after the start.
 * @param travel how the roads are shown and compared, null until known.
 * @param roads the roads from the customer to the others asked so far.
 * @param roadsToNext the roads from the appointments of each day chosen so far to the next one of their day, by the id
 *   of the appointment they start from.
 * @param searchFrom the day the form opened: the next free slots are looked for from then on.
 * @param searchMinutes how long the next free slots must last at least: the duration in the car, where it is chosen
 *   first; half an hour on the phone.
 * @param searchSettled the customers whose road was asked for the near slot: known, missing or failed.
 * @param roadsLoading whether roads are asked: the calendar then shows the availability without proximity.
 * @param deleted whether the appointment was deleted, rather than saved.
 * @param done whether the appointment was saved or deleted: the form then closes.
 */
data class AppointmentFormUiState(
    val appointment: Appointment? = null,
    val date: LocalDate? = null,
    val customerFixed: Boolean = false,
    val customerSearch: String = "",
    val initial: AppointmentFormValues? = null,
    val values: AppointmentFormValues? = initial,
    val endChosen: Boolean = false,
    val submitted: Boolean = false,
    val nearness: Int = DEFAULT_NEARNESS,
    val month: YearMonth? = null,
    val months: Map<YearMonth, PeriodSchedule> = emptyMap(),
    val freeDays: Map<FreeMonth, Map<LocalDate, FreeDay>> = emptyMap(),
    val monthError: ApiError? = null,
    val durations: Map<ServiceKind, Int>? = null,
    val travel: Travel? = null,
    val roads: Map<String, Road> = emptyMap(),
    val roadsToNext: Map<LocalDate, Map<String, Road>> = emptyMap(),
    val roadsLoading: Boolean = false,
    val searchFrom: LocalDate? = null,
    val searchMinutes: Int = SLOT_MINUTES,
    val searchSettled: Set<String> = emptySet(),
    val saving: Boolean = false,
    val saveError: SaveError? = null,
    val confirmingDelete: Boolean = false,
    val deleting: Boolean = false,
    val deleteFailed: Boolean = false,
    val deleted: Boolean = false,
    val done: Boolean = false,
    val sessionExpired: Boolean = false,
) {
    /** Whether the form adds an appointment, rather than changes one. */
    val isNew: Boolean
        get() = appointment == null

    /** Whether something was changed or typed: closing the form then asks for a confirmation. */
    val changed: Boolean
        get() = values != initial || (values?.customer == null && customerSearch.isNotBlank())

    /** The error of the end to show: once it was chosen, or once the form was submitted. */
    val endError: EndError?
        get() = values?.endError()?.takeIf { submitted || endChosen }

    /** Whether to show that no customer is chosen: once the form was submitted, as on the web. */
    val customerMissing: Boolean
        get() = submitted && values?.customer == null

    /** Whether to show that no start is chosen: once the form was submitted. */
    val startMissing: Boolean
        get() = submitted && values?.start == null

    /**
     * [values] with the end that follows their start and their services: the one chosen while it can, or the one
     * proposed. The end stays as it is without a start, and until the working hours are known.
     */
    fun withEnd(values: AppointmentFormValues): AppointmentFormValues {
        val start = values.start
        val hours = months.values.firstOrNull()?.hours
        if (start == null || hours == null) return values
        val minutes = durations?.let { values.services.sumOf(it::getValue) } ?: USUAL_MINUTES
        return values.copy(end = endAfter(hours, start, minutes, chosen = values.end.takeIf { endChosen }))
    }

    /** The free time of the day [date], in half hours, once that of its month is loaded. */
    fun freeDay(date: LocalDate): FreeDay? = freeDays[FreeMonth(YearMonth.from(date))]?.get(date)

    /** The day [date], without the appointment changed, once its month and its free time are loaded. */
    fun day(date: LocalDate): FormDay? = freeDay(date)?.let { free ->
        months[YearMonth.from(date)]?.let { FormDay(it.day(date, appointment?.id), free) }
    }

    /**
     * The road from the appointment [id] of the day chosen to the next one, if known. None to the appointment changed:
     * its slot is shown free, so the road would seem to lead to the one after it, as on the web.
     */
    fun roadToNext(id: String): Road? {
        val date = values?.date ?: return null
        val ofDay = months[YearMonth.from(date)]?.day(date)?.appointments.orEmpty()
        val next = ofDay.getOrNull(ofDay.indexOfFirst { it.id == id } + 1)
        return if (next == null || next.id == appointment?.id) null else roadsToNext[date]?.get(id)
    }

    /**
     * Whether the appointments of a customer are near the customer of the appointment; null while the roads or the
     * settings are not known: the calendar then shows the availability without proximity.
     */
    val isNear: ((String) -> Boolean)?
        get() {
            val customer = values?.customer?.id ?: return null
            val travel = travel ?: return null
            return if (roadsLoading) null else isNear(customer, roads, travel, nearness)
        }

    /** What the next free slots depend on, once the form is open. */
    val searchInputs: SearchInputs?
        get() = searchFrom?.let {
            SearchInputs(
                from = it,
                freeDays = freeDays,
                minutes = searchMinutes,
                customer = values?.customer?.id,
                travel = travel,
                nearness = nearness,
                roads = roads,
                settled = searchSettled,
            )
        }

    companion object {
        const val DEFAULT_NEARNESS = 10
        const val MIN_NEARNESS = 10
        const val MAX_NEARNESS = 60
    }
}

/** Fills the form of an appointment, and adds, saves or deletes it through the back end. */
class AppointmentFormViewModel(
    private val repository: AppointmentsRepository,
    travelsRepository: TravelsRepository,
    freeDaysRepository: FreeDaysRepository,
    private val today: () -> LocalDate = ::today,
) : ViewModel() {
    private val state = MutableStateFlow(AppointmentFormUiState())
    val uiState: StateFlow<AppointmentFormUiState> = state.asStateFlow()
    private val suggestions = NextSlotsMemo()
    private val loader = AvailabilityLoader(repository, freeDaysRepository, state, viewModelScope, suggestions, today)
    private val roadsToNext = RoadsToNextLoader(travelsRepository, state, viewModelScope)

    /** The two suggestions of the form, looked for again only when what they depend on changes. */
    val nextSlots: StateFlow<NextSlots?> =
        state.map { suggestions.of(it.searchInputs)?.slots }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Opens the form of [appointment] of the day [date], or of a new appointment on that day, for [customer] and over
     * the free half hour [slot] if given: a start chosen later moves the end with it. The next free slots last at least
     * [searchMinutes].
     * The form already open for the same appointment is kept as it is, when the screen is shown again (rotation).
     */
    fun open(
        date: LocalDate,
        appointment: Appointment? = null,
        customer: AppointmentCustomer? = null,
        slot: DaySegment.Free? = null,
        searchMinutes: Int = SLOT_MINUTES,
    ) {
        val current = state.value
        val same =
            current.date != null && current.appointment?.id == appointment?.id &&
                (appointment != null || current.customerFixed == (customer != null))
        if (same && !current.done) return
        close()
        val initial = if (appointment == null) newFormValues(date, customer, slot) else formValues(appointment, date)
        state.value =
            AppointmentFormUiState(
                appointment = appointment,
                date = date,
                customerFixed = initial.customer != null,
                initial = initial,
                month = YearMonth.from(date),
                searchFrom = today(),
                searchMinutes = searchMinutes,
            )
        loader.start(date)
        roadsToNext.load(date)
    }

    fun showMonth(month: YearMonth) {
        state.update { it.copy(month = month) }
        loader.loadMonth(month)
    }

    /**
     * Up to how many kilometers or minutes another appointment is near, and how long the next free slots must last at
     * least: the search may need other free slots, and more roads.
     */
    fun changeSearch(nearness: Int = state.value.nearness, minutes: Int = state.value.searchMinutes) {
        state.update { it.copy(nearness = nearness, searchMinutes = minutes) }
        loader.search()
    }

    /** Sets the start, from the menu or the day's slots, and moves the end with it unless it was chosen. */
    fun chooseStart(start: Int) = state.update { current ->
        current.copy(values = current.values?.copy(start = start)?.let(current::withEnd))
    }

    /**
     * The customer, the services, the day, the end or the notes chosen, the notes kept to [MAX_NOTES_LENGTH]
     * characters. Another day loads its month, which the calendar shows, as for a suggested slot, and the roads between
     * its appointments; another customer asks the roads from it; other services move the end with the time they take,
     * unless it was chosen.
     */
    fun change(values: AppointmentFormValues) {
        val before = state.value.values
        val otherServices = values.services.isNotEmpty() && values.services != before?.services
        state.update {
            it.copy(
                values =
                (if (otherServices) it.withEnd(values) else values)
                    .copy(notes = values.notes.take(MAX_NOTES_LENGTH)),
                endChosen = it.endChosen || values.end != before?.end,
                month = if (values.date != before?.date) YearMonth.from(values.date) else it.month,
            )
        }
        if (values.customer != before?.customer) loader.changeCustomer()
        if (values.date != before?.date) {
            loader.loadMonth(YearMonth.from(values.date))
            roadsToNext.load(values.date)
        }
    }

    /** The text typed to find the customer of a new appointment: no customer is chosen any more. */
    fun searchCustomer(search: String) {
        val values = state.value.values ?: return
        if (state.value.customerFixed) return
        state.update { it.copy(customerSearch = search) }
        if (values.customer != null) change(values.copy(customer = null))
    }

    /** Adds or saves the appointment if the form is valid. */
    fun save() {
        state.update { it.copy(submitted = true) }
        val current = state.value.takeIf { !it.saving && !it.deleting }
        val values = current?.values?.takeIf { it.errors().none } ?: return
        val appointment = current.appointment
        state.update { it.copy(saving = true, saveError = null) }
        loader.launch {
            val result =
                if (appointment == null) repository.create(values) else repository.update(appointment.id, values)
            state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(saving = false, done = true)

                    is ApiResult.Failure ->
                        it.copy(
                            saving = false,
                            saveError = if (result.error.httpCode == CONFLICT) SaveError.CONFLICT else SaveError.OTHER,
                            sessionExpired = it.sessionExpired || result.error.isSessionExpired,
                        )
                }
            }
        }
    }

    /** Asks whether to delete the appointment, or stops asking when [confirming] is false. */
    fun confirmDelete(confirming: Boolean) = state.update {
        it.copy(confirmingDelete = confirming, deleteFailed = if (confirming) it.deleteFailed else false)
    }

    fun delete() {
        val current = state.value
        val appointment = current.appointment ?: return
        if (current.deleting || current.saving) return
        state.update { it.copy(deleting = true, deleteFailed = false) }
        loader.launch {
            val result = repository.delete(appointment.id)
            state.update {
                when (result) {
                    is ApiResult.Success ->
                        it.copy(deleting = false, confirmingDelete = false, deleted = true, done = true)

                    is ApiResult.Failure ->
                        it.copy(
                            deleting = false,
                            deleteFailed = true,
                            sessionExpired =
                            it.sessionExpired || result.error.isSessionExpired,
                        )
                }
            }
        }
    }

    /** Closes the form; a load or a save still running is dropped. */
    fun close() {
        loader.cancel()
        roadsToNext.cancel()
        state.value = AppointmentFormUiState()
    }

    companion object {
        private const val CONFLICT = 409

        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    AppointmentFormViewModel(
                        container.appointmentsRepository,
                        container.travelsRepository,
                        container.freeDaysRepository,
                    )
                }
            }
    }
}
