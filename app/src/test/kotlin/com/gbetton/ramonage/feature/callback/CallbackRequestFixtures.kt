package com.gbetton.ramonage.feature.callback

import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.api.model.ServiceKind
import java.time.OffsetDateTime

/** Made-up requests, the oldest first, as the back end gives them. */
val sampleCallbackRequests =
    listOf(
        CallbackRequest(
            id = "r1",
            firstName = "Inès",
            lastName = "Faure",
            phone = "07 61 08 94 35",
            town = "Thônes",
            services = listOf(ServiceKind.ROOF_CLEANING),
            inserts = emptyList(),
            sentAt = OffsetDateTime.parse("2026-12-22T19:17:00Z"),
        ),
        CallbackRequest(
            id = "r2",
            firstName = "Théo",
            lastName = "Lambert",
            phone = "06 90 12 47 58",
            town = "Cran-Gevrier",
            services = listOf(ServiceKind.CHIMNEY_SWEEPING, ServiceKind.ROOF_CLEANING),
            inserts = listOf(InsertType.WOOD, InsertType.GAS),
            sentAt = OffsetDateTime.parse("2026-12-24T10:30:00Z"),
        ),
        CallbackRequest(
            id = "r3",
            firstName = "Claire",
            lastName = "Moreau",
            phone = "06 43 77 25 09",
            town = "Faverges",
            services = listOf(ServiceKind.CHIMNEY_SWEEPING),
            inserts = emptyList(),
            sentAt = OffsetDateTime.parse("2026-12-25T08:12:00Z"),
        ),
    )
