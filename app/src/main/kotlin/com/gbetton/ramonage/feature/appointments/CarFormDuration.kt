package com.gbetton.ramonage.feature.appointments

/**
 * How long the appointment of the form of the car lasts: [minutes], an hour until another duration is chosen. The end
 * follows the start, and stops at the end of its free time: a later one would take another appointment's slot. The
 * next free slots last that long.
 */
internal class CarFormDuration(private val form: AppointmentFormViewModel) {
    var minutes = USUAL_MINUTES
        private set

    /** Back to the duration of the appointment changed, or to the usual one for a new appointment, then given. */
    fun reset(appointment: Appointment? = null): Int {
        minutes = appointment?.let { it.end - it.start } ?: USUAL_MINUTES
        return minutes
    }

    /** Sets the duration, and the end; without a start any more when the one chosen does not have room for it. */
    fun choose(minutes: Int, fits: Boolean) {
        this.minutes = minutes
        form.changeSearch(minutes = minutes)
        val values = form.uiState.value.values ?: return
        val start = values.start?.takeIf { fits }
        form.change(values.copy(start = start, end = start?.plus(minutes)))
    }

    /** Sets the start, once the day is known. */
    fun chooseStart(start: Int) {
        form.chooseStart(start)
        val state = form.uiState.value
        val hours = state.months.values.firstOrNull()?.hours ?: return
        val last = endOptions(hours, start, null).lastOrNull() ?: return
        state.values?.let { values ->
            val free = state.freeDay(values.date)?.freeUntil(start) ?: last
            form.change(values.copy(end = minOf(start + minutes, last, free)))
        }
    }
}
