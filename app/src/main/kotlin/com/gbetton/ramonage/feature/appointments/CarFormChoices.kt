package com.gbetton.ramonage.feature.appointments

import androidx.car.app.CarContext
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Row
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_FREE
import com.gbetton.ramonage.core.car.emberIcon
import com.gbetton.ramonage.core.car.icon
import com.gbetton.ramonage.core.car.inColor
import com.gbetton.ramonage.core.car.inEmber
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The choices, which the car may list in several pages: [nextFrom] titles the line that opens the page from one. */
internal class ChoiceLines(val rows: List<Row>, val nextFrom: (Int) -> String) {
    companion object {
        val NONE = ChoiceLines(emptyList()) { "" }
    }
}

/** The days that can be chosen: from [today], the day of the form [date] first if it is earlier, but Sundays. */
internal fun choosableDays(date: LocalDate, today: LocalDate): List<LocalDate> {
    val end = today.plusMonths(SEARCH_MONTHS)
    val next =
        generateSequence(today) { it.plusDays(1) }
            .takeWhile { it < end }
            .filter { it.dayOfWeek != DayOfWeek.SUNDAY }
            .toList()
    return if (date < today) listOf(date) + next else next
}

/**
 * The choices of [FormChoiceCarScreen], by the rules of the phone: the next days but Sundays, with their free time and
 * whether a slot is near; the whole day chosen, its free half hours between its appointments ([CarFormDay]); the
 * durations. The value chosen has a check; tapping a line sets it in [form], then calls [onChosen].
 */
internal class CarFormChoices(
    private val carContext: CarContext,
    private val form: AppointmentFormViewModel,
    private val duration: CarFormDuration,
    private val onChosen: () -> Unit,
) {
    fun title(choice: FormChoice, values: AppointmentFormValues): String = when (choice) {
        FormChoice.DAY -> text(R.string.car_form_day)
        FormChoice.START -> titled(R.string.car_form_time, shortDay(values.date))
        FormChoice.DURATION -> text(R.string.car_form_duration)
    }

    private fun titled(choice: Int, value: String) =
        carContext.getString(R.string.car_form_choice_title, text(choice), value)

    fun days(state: AppointmentFormUiState, values: AppointmentFormValues, today: LocalDate): ChoiceLines {
        val all = choosableDays(values.date, today)
        val roads = CarFormRoads(carContext.resources, state)
        val rows =
            all.map { date ->
                choiceRow(
                    dayTitleText(date),
                    freeText(state.day(date), roads),
                    chosenIcon(date == values.date, R.drawable.ic_calendar),
                ) {
                    form.change(values.copy(date = date))
                }
            }
        return ChoiceLines(rows) { carContext.getString(R.string.car_form_next_days, dayText(all[it])) }
    }

    /** "2 h 30 libres · créneau proche" in green, "· tous éloignés" in orange, "Complet", or an absence. */
    private fun freeText(day: DaySchedule?, roads: CarFormRoads): CharSequence {
        if (day == null) return text(R.string.appointment_form_next_searching)
        val free = day.periods().filterIsInstance<DaySegment.Free>().sumOf { it.end - it.start }
        val text = carContext.resources.durationText(free)
        return when {
            day.absences.any { it.wholeDay } -> text(R.string.appointments_absent_day)

            day.freeRuns().isEmpty() -> text(R.string.car_form_day_full)

            // What is left is during an absence: it can still be chosen, as on the phone.
            free == 0 -> text(R.string.appointments_absent_short)

            else -> when (roads.hasNearSlot(day)) {
                null -> inColor(carContext.getString(R.string.car_form_day_free, text), CAR_FREE)
                true -> inColor(carContext.getString(R.string.car_form_day_near, text), CAR_FREE)
                false -> inEmber(carContext.getString(R.string.car_form_day_far, text))
            }
        }
    }

    /** The day of the form, to choose its start. */
    fun starts(state: AppointmentFormUiState, values: AppointmentFormValues): ChoiceLines {
        val day = state.day(values.date) ?: return ChoiceLines.NONE
        return CarFormDay(carContext, state, day) { start ->
            duration.chooseStart(start)
            onChosen()
        }.lines()
    }

    /**
     * The durations, up to the longest half-day, whatever the free time of the start: one it has no room for asks for
     * another start.
     */
    fun durations(state: AppointmentFormUiState, values: AppointmentFormValues): ChoiceLines {
        val day = state.day(values.date) ?: return ChoiceLines.NONE
        val chosen = values.duration ?: duration.minutes
        val longest = maxOf(day.hours.morning.length, day.hours.afternoon.length)
        val all = ((SLOT_MINUTES..longest step SLOT_MINUTES) + chosen).distinct().sorted()
        val until = values.start?.let { start -> day.freeRuns().find { start in it }?.end }
        val rows =
            all.map { minutes ->
                val end = values.start?.plus(minutes)
                val fits = minutes == chosen || end == null || until == null || end <= until
                val text = if (fits) null else text(R.string.car_form_too_long)
                val image = chosenIcon(minutes == chosen, R.drawable.ic_clock)
                choiceRow(carContext.resources.durationText(minutes), text, image) { duration.choose(minutes, fits) }
            }
        return ChoiceLines(rows) {
            carContext.getString(R.string.car_form_longer, carContext.resources.durationText(all[it]))
        }
    }

    private val Period.length get() = end - start

    private fun choiceRow(title: String, text: CharSequence?, image: CarIcon, choose: () -> Unit) = Row
        .Builder()
        .setTitle(title)
        .setImage(image)
        .apply { if (text != null) addText(text) }
        .setOnClickListener {
            choose()
            onChosen()
        }.build()

    /** A check in orange on the value chosen, else the icon [id]. */
    private fun chosenIcon(chosen: Boolean, id: Int) =
        if (chosen) carContext.emberIcon(R.drawable.ic_check) else carContext.icon(id)

    private fun text(id: Int): String = carContext.getString(id)

    private companion object {
        val SHORT_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)

        /** "Lun. 21 déc.". */
        fun shortDay(date: LocalDate) = date.format(SHORT_DAY).replaceFirstChar { it.uppercase(Locale.FRENCH) }
    }
}
