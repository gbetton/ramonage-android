package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.model.ServiceKind

/** 08:00 – 12:00, then 13:30 – 17:30. */
val workingHours = WorkingHours(morning = Period(8 * 60, 12 * 60), afternoon = Period(13 * 60 + 30, 17 * 60 + 30))

/** How long the services take on a new instance. */
val serviceDurations = mapOf(ServiceKind.CHIMNEY_SWEEPING to 60, ServiceKind.ROOF_CLEANING to 120)

/** An appointment of a made-up customer, from [start] to [end], "09:30", in [town]. */
fun appointment(
    start: String,
    end: String,
    lastName: String = "Durand",
    firstName: String? = "Camille",
    town: String = "Annecy",
) = Appointment(
    id = "$lastName-$start",
    start = minutesOf(start),
    end = minutesOf(end),
    customer =
    AppointmentCustomer(
        id = "customer-$lastName",
        firstName = firstName,
        lastName = lastName,
        phone = "06 12 34 56 78",
        address = "12 Rue des Lilas 74000 $town",
    ),
    services = listOf(ServiceKind.CHIMNEY_SWEEPING),
)

/** The roads of [sampleDay]: from Annecy to Sevrier, then on to Talloires, the last appointment. */
val sampleTravels =
    TravelsToNext(
        Travel.DISTANCE,
        mapOf("Durand-08:00" to Road(6_400, 540), "Favre-09:30" to Road(13_800, 1_140)),
    )

/** The day of the user guide: four appointments and a training in the late afternoon. */
val sampleDay =
    DaySchedule(
        hours = workingHours,
        appointments =
        listOf(
            appointment("08:00", "09:00"),
            appointment("09:30", "10:30", "Favre", "Lucien", "Sevrier"),
            appointment("14:00", "15:30", "Martin", "Élise", "Talloires-Montmin"),
        ),
        absences = listOf(Absence(start = minutesOf("15:30"), end = minutesOf("17:30"), text = "Formation")),
    )
