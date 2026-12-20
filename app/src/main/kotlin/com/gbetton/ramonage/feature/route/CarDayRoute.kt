package com.gbetton.ramonage.feature.route

import android.content.Intent
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.core.net.toUri
import com.gbetton.ramonage.R
import com.gbetton.ramonage.feature.customers.tryStart

/** Opens the route of a day in Google Maps, on the phone: the car itself takes one destination at a time. */
class CarDayRoute(private val carContext: CarContext, private val viewModel: DayRouteViewModel) {
    /** Opens the link of [state] once it is known, or tells why there is none. */
    fun handle(state: DayRouteUiState) {
        val refusal = carContext.resources.refusalText(state)
        if (refusal != null) {
            tell(refusal)
            viewModel.dismiss()
        }
        state.link?.let { link ->
            val started =
                carContext.tryStart(Intent(Intent.ACTION_VIEW, link.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            if (started) tell(carContext.getString(R.string.car_day_route_opened))
            viewModel.opened(started)
        }
    }

    private fun tell(text: String) = CarToast.makeText(carContext, text, CarToast.LENGTH_LONG).show()
}
