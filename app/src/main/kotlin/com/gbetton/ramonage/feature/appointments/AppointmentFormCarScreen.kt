package com.gbetton.ramonage.feature.appointments

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.ScreenManager
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_PRIMARY
import com.gbetton.ramonage.core.car.ViewModelCarScreen
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.icon
import com.gbetton.ramonage.core.car.longWait
import com.gbetton.ramonage.core.car.messageTemplate
import com.gbetton.ramonage.core.car.signInTemplate
import com.gbetton.ramonage.core.car.waitingTemplate
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate

/** What the form of the car opens with: an appointment to change, or a new one on a day, at a time, for a customer. */
sealed interface CarFormOpening {
    data class Change(val dated: DatedAppointment) : CarFormOpening

    data class New(val date: LocalDate, val start: Int? = null, val customer: AppointmentCustomer? = null) :
        CarFormOpening
}

/**
 * The form of an appointment in the car, as on the phone and with its rules: a summary of its customer, duration, day
 * and start, each line opening a list to choose from, and at the top a check to save it and, for an appointment
 * changed, a bin to delete it, which asks first: the car allows no button with a title under a list. The notes are kept
 * as they are: they are typed on the phone.
 *
 * @param onPickCustomer opens the customers, to call back with the one tapped.
 * @param today the day in France, from which the days are listed.
 */
class AppointmentFormCarScreen(
    carContext: CarContext,
    private val opening: CarFormOpening,
    private val onPickCustomer: ((Customer) -> Unit) -> Unit,
    private val today: () -> LocalDate = ::today,
    createForm: () -> AppointmentFormViewModel,
) : ViewModelCarScreen(carContext) {
    private val form = viewModel(createForm)
    private val screens get() = carContext.getCarService(ScreenManager::class.java)
    private var waking = false
    private val duration = CarFormDuration(form)
    private val summary =
        CarFormSummary(
            carContext,
            CarFormSuggestions(carContext, form, duration),
            duration,
            CarFormPicks(
                customer = ::pickCustomer,
                day = { pick(FormChoice.DAY) },
                start = { pick(FormChoice.START) },
                duration = { pick(FormChoice.DURATION) },
            ),
        )

    /** Whether the last failure to save was read: the summary shows again until the next one. */
    private var failureRead = false

    /** The start of the free time tapped, chosen once the day is known: its free time limits the end. */
    private var pendingStart = (opening as? CarFormOpening.New)?.start

    init {
        marker = MARKER
    }

    override val changes =
        combine(
            form.uiState.onEach { state ->
                if (state.done) close(state)
                val start = pendingStart
                if (start != null && state.values?.let { state.day(it.date) } != null) {
                    pendingStart = null
                    duration.chooseStart(start)
                }
            },
            form.nextSlots,
            form.uiState.map { it.saving || it.deleting }.longWait(LONG_WAIT_MS),
        ) { _, _, long -> waking = long }

    override fun refresh() {
        // Shown again after a choice: the form stays as it is.
        if (form.uiState.value.date != null) return
        when (opening) {
            is CarFormOpening.Change -> {
                val (date, appointment) = opening.dated
                form.open(date, appointment, searchMinutes = duration.reset(appointment))
            }

            is CarFormOpening.New ->
                form.open(opening.date, customer = opening.customer, searchMinutes = duration.reset())
        }
    }

    private fun close(state: AppointmentFormUiState) {
        val text =
            when {
                state.deleted -> R.string.appointment_deleted
                state.isNew -> R.string.appointment_created
                else -> R.string.appointment_saved
            }
        CarToast.makeText(carContext, carContext.getString(text), CarToast.LENGTH_SHORT).show()
        // With the confirmation of the deletion above it.
        screens.popTo(MARKER)
        finish()
    }

    override fun onGetTemplate(): Template {
        val state = form.uiState.value
        val values = state.values
        val header = header(state).build()
        val error = state.saveError
        return when {
            state.sessionExpired -> carContext.signInTemplate {
                // The session renewed on the phone: the form as it was opened.
                pendingStart = (opening as? CarFormOpening.New)?.start
                form.close()
                refresh()
            }

            values == null || state.saving || state.done -> carContext.waitingTemplate(header, waking)

            error != null && !failureRead -> failure(header, error)

            else -> summary(state, values)
        }
    }

    private fun header(state: AppointmentFormUiState) = Header
        .Builder()
        .setStartHeaderAction(Action.BACK)
        .setTitle(carContext.getString(if (state.isNew) R.string.appointment_new else R.string.appointment_edit))

    /** The slot taken: another start is chosen, then the summary shows again. Else *Réessayer*. */
    private fun failure(header: Header, error: SaveError): Template = when (error) {
        SaveError.CONFLICT -> {
            val otherTime =
                Action
                    .Builder()
                    .setTitle(text(R.string.car_form_other_time))
                    .setFlags(Action.FLAG_PRIMARY)
                    .setBackgroundColor(CAR_PRIMARY)
                    .setOnClickListener {
                        failureRead = true
                        pick(FormChoice.START)
                    }.build()
            MessageTemplate
                .Builder(text(R.string.appointment_form_conflict))
                .setHeader(header)
                .addAction(otherTime)
                .build()
        }

        SaveError.OTHER -> carContext.messageTemplate(header, text(R.string.appointment_form_save_error), ::save)
    }

    private fun summary(state: AppointmentFormUiState, values: AppointmentFormValues): Template {
        val list = summary.list(state, values)
        val save =
            Action
                .Builder()
                .setIcon(carContext.emberIcon(R.drawable.ic_check))
                .setEnabled(values.errors().none)
                .setOnClickListener(::save)
                .build()
        val buttons = header(state).addEndHeaderAction(save)
        if (!state.isNew) {
            val delete =
                Action
                    .Builder()
                    .setIcon(carContext.icon(R.drawable.ic_trash))
                    .setOnClickListener { screens.push(DeleteAppointmentCarScreen(carContext, form)) }
                    .build()
            buttons.addEndHeaderAction(delete)
        }
        return ListTemplate.Builder().setHeader(buttons.build()).setSingleList(list).build()
    }

    private fun save() {
        failureRead = false
        form.save()
    }

    private fun pickCustomer() = onPickCustomer { picked ->
        form.uiState.value.values?.let { form.change(it.copy(customer = picked.toAppointmentCustomer())) }
        screens.popTo(MARKER)
    }

    private fun pick(choice: FormChoice) = screens.push(FormChoiceCarScreen(carContext, form, duration, choice, today))

    private fun text(id: Int): String = carContext.getString(id)

    private companion object {
        const val MARKER = "appointment_form"
    }
}
