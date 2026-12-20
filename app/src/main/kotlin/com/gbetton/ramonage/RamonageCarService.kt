package com.gbetton.ramonage

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator
import com.gbetton.ramonage.feature.customers.CarCustomersViewModel
import com.gbetton.ramonage.feature.customers.CustomersCarScreen

/** The app on the screen of the car, shown there by Android Auto. */
class RamonageCarService : CarAppService() {
    /** Android Auto, recognized by its signature: no other app may read the customers. */
    override fun createHostValidator(): HostValidator = HostValidator
        .Builder(applicationContext)
        .addAllowedHosts(R.array.car_hosts)
        .build()

    override fun onCreateSession(sessionInfo: SessionInfo): Session = RamonageCarSession()
}

/** The app in the car, from its opening there to its closing; it shares the session and the data of the phone app. */
class RamonageCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        val container = (carContext.applicationContext as RamonageApplication).container
        return CustomersCarScreen(carContext) {
            CarCustomersViewModel(container.customersRepository, container.signInRepository)
        }
    }
}
