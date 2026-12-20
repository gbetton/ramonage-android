package com.gbetton.ramonage

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator
import com.gbetton.ramonage.feature.appointments.AppointmentDatesViewModel
import com.gbetton.ramonage.feature.appointments.AppointmentsViewModel
import com.gbetton.ramonage.feature.appointments.CustomerHistoryCarScreen
import com.gbetton.ramonage.feature.appointments.CustomerHistoryViewModel
import com.gbetton.ramonage.feature.appointments.DatedAppointment
import com.gbetton.ramonage.feature.customers.CarCustomersViewModel
import com.gbetton.ramonage.feature.customers.Customer
import com.gbetton.ramonage.feature.customers.CustomerViewModel
import com.gbetton.ramonage.feature.customers.CustomersCarScreen
import com.gbetton.ramonage.feature.home.AppointmentCarScreen
import com.gbetton.ramonage.feature.home.CustomerCarScreen
import com.gbetton.ramonage.feature.home.DayCarScreen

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
    private val container by lazy { (carContext.applicationContext as RamonageApplication).container }
    private val screens get() = carContext.getCarService(ScreenManager::class.java)

    override fun onCreateScreen(intent: Intent): Screen =
        DayCarScreen(carContext, ::openCustomers, ::openAppointment, container.dayRouteRepository) {
            AppointmentsViewModel(container.appointmentsRepository, container.travelsRepository)
        }

    private fun openAppointment(appointment: DatedAppointment) = screens.push(
        AppointmentCarScreen(
            carContext,
            appointment,
            onCustomer = ::openCustomer,
            createCustomer = { CustomerViewModel(container.customersRepository) },
            createAppointments = { CustomerHistoryViewModel(container.appointmentsRepository) },
        ),
    )

    private fun openCustomers() = screens.push(
        CustomersCarScreen(carContext, ::openCustomer) {
            CarCustomersViewModel(container.customersRepository, container.signInRepository)
        },
    )

    private fun openCustomer(customer: Customer) = screens.push(
        CustomerCarScreen(
            carContext,
            customer,
            onHistory = { openHistory(customer) },
            createCustomer = { CustomerViewModel(container.customersRepository) },
            createDates = { AppointmentDatesViewModel(container.appointmentsRepository) },
        ),
    )

    private fun openHistory(customer: Customer) = screens.push(
        CustomerHistoryCarScreen(carContext, customer) { CustomerHistoryViewModel(container.appointmentsRepository) },
    )
}
