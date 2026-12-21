package com.gbetton.ramonage.feature.appointments

import androidx.activity.OnBackPressedCallback
import androidx.car.app.CarContext
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.ViewModelCarScreen
import com.gbetton.ramonage.core.car.longWait
import com.gbetton.ramonage.core.car.messageTemplate
import com.gbetton.ramonage.core.car.waitingTemplate
import com.gbetton.ramonage.feature.customers.LONG_WAIT_MS
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

/** What [FormChoiceCarScreen] chooses. */
enum class FormChoice { DAY, START, DURATION }

/**
 * A list to choose the day, the start or the duration of the form of the car, by the rules of the phone
 * ([CarFormChoices]); tapped, a line sets its value and goes back to the summary. When the car allows fewer lines, the
 * last one opens the next ones.
 *
 * @param today the day in France, from which the days are listed.
 */
internal class FormChoiceCarScreen(
    carContext: CarContext,
    private val form: AppointmentFormViewModel,
    private val duration: CarFormDuration,
    private val choice: FormChoice,
    private val today: () -> LocalDate = ::today,
) : ViewModelCarScreen(carContext) {
    private var waking = false
    override val changes =
        combine(
            form.uiState,
            form.nextSlots,
            form.uiState.map { !it.loaded && it.monthError == null }.longWait(LONG_WAIT_MS),
        ) { _, _, long -> waking = long }
    private val choices = CarFormChoices(carContext, form, duration, onChosen = ::finish)

    /** The line the choices start at, after the first ones when the car cannot list them all. */
    private var first = 0

    /** From the next choices, back to the first ones. */
    private val backToStart =
        object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() = startAt(0)
        }

    init {
        carContext.onBackPressedDispatcher.addCallback(this, backToStart)
    }

    private val limit
        get() =
            carContext
                .getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)

    /** Loads the months of the days listed, each once, and their roads: the first month last, as it is the one kept. */
    override fun refresh() {
        val values = form.uiState.value.values ?: return
        val days =
            when (choice) {
                FormChoice.DAY -> choosableDays(values.date, today()).drop(first).take(limit)
                FormChoice.START, FormChoice.DURATION -> listOf(values.date)
            }
        days.map(YearMonth::from).distinct().asReversed().forEach(form::showMonth)
    }

    private fun startAt(line: Int) {
        first = line
        backToStart.isEnabled = line > 0
        refresh()
        invalidate()
    }

    override fun onGetTemplate(): Template {
        val state = form.uiState.value
        // The form closed meanwhile.
        val values = state.values ?: return ListTemplate.Builder().setLoading(true).build().also { finish() }
        val header = Header.Builder().setStartHeaderAction(Action.BACK).setTitle(choices.title(choice, values)).build()
        val error = state.monthError
        return when {
            state.loaded -> list(header, lines(state, values))

            error != null ->
                carContext.messageTemplate(
                    header,
                    carContext.getString(R.string.appointment_form_month_error),
                    ::refresh,
                )

            else -> carContext.waitingTemplate(header, waking)
        }
    }

    private fun lines(state: AppointmentFormUiState, values: AppointmentFormValues) = when (choice) {
        FormChoice.DAY -> choices.days(state, values, today())
        FormChoice.START -> choices.starts(state, values)
        FormChoice.DURATION -> choices.durations(state, values)
    }

    /** Whether the day of the form is known: the other months may still load, or fail, one by one. */
    private val AppointmentFormUiState.loaded get() = values?.let { day(it.date) } != null

    private fun list(header: Header, lines: ChoiceLines): Template {
        val left = lines.rows.drop(first)
        val shown = if (left.size <= limit) left else left.take(limit - 1)
        val list = ItemList.Builder().setNoItemsMessage(carContext.getString(R.string.car_form_none))
        shown.forEach(list::addItem)
        if (shown.size < left.size) {
            val next = first + shown.size
            list.addItem(Row.Builder().setTitle(lines.nextFrom(next)).setOnClickListener { startAt(next) }.build())
        }
        return ListTemplate.Builder().setHeader(header).setSingleList(list.build()).build()
    }
}
