package com.gbetton.ramonage.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gbetton.ramonage.core.network.ApiResult
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.appointments.AppointmentDates
import com.gbetton.ramonage.feature.appointments.AppointmentDatesViewModel
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.appointments.CustomerAppointmentsActions
import com.gbetton.ramonage.feature.customers.CustomerUiState
import com.gbetton.ramonage.testing.MainLooperFlush
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CustomerAppointmentsEntryTest {
    // Around the compose rule: see MainLooperFlush.
    @get:Rule(order = 0)
    val flush = MainLooperFlush()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val repository =
        mockk<AppointmentsRepository> {
            coEvery { appointmentDates("c1") } returns ApiResult.Success(AppointmentDates(next = null, last = null))
        }

    @Test
    fun `loads the dates once when shown during a load of the customer, then on each new one`() {
        var customer by mutableStateOf(CustomerUiState(id = "c1", loading = true))
        val dates = AppointmentDatesViewModel(repository)
        compose.setContent {
            RamonageTheme {
                CustomerAppointmentsEntry(
                    "c1",
                    customer,
                    dates,
                    CustomerAppointmentsActions(onEdit = {
                    }, onHistory = {}),
                )
            }
        }
        compose.waitForIdle()
        coVerify(exactly = 1) { repository.appointmentDates("c1") }

        customer = CustomerUiState(id = "c1")
        compose.waitForIdle()
        customer = CustomerUiState(id = "c1", loading = true)
        compose.waitForIdle()

        coVerify(exactly = 2) { repository.appointmentDates("c1") }
    }
}
