package com.gbetton.ramonage.feature.appointments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gbetton.ramonage.RamonageApplication
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.network.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

/** What the form ends with: the appointment saved or deleted, from the day [date] to the day [newDate]. */
data class AppointmentFormResult(val deleted: Boolean, val date: LocalDate, val newDate: LocalDate)

/** Why the last save of the form failed. */
enum class SaveError {
    /** The slot is taken by another appointment (409 Conflict). */
    CONFLICT,
    OTHER,
}

/**
 * The form to change an appointment, or to delete it.
 *
 * @param appointment the appointment changed, null before the form is opened.
 * @param date the day the appointment was on when the form opened.
 * @param initial the values the form opened with: closing it once they are changed asks for a confirmation.
 * @param endChosen whether the end was chosen: a new start then keeps it while it can.
 * @param submitted whether *Enregistrer* was tapped: the end then shows its error.
 * @param nearness up to how many kilometers or minutes another appointment is near.
 * @param month the month shown by the calendar.
 * @param months the agenda of each month loaded, with the appointment changed in it.
 * @param travel how the roads are shown and compared, null until known.
 * @param roads the roads from the customer to the others asked so far.
 * @param roadsLoading whether roads are asked: the calendar then shows the availability without proximity.
 * @param deleted whether the appointment was deleted, rather than saved.
 * @param done whether the appointment was saved or deleted: the form then closes.
 */
data class AppointmentFormUiState(
    val appointment: Appointment? = null,
    val date: LocalDate? = null,
    val initial: AppointmentFormValues? = null,
    val values: AppointmentFormValues? = initial,
    val endChosen: Boolean = false,
    val submitted: Boolean = false,
    val nearness: Int = DEFAULT_NEARNESS,
    val month: YearMonth? = null,
    val months: Map<YearMonth, PeriodSchedule> = emptyMap(),
    val monthError: ApiError? = null,
    val travel: Travel? = null,
    val roads: Map<String, Road> = emptyMap(),
    val roadsLoading: Boolean = false,
    val saving: Boolean = false,
    val saveError: SaveError? = null,
    val confirmingDelete: Boolean = false,
    val deleting: Boolean = false,
    val deleteFailed: Boolean = false,
    val deleted: Boolean = false,
    val done: Boolean = false,
    val sessionExpired: Boolean = false,
) {
    /** Whether something was changed: closing the form then asks for a confirmation. */
    val changed: Boolean
        get() = values != initial

    /** The error of the end to show: once it was chosen, or once the form was submitted. */
    val endError: EndError?
        get() = values?.endError()?.takeIf { submitted || endChosen }

    /** The day [date], without the appointment changed, once its month is loaded. */
    fun day(date: LocalDate): DaySchedule? = months[YearMonth.from(date)]?.day(date, appointment?.id)

    /**
     * Whether the appointments of a customer are near the customer of the appointment; null while the roads or the
     * settings are not known: the calendar then shows the availability without proximity.
     */
    val isNear: ((String) -> Boolean)?
        get() {
            val customer = appointment?.customer?.id ?: return null
            val travel = travel ?: return null
            return if (roadsLoading) null else isNear(customer, roads, travel, nearness)
        }

    companion object {
        const val DEFAULT_NEARNESS = 10
        const val MIN_NEARNESS = 10
        const val MAX_NEARNESS = 60
    }
}

/** Fills the form of an appointment, and saves or deletes it through the back end. */
class AppointmentFormViewModel(private val repository: AppointmentsRepository, today: () -> LocalDate = ::today) :
    ViewModel() {
    private val state = MutableStateFlow(AppointmentFormUiState())
    val uiState: StateFlow<AppointmentFormUiState> = state.asStateFlow()
    private val loader = AvailabilityLoader(repository, state, viewModelScope, today)

    /**
     * Opens the form of [appointment], on the day [date]. The form already open for it is kept as it is, when the
     * screen is shown again (rotation).
     */
    fun open(appointment: Appointment, date: LocalDate) {
        if (state.value.appointment?.id == appointment.id && !state.value.done) return
        close()
        state.value =
            AppointmentFormUiState(
                appointment = appointment,
                date = date,
                initial = formValues(appointment, date),
                month = YearMonth.from(date),
            )
        loader.start(date)
    }

    fun showMonth(month: YearMonth) {
        state.update { it.copy(month = month) }
        loader.loadMonth(month)
    }

    fun changeNearness(nearness: Int) = state.update { it.copy(nearness = nearness) }

    fun chooseDate(date: LocalDate) {
        state.update { it.copy(values = it.values?.copy(date = date)) }
        loader.loadMonth(YearMonth.from(date))
    }

    /** Sets the start, from the menu or the day's slots, and moves the end with it unless it was chosen. */
    fun chooseStart(start: Int) = state.update { current ->
        val hours = current.months.values.firstOrNull()?.hours
        val values = current.values
        val end = if (hours == null) values?.end else endAfter(hours, start, values?.end, current.endChosen)
        current.copy(values = values?.copy(start = start, end = end))
    }

    /** The end chosen or the notes typed, kept to [MAX_NOTES_LENGTH] characters. */
    fun change(values: AppointmentFormValues) = state.update {
        it.copy(
            values = values.copy(notes = values.notes.take(MAX_NOTES_LENGTH)),
            endChosen = it.endChosen || values.end != it.values?.end,
        )
    }

    /** Saves the appointment if the form is valid. */
    fun save() {
        state.update { it.copy(submitted = true) }
        val current = state.value.takeIf { !it.saving && !it.deleting }
        val appointment = current?.appointment
        val values = current?.values?.takeIf { it.endError() == null }
        if (appointment == null || values == null) return
        state.update { it.copy(saving = true, saveError = null) }
        loader.launch {
            val result = repository.update(appointment.id, appointment.customer.id, values)
            state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(saving = false, done = true)

                    is ApiResult.Failure ->
                        it.copy(
                            saving = false,
                            saveError = if (result.error.httpCode == CONFLICT) SaveError.CONFLICT else SaveError.OTHER,
                            sessionExpired = it.sessionExpired || result.expired,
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
                            it.sessionExpired || result.expired,
                        )
                }
            }
        }
    }

    /** Closes the form; a load or a save still running is dropped. */
    fun close() {
        loader.cancel()
        state.value = AppointmentFormUiState()
    }

    companion object {
        private const val CONFLICT = 409

        val Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as RamonageApplication).container
                    AppointmentFormViewModel(container.appointmentsRepository)
                }
            }
    }
}
