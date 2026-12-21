package com.gbetton.ramonage.feature.appointments

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.Header
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.ViewModelCarScreen
import com.gbetton.ramonage.feature.customers.sortName

/**
 * Asks whether to delete the appointment of [form], with the words of the phone: *Supprimer* deletes it, and the form
 * then closes with this screen; *Annuler* goes back to the form.
 */
class DeleteAppointmentCarScreen(carContext: CarContext, private val form: AppointmentFormViewModel) :
    ViewModelCarScreen(carContext) {
    override val changes = form.uiState

    override fun refresh() = Unit

    override fun onGetTemplate(): Template {
        val state = form.uiState.value
        val header =
            Header.Builder().setStartHeaderAction(Action.BACK).setTitle(text(R.string.appointment_delete_title)).build()
        val template = MessageTemplate.Builder(message(state)).setHeader(header)
        if (state.deleting || state.done || state.appointment == null) {
            // Until the form under it closes both.
            template.setLoading(true)
        } else {
            template.addAction(delete()).addAction(cancel())
        }
        return template.build()
    }

    private fun delete() = Action
        .Builder()
        .setTitle(text(R.string.appointment_form_delete))
        .setFlags(Action.FLAG_PRIMARY)
        .setBackgroundColor(CarColor.RED)
        .setOnClickListener(form::delete)
        .build()

    private fun cancel() = Action
        .Builder()
        .setTitle(text(R.string.appointment_delete_cancel))
        .setOnClickListener(::finish)
        .build()

    /** The question of the phone, and the failure of the last try. */
    private fun message(state: AppointmentFormUiState): String {
        val customer = state.appointment?.customer
        val question =
            carContext.getString(
                R.string.appointment_delete_text,
                customer?.let { sortName(it.lastName, it.firstName) }.orEmpty(),
                state.date?.let(::dayText).orEmpty(),
            )
        return if (state.deleteFailed) "$question\n${text(R.string.appointment_delete_error)}" else question
    }

    private fun text(id: Int): String = carContext.getString(id)
}
